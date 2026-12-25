package com.modularmc.gtpm.client.gui.multiblock.selection

import com.lowdragmc.lowdraglib2.utils.data.BlockPosFace
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.util.Mth
import org.joml.Matrix4fc
import org.joml.Vector3f
import kotlin.math.abs

/** Two voxel corners in the rendered model. The wheel moves the second corner normal to the picked face.  */
class VolumeDrag(private val bounds: SelectionVolume, inverse: Matrix4fc, x: Float, y: Float, hit: BlockPosFace?) {
    private val face: Direction
    private val fromOutside: Boolean
    private val ray = Vector3f()
    private val near = Vector3f()

    val origin: BlockPos

    var target: BlockPos
        private set
    private var fixedDepth = false

    init {
        cast(inverse, x, y)
        fromOutside = hit == null
        face = if (hit == null) Direction.getNearest(-ray.x, -ray.y, -ray.z) else hit.facing()
        origin = if (hit == null) onPlane(boundary(true)) else hit.pos().immutable()
        target = origin
    }

    /** Project through gaps in a hollow structure without moving a manually chosen depth.  */
    fun move(inverse: Matrix4fc, x: Float, y: Float, hit: BlockPosFace?) {
        if (hit != null && !fixedDepth) {
            target = hit.pos().immutable()
            return
        }
        cast(inverse, x, y)
        // An edge-on ray never intersects the locked plane. Keep the last valid corner.
        if (abs(face.getAxis().choose(ray.x.toDouble(), ray.y.toDouble(), ray.z.toDouble())) < 1.0e-6) return
        target =
            onPlane(if (fixedDepth) coordinate(target) else if (fromOutside) boundary(false) else coordinate(origin))
    }

    fun step(amount: Int) {
        fixedDepth = true
        val depth = coordinate(target)
        val next = Math.clamp(
            depth.toLong() - face.getAxisDirection().getStep().toLong() * amount,
            coordinate(bounds.min), coordinate(bounds.max)
        )
        target = target.relative(face, (next - depth) * face.getAxisDirection().getStep())
    }

    private fun cast(inverse: Matrix4fc, x: Float, y: Float) {
        inverse.transformProject(x * 2 - 1, 1 - y * 2, -1f, near)
        inverse.transformProject(x * 2 - 1, 1 - y * 2, 1f, ray).sub(near)
    }

    private fun boundary(front: Boolean): Int {
        return coordinate(if (front == (face.getAxisDirection() == Direction.AxisDirection.POSITIVE)) bounds.max else bounds.min)
    }

    private fun coordinate(position: BlockPos): Int {
        return face.getAxis().choose(position.getX(), position.getY(), position.getZ())
    }

    private fun onPlane(depth: Int): BlockPos {
        val axis = face.getAxis()
        val divisor = axis.choose(ray.x.toDouble(), ray.y.toDouble(), ray.z.toDouble())
        val distance = (depth + 0.5 - axis.choose(near.x.toDouble(), near.y.toDouble(), near.z.toDouble())) / divisor
        val min = bounds.min
        val max = bounds.max
        return BlockPos(
            if (axis === Direction.Axis.X) depth else Math.clamp(
                Mth.floor(near.x + ray.x * distance).toLong(),
                min.getX(),
                max.getX()
            ),
            if (axis === Direction.Axis.Y) depth else Math.clamp(
                Mth.floor(near.y + ray.y * distance).toLong(),
                min.getY(),
                max.getY()
            ),
            if (axis === Direction.Axis.Z) depth else Math.clamp(
                Mth.floor(near.z + ray.z * distance).toLong(),
                min.getZ(),
                max.getZ()
            )
        )
    }
}
