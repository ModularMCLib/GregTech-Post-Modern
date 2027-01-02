package com.modularmc.gtpm.client.particle;

import com.modularmc.gtpm.client.renderer.lod.LodSelector;
import com.modularmc.gtpm.client.renderer.lod.ProjectedSize;
import com.modularmc.gtpm.client.util.RenderBufferHelper;
import com.modularmc.gtpm.client.util.RenderUtil;
import com.modularmc.gtpm.common.blockentity.CableBlockEntity;

import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

/**
 * @author brachy84
 */
public final class GTOverheatParticle {

    /**
     * <a href="http://www.vendian.org/mncharity/dir3/blackbody/">Source</a>
     */
    private static final int[] blackBodyColors = {
            0xFF3300, // 1000 K
            0xFF5300, // 1200 K
            0xFF6500, // 1400 K
            0xFF7300, // 1600 K
            0xFF7E00, // 1800 K
            0xFF8912, // 2000 K
            0xFF932C, // 2200 K
            0xFF9D3F, // 2400 K
            0xffa54f, // 2600 K
            0xffad5e, // 2800 K
            0xffb46b, // 3000 K
            0xffbb78, // 3200 K
            0xffc184, // 3400 K
            0xffc78f, // 3600 K
            0xffcc99, // 3800 K
            0xffd1a3, // 4000 K
            0xffd5ad, // 4200 K
            0xffd9b6, // 4400 K
            0xffddbe, // 4600 K
            0xffe1c6, // 4800 K
            0xffe4ce, // 5000 K
            0xffe8d5, // 5200 K
            0xffebdc, // 5400 K
            0xffeee3, // 5600 K
            0xfff0e9, // 5800 K
            0xfff3ef, // 6000 K
            0xfff5f5, // 6200 K
            0xfff8fb, // 6400 K
            0xfef9ff, // 6600 K
            0xf9f6ff, // 6800 K
            0xf5f3ff, // 7000 K
            0xf0f1ff, // 7200 K
            0xedefff, // 7400 K
            0xe9edff, // 7600 K
            0xe6ebff, // 7800 K
            0xe3e9ff, // 8000 K
            0xe0e7ff, // 8200 K
            0xdde6ff, // 8400 K
            0xdae4ff, // 8600 K
            0xd8e3ff, // 8800 K
            0xd6e1ff, // 9000 K
            0xd3e0ff, // 9200 K
            0xd1dfff, // 9400 K
            0xcfddff, // 9600 K
            0xcedcff, // 9800 K
            0xccdbff, // 10000 K
            0xcadaff, // 10200 K
            0xc9d9ff, // 10400 K
            0xc7d8ff, // 10600 K
            0xc6d8ff, // 10800 K
            0xc4d7ff, // 11000 K
            0xc3d6ff, // 11200 K
            0xc2d5ff, // 11400 K
            0xc1d4ff, // 11600 K
            0xc0d4ff, // 11800 K
            0xbfd3ff, // 12000 K
            0xbed2ff, // 12200 K
            0xbdd2ff, // 12400 K
            0xbcd1ff, // 12600 K
            0xbbd1ff, // 12800 K
            0xbad0ff, // 13000 K
            0xb9d0ff, // 13200 K
            0xb8cfff, // 13400 K
            0xb7cfff, // 13600 K
            0xb7ceff, // 13800 K
            0xb6ceff, // 14000 K
            0xb5cdff, // 14200 K
            0xb5cdff, // 14400 K
            0xb4ccff, // 14600 K
            0xb3ccff, // 14800 K
            0xb3ccff, // 15000 K
            0xb2cbff, // 15200 K
            0xb2cbff, // 15400 K
            0xb1caff, // 15600 K
            0xb1caff, // 15800 K
            0xb0caff, // 16000 K
            0xafc9ff, // 16200 K
            0xafc9ff, // 16400 K
            0xafc9ff, // 16600 K
            0xaec9ff, // 16800 K
            0xaec8ff, // 17000 K
            0xadc8ff, // 17200 K
            0xadc8ff, // 17400 K
            0xacc7ff, // 17600 K
            0xacc7ff, // 17800 K
            0xacc7ff, // 18000 K
            0xabc7ff, // 18200 K
            0xabc6ff, // 18400 K
            0xaac6ff, // 18600 K
            0xaac6ff, // 18800 K
            0xaac6ff, // 19000 K
            0xa9c6ff, // 19200 K
            0xa9c5ff, // 19400 K
            0xa9c5ff, // 19600 K
            0xa9c5ff, // 19800 K
            0xa8c5ff, // 20000 K
            // 更高温度的颜色变化已不明显。
    };

    public static int getBlackBodyColor(int temperature) {
        if (temperature < 1000)
            return blackBodyColors[0];
        int index = (temperature - 1000) / 200;
        if (index >= blackBodyColors.length - 1)
            return blackBodyColors[blackBodyColors.length - 1];
        int color = blackBodyColors[index];
        return RenderUtil.interpolateColor(color, blackBodyColors[index + 1], temperature % 200 / 200f);
    }

    private static final LodSelector LOD = new LodSelector(14, 10, 5, 3, 1.5f, 1);
    private LodSelector.@Nullable Level detail;
    @Getter
    private final CableBlockEntity blockEntity;
    private @Nullable VoxelShape pipeShape;
    private @Nullable AABB bounds;
    private float alpha;
    private int color;

    public GTOverheatParticle(CableBlockEntity cable) {
        blockEntity = cable;
        updateTemperature();
        updateShape();
    }

    public void updateTemperature() {
        int temperature = blockEntity.getTemperature();
        alpha = temperature <= 300 ? 0 : temperature < 600 ? 0.16f * (temperature - 300) / 300 :
                Math.min(0.8f, 0.8f * (temperature - 500) / 500);
        color = getBlackBodyColor(temperature);
    }

    // 线缆连接变化不一定触发温度同步，离开视野后也要继续更新形状。
    public void updateShape() {
        VoxelShape shape = blockEntity.getBlockState().getVisualShape(blockEntity.getLevel(),
                blockEntity.getBlockPos(), CollisionContext.empty());
        if (shape == pipeShape) return;
        pipeShape = shape;
        bounds = shape.isEmpty() ? null : shape.bounds().inflate(0.001).move(blockEntity.getBlockPos());
    }

    public boolean emitSmoke() {
        if (blockEntity.getTemperature() <= 400 || blockEntity.getLevel().getRandom().nextFloat() >= 0.04f) return false;
        spawnSmoke();
        return true;
    }

    private void spawnSmoke() {
        BlockPos pos = blockEntity.getBlockPos();
        float xPos = pos.getX() + 0.5F;
        float yPos = pos.getY() + 0.9F;
        float zPos = pos.getZ() + 0.5F;

        float ySpd = 0.3F + 0.1F * blockEntity.getLevel().getRandom().nextFloat();
        blockEntity.getLevel().addParticle(ParticleTypes.LARGE_SMOKE, xPos, yPos, zPos, 0, ySpd, 0);
    }

    /** 只裁掉投影不足一个像素的远处光点。其余档位决定预算顺序，保留管道的真实轮廓。 */
    public LodSelector.Level visibility(Frustum frustum, @Nullable ProjectedSize projection) {
        if (alpha <= 0 || bounds == null || blockEntity.getPipeType().isCable() || !frustum.isVisible(bounds)) {
            return LodSelector.Level.CULLED;
        }
        if (projection == null) return LodSelector.Level.FULL;
        double radius = Math.max(bounds.getXsize(), Math.max(bounds.getYsize(), bounds.getZsize())) * 0.5;
        detail = LOD.select(projection.radius((bounds.minX + bounds.maxX) * 0.5, (bounds.minY + bounds.maxY) * 0.5,
                (bounds.minZ + bounds.maxZ) * 0.5, radius), detail);
        return detail;
    }

    public void draw(PoseStack poseStack, VertexConsumer buffer) {
        if (pipeShape == null) return;
        float red = ((color >> 16) & 0xFF) / 255f;
        float green = ((color >> 8) & 0xFF) / 255f;
        float blue = (color & 0xFF) / 255f;

        BlockPos pos = blockEntity.getBlockPos();
        poseStack.pushPose();
        try {
            poseStack.translate(pos.getX(), pos.getY(), pos.getZ());
            pipeShape.forAllBoxes((x1, y1, z1, x2, y2, z2) -> RenderBufferHelper.renderColorCube(poseStack, buffer,
                    (float) x1 - 0.001f, (float) y1 - 0.001f, (float) z1 - 0.001f,
                    (float) x2 + 0.001f, (float) y2 + 0.001f, (float) z2 + 0.001f,
                    red, green, blue, alpha));
        } finally {
            poseStack.popPose();
        }
    }
}
