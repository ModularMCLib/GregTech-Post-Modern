package com.modularmc.gtpm.client.renderer.lod;

import net.minecraft.client.Camera;

import org.joml.Matrix4fc;

/** 一次世界绘制共用相机与投影参数，像素半径以实际渲染视口为准。 */
public final class ProjectedSize {

    private final double x;
    private final double y;
    private final double z;
    private final float lookX;
    private final float lookY;
    private final float lookZ;
    private final float scale;

    public ProjectedSize(Camera camera, Matrix4fc projection, int height) {
        var origin = camera.position();
        x = origin.x;
        y = origin.y;
        z = origin.z;
        var look = camera.forwardVector();
        lookX = look.x();
        lookY = look.y();
        lookZ = look.z();
        scale = height * Math.abs(projection.m11()) * 0.5f;
    }

    /** 先用双精度减去相机原点。包围球跨过相机时保留完整几何，避免除以接近零的深度。 */
    public float radius(double centerX, double centerY, double centerZ, double radius) {
        double depth = (centerX - x) * lookX + (centerY - y) * lookY + (centerZ - z) * lookZ;
        if (depth <= -radius) return 0;
        if (depth <= radius) return Float.POSITIVE_INFINITY;
        return (float) (radius * scale / depth);
    }
}
