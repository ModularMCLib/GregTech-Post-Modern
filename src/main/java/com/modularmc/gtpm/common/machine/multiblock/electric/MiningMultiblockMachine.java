package com.modularmc.gtpm.common.machine.multiblock.electric;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.data.tag.TagPrefix;
import com.modularmc.gtpm.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.modularmc.gtpm.api.machine.trait.RecipeLogic;
import com.modularmc.gtpm.common.data.GTBlocks;
import com.modularmc.gtpm.common.data.GTMaterialBlocks;
import com.modularmc.gtpm.common.data.GTMaterials;
import com.modularmc.gtpm.utils.GTUtil;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

import org.jspecify.annotations.NullMarked;

import java.util.List;

@NullMarked
public abstract class MiningMultiblockMachine extends WorkableElectricMultiblockMachine {

    protected MiningMultiblockMachine(BlockEntityCreationInfo info, RecipeLogic logic) {
        super(info, logic);
    }

    /** Mining can use one extra tier of aggregate power, independently of the highest input hatch. */
    public int getMiningTier() {
        int tier = getTier();
        if (energyContainer == null) return tier;
        return Math.clamp(GTUtil.getFloorTierByVoltage(energyContainer.getEffectiveVoltage()), tier, tier + 1);
    }

    public boolean isMiningBoosted() {
        return getMiningTier() > getTier();
    }

    protected void addMiningPowerLine(List<Component> lines) {
        int tier = getMiningTier();
        lines.add(Component.translatable("gtpm.multiblock.max_energy_per_tick", GTValues.V[tier], GTValues.VNF[tier]));
    }

    /** Vein depletion depends on the installed rig, even when running one tier faster. */
    public boolean shouldDepleteVein() {
        int divisor = rigDepletionDivisor(getTier());
        return divisor == 1 || GTValues.RNG.nextInt(divisor) == 0;
    }

    public static int rigDepletionDivisor(int tier) {
        return switch (tier) {
            case GTValues.HV -> 2;
            case GTValues.EV -> 8;
            default -> 1;
        };
    }

    public static Block rigCasing(int tier) {
        return switch (tier) {
            case GTValues.HV -> GTBlocks.CASING_TITANIUM_STABLE.get();
            case GTValues.EV -> GTBlocks.CASING_TUNGSTENSTEEL_ROBUST.get();
            default -> GTBlocks.CASING_STEEL_SOLID.get();
        };
    }

    public static Block getFrameState(int tier) {
        var material = switch (tier) {
            case GTValues.HV -> GTMaterials.Titanium;
            case GTValues.EV -> GTMaterials.TungstenSteel;
            default -> GTMaterials.Steel;
        };
        return GTMaterialBlocks.MATERIAL_BLOCKS.get(TagPrefix.frameGt, material).get();
    }

    public static ResourceLocation rigTexture(int tier) {
        return GTPM.id("block/casings/solid/" + switch (tier) {
            case GTValues.HV -> "machine_casing_stable_titanium";
            case GTValues.EV -> "machine_casing_robust_tungstensteel";
            default -> "machine_casing_solid_steel";
        });
    }
}
