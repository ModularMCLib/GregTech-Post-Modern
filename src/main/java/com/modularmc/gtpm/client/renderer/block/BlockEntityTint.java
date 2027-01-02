package com.modularmc.gtpm.client.renderer.block;

import com.modularmc.gtpm.api.block.MaterialPipeBlock;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.pipenet.IPipeNode;

import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.model.data.ModelData;
import net.neoforged.neoforge.model.data.ModelProperty;

import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

/** Resolve paint and frame colors on the client thread before chunk meshing reads them. */
public record BlockEntityTint(int index) implements BlockTintSource {

    private static final ModelProperty<int[]> COLORS = new ModelProperty<>();
    // Bus and hatch overlays use layer 9. Pipes use the first five layers, including frames.
    public static final List<BlockTintSource> MACHINE = IntStream.rangeClosed(0, 9)
            .<BlockTintSource>mapToObj(BlockEntityTint::new).toList();
    public static final List<BlockTintSource> PIPE = MACHINE.subList(0, 5);

    public static void capture(MetaMachine machine, ModelData.Builder data) {
        int[] colors = new int[MACHINE.size()];
        for (int i = 0; i < colors.length; i++) colors[i] = ARGB.opaque(machine.tintColor(i));
        data.with(COLORS, colors);
    }

    public static void capture(IPipeNode<?, ?> pipe, ModelData.Builder data) {
        var state = pipe.getState();
        int[] colors = new int[PIPE.size()];
        if (state.getBlock() instanceof MaterialPipeBlock<?, ?, ?> block) {
            for (int index = 0; index < colors.length; index++) {
                colors[index] = index < 2 && pipe.isPainted() ? pipe.getPaintingColor() :
                        block.tinted(index);
            }
        } else {
            Arrays.fill(colors, pipe.isPainted() ? pipe.getRealColor() : -1);
            var frame = pipe.getFrameMaterial();
            if (!frame.isNull()) {
                colors[3] = frame.getMaterialRGB();
                colors[4] = frame.getMaterialSecondaryRGB();
            }
        }
        data.with(COLORS, colors);
    }

    @Override
    public int color(BlockState state) {
        return state.getBlock() instanceof MaterialPipeBlock<?, ?, ?> block ? block.tinted(index) : -1;
    }

    @Override
    public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        var colors = level.getModelData(pos).get(COLORS);
        return colors == null ? color(state) : colors[index];
    }
}
