package com.modularmc.gtpm.data.model;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.registry.registrate.provider.GTBlockstateProvider;
import com.modularmc.gtpm.data.model.builder.MachinePart;

import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

import static com.modularmc.gtpm.common.data.models.GTMachineModels.*;

public class BlockstateModelLoader {

    public static void init(GTBlockstateProvider provider) {
        for (int tier : GTValues.ALL_TIERS) {
            hull(provider, TIERED_HULL_MODELS.get(tier));
        }
        hull(provider, LP_STEAM_HULL_MODEL);
        hull(provider, HP_STEAM_HULL_MODEL);

        var vent = TextureSlot.create("steam_vent");
        ExtendedModelTemplateBuilder.builder().requiredTextureSlot(vent)
                .element(element -> element.from(0, 0, -0.002f).to(16, 16, -0.002f)
                        .face(Direction.NORTH, face -> face.uvs(0, 0, 16, 16).texture(vent).cullface(Direction.NORTH)))
                .build().create(VENT_OVERLAY, new TextureMapping().put(vent, new Material(VENT_OVERLAY))
                        .copyForced(vent, TextureSlot.PARTICLE), provider.modelOutput());
    }

    private static void hull(GTBlockstateProvider provider, Identifier id) {
        casingTextures(MachinePart.inline(SIDED_SIDED_OVERLAY_MODEL), id).generate(id, provider.modelOutput());
    }
}
