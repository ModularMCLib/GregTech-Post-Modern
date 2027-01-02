package com.modularmc.gtpm.client.model.machine.overlays;

import com.modularmc.gtpm.api.machine.trait.WorkLogic.Status;
import com.modularmc.gtpm.api.registry.registrate.provider.GTBlockstateProvider;
import com.modularmc.gtpm.common.data.models.GTMachineModels;

import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;

import lombok.Getter;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.*;

@NullMarked
public class WorkableOverlays {

    public static WorkableOverlays get(Identifier textureDir, GTBlockstateProvider provider) {
        WorkableOverlays model = new WorkableOverlays(textureDir);

        for (OverlayFace overlayFace : OverlayFace.VALUES) {
            final String overlayPath = "/" + GTMachineModels.OVERLAY_PREFIX + overlayFace.getName();

            // normal
            var normalSprite = textureDir.withSuffix(overlayPath);
            if (!provider.hasTexture(normalSprite)) {
                model.textures.put(overlayFace, StatusTextures.EMPTY);
                continue;
            }
            Identifier activeSprite = normalSprite.withSuffix("_active");
            if (!provider.hasTexture(activeSprite)) activeSprite = normalSprite;

            Identifier pausedSprite = normalSprite.withSuffix("_paused");
            if (!provider.hasTexture(pausedSprite)) pausedSprite = normalSprite;

            // emissive
            Identifier normalSpriteEmissive = normalSprite.withSuffix("_emissive");
            if (!provider.hasTexture(normalSpriteEmissive)) normalSpriteEmissive = null;

            Identifier activeSpriteEmissive = activeSprite.withSuffix("_emissive");
            if (!provider.hasTexture(activeSpriteEmissive)) activeSpriteEmissive = null;

            Identifier pausedSpriteEmissive = pausedSprite.withSuffix("_emissive");
            if (!provider.hasTexture(pausedSpriteEmissive)) pausedSpriteEmissive = null;

            model.textures.put(overlayFace, new StatusTextures(normalSprite, activeSprite, pausedSprite,
                    normalSpriteEmissive, activeSpriteEmissive, pausedSpriteEmissive));
        }

        return model;
    }

    @Getter
    private final Identifier location;

    @Getter
    private final Map<OverlayFace, StatusTextures> textures = new EnumMap<>(OverlayFace.class);

    public WorkableOverlays(Identifier location) {
        this.location = location;
    }

    public enum OverlayFace {

        FRONT,
        BACK,
        TOP,
        BOTTOM,
        SIDE;

        public static final OverlayFace[] VALUES = values();

        public static OverlayFace bySide(Direction side) {
            return switch (side) {
                case DOWN -> BOTTOM;
                case UP -> TOP;
                case NORTH -> FRONT;
                case SOUTH -> BACK;
                case WEST, EAST -> SIDE;
            };
        }

        public String getName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    public static class StatusTextures {

        public static final StatusTextures EMPTY = new StatusTextures();

        private final Map<Status, @Nullable Identifier> textures = new EnumMap<>(Status.class);
        private final Map<Status, @Nullable Identifier> emissiveTextures = new EnumMap<>(Status.class);

        public StatusTextures(@Nullable Identifier normalSprite,
                              @Nullable Identifier activeSprite,
                              @Nullable Identifier pausedSprite,
                              @Nullable Identifier normalSpriteEmissive,
                              @Nullable Identifier activeSpriteEmissive,
                              @Nullable Identifier pausedSpriteEmissive) {
            textures.put(Status.IDLE, normalSprite);
            emissiveTextures.put(Status.IDLE, normalSpriteEmissive);

            textures.put(Status.WORKING, activeSprite);
            emissiveTextures.put(Status.WORKING, activeSpriteEmissive);
            textures.put(Status.WAITING, activeSprite);
            emissiveTextures.put(Status.WAITING, activeSpriteEmissive);

            textures.put(Status.SUSPEND, pausedSprite);
            emissiveTextures.put(Status.SUSPEND, pausedSpriteEmissive);
        }

        private StatusTextures() {}

        public Identifier getTexture(Status status) {
            Identifier value = textures.get(status);
            return value != null ? value : GTMachineModels.BLANK_TEXTURE;
        }

        public Identifier getEmissiveTexture(Status status) {
            Identifier value = emissiveTextures.get(status);
            return value != null ? value : GTMachineModels.BLANK_TEXTURE;
        }
    }
}
