package com.modularmc.gtpm.integration.ae2.machine;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.ItemRecipeCapability;
import com.modularmc.gtpm.api.data.chemical.ChemicalHelper;
import com.modularmc.gtpm.api.data.chemical.material.Material;
import com.modularmc.gtpm.api.recipe.GTRecipeDefinition;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** Resolves one material template against actual recipes and publishes only verified substitutions. */
public final class MEWildcardPatternBufferPartMachine extends MEPatternBufferPartMachine {

    private final Object2ObjectLinkedOpenHashMap<IPatternDetails, ResourceLocation> expansions = new Object2ObjectLinkedOpenHashMap<>();
    @SaveField
    @SyncToClient
    private final ObjectSet<String> excluded = new ObjectOpenHashSet<>();
    @SaveField
    private String activeRecipe = "";
    @Getter
    @SyncToClient
    private ItemStack[] materials = new ItemStack[0];
    private boolean dirty = true;

    public MEWildcardPatternBufferPartMachine(BlockEntityCreationInfo info) {
        super(info, 1, false);
        getCircuitInventory().addChangedListener(this::queuePatternSync);
        getSlotCircuits()[0].addChangedListener(this::queuePatternSync);
        getSlotItems()[0].addChangedListener(this::queuePatternSync);
        getSlotFluids()[0].addChangedListener(this::queuePatternSync);
        getShareInventory().addChangedListener(this::queuePatternSync);
        getShareTank().addChangedListener(this::queuePatternSync);
    }

    @Override
    protected void queuePatternSync() {
        dirty = true;
        super.queuePatternSync();
    }

    @Override
    public ObjectList<IPatternDetails> getAvailablePatterns() {
        if (dirty) rebuild();
        return new ObjectArrayList<>(expansions.keySet());
    }

    private void rebuild() {
        dirty = false;
        expansions.clear();
        var outputs = new ObjectArrayList<ItemStack>();
        var details = super.getAvailablePatterns();
        if (!details.isEmpty() && details.getFirst().getPrimaryOutput().what() instanceof AEItemKey primary) {
            var template = details.getFirst();
            var reference = ChemicalHelper.getMaterialEntry(primary.getItem());
            if (!reference.isEmpty()) {
                var selected = super.slotMode(0, this);
                for (var type : availableModes()) {
                    if (selected != null && type != selected) continue;
                    for (var holder : getLevel().getRecipeManager().getAllRecipesFor(type)) {
                        var recipe = holder.value();
                        var products = recipe.outputs.get(ItemRecipeCapability.CAP);
                        if (products == null || products.isEmpty()) continue;
                        var stacks = ((SizedIngredient) products.getFirst().content).ingredient().getItems();
                        if (stacks.length == 0) continue;
                        var target = ChemicalHelper.getMaterialEntry(stacks[0].getItem());
                        if (target.isEmpty() || target.tagPrefix() != reference.tagPrefix()) continue;
                        var inputs = new ObjectArrayList<GenericStack>();
                        for (var input : template.getInputs()) {
                            var choices = input.getPossibleInputs();
                            if (choices.length == 0) break;
                            var stack = choices[0];
                            var key = replace(stack.what(), reference.material(), target.material());
                            if (key == null || input.getMultiplier() < 1 ||
                                    stack.amount() > Long.MAX_VALUE / input.getMultiplier())
                                break;
                            inputs.add(new GenericStack(key, stack.amount() * input.getMultiplier()));
                        }
                        if (inputs.size() != template.getInputs().length || !matches(recipe, inputs)) continue;
                        var result = new ObjectArrayList<GenericStack>();
                        for (var output : template.getOutputs()) {
                            var key = replace(output.what(), reference.material(), target.material());
                            if (key == null) break;
                            result.add(new GenericStack(key, output.amount()));
                        }
                        if (result.size() != template.getOutputs().size() || !matchesOutputs(recipe, result)) continue;
                        var expanded = PatternDetailsHelper.decodePattern(
                                PatternDetailsHelper.encodeProcessingPattern(inputs, result), getLevel());
                        if (expanded == null || expansions.containsKey(expanded)) continue;
                        outputs.add(stacks[0].copyWithCount(1));
                        if (!isExcluded(stacks[0])) expansions.put(expanded, holder.id());
                    }
                    if (!outputs.isEmpty()) break;
                }
            }
        }
        materials = outputs.toArray(ItemStack[]::new);
        syncDataHolder.markClientSyncFieldDirty("materials");
    }

    private static @Nullable AEKey replace(AEKey key, Material source, Material target) {
        if (key instanceof AEItemKey item) {
            var entry = ChemicalHelper.getMaterialEntry(item.getItem());
            if (!entry.isEmpty() && entry.material() == source) {
                var stack = ChemicalHelper.get(entry.tagPrefix(), target);
                return stack.isEmpty() ? null : AEItemKey.of(stack);
            }
        }
        return key;
    }

    private boolean matches(GTRecipeDefinition recipe, List<GenericStack> inputs) {
        var rest = new ObjectArrayList<>(inputs);
        for (var list : recipe.inputs.values()) {
            for (var entry : list) {
                if (entry.chance == 0) {
                    if (!hasCatalyst(entry)) return false;
                } else if (!consume(rest, entry)) return false;
            }
        }
        return rest.isEmpty();
    }

    private boolean hasCatalyst(Content entry) {
        if (entry.content instanceof SizedIngredient item) {
            for (var handler : List.of(getCircuitInventory(), getSlotCircuits()[0], getSlotItems()[0],
                    getShareInventory())) {
                for (int i = 0; i < handler.getSlots(); i++) {
                    var stack = handler.getStackInSlot(i);
                    if (stack.getCount() >= entry.amount() && item.ingredient().test(stack)) return true;
                }
            }
        } else if (entry.content instanceof SizedFluidIngredient fluid) {
            for (var handler : List.of(getSlotFluids()[0], getShareTank())) {
                for (var tank : handler.getStorages()) {
                    if (tank.getFluidAmount() >= entry.amount() && fluid.ingredient().test(tank.getFluid()))
                        return true;
                }
            }
        }
        return false;
    }

    private static boolean matchesOutputs(GTRecipeDefinition recipe, List<GenericStack> outputs) {
        var rest = new ObjectArrayList<>(outputs);
        for (var list : recipe.outputs.values()) {
            for (var entry : list) if (entry.chance != entry.maxChance || !consume(rest, entry)) return false;
        }
        return rest.isEmpty();
    }

    private static boolean consume(List<GenericStack> stacks, Content entry) {
        for (int i = 0; i < stacks.size(); i++) {
            var stack = stacks.get(i);
            if (stack.amount() < entry.amount()) continue;
            if (entry.content instanceof SizedIngredient item && stack.what() instanceof AEItemKey key &&
                    item.ingredient().test(key.toStack()) ||
                    entry.content instanceof SizedFluidIngredient fluid &&
                            stack.what() instanceof AEFluidKey fluidKey &&
                            fluid.ingredient().test(fluidKey.toStack(1))) {
                if (stack.amount() == entry.amount()) stacks.remove(i);
                else stacks.set(i, new GenericStack(stack.what(), stack.amount() - entry.amount()));
                return true;
            }
        }
        return false;
    }

    public boolean isExcluded(ItemStack stack) {
        return excluded
                .contains(ChemicalHelper.getMaterialEntry(stack.getItem()).material().getResourceLocation().toString());
    }

    @RPCMethod
    public void toggleMaterial(int index, ItemStack expected) {
        if (index < 0 || index >= materials.length || !ItemStack.isSameItemSameComponents(materials[index], expected))
            return;
        String name = ChemicalHelper.getMaterialEntry(expected.getItem()).material().getResourceLocation().toString();
        if (!excluded.remove(name)) excluded.add(name);
        syncDataHolder.markClientSyncFieldDirty("excluded");
        onFieldWrite(false, true);
        queuePatternSync();
    }

    @Override
    public @Nullable ResourceLocation routeRecipe(int index, MEPatternPartMachine entry) {
        return activeRecipe.isEmpty() ? null : ResourceLocation.tryParse(activeRecipe);
    }

    @Override
    public @Nullable GTRecipeType slotMode(int index, MEPatternPartMachine entry) {
        var selected = entry.selectedMode();
        if (selected != null) return selected;
        var active = routeRecipe(index, entry);
        return active == null ? super.slotMode(index, entry) : lookupType(active);
    }

    @Override
    public boolean pushPattern(IPatternDetails details, KeyCounter[] inputs) {
        if (!isFormed() || !getMainNode().isActive() || !checkInput(inputs)) return false;
        if (dirty) rebuild();
        var id = expansions.get(details);
        if (id == null) return false;
        var slot = internalInventory[0];
        if ((!slot.isItemEmpty() || !slot.isFluidEmpty()) && !id.toString().equals(activeRecipe)) return false;
        activeRecipe = id.toString();
        slot.pushPattern(details, inputs);
        return true;
    }
}
