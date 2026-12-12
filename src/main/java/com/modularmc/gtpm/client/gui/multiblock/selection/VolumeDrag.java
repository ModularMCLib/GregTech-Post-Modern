package com.modularmc.gtpm.client.gui.multiblock.selection;

import com.lowdragmc.lowdraglib2.utils.data.BlockPosFace;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

import lombok.Getter;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Two voxel corners in the rendered model. The wheel moves the second corner normal to the picked face. */
@NullMarked
public final class VolumeDrag {

    private final SelectionVolume bounds;
    private final Direction face;
    private final boolean fromOutside;
    private final Vector3f ray = new Vector3f();
    private final Vector3f near = new Vector3f();
    @Getter
    private final BlockPos origin;
    @Getter
    private BlockPos target;
    private boolean fixedDepth;

    public VolumeDrag(SelectionVolume bounds, Matrix4fc inverse, float x, float y, @Nullable BlockPosFace hit) {
        this.bounds = bounds;
        cast(inverse, x, y);
        fromOutside = hit == null;
        face = hit == null ? Direction.getNearest(-ray.x, -ray.y, -ray.z) : hit.facing();
        origin = hit == null ? onPlane(boundary(true)) : hit.pos().immutable();
        target = origin;
    }

    /** Project through gaps in a hollow structure without moving a manually chosen depth. */
    public void move(Matrix4fc inverse, float x, float y, @Nullable BlockPosFace hit) {
        if (hit != null && !fixedDepth) {
            target = hit.pos().immutable();
            return;
        }
        cast(inverse, x, y);
        // An edge-on ray never intersects the locked plane. Keep the last valid corner.
        if (Math.abs(face.getAxis().choose(ray.x, ray.y, ray.z)) < 1.0e-6) return;
        target = onPlane(fixedDepth ? coordinate(target) : fromOutside ? boundary(false) : coordinate(origin));
    }

    public void step(int amount) {
        fixedDepth = true;
        int depth = coordinate(target);
        int next = Math.clamp((long) depth - (long) face.getAxisDirection().getStep() * amount,
                coordinate(bounds.min()), coordinate(bounds.max()));
        target = target.relative(face, (next - depth) * face.getAxisDirection().getStep());
    }

    private void cast(Matrix4fc inverse, float x, float y) {
        inverse.transformProject(x * 2 - 1, 1 - y * 2, -1, near);
        inverse.transformProject(x * 2 - 1, 1 - y * 2, 1, ray).sub(near);
    }

    private int boundary(boolean front) {
        return coordinate(front == (face.getAxisDirection() == Direction.AxisDirection.POSITIVE) ?
                bounds.max() : bounds.min());
    }

    private int coordinate(BlockPos position) {
        return face.getAxis().choose(position.getX(), position.getY(), position.getZ());
    }

    private BlockPos onPlane(int depth) {
        var axis = face.getAxis();
        double divisor = axis.choose(ray.x, ray.y, ray.z);
        double distance = (depth + 0.5 - axis.choose(near.x, near.y, near.z)) / divisor;
        var min = bounds.min();
        var max = bounds.max();
        return new BlockPos(
                axis == Direction.Axis.X ? depth :
                        Math.clamp(Mth.floor(near.x + ray.x * distance), min.getX(), max.getX()),
                axis == Direction.Axis.Y ? depth :
                        Math.clamp(Mth.floor(near.y + ray.y * distance), min.getY(), max.getY()),
                axis == Direction.Axis.Z ? depth :
                        Math.clamp(Mth.floor(near.z + ray.z * distance), min.getZ(), max.getZ()));
    }
}
