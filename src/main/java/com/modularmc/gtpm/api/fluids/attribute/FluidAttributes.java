package com.modularmc.gtpm.api.fluids.attribute;

import com.modularmc.gtpm.GTPM;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.network.chat.Component;

@TransKey("gtpm.fluid.type_acid.tooltip")
@EnUS("§6Acidic! Handle with care!")
@ZhCN("§6酸性流体！轻拿轻放！")
public final class FluidAttributes {

    /**
     * Attribute for acidic fluids.
     */
    public static final FluidAttribute ACID = new FluidAttribute(GTPM.id("acid"),
            list -> list.accept(Component.translatable("gtpm.fluid.type_acid.tooltip")),
            list -> list.accept(Component.translatable("gtpm.fluid_pipe.acid_proof")));

    private FluidAttributes() {}
}
