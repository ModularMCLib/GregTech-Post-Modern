package com.modularmc.gtpm.common.block;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.block.ActiveBlock;
import com.modularmc.gtpm.api.block.ICoilType;
import com.modularmc.gtpm.api.data.chemical.material.Material;
import com.modularmc.gtpm.api.item.component.IAddInformation;
import com.modularmc.gtpm.common.data.GTMaterials;
import com.modularmc.gtpm.common.data.GTStructureTiers;

import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import lombok.Getter;
import org.jetbrains.annotations.NotNull;

import java.util.List;

@TransPrefix(valuePrefix = "block.gtpm.wire_coil")
@VariantEnUS(id = "tooltip_cracking", value = "§8Cracking Unit:")
@VariantZhCN(id = "tooltip_cracking", value = "§8裂化机：")
@VariantEnUS(id = "tooltip_energy_cracking", value = "  §aEnergy Usage: §f%s%%")
@VariantZhCN(id = "tooltip_energy_cracking", value = "§a耗能：§f%s%%")
@VariantEnUS(id = "tooltip_energy_smelter", value = "  §aFull load before overclocking: §f%s EU/t")
@VariantZhCN(id = "tooltip_energy_smelter", value = "  §a满并行总功耗（超频前）：§f%s EU/t")
@VariantEnUS(id = "tooltip_heat", value = "§cBase Heat Capacity: §f%s K")
@VariantZhCN(id = "tooltip_heat", value = "§c基础热容：§f%s K")
@VariantEnUS(id = "tooltip_parallel_smelter", value = "  §5Max Parallel: §f%s")
@VariantZhCN(id = "tooltip_parallel_smelter", value = "§5最大并行：§f%s")
@VariantEnUS(id = "tooltip_pyro", value = "§8Pyrolyse Oven:")
@VariantZhCN(id = "tooltip_pyro", value = "§8热解炉：")
@VariantEnUS(id = "tooltip_smelter", value = "§8Multi Smelter:")
@VariantZhCN(id = "tooltip_smelter", value = "§8工业熔炉：")
@VariantEnUS(id = "tooltip_speed_pyro", value = "  §bProcessing Speed: §f%s%%")
@VariantZhCN(id = "tooltip_speed_pyro", value = "§b处理速度：§f%s%%")
public class CoilBlock extends ActiveBlock implements IAddInformation {

    public ICoilType coilType;

    public CoilBlock(Properties properties, ICoilType coilType) {
        super(properties);
        this.coilType = coilType;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        GTStructureTiers.COIL.appendItemTips(coilType, tooltip);
    }

    public enum CoilType implements StringRepresentable, ICoilType {

        // spotless:off
        CUPRONICKEL("cupronickel", 1800, 1, 1, GTMaterials.Cupronickel, GTPM.id("block/casings/coils/machine_coil_cupronickel")),
        KANTHAL("kanthal", 2700, 2, 1, GTMaterials.Kanthal, GTPM.id("block/casings/coils/machine_coil_kanthal")),
        NICHROME("nichrome", 3600, 2, 2, GTMaterials.Nichrome, GTPM.id("block/casings/coils/machine_coil_nichrome")),
        RTMALLOY("rtm_alloy", 4500, 4, 2, GTMaterials.RTMAlloy, GTPM.id("block/casings/coils/machine_coil_rtm_alloy")),
        HSSG("hssg", 5400, 4, 4, GTMaterials.HSSG, GTPM.id("block/casings/coils/machine_coil_hssg")),
        NAQUADAH("naquadah", 7200, 8, 4, GTMaterials.Naquadah, GTPM.id("block/casings/coils/machine_coil_naquadah")),
        TRINIUM("trinium", 9001, 8, 8, GTMaterials.Trinium, GTPM.id("block/casings/coils/machine_coil_trinium")),
        TRITANIUM("tritanium", 10800, 16, 8, GTMaterials.Tritanium, GTPM.id("block/casings/coils/machine_coil_tritanium"));
        // spotless:on
        @NotNull
        @Getter
        private final String name;
        // electric blast furnace properties
        @Getter
        private final int coilTemperature;
        // multi smelter properties
        @Getter
        private final int level;
        @Getter
        private final int energyDiscount;
        @NotNull
        @Getter
        private final Material material;
        @NotNull
        @Getter
        private final Identifier texture;

        CoilType(String name, int coilTemperature, int level, int energyDiscount, Material material,
                 Identifier texture) {
            this.name = name;
            this.coilTemperature = coilTemperature;
            this.level = level;
            this.energyDiscount = energyDiscount;
            this.material = material;
            this.texture = texture;
        }

        public int getTier() {
            return this.ordinal();
        }

        @NotNull
        @Override
        public String toString() {
            return getName();
        }

        @Override
        @NotNull
        public String getSerializedName() {
            return name;
        }
    }
}
