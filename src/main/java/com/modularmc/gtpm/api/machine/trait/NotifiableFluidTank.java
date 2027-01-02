package com.modularmc.gtpm.api.machine.trait;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.capability.recipe.FluidRecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.RecipeHelper;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.delivery.BulkRecipeOutput;
import com.modularmc.gtpm.api.recipe.handler.BulkRecipeInput;
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderFluidIngredient;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.api.transfer.BulkResourceHandler;
import com.modularmc.gtpm.api.transfer.CombinedBulkResourceHandler;
import com.modularmc.gtpm.api.transfer.fluid.CustomFluidTank;
import com.modularmc.gtpm.utils.GTTransferUtils;

import net.minecraft.core.Direction;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.Getter;

import java.util.List;
import java.util.function.Predicate;

public class NotifiableFluidTank extends NotifiableRecipeHandlerTrait<SizedFluidIngredient>
                                 implements BulkRecipeInput, BulkRecipeOutput, ICapabilityTrait.Fluids {

    public static final MachineTraitType<NotifiableFluidTank> TYPE = new MachineTraitType<>(NotifiableFluidTank.class);

    @Override
    public MachineTraitType<NotifiableFluidTank> getTraitType() {
        return TYPE;
    }

    @Getter
    public final IO handlerIO;
    @Getter
    public final IO capabilityIO;
    @SaveField
    @Getter
    protected final CustomFluidTank[] storages;
    @Getter
    protected boolean allowSameFluids; // Can different tanks be filled with the same fluid. It should be determined
                                       // while creating tanks.
    public final BulkResourceHandler<FluidResource> storage;

    @SaveField
    @SyncToClient
    @Getter
    protected final CustomFluidTank lockedFluid = new CustomFluidTank(FluidType.BUCKET_VOLUME);
    @Getter
    protected Predicate<FluidStack> filter = f -> true;

    public NotifiableFluidTank(int slots, long capacity, IO io, IO capabilityIO) {
        super();
        this.handlerIO = io;
        this.allowSameFluids = io == IO.OUT;
        this.storages = new CustomFluidTank[slots];
        this.capabilityIO = capabilityIO;
        for (int i = 0; i < this.storages.length; i++) {
            this.storages[i] = new CustomFluidTank(capacity);
            this.storages[i].setOnContentsChanged(this::onContentsChanged);
        }
        this.storage = new TankStorage();
    }

    public NotifiableFluidTank(List<CustomFluidTank> storages, IO io, IO capabilityIO) {
        super();
        this.handlerIO = io;
        this.storages = storages.toArray(CustomFluidTank[]::new);
        this.capabilityIO = capabilityIO;
        for (CustomFluidTank storage : this.storages) {
            storage.setOnContentsChanged(this::onContentsChanged);
        }
        this.allowSameFluids = io == IO.IN || io == IO.OUT;
        this.storage = new TankStorage();
    }

    public NotifiableFluidTank(int slots, long capacity, IO io) {
        this(slots, capacity, io, io);
    }

    public NotifiableFluidTank(List<CustomFluidTank> storages, IO io) {
        this(storages, io, io);
    }

    public void onContentsChanged() {
        onFieldWrite(false, true);
        notifyListeners();
    }

    @Override
    public List<Content> insertBulk(List<Content> products, boolean simulate) {
        return transferBulk(IO.OUT, products, simulate);
    }

    @Override
    public List<Content> extractBulk(List<Content> demands, boolean simulate) {
        return transferBulk(IO.IN, demands, simulate);
    }

    private List<Content> transferBulk(IO io, List<Content> entries, boolean simulate) {
        if (!handlerIO.support(io)) return entries;
        if (!simulate) beginTransfer();
        try (var transaction = Transaction.openRoot()) {
            ObjectArrayList<Content> left = null;
            for (var entry : entries) {
                var fluid = ((SizedFluidIngredient) entry.content).ingredient();
                if (fluid.fluids().isEmpty()) continue;
                long amount = entry.amount();
                long remaining = transfer(io, fluid, amount, transaction);
                if (remaining == 0) continue;
                if (left == null) left = new ObjectArrayList<>(entries.size());
                left.add(remaining == amount ? entry : entry.withAmount(remaining));
            }
            if (!simulate) transaction.commit();
            return left == null ? List.of() : left;
        } finally {
            if (!simulate) endTransfer();
        }
    }

    private long transfer(IO io, FluidIngredient ingredient, long remaining, TransactionContext transaction) {
        var storage = recipeStorage();
        if (io == IO.IN) {
            for (int tank = 0; tank < storage.size() && remaining > 0; tank++) {
                var resource = storage.getResource(tank);
                if (!resource.isEmpty() && resource.test(ingredient)) {
                    remaining -= GTTransferUtils.extract(storage, tank, resource, remaining, transaction);
                }
            }
        } else {
            var output = RecipeHelper.fluidStacks(ingredient).findFirst().orElse(FluidStack.EMPTY);
            if (output.isEmpty()) return remaining;
            remaining -= GTTransferUtils.insert(storage, FluidResource.of(output), remaining, transaction);
        }
        return remaining;
    }

    @Override
    public List<SizedFluidIngredient> handleRecipeInner(IO io, GTRecipe recipe, List<SizedFluidIngredient> left,
                                                        boolean simulate) {
        if (!handlerIO.support(io)) return left;
        if (io != IO.IN && io != IO.OUT) return left;

        if (!simulate) beginTransfer();
        try (var transaction = Transaction.openRoot()) {
            for (var it = left.listIterator(); it.hasNext();) {
                var ingredient = it.next();
                var fluid = ingredient.ingredient();
                int amount = ingredient.amount();
                if (fluid instanceof IntProviderFluidIngredient provider) {
                    fluid = provider.getInner();
                    amount = simulate ? provider.getCountProvider().maxInclusive() :
                            provider.getCountProvider().sample(GTValues.RNG);
                }
                if (amount <= 0 || fluid.fluids().isEmpty()) {
                    it.remove();
                    continue;
                }
                int remaining = (int) transfer(io, fluid, amount, transaction);
                if (remaining == 0) it.remove();
                else if (remaining != ingredient.amount() || fluid != ingredient.ingredient()) {
                    it.set(new SizedFluidIngredient(fluid, remaining));
                }
            }
            if (!simulate) transaction.commit();
            return left;
        } finally {
            if (!simulate) endTransfer();
        }
    }

    @Override
    public boolean test(SizedFluidIngredient ingredient) {
        return !isLocked() || lockedFluid.getResource(0).test(ingredient.ingredient());
    }

    @Override
    public int getPriority() {
        return isLocked() ? HIGH - size() : super.getPriority();
    }

    public boolean isLocked() {
        return !lockedFluid.isEmpty();
    }

    public void setLocked(boolean locked) {
        setLocked(locked, FluidUtil.getStack(this, 0));
    }

    public void setLocked(boolean locked, FluidStack fluidStack) {
        if (this.isLocked() == locked) return;
        if (locked && !fluidStack.isEmpty()) {
            lockedFluid.set(0, FluidResource.of(fluidStack), 1);
            setFilter(lockedFluid.getResource(0)::matches);
        } else {
            lockedFluid.set(FluidStack.EMPTY);
            setFilter(stack -> true);
        }
        syncDataHolder.markClientSyncFieldDirty("lockedFluid");
        onContentsChanged();
    }

    public NotifiableFluidTank setFilter(Predicate<FluidStack> filter) {
        this.filter = filter;
        for (CustomFluidTank storage : storages) {
            storage.setFilter(filter);
        }
        return this;
    }

    @Override
    public RecipeCapability<SizedFluidIngredient> getCapability() {
        return FluidRecipeCapability.CAP;
    }

    protected ResourceHandler<FluidResource> recipeStorage() {
        return storage;
    }

    @Override
    public int size() {
        return recipeStorage().size();
    }

    @Override
    public int getSize() {
        return size();
    }

    @Override
    public List<Object> getContents() {
        var ingredients = new ObjectArrayList<Object>(size());
        for (int i = 0; i < size(); ++i) {
            var stack = FluidUtil.getStack(this, i);
            if (!stack.isEmpty()) ingredients.add(stack);
        }
        return ingredients;
    }

    @Override
    public double getTotalContentAmount() {
        long amount = 0;
        for (int i = 0; i < size(); ++i) amount += getAmountAsLong(i);
        return amount;
    }

    public boolean isEmpty() {
        return ResourceHandlerUtil.isEmpty(this);
    }

    public void exportToNearby(Direction... facings) {
        if (isEmpty()) return;
        var level = getMachine().getLevel();
        var pos = getMachine().getBlockPos();
        for (Direction facing : facings) {
            var filter = getMachine().getFluidCapFilter(facing, IO.OUT);
            GTTransferUtils.getAdjacentFluidHandler(level, pos, facing)
                    .ifPresent(adj -> GTTransferUtils.transferFluidsFiltered(this, adj, filter));
        }
    }

    public void importFromNearby(Direction... facings) {
        var level = getMachine().getLevel();
        var pos = getMachine().getBlockPos();
        for (Direction facing : facings) {
            var filter = getMachine().getFluidCapFilter(facing, IO.IN);
            GTTransferUtils.getAdjacentFluidHandler(level, pos, facing)
                    .ifPresent(adj -> GTTransferUtils.transferFluidsFiltered(adj, this, filter));
        }
    }

    //////////////////////////////////////
    // ******* Capability ********//
    //////////////////////////////////////
    @Override
    public FluidResource getResource(int index) {
        return recipeStorage().getResource(index);
    }

    @Override
    public long getAmountAsLong(int index) {
        return recipeStorage().getAmountAsLong(index);
    }

    @Override
    public long getCapacityAsLong(int index, FluidResource resource) {
        return recipeStorage().getCapacityAsLong(index, resource);
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        return recipeStorage().isValid(index, resource);
    }

    @Override
    public long insert(int index, FluidResource resource, long amount, TransactionContext transaction) {
        return canCapInput() ? storage.insert(index, resource, amount, transaction) : 0;
    }

    @Override
    public long insert(FluidResource resource, long amount, TransactionContext transaction) {
        return canCapInput() ? storage.insert(resource, amount, transaction) : 0;
    }

    @Override
    public long extract(int index, FluidResource resource, long amount, TransactionContext transaction) {
        return canCapOutput() ? storage.extract(index, resource, amount, transaction) : 0;
    }

    private final class TankStorage extends CombinedBulkResourceHandler<FluidResource> {

        private TankStorage() {
            super(List.of(storages));
        }

        private boolean accepts(int index, FluidResource resource) {
            if (allowSameFluids || resource.isEmpty()) return true;
            int existing = ResourceHandlerUtil.indexOf(this, resource);
            return existing < 0 || existing == index;
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            return accepts(index, resource) && super.isValid(index, resource);
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            return accepts(index, resource) ? super.insert(index, resource, amount, transaction) : 0;
        }

        @Override
        public long insert(int index, FluidResource resource, long amount, TransactionContext transaction) {
            return accepts(index, resource) ? super.insert(index, resource, amount, transaction) : 0;
        }

        @Override
        public long insert(FluidResource resource, long amount, TransactionContext transaction) {
            return GTTransferUtils.insertStacking(this, resource, amount, transaction);
        }

        @Override
        public int insert(FluidResource resource, int amount, TransactionContext transaction) {
            return ResourceHandlerUtil.insertStacking(this, resource, amount, transaction);
        }
    }

    @Override
    public void onMachineLoad() {
        super.onMachineLoad();
        if (this.isLocked()) {
            setFilter(lockedFluid.getResource(0)::matches);
        }
    }
}
