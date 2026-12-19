package com.modularmc.gtpm.api.machine.trait;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.capability.recipe.FluidRecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.delivery.BulkRecipeOutput;
import com.modularmc.gtpm.api.recipe.handler.BulkRecipeInput;
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderFluidIngredient;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.api.transfer.fluid.CustomFluidTank;
import com.modularmc.gtpm.api.transfer.fluid.FluidExportSource;
import com.modularmc.gtpm.api.transfer.fluid.IFluidHandlerModifiable;
import com.modularmc.gtpm.utils.GTTransferUtils;

import net.minecraft.core.Direction;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.Getter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;

public class NotifiableFluidTank extends NotifiableRecipeHandlerTrait<SizedFluidIngredient>
                                 implements BulkRecipeInput, BulkRecipeOutput, ICapabilityTrait,
                                 IFluidHandlerModifiable,
                                 FluidExportSource {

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
    private @Nullable Boolean isEmpty;
    private boolean exporting;

    @SaveField
    @SyncToClient
    @Getter
    protected final CustomFluidTank lockedFluid = new CustomFluidTank(FluidType.BUCKET_VOLUME);
    @Getter
    protected Predicate<FluidStack> filter = f -> true;

    public NotifiableFluidTank(int slots, int capacity, IO io, IO capabilityIO) {
        super();
        this.handlerIO = io;
        this.allowSameFluids = io == IO.OUT;
        this.storages = new CustomFluidTank[slots];
        this.capabilityIO = capabilityIO;
        for (int i = 0; i < this.storages.length; i++) {
            this.storages[i] = new CustomFluidTank(capacity);
            this.storages[i].setOnContentsChanged(this::onContentsChanged);
        }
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
    }

    public NotifiableFluidTank(int slots, int capacity, IO io) {
        this(slots, capacity, io, io);
    }

    public NotifiableFluidTank(List<CustomFluidTank> storages, IO io) {
        this(storages, io, io);
    }

    public void onContentsChanged() {
        isEmpty = null;
        syncDataHolder.markClientSyncFieldDirty("storages");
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
        try {
            ObjectArrayList<Content> left = null;
            FluidStack[] preview = simulate && entries.size() > 1 ? new FluidStack[storages.length] : null;
            var action = simulate ? FluidAction.SIMULATE : FluidAction.EXECUTE;
            for (var entry : entries) {
                var fluid = ((SizedFluidIngredient) entry.content).ingredient();
                long amount = entry.amount();
                long remaining;
                if (io == IO.IN) {
                    if (fluid.hasNoFluids()) continue;
                    remaining = extractInput(fluid, amount, action, preview);
                } else {
                    var stacks = fluid.getStacks();
                    if (stacks.length == 0 || stacks[0].isEmpty()) continue;
                    remaining = fillOutput(stacks[0], amount, action, preview);
                }
                if (remaining == 0) continue;
                if (left == null) left = new ObjectArrayList<>(entries.size());
                left.add(remaining == amount ? entry : entry.withAmount(remaining));
            }
            return left == null ? List.of() : left;
        } finally {
            if (!simulate) endTransfer();
        }
    }

    private long extractInput(FluidIngredient fluid, long amount, FluidAction action, FluidStack @Nullable [] preview) {
        for (int tank = 0; tank < storages.length && amount > 0; tank++) {
            FluidStack current = preview != null && preview[tank] != null ? preview[tank] :
                    getFluidInTank(tank);
            if (current.isEmpty() || !fluid.test(current)) continue;
            int drained = storages[tank].drain((int) Math.min(current.getAmount(), amount), action).getAmount();
            if (preview != null && drained > 0) {
                preview[tank] = current.copyWithAmount(current.getAmount() - drained);
            }
            amount -= drained;
        }
        return amount;
    }

    @Override
    public List<SizedFluidIngredient> handleRecipeInner(IO io, GTRecipe recipe, List<SizedFluidIngredient> left,
                                                        boolean simulate) {
        if (!handlerIO.support(io)) return left;
        if (io != IO.IN && io != IO.OUT) return left;

        if (!simulate) beginTransfer();
        try {
            return transfer(io, left, simulate);
        } finally {
            if (!simulate) endTransfer();
        }
    }

    private List<SizedFluidIngredient> transfer(IO io, List<SizedFluidIngredient> left, boolean simulate) {
        FluidAction action = simulate ? FluidAction.SIMULATE : FluidAction.EXECUTE;
        // Only a simulation with multiple entries needs a shadow of the changed tanks.
        FluidStack[] preview = simulate && left.size() > 1 ? new FluidStack[storages.length] : null;
        for (var it = left.listIterator(); it.hasNext();) {
            var ingredient = it.next();
            var fluid = ingredient.ingredient();
            int amount = ingredient.amount();
            if (fluid instanceof IntProviderFluidIngredient provider) {
                fluid = provider.getInner();
                amount = simulate ? provider.getCountProvider().getMaxValue() :
                        provider.getCountProvider().sample(GTValues.RNG);
            }
            if (amount <= 0 || fluid.hasNoFluids()) {
                it.remove();
                continue;
            }
            if (io == IO.OUT) {
                var stacks = fluid.getStacks();
                if (stacks.length == 0 || stacks[0].isEmpty()) {
                    it.remove();
                    continue;
                }
                amount -= fillInternal(stacks[0].copyWithAmount(amount), action, preview);
            } else {
                amount = (int) extractInput(fluid, amount, action, preview);
            }
            if (amount == 0) it.remove();
            else if (amount != ingredient.amount() || fluid != ingredient.ingredient()) {
                // Carry an already sampled remainder across hatches without rolling the provider again.
                it.set(new SizedFluidIngredient(fluid, amount));
            }
        }
        return left;
    }

    @Override
    public boolean test(SizedFluidIngredient ingredient) {
        return !this.isLocked() || ingredient.ingredient().test(this.lockedFluid.getFluid());
    }

    @Override
    public int getPriority() {
        return !isLocked() || lockedFluid.getFluid().isEmpty() ? super.getPriority() : HIGH - getTanks();
    }

    public boolean isLocked() {
        return !lockedFluid.getFluid().isEmpty();
    }

    public void setLocked(boolean locked) {
        setLocked(locked, storages[0].getFluid());
    }

    public void setLocked(boolean locked, FluidStack fluidStack) {
        if (this.isLocked() == locked) return;
        if (locked && !fluidStack.isEmpty()) {
            this.lockedFluid.setFluid(fluidStack.copy());
            this.lockedFluid.getFluid().setAmount(1);
            setFilter(stack -> FluidStack.isSameFluidSameComponents(stack, this.lockedFluid.getFluid()));
        } else {
            this.lockedFluid.setFluid(FluidStack.EMPTY);
            setFilter(stack -> true);
        }
        syncDataHolder.markClientSyncFieldDirty("lockedFluid");
        onContentsChanged();
    }

    public NotifiableFluidTank setFilter(Predicate<FluidStack> filter) {
        this.filter = filter;
        for (CustomFluidTank storage : storages) {
            storage.setValidator(filter);
        }
        return this;
    }

    @Override
    public RecipeCapability<SizedFluidIngredient> getCapability() {
        return FluidRecipeCapability.CAP;
    }

    public int getTanks() {
        return storages.length;
    }

    @Override
    public int getSize() {
        return getTanks();
    }

    @Override
    public List<Object> getContents() {
        var ingredients = new ObjectArrayList<Object>(getTanks());
        for (int i = 0; i < getTanks(); ++i) {
            FluidStack stack = getFluidInTank(i);
            if (!stack.isEmpty()) {
                ingredients.add(stack);
            }
        }
        return ingredients;
    }

    @Override
    public double getTotalContentAmount() {
        long amount = 0;
        for (int i = 0; i < getTanks(); ++i) {
            FluidStack stack = getFluidInTank(i);
            if (!stack.isEmpty()) {
                amount += stack.getAmount();
            }
        }
        return amount;
    }

    public boolean isEmpty() {
        if (isEmpty == null) {
            isEmpty = true;
            for (CustomFluidTank storage : storages) {
                if (!storage.getFluid().isEmpty()) {
                    isEmpty = false;
                    break;
                }
            }
        }
        return isEmpty;
    }

    /** Offers each local tank once on the server thread. A partial fill leaves the balance in that same tank. */
    @Override
    public int exportFluids(IFluidHandler target, Predicate<FluidStack> allowed, int limit) {
        if (exporting || target == this || !canCapOutput()) return 0;
        int sent = 0;
        for (var tank : storages) {
            if (sent >= limit) break;
            if (target == tank || tank.isEmpty() || !allowed.test(tank.getFluid())) continue;
            var offer = tank.drain(limit - sent, FluidAction.SIMULATE);
            if (offer.isEmpty()) continue;
            int amount = offer.getAmount();
            exporting = true;
            try {
                int accepted = target.fill(offer, FluidAction.EXECUTE);
                if (accepted < 0 || accepted > amount)
                    throw new IllegalStateException("Invalid fluid receipt from " + target);
                if (accepted == 0) continue;
                if (tank.drain(accepted, FluidAction.EXECUTE).getAmount() != accepted) {
                    throw new IllegalStateException("Fluid output changed during transfer");
                }
                sent += accepted;
            } finally {
                exporting = false;
            }
        }
        return sent;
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
    public FluidStack getFluidInTank(int tank) {
        return storages[tank].getFluid();
    }

    @Override
    public void setFluidInTank(int tank, @NotNull FluidStack fluidStack) {
        storages[tank].setFluid(fluidStack);
    }

    @Override
    public int getTankCapacity(int tank) {
        return storages[tank].getCapacity();
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return storages[tank].isFluidValid(stack);
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (!canCapInput()) return 0;
        return fillInternal(resource, action);
    }

    public int fillInternal(FluidStack resource, FluidAction action) {
        return fillInternal(resource, action, null);
    }

    private int fillInternal(FluidStack resource, FluidAction action, FluidStack @Nullable [] preview) {
        if (resource.isEmpty()) return 0;
        if (storages.length == 1 && preview == null) return storages[0].fill(resource, action);

        return resource.getAmount() - (int) fillOutput(resource, resource.getAmount(), action, preview);
    }

    private long fillOutput(FluidStack resource, long remaining, FluidAction action, FluidStack @Nullable [] preview) {
        // Top up matching tanks before opening an empty one, regardless of their physical order.
        for (int pass = 0; pass < 2; pass++) {
            for (int tank = 0; tank < storages.length; tank++) {
                var storage = storages[tank];
                var current = preview != null && preview[tank] != null ? preview[tank] : storage.getFluid();
                if (pass == 0 ? current.isEmpty() || !FluidStack.isSameFluidSameComponents(current, resource) :
                        !current.isEmpty())
                    continue;

                int space = storage.getCapacity() - current.getAmount();
                if (space > 0) {
                    int offered = (int) Math.min(space, remaining);
                    int filled = storage.fill(resource.copyWithAmount(offered), action);
                    if (filled > 0) {
                        if (preview != null) preview[tank] = resource.copyWithAmount(current.getAmount() + filled);
                        remaining -= filled;
                        if (remaining == 0 || !allowSameFluids) return remaining;
                    }
                }
                if (pass == 0 && !allowSameFluids) return remaining;
            }
        }
        return remaining;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        if (!exporting && canCapOutput()) {
            return drainInternal(resource, action);
        }
        return FluidStack.EMPTY;
    }

    public FluidStack drainInternal(FluidStack resource, FluidAction action) {
        if (resource.isEmpty()) return FluidStack.EMPTY;

        var copied = resource.copy();
        for (var storage : storages) {
            var candidate = copied.copy();
            copied.shrink(storage.drain(candidate, action).getAmount());
            if (copied.isEmpty()) break;
        }
        copied.setAmount(resource.getAmount() - copied.getAmount());
        return copied;
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        if (!exporting && canCapOutput()) {
            return drainInternal(maxDrain, action);
        }
        return FluidStack.EMPTY;
    }

    public FluidStack drainInternal(int maxDrain, FluidAction action) {
        if (maxDrain == 0) return FluidStack.EMPTY;
        FluidStack totalDrained = null;
        for (var storage : storages) {
            if (totalDrained == null || totalDrained.isEmpty()) {
                totalDrained = storage.drain(maxDrain, action);
                if (totalDrained.isEmpty()) {
                    totalDrained = null;
                } else {
                    maxDrain -= totalDrained.getAmount();
                }
            } else {
                FluidStack copy = totalDrained.copy();
                copy.setAmount(maxDrain);
                FluidStack drain = storage.drain(copy, action);
                totalDrained.grow(drain.getAmount());
                maxDrain -= drain.getAmount();
            }
            if (maxDrain <= 0) break;
        }
        return totalDrained == null ? FluidStack.EMPTY : totalDrained;
    }

    @Override
    public void onMachineLoad() {
        super.onMachineLoad();
        if (this.isLocked()) {
            setFilter(stack -> FluidStack.isSameFluidSameComponents(stack, this.lockedFluid.getFluid()));
        }
    }
}
