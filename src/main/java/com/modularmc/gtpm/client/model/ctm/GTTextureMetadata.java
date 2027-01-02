package com.modularmc.gtpm.client.model.ctm;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.data.chemical.material.properties.SurfaceProperty;

import com.modularmc.mmclutils.api.data.TriState;

import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.metadata.MetadataSectionType;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

public record GTTextureMetadata(@Nullable Identifier connectionTexture, TriState bloom,
                                Optional<SurfaceProperty> surface) {

    private static final Codec<SurfaceProperty> SURFACE = Codec.stringResolver(
            SurfaceProperty.PRESETS.inverse()::get, SurfaceProperty.PRESETS::get);
    public static final MetadataSectionType<GTTextureMetadata> SERIALIZER = new MetadataSectionType<>(GTPM.MOD_ID,
            RecordCodecBuilder.create(instance -> instance.group(
                    Identifier.CODEC.optionalFieldOf("connection_texture").forGetter(m -> Optional.ofNullable(m.connectionTexture)),
                    TriState.CODEC.optionalFieldOf("bloom", TriState.DEFAULT).forGetter(GTTextureMetadata::bloom),
                    SURFACE.optionalFieldOf("surface").forGetter(GTTextureMetadata::surface)
            ).apply(instance, (texture, bloom, surface) -> new GTTextureMetadata(texture.orElse(null), bloom, surface))));
    public static final GTTextureMetadata EMPTY = new GTTextureMetadata(null, TriState.DEFAULT, Optional.empty());
}
