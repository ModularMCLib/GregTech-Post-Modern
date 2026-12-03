package com.modularmc.gtpm.api.data.chemical.material;

import com.modularmc.gtpm.api.data.chemical.material.MarkerMaterials.Color;
import com.modularmc.gtpm.api.data.chemical.material.stack.ItemMaterialInfo;
import com.modularmc.gtpm.api.data.chemical.material.stack.MaterialEntry;
import com.modularmc.gtpm.api.data.chemical.material.stack.MaterialStack;
import com.modularmc.gtpm.api.data.tag.TagPrefix;
import com.modularmc.gtpm.api.registry.GTRegistries;
import com.modularmc.gtpm.common.data.GTMaterialItems;
import com.modularmc.gtpm.common.data.GTMaterials;
import com.modularmc.gtpm.data.recipe.misc.StoneMachineRecipes;
import com.modularmc.gtpm.data.recipe.misc.WoodMachineRecipes;
import com.modularmc.gtpm.utils.memoization.MemoizedBlockSupplier;

import com.modularmc.mmclutils.api.inventory.ItemStackStrategy;
import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.Trans;
import com.modularmc.registrate.localization.annotation.Translation;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.registries.DeferredHolder;

import com.mojang.datafixers.util.Pair;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenCustomHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ReferenceOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2LongOpenHashMap;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Supplier;

@Trans(key = "tag.item.c.ingots.clay",
       source = "Clay Ingot",
       translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "黏土锭"))
public class ItemMaterialData {

    /** Effective custom material data, including results from the current recipe generation. */
    public static final Map<Item, ItemMaterialInfo> ITEM_MATERIAL_INFO = new Object2ObjectOpenHashMap<>();

    // Declarations made outside of recipe generation seed every round.
    private static final Map<Item, ItemMaterialInfo> REGISTERED_ITEM_MATERIAL_INFO = new Object2ObjectOpenHashMap<>();
    private static boolean generatingRecipes;
    /** Mapping of an item to a "prefix, material" pair */
    public static final List<Pair<Supplier<? extends Item>, MaterialEntry>> ITEM_MATERIAL_ENTRY = new ArrayList<>();
    public static final Map<Item, MaterialEntry> ITEM_MATERIAL_ENTRY_COLLECTED = new Object2ObjectOpenHashMap<>();
    /** Mapping of a tag to a "prefix, material" pair */
    public static final Map<TagKey<Item>, MaterialEntry> TAG_MATERIAL_ENTRY = new Object2ObjectLinkedOpenHashMap<>();
    /** Mapping of a fluid to a material */
    public static final Map<Fluid, Material> FLUID_MATERIAL = new Object2ObjectOpenHashMap<>();
    /** Mapping of all items that represent a "prefix, material" pair */
    public static final Map<MaterialEntry, List<Supplier<? extends Item>>> MATERIAL_ENTRY_ITEM_MAP = new Object2ObjectOpenHashMap<>();
    public static final Map<MaterialEntry, List<Supplier<? extends Block>>> MATERIAL_ENTRY_BLOCK_MAP = new Object2ObjectOpenHashMap<>();
    /** Mapping of stone type blockState to "prefix, material" */
    public static final Map<Supplier<BlockState>, TagPrefix> ORES_INVERSE = new Object2ReferenceOpenHashMap<>();

    public static final Map<ItemStack, List<ItemStack>> UNRESOLVED_ITEM_MATERIAL_INFO = new Object2ObjectOpenCustomHashMap<>(
            ItemStackStrategy.comparingAllButCount());

    public static void registerMaterialInfo(ItemLike item, ItemMaterialInfo materialInfo) {
        Item key = item.asItem();
        if (!generatingRecipes) {
            REGISTERED_ITEM_MATERIAL_INFO.put(key, materialInfo);
        }
        ITEM_MATERIAL_INFO.put(key, materialInfo);
    }

    public static ItemMaterialInfo getMaterialInfo(ItemLike item) {
        return ITEM_MATERIAL_INFO.get(item.asItem());
    }

    public static void clearMaterialInfo(ItemLike item) {
        Item key = item.asItem();
        if (!generatingRecipes) {
            REGISTERED_ITEM_MATERIAL_INFO.remove(key);
        }
        ITEM_MATERIAL_INFO.remove(key);
    }

    /**
     * Register Material Entry for an item
     *
     * @param supplier      a supplier to the item
     * @param materialEntry the entry to register
     */
    public static void registerMaterialEntry(@NotNull Supplier<? extends ItemLike> supplier,
                                             @NotNull MaterialEntry materialEntry) {
        registerItemEntry(supplier, materialEntry);
        ITEM_MATERIAL_ENTRY.add(Pair.of(() -> supplier.get().asItem(), materialEntry));
        var blockSupplier = convertToBlock(supplier);
        if (blockSupplier != null) {
            registerBlockEntry(blockSupplier, materialEntry);
        }
    }

    /**
     * @see #registerMaterialEntry(Supplier, MaterialEntry)
     */
    public static void registerMaterialEntries(@NotNull Collection<Supplier<? extends ItemLike>> items,
                                               @NotNull TagPrefix tagPrefix, @NotNull Material material) {
        if (!items.isEmpty()) {
            MaterialEntry entry = new MaterialEntry(tagPrefix, material);
            for (var supplier : items) {
                registerMaterialEntry(supplier, entry);
            }
        }
    }

    /**
     * @see #registerMaterialEntry(Supplier, MaterialEntry)
     */
    public static void registerMaterialEntry(@NotNull Supplier<? extends ItemLike> item,
                                             @NotNull TagPrefix tagPrefix, @NotNull Material material) {
        registerMaterialEntry(item, new MaterialEntry(tagPrefix, material));
    }

    /**
     * @see #registerMaterialEntry(Supplier, MaterialEntry)
     */
    public static void registerMaterialEntry(@NotNull ItemLike item,
                                             @NotNull TagPrefix tagPrefix, @NotNull Material material) {
        registerMaterialEntry(() -> item, new MaterialEntry(tagPrefix, material));
    }

    private static void registerItemEntry(@NotNull Supplier<? extends ItemLike> supplier,
                                          @NotNull MaterialEntry materialEntry) {
        var items = MATERIAL_ENTRY_ITEM_MAP.computeIfAbsent(materialEntry, k -> new ObjectArrayList<>());
        boolean first = items.isEmpty();
        items.add(() -> supplier.get().asItem());
        if (TagPrefix.ORES.containsKey(materialEntry.tagPrefix()) &&
                !ORES_INVERSE.containsValue(materialEntry.tagPrefix())) {
            ORES_INVERSE.put(TagPrefix.ORES.get(materialEntry.tagPrefix()).stoneType(), materialEntry.tagPrefix());
        }
        if (!materialEntry.isEmpty()) {
            if (first) materialEntry.tagPrefix().localizeMaterialTags(materialEntry.material());
            for (TagKey<Item> tag : materialEntry.tagPrefix().getAllItemTags(materialEntry.material())) {
                TAG_MATERIAL_ENTRY.putIfAbsent(tag, materialEntry);
            }
        }
    }

    private static void registerBlockEntry(@NotNull Supplier<? extends Block> supplier,
                                           @NotNull MaterialEntry materialEntry) {
        MATERIAL_ENTRY_BLOCK_MAP.computeIfAbsent(materialEntry, k -> new ArrayList<>())
                .add(supplier);
    }

    @SuppressWarnings("unchecked")
    public static @Nullable Supplier<? extends Block> convertToBlock(@NotNull Supplier<? extends ItemLike> supplier) {
        if (supplier instanceof DeferredHolder<?, ?> registryObject) {
            var key = registryObject.getKey();
            if (key.isFor(Registries.BLOCK)) {
                return (Supplier<? extends Block>) registryObject;
            }
        } else if (supplier instanceof MemoizedBlockSupplier<?> blockSupplier) {
            return blockSupplier;
        }
        return null;
    }

    @ApiStatus.Internal
    public static void beginRecipeGeneration() {
        generatingRecipes = true;
        ITEM_MATERIAL_INFO.clear();
        ITEM_MATERIAL_INFO.putAll(REGISTERED_ITEM_MATERIAL_INFO);
        UNRESOLVED_ITEM_MATERIAL_INFO.clear();
    }

    @ApiStatus.Internal
    public static void endRecipeGeneration() {
        UNRESOLVED_ITEM_MATERIAL_INFO.clear();
        generatingRecipes = false;
    }

    public static void reinitializeMaterialData() {
        // Clear old data
        MATERIAL_ENTRY_ITEM_MAP.clear();
        MATERIAL_ENTRY_BLOCK_MAP.clear();
        ITEM_MATERIAL_ENTRY.clear();
        FLUID_MATERIAL.clear();

        // Restore vanilla unification entries before adding generated material items.
        registerMaterialEntry(Items.CLAY_BALL, TagPrefix.ingot, GTMaterials.Clay);

        registerMaterialEntry(Items.BLACK_DYE, TagPrefix.dye, Color.Black);
        registerMaterialEntry(Items.RED_DYE, TagPrefix.dye, Color.Red);
        registerMaterialEntry(Items.GREEN_DYE, TagPrefix.dye, Color.Green);
        registerMaterialEntry(Items.BROWN_DYE, TagPrefix.dye, Color.Brown);
        registerMaterialEntry(Items.BLUE_DYE, TagPrefix.dye, Color.Blue);
        registerMaterialEntry(Items.PURPLE_DYE, TagPrefix.dye, Color.Purple);
        registerMaterialEntry(Items.CYAN_DYE, TagPrefix.dye, Color.Cyan);
        registerMaterialEntry(Items.LIGHT_GRAY_DYE, TagPrefix.dye, Color.LightGray);
        registerMaterialEntry(Items.GRAY_DYE, TagPrefix.dye, Color.Gray);
        registerMaterialEntry(Items.PINK_DYE, TagPrefix.dye, Color.Pink);
        registerMaterialEntry(Items.LIME_DYE, TagPrefix.dye, Color.Lime);
        registerMaterialEntry(Items.YELLOW_DYE, TagPrefix.dye, Color.Yellow);
        registerMaterialEntry(Items.LIGHT_BLUE_DYE, TagPrefix.dye, Color.LightBlue);
        registerMaterialEntry(Items.MAGENTA_DYE, TagPrefix.dye, Color.Magenta);
        registerMaterialEntry(Items.ORANGE_DYE, TagPrefix.dye, Color.Orange);
        registerMaterialEntry(Items.WHITE_DYE, TagPrefix.dye, Color.White);

        for (TagPrefix prefix : GTRegistries.TAG_PREFIXES) {
            prefix.getIgnored().forEach((mat, items) -> registerMaterialEntries(items, prefix, mat));
        }
        GTMaterialItems.toUnify
                .forEach((materialEntry, supplier) -> registerMaterialEntry(supplier, materialEntry));
        WoodMachineRecipes.registerMaterialInfo();
        StoneMachineRecipes.registerMaterialInfo();
    }

    @ApiStatus.Internal
    public static void resolveItemMaterialInfos() {
        if (UNRESOLVED_ITEM_MATERIAL_INFO.isEmpty()) return;

        // The lookup ignores count, but the stored output count is needed to compute material per item.
        var outputs = new Object2ObjectOpenCustomHashMap<ItemStack, ItemStack>(UNRESOLVED_ITEM_MATERIAL_INFO.size(),
                ItemStackStrategy.comparingAllButCount());
        var pending = UNRESOLVED_ITEM_MATERIAL_INFO.keySet().toArray(ItemStack[]::new);
        for (var output : pending) {
            outputs.put(output, output);
        }
        for (var output : pending) {
            resolveMaterialInfo(output, outputs);
        }
    }

    private static @Nullable ItemMaterialInfo resolveMaterialInfo(ItemStack stack, Map<ItemStack, ItemStack> outputs) {
        ItemStack output = outputs.remove(stack);
        if (output == null) {
            // A pending input whose output is already being visited would close a cycle.
            return UNRESOLVED_ITEM_MATERIAL_INFO.containsKey(stack) ? null : getMaterialInfo(stack.getItem());
        }

        ItemMaterialInfo base = getMaterialInfo(output.getItem());
        Reference2LongOpenHashMap<Material> materials = null;
        for (var input : UNRESOLVED_ITEM_MATERIAL_INFO.get(output)) {
            ItemMaterialInfo inputInfo = resolveMaterialInfo(input, outputs);
            if (inputInfo == null) continue;
            List<MaterialStack> inputMaterials = inputInfo.getMaterials();
            if (inputMaterials.isEmpty()) continue;

            if (materials == null) {
                materials = new Reference2LongOpenHashMap<>();
                if (base != null) {
                    for (var material : base.getMaterials()) {
                        materials.addTo(material.material(), material.amount());
                    }
                }
            }
            for (var material : inputMaterials) {
                materials.addTo(material.material(), material.amount() * input.getCount() / output.getCount());
            }
        }
        UNRESOLVED_ITEM_MATERIAL_INFO.remove(output);
        if (materials != null) {
            base = new ItemMaterialInfo(materials);
            ITEM_MATERIAL_INFO.put(output.getItem(), base);
        }
        return base;
    }
}
