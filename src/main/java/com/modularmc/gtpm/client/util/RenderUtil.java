package com.modularmc.gtpm.client.util;

import com.modularmc.gtpm.api.capability.recipe.FluidRecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.ItemRecipeCapability;
import com.modularmc.gtpm.api.item.IComponentItem;
import com.modularmc.gtpm.api.item.IGTTool;
import com.modularmc.gtpm.api.item.MaterialBlockItem;
import com.modularmc.gtpm.api.item.MaterialPipeBlockItem;
import com.modularmc.gtpm.api.item.MetaMachineItem;
import com.modularmc.gtpm.api.item.SurfaceRockBlockItem;
import com.modularmc.gtpm.api.item.TagPrefixItem;
import com.modularmc.gtpm.api.item.component.ElectricStats;
import com.modularmc.gtpm.api.item.component.IMaterialPartItem;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.RecipeHelper;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.common.block.LampBlock;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.item.LampBlockItem;
import com.modularmc.gtpm.common.item.armor.GTArmorItem;
import com.modularmc.gtpm.common.item.behavior.IntCircuitBehaviour;
import com.modularmc.gtpm.common.item.behavior.NanoSaberBehavior;
import com.modularmc.gtpm.utils.GTUtil;
import com.modularmc.gtpm.utils.ResearchManager;

import com.modularmc.mmclutils.utils.MatrixUtils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.*;
import org.jspecify.annotations.Nullable;

import java.lang.Math;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class RenderUtil {

    public static int itemTint(ItemStack stack, int index) {
        return switch (stack.getItem()) {
            case MetaMachineItem machine -> ARGB.opaque(machine.getDefinition().getItemColor().apply(stack, index));
            case IGTTool tool -> IGTTool.tintColor(stack, index);
            case GTArmorItem armor -> armor.material.getLayerARGB(index);
            case MaterialBlockItem block -> block.material.getLayerARGB(index);
            case MaterialPipeBlockItem pipe -> pipe.getBlock().tinted(index);
            case SurfaceRockBlockItem rock -> rock.getMat().getMaterialARGB();
            case TagPrefixItem item -> item.material.getLayerARGB(index);
            case IComponentItem item -> {
                for (var component : item.getComponents()) {
                    if (component instanceof IMaterialPartItem part) yield part.getPartMaterial(stack).getMaterialARGB();
                }
                var fluid = stack.getOrDefault(GTDataComponents.FLUID_CONTENT, SimpleFluidContent.EMPTY);
                if (index != 1 || fluid.isEmpty()) yield -1;
                yield fluid.is(Fluids.LAVA) ? 0xFFFF7000 : GTUtil.getFluidColor(fluid.copy());
            }
            default -> -1;
        };
    }

    public static float itemProperty(ItemStack stack, Identifier property) {
        return switch (property.getPath()) {
            case "lamp" -> {
                if (!(stack.getItem() instanceof LampBlockItem lamp)) yield 0;
                var state = lamp.applyLampData(lamp.getBlock().defaultBlockState(), stack);
                yield !LampBlock.isLightActive(state) ? 0 : LampBlock.isBloomEnabled(state) ? 2 : 1;
            }
            case "lighter_open" -> stack.getOrDefault(GTDataComponents.LIGHTER_OPEN, false) ? 1 : 0;
            case "nano_saber_active" -> NanoSaberBehavior.isItemActive(stack) ? 1 : 0;
            case "battery", "electric_jetpack" -> ElectricStats.getChargeLevel(stack);
            case "circuit" -> IntCircuitBehaviour.getCircuitConfiguration(stack);
            default -> 0;
        };
    }

    // spotless:off
    private static final Map<Direction, Vector3fc[]> DIRECTION_POSITION_MAP = Util.make(new EnumMap<>(Direction.class), map -> {
        map.put(Direction.UP, new Vector3fc[] { new Vector3f(0, 1, 1), new Vector3f(1, 1, 1), new Vector3f(1, 1, 0), new Vector3f(0, 1, 0) });
        map.put(Direction.DOWN, new Vector3fc[] { new Vector3f(1, 0, 1), new Vector3f(0, 0, 1), new Vector3f(0, 0, 0), new Vector3f(1, 0, 0) });
        map.put(Direction.SOUTH, new Vector3fc[] { new Vector3f(1, 1, 0), new Vector3f(1, 0, 0), new Vector3f(0, 0, 0), new Vector3f(0, 1, 0) });
        map.put(Direction.NORTH, new Vector3fc[] { new Vector3f(0, 1, 1), new Vector3f(0, 0, 1), new Vector3f(1, 0, 1), new Vector3f(1, 1, 1) });
        map.put(Direction.EAST, new Vector3fc[] { new Vector3f(0, 1, 0), new Vector3f(0, 0, 0), new Vector3f(0, 0, 1), new Vector3f(0, 1, 1) });
        map.put(Direction.WEST, new Vector3fc[] { new Vector3f(1, 1, 1), new Vector3f(1, 0, 1), new Vector3f(1, 0, 0), new Vector3f(1, 1, 0) });
    });
    // spotless:on

    public static Vector3fc[] getVertices(Direction direction) {
        return DIRECTION_POSITION_MAP.get(direction);
    }

    // spotless:off
    private static final Map<Direction, Vector3fc> DIRECTION_NORMAL_MAP = Util.make(new EnumMap<>(Direction.class), map -> {
        map.put(Direction.UP, new Vector3f(0, 1, 0));
        map.put(Direction.DOWN, new Vector3f(0, 1, 0));
        map.put(Direction.SOUTH, new Vector3f(0, 0, 1));
        map.put(Direction.NORTH, new Vector3f(0, 0, 1));
        map.put(Direction.EAST, new Vector3f(1, 0, 0));
        map.put(Direction.WEST, new Vector3f(1, 0, 0));
    });
    // spotless:on

    public static Vector3fc getNormal(Direction direction) {
        return DIRECTION_NORMAL_MAP.get(direction);
    }

    public static void vertex(Matrix4f pose, VertexConsumer vertexConsumer,
                              float x, float y, float z,
                              int r, int g, int b, int a,
                              float u, float v, int overlayCoords, int lightOverlay,
                              float v0, float v1, float v2) {
        /*
         * For future reference:
         * The order of the vertex calls is important.
         * Change it, and it'll break and complain that you didn't fill all elements (even though you did).
         */
        vertexConsumer
                .addVertex(pose, x, y, z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(overlayCoords)
                .setLight(lightOverlay)
                .setNormal(v0, v1, v2);
    }

    public static Vector3f transformVertex(Vector3fc vertex, Direction direction,
                                           float offsetX, float offsetY, float offsetZ) {
        float addX = offsetX, addY = offsetY, addZ = offsetZ;
        switch (direction) {
            case DOWN -> addY = -addY;
            case SOUTH -> addZ = -addZ;
            case EAST -> addX = -addX;
        }

        return new Vector3f(vertex).add(addX, addY, addZ);
    }

    public static @Nullable Fluid getRecipeFluidToRender(@Nullable GTRecipe recipe) {
        if (recipe == null) return null;
        return firstFluid(recipe.getOutputContents(FluidRecipeCapability.CAP))
                .or(() -> firstFluid(recipe.getInputContents(FluidRecipeCapability.CAP)))
                .map(FluidStack::getFluid).orElse(null);
    }

    private static Optional<FluidStack> firstFluid(List<Content> contents) {
        return contents.stream().flatMap(content -> RecipeHelper.fluidStacks(FluidRecipeCapability.CAP.of(content.content)))
                .filter(stack -> !stack.isEmpty()).findFirst();
    }

    public static void fillHorizontalGradient(GuiGraphicsExtractor graphics, int x1, int y1, int x2, int y2,
                                              int colorFrom, int colorTo) {
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x1, y2).rotate(-Mth.HALF_PI);
        graphics.fillGradient(0, 0, y2 - y1, x2 - x1, colorFrom, colorTo);
        pose.popMatrix();
    }

    public static int interpolateColor(int color1, int color2, float blend) {
        int a1 = color1 >> 24 & 255;
        int r1 = color1 >> 16 & 255;
        int g1 = color1 >> 8 & 255;
        int b1 = color1 & 255;

        int a2 = color2 >> 24 & 255;
        int r2 = color2 >> 16 & 255;
        int g2 = color2 >> 8 & 255;
        int b2 = color2 & 255;

        int a = (int) (a1 * (1 - blend) + a2 * blend);
        int r = (int) (r1 * (1 - blend) + r2 * blend);
        int g = (int) (g1 * (1 - blend) + g2 * blend);
        int b = (int) (b1 * (1 - blend) + b2 * blend);
        return a << 24 | r << 16 | g << 8 | b;
    }

    public static void moveToFace(PoseStack poseStack, Vector3fc pos, Direction face) {
        moveToFace(poseStack, pos.x(), pos.y(), pos.z(), face);
    }

    public static void moveToFace(PoseStack poseStack, float x, float y, float z, Direction face) {
        poseStack.translate(Math.fma(face.getStepX(), 0.5f, x),
                Math.fma(face.getStepY(), 0.5f, y),
                Math.fma(face.getStepZ(), 0.5f, z));
    }

    /**
     * Rotate the current coordinate system, so it is on the face of the given block side.
     * This can be used to render on the given face as if it was a 2D canvas,
     * where x+ is facing right and y+ is facing up.
     */
    public static void rotateToFace(PoseStack poseStack, Direction face, Direction spin) {
        float rotationAngle = Mth.HALF_PI * switch (face) {
            case UP, WEST -> 1;
            case DOWN, EAST -> -1;
            case SOUTH -> 2;
            case NORTH -> 0;
        };
        Quaternionf rotation = new Quaternionf();
        if (face.getAxis() == Direction.Axis.Y) {
            poseStack.scale(1.0f, -1.0f, 1.0f);
            rotation.rotateX(rotationAngle);
        } else {
            poseStack.scale(-1.0f, -1.0f, -1.0f);
            rotation.rotateY(rotationAngle);
        }
        rotation.rotateZ(getSpinAngle(spin, face));

        poseStack.mulPose(rotation);
    }

    private static float getSpinAngle(Direction spin, Direction face) {
        if (spin.getAxis() == Direction.Axis.Z && face == Direction.DOWN) {
            spin = spin.getOpposite();
        }
        return MatrixUtils.upwardFacingAngle(spin);
    }

    public static boolean renderResearchItemContent(GuiGraphicsExtractor graphics, Operation<Void> originalMethod,
                                                    @Nullable LivingEntity entity, @Nullable Level level,
                                                    ItemStack stack, int x, int y, int seed) {
        if (!Minecraft.getInstance().hasShiftDown()) return false;

        ResearchManager.ResearchItem researchData = stack.get(GTDataComponents.RESEARCH_ITEM);
        if (researchData == null) return false;

        var recipes = researchData.recipeType().getClientDataStickEntry(researchData.researchId());
        if (recipes == null) return false;

        for (var recipe : recipes) {
            var item = recipe.getOutputContents(ItemRecipeCapability.CAP).stream()
                    .flatMap(content -> RecipeHelper.itemStacks(ItemRecipeCapability.CAP.of(content.content)))
                    .filter(output -> !output.isEmpty() && !ItemStack.isSameItemSameComponents(output, stack))
                    .findFirst();
            if (item.isPresent()) {
                originalMethod.call(entity, level, item.get(), x, y, seed);
                return true;
            }

            var fluid = firstFluid(recipe.getOutputContents(FluidRecipeCapability.CAP));
            if (fluid.isPresent()) {
                FluidStack output = fluid.get();
                var model = Minecraft.getInstance().getModelManager().getFluidStateModelSet()
                        .get(output.getFluid().defaultFluidState());
                var tint = model.fluidTintSource();
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, model.stillMaterial().sprite(), x, y, 16, 16,
                        tint == null ? -1 : tint.colorAsStack(output));
                return true;
            }
        }
        return false;
    }
}
