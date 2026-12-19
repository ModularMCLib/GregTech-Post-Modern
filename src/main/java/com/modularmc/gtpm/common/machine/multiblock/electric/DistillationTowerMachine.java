package com.modularmc.gtpm.common.machine.multiblock.electric;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.FluidRecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.gui.fancy.TooltipsPanel;
import com.modularmc.gtpm.api.machine.feature.multiblock.IMaintenanceMachine;
import com.modularmc.gtpm.api.machine.feature.multiblock.IMultiPart;
import com.modularmc.gtpm.api.machine.multiblock.PartAbility;
import com.modularmc.gtpm.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.delivery.LayeredRecipeOutput;
import com.modularmc.gtpm.api.recipe.handler.RecipeHandlerList;
import com.modularmc.gtpm.common.data.GTRecipeTypes;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.Trans;
import com.modularmc.registrate.localization.annotation.Translation;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

@NullMarked
@Trans(key = "gtpm.multiblock.distillation_tower.distilling_fluid",
       source = "Distilling %s",
       translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "正在蒸馏%s"))
public class DistillationTowerMachine extends WorkableElectricMultiblockMachine implements LayeredRecipeOutput {

    private final int yOffset;
    private final ObjectArrayList<RecipeHandlerList> fluidOutputs = new ObjectArrayList<>();
    private List<RecipeHandlerList> distilleryOutput = List.of();

    public DistillationTowerMachine(BlockEntityCreationInfo info) {
        this(info, 1);
    }

    /** The Y offset is measured from the controller to the first possible product layer. */
    public DistillationTowerMachine(BlockEntityCreationInfo info, int yOffset) {
        super(info);
        this.yOffset = yOffset;
    }

    @Override
    public void formStructure(String structureName) {
        super.formStructure(structureName);
        if (!DEFAULT_STRUCTURE.equals(structureName)) return;
        clearLayers();
        int startY = getBlockPos().getY() + yOffset;
        int first = Integer.MAX_VALUE;
        for (var part : getParts()) {
            if (!PartAbility.EXPORT_FLUIDS.isApplicable(part.self().getBlockState().getBlock())) continue;
            int layer = part.self().getBlockPos().getY() - startY;
            if (layer < 0) continue;
            for (var port : part.getRecipeHandlers()) {
                if (!port.isValid(IO.OUT) || !port.hasCapability(FluidRecipeCapability.CAP)) continue;
                while (fluidOutputs.size() <= layer) fluidOutputs.add(RecipeHandlerList.NO_DATA);
                if (fluidOutputs.set(layer, port) != RecipeHandlerList.NO_DATA) {
                    GTPM.LOGGER.error("Duplicate fluid output at layer {} of distillation tower {}", layer,
                            getBlockPos());
                    invalidateStructure(structureName);
                    return;
                }
                first = Math.min(first, layer);
                break;
            }
        }
        if (fluidOutputs.isEmpty()) {
            invalidateStructure(structureName);
            return;
        }
        distilleryOutput = List.of(fluidOutputs.get(first));
    }

    @Override
    public @Nullable List<RecipeHandlerList> outputLayers(GTRecipe recipe, RecipeCapability<?> capability) {
        if (capability != FluidRecipeCapability.CAP) return null;
        return recipe.recipeType == GTRecipeTypes.DISTILLERY_RECIPES ? distilleryOutput : fluidOutputs;
    }

    private void clearLayers() {
        fluidOutputs.clear();
        distilleryOutput = List.of();
    }

    @Override
    public void invalidateStructure(String structureName) {
        if (DEFAULT_STRUCTURE.equals(structureName)) clearLayers();
        super.invalidateStructure(structureName);
    }

    @Override
    public void onPartUnload() {
        clearLayers();
        super.onPartUnload();
    }

    @Override
    public void attachTooltips(TooltipsPanel tooltipsPanel) {
        for (IMultiPart part : getParts()) {
            if (part instanceof IMaintenanceMachine maintenanceMachine) {
                maintenanceMachine.attachMaintenanceTooltips(tooltipsPanel);
            }
        }
    }
}
