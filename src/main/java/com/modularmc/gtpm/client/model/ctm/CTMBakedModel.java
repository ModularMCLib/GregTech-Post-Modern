package com.modularmc.gtpm.client.model.ctm;

import com.modularmc.gtpm.client.model.machine.MachineModel;

import com.modularmc.mmclutils.client.model.ConnectedTextureUtils;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;

import lombok.Getter;

/** The delegate recomputes connections against the supplied block view, including during section rebuilds. */
public class CTMBakedModel<T extends BlockStateModel> extends DelegateBlockStateModel {

    /** 原生材质标记低两位表示透明与动画。连接纹理位随所有权重分支和多部件合并。 */
    public static final @BakedQuad.MaterialFlags int CONNECTED = 1 << 2;

    /** 机器自己根据成型外观处理连接。其他模型只在有连接贴图时添加一次包装。 */
    public static BlockStateModel connect(BlockState state, BlockStateModel model) {
        if (model instanceof MachineModel || model instanceof CTMBakedModel<?>) return model;
        return model.hasMaterialFlag(BlockAndTintGetter.EMPTY, BlockPos.ZERO, state, CONNECTED) ?
                new CTMBakedModel<>(model) : model;
    }

    @Getter
    private final T parent;

    private CTMBakedModel(T parent) {
        super(ConnectedTextureUtils.wrap(parent, CTMMeshBuilder.REPLACEMENT_FLAGS,
                CTMMeshBuilder::connectedFaces));
        this.parent = parent;
    }
}
