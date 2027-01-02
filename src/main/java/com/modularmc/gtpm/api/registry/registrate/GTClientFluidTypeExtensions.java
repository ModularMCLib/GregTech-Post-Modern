package com.modularmc.gtpm.api.registry.registrate;

import com.modularmc.gtpm.GTPM;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.fluid.FluidTintSource;
import net.neoforged.neoforge.fluids.FluidStack;

/** Shared camera overlay for material fluids. Registrate supplies their model on every resource reload. */
public final class GTClientFluidTypeExtensions implements IClientFluidTypeExtensions {

    public static final GTClientFluidTypeExtensions INSTANCE = new GTClientFluidTypeExtensions();
    public static final Identifier FLUID_SCREEN_OVERLAY = GTPM.id("textures/misc/fluid_screen_overlay.png");

    private GTClientFluidTypeExtensions() {}

    public static FluidModel.Unbaked model(Identifier still, Identifier flowing, FluidTintSource tint) {
        return new FluidModel.Unbaked(new Material(still), new Material(flowing), null, tint);
    }

    public static FluidModel.Unbaked potionModel(Identifier texture) {
        return model(texture, texture, new FluidTintSource() {

            @Override
            public int color(FluidState state) {
                return PotionContents.EMPTY.getColor() | 0xff000000;
            }

            @Override
            public int colorAsStack(FluidStack stack) {
                return stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).getColor() | 0xff000000;
            }
        });
    }

    @Override
    public Identifier getRenderOverlayTexture(Minecraft mc) {
        return FLUID_SCREEN_OVERLAY;
    }
}
