package com.modularmc.gtpm.client.model.machine.multipart;

import com.modularmc.gtpm.client.model.machine.MachineRenderState;

import net.minecraft.client.renderer.block.dispatch.BlockStateModel;

import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;

import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/** Resolve selectors once during baking so mesh workers only read immutable lists. */
public final class MultiPartBakedModel {

    private final Map<MachineRenderState, List<BlockStateModel>> parts = new Reference2ObjectOpenHashMap<>();

    public MultiPartBakedModel(List<MachineRenderState> states, List<Part> selectors) {
        for (var state : states) {
            parts.put(state, selectors.stream().filter(part -> part.condition.test(state)).map(Part::model).toList());
        }
    }

    public List<BlockStateModel> parts(MachineRenderState state) {
        return parts.get(state);
    }

    public record Part(Predicate<MachineRenderState> condition, BlockStateModel model) {}
}
