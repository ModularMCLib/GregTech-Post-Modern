package com.modularmc.gtpm.api.machine;

import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.machine.multiblock.PartAbility;
import com.modularmc.gtpm.api.multiblock.pattern.match.MultiBlockPattern;
import com.modularmc.gtpm.api.multiblock.structurepredicate.StructureTooltip;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.api.recipe.modifier.RecipeModifier;
import com.modularmc.gtpm.api.tooltip.TipRole;
import com.modularmc.gtpm.api.tooltip.TipSlot;
import com.modularmc.gtpm.api.tooltip.TipSpec;
import com.modularmc.gtpm.data.pattern.StructurePatternRegistry;

import com.modularmc.mmclutils.utils.ComponentUtils;
import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.Trans;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.jspecify.annotations.NullMarked;

/** Builds common tooltip rows from the same recipe and structure definitions that machines use. */
@NullMarked
@TransVariants(keyPrefix = "gtpm.tooltip.machine", useFieldValues = true)
public final class MachineTooltip {

    private static final Component LIST_SEPARATOR = Component.literal(", ");

    @Trans(source = "Recipe Type: %s",
           translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "配方类型：%s"))
    private static final String RECIPE_TYPES = "recipe_types";

    @Trans(source = "Requires %s", translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "需要安装%s"))
    private static final String REQUIRES_STRUCTURE = "requires_structure";

    // Render and recipe viewer threads each cache only their own tooltips for the current pattern generation.
    private static final ThreadLocal<MachineTooltip> CACHE = ThreadLocal.withInitial(MachineTooltip::new);
    private final Reference2ObjectOpenHashMap<MultiblockMachineDefinition, TipSpec> structures = new Reference2ObjectOpenHashMap<>();
    private final Reference2ObjectOpenHashMap<Block, ObjectList<PartAbility>> blockAbilities = new Reference2ObjectOpenHashMap<>();
    private long structureGeneration = Long.MIN_VALUE;

    private MachineTooltip() {}

    public static TipSpec forDefinition(MachineDefinition definition) {
        TipSpec.Builder tips = TipSpec.builder();
        if (definition instanceof MultiblockMachineDefinition multiblock) {
            tips.deferred(context -> CACHE.get().structureTips(multiblock));
        } else {
            RecipeModifier.collectTips(definition.getRecipeModifier(),
                    new RecipeModifier.TipContext(definition, ability -> false), tips);
        }
        GTRecipeType[] recipeTypes = definition.getRecipeTypes();
        if (recipeTypes.length != 0) {
            var types = new ObjectLinkedOpenHashSet<GTRecipeType>();
            var names = new ObjectArrayList<Component>(recipeTypes.length);
            for (var type : recipeTypes) {
                if (types.add(type)) names.add(type.getName());
            }
            var namesText = ComponentUtils.join(names, LIST_SEPARATOR).copy().withStyle(ChatFormatting.WHITE);
            tips.line(TipSlot.ATTRIBUTES, TipRole.STAT,
                    Component.translatable("gtpm.tooltip.machine." + RECIPE_TYPES, namesText)
                            .withStyle(ChatFormatting.YELLOW));
        }
        return tips.build();
    }

    private TipSpec structureTips(MultiblockMachineDefinition definition) {
        long generation = StructurePatternRegistry.generation();
        if (structureGeneration != generation) {
            structures.clear();
            blockAbilities.clear();
            for (PartAbility ability : PartAbility.values()) {
                for (Block block : ability.getAllBlocks()) {
                    blockAbilities.computeIfAbsent(block, ignored -> new ObjectArrayList<>()).add(ability);
                }
            }
            structureGeneration = generation;
        }
        return structures.computeIfAbsent(definition, this::describeStructure);
    }

    private TipSpec describeStructure(MultiblockMachineDefinition definition) {
        var structure = StructureTooltip.collect(definition, blockAbilities);
        var tips = TipSpec.builder().include(structure.tips());
        RecipeModifier.collectTips(definition.getRecipeModifier(),
                new RecipeModifier.TipContext(definition, structure.abilities()::contains), tips);
        String main = MultiblockControllerMachine.DEFAULT_STRUCTURE;
        if (definition.getStructureNames().contains(main)) {
            MultiBlockPattern pattern = definition.getPattern(main);
            var dimensions = Component.translatable("gtpm.multiblock.dimension",
                    pattern.getFingerLength(), pattern.getThumbLength(), pattern.getPalmLength());
            tips.dynamicLine(TipSlot.DETAILS, TipRole.STAT, context -> context.expanded() ? dimensions : null);
        }
        return tips.build();
    }
}
