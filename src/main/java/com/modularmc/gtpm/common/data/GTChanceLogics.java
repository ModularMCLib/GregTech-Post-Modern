package com.modularmc.gtpm.common.data;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.chance.logic.ChanceLogic;
import com.modularmc.gtpm.api.recipe.chance.logic.ExclusiveRolls;
import com.modularmc.gtpm.api.recipe.chance.logic.UnitChance;
import com.modularmc.gtpm.api.recipe.content.Content;

import com.modularmc.registrate.localization.MinecraftLocale;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

import java.util.List;

import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;

public final class GTChanceLogics {

    public static final ChanceLogic OR = REGISTRATE.chanceLogic("or")
            .definition(new ChanceLogic(Component.translatable("gtpm.chance_logic.or")) {

                @Override
                public List<Content> roll(GTRecipe recipe, RecipeCapability<?> cap, List<Content> entries) {
                    var result = new ObjectArrayList<Content>(entries.size());
                    long runs = recipe.getTotalRuns();
                    for (var entry : entries) {
                        var product = UnitChance.roll(GTValues.RNG, cap, entry, recipe.boostedChance(entry), runs);
                        if (product != null) result.add(product);
                    }
                    return result;
                }
            }).localization(text -> text.source("OR").translation(MinecraftLocale.ZH_CN, "OR")).register();

    public static final ChanceLogic AND = REGISTRATE.chanceLogic("and")
            .definition(new ChanceLogic(Component.translatable("gtpm.chance_logic.and")) {

                @Override
                public List<Content> roll(GTRecipe recipe, RecipeCapability<?> cap, List<Content> entries) {
                    long hits = recipe.getTotalRuns();
                    for (var entry : entries) {
                        hits = UnitChance.sample(GTValues.RNG, hits, recipe.boostedChance(entry), entry.maxChance);
                        if (hits == 0) return List.of();
                    }
                    var result = new ObjectArrayList<Content>(entries.size());
                    for (var entry : entries) result.add(entry.repeated(cap, hits));
                    return result;
                }
            }).localization(text -> text.source("AND").translation(MinecraftLocale.ZH_CN, "AND")).register();

    public static final ChanceLogic XOR = REGISTRATE.chanceLogic("xor")
            .definition(new ChanceLogic(Component.translatable("gtpm.chance_logic.xor")) {

                @Override
                public List<Content> roll(GTRecipe recipe, RecipeCapability<?> cap, List<Content> entries) {
                    var selected = ExclusiveRolls.alternatives(recipe, entries).draw(recipe.getTotalRuns());
                    var result = new ObjectArrayList<Content>(entries.size());
                    for (int i = 0; i < entries.size(); i++) {
                        long hits = selected.get(i);
                        if (hits > 0) result.add(entries.get(i).repeated(cap, hits));
                    }
                    return result;
                }
            }).localization(text -> text.source("XOR").translation(MinecraftLocale.ZH_CN, "XOR")).register();

    public static final ChanceLogic NONE = REGISTRATE.chanceLogic("none")
            .definition(new ChanceLogic(Component.translatable("gtpm.chance_logic.none")) {

                @Override
                public List<Content> roll(GTRecipe recipe, RecipeCapability<?> cap, List<Content> entries) {
                    return List.of();
                }
            }).localization(text -> text.source("NONE").translation(MinecraftLocale.ZH_CN, "NONE")).register();

    public static void init() {}
}
