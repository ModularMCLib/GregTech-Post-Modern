package com.modularmc.gtpm.common.machine.multiblock.electric;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.machine.multiblock.CoilWorkableElectricMultiblockMachine;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.RecipeData;
import com.modularmc.gtpm.api.recipe.modifier.ModifierFunction;

import net.minecraft.network.chat.Component;

import org.jspecify.annotations.NullMarked;

@NullMarked
public class ElectricBlastFurnaceMachine extends CoilWorkableElectricMultiblockMachine {

    public ElectricBlastFurnaceMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    /** Every 900 K grants a discount. Each pair of discounts upgrades one step to perfect. */
    @Override
    public ModifierFunction overclockRecipe(GTRecipe recipe) {
        int temperature = getCoilType().getCoilTemperature() + 100 * Math.max(0, getTier() - GTValues.MV);
        int required = RecipeData.getInt(recipe.data, "ebf_temp");
        if (!RecipeData.contains(recipe.data, "ebf_temp") || required > temperature) {
            return ModifierFunction.cancel(Component.translatable("gtpm.recipe_modifier.coil_temperature_too_low"));
        }
        int steps = (temperature - required) / 900;
        var oc = getOverclock().getModifier(this, recipe, getOverclockVoltage(), steps / 2);
        if (required < 900 || steps == 0) return oc;
        return oc.compose(ModifierFunction.builder().eutMultiplier(Math.pow(0.95, steps)).build());
    }
}
