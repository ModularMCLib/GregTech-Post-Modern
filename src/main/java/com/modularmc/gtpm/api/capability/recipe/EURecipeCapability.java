package com.modularmc.gtpm.api.capability.recipe;

import com.modularmc.gtpm.api.machine.feature.IOverclockMachine;
import com.modularmc.gtpm.api.machine.feature.ITieredMachine;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.chance.logic.ChanceLogic;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.content.ContentModifier;
import com.modularmc.gtpm.api.recipe.content.SerializerLong;

import com.modularmc.mmclutils.utils.MathUtils;
import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.Trans;
import com.modularmc.registrate.localization.annotation.Translation;

import it.unimi.dsi.fastutil.longs.LongList;

import java.util.List;

@Trans(key = "recipe.capability.eu.name",
       source = "GTPM Energy",
       translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "GTCEu能量"))
public class EURecipeCapability extends RecipeCapability<Long> {

    public final static EURecipeCapability CAP = new EURecipeCapability();

    protected EURecipeCapability() {
        super("eu", 0xFFFFFF00, false, 2, SerializerLong.INSTANCE);
    }

    @Override
    public Long copyWithModifier(Long content, ContentModifier modifier) {
        return modifier.apply(content);
    }

    @Override
    public long limitMaxParallelByOutput(IRecipeCapabilityHolder holder, GTRecipe recipe, long limit, boolean tick) {
        if (tick) return voltageLimit(holder, recipe.getOutputEUt(), limit);

        long perRun = 0;
        for (var entry : recipe.getOutputContents(this)) {
            perRun = MathUtils.saturatedAddNonNegative(perRun, of(entry.content));
        }
        if (perRun == 0) return limit;

        // EU handlers accept part of a request and return the exact remainder, so one probe is sufficient.
        limit = Math.min(limit, Long.MAX_VALUE / perRun);
        long offered = perRun * limit;
        List<?> left = LongList.of(offered);
        for (var handler : holder.getCapabilitiesFlat(IO.OUT, this)) {
            left = handler.handleRecipe(IO.OUT, recipe, left, true);
            if (left.isEmpty()) return limit;
        }
        for (var value : left) offered -= (long) value;
        return offered / perRun;
    }

    @Override
    public long getMaxParallelByInput(IRecipeCapabilityHolder holder, GTRecipe recipe, long limit, boolean tick) {
        if (tick) return voltageLimit(holder, recipe.getInputEUt(), limit);

        long reserved = 0;
        long perRun = 0;
        for (var entry : recipe.getInputContents(this)) {
            long eu = of(entry.content);
            if (entry.chance == 0) reserved = MathUtils.saturatedAddNonNegative(reserved, eu);
            else perRun = MathUtils.saturatedAddNonNegative(perRun, eu);
        }
        if (reserved == 0 && perRun == 0) return limit;
        long stored = 0;
        for (var handler : holder.getCapabilitiesFlat(IO.IN, this)) {
            for (var content : handler.getContents()) {
                if (content instanceof Long eu) stored = MathUtils.saturatedAddNonNegative(stored, eu);
            }
        }
        if (stored < reserved) return 0;
        return perRun == 0 ? limit : Math.min((stored - reserved) / perRun, limit);
    }

    private static long voltageLimit(IRecipeCapabilityHolder holder, long eut, long limit) {
        if (eut == 0) return limit;
        long voltage = holder instanceof IOverclockMachine machine ? machine.getOverclockVoltage() :
                holder instanceof ITieredMachine tiered ? tiered.getTierVoltage() : Long.MAX_VALUE;
        return Math.min(limit, voltage / Math.abs(eut));
    }

    /**
     * Creates a {@code List<Content>} with the specified EU
     *
     * @param eu EU/t value to put in the Content
     * @return Singleton list of a new Content with the given EU value
     */
    public static List<Content> makeEUContent(Long eu) {
        return List.of(
                new Content(eu, ChanceLogic.getMaxChancedValue(), ChanceLogic.getMaxChancedValue(), 0));
    }
}
