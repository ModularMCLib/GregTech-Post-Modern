package com.modularmc.gtpm.client.model.machine.overlays;

import com.modularmc.gtpm.api.machine.trait.WorkLogic.Status;
import com.modularmc.gtpm.api.registry.registrate.provider.GTBlockstateProvider;
import com.modularmc.gtpm.common.data.models.GTMachineModels;

import net.minecraft.resources.Identifier;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

@NullMarked
public class HPCAOverlay {

    // spotless:off
    public static HPCAOverlay get(Identifier normalSprite, Identifier damagedSprite,
                                  GTBlockstateProvider provider) {
        // normal
        if (!provider.hasTexture(normalSprite)) {
            return HPCAOverlay.EMPTY;
        }
        Identifier activeSprite = normalSprite.withSuffix("_active");
        if (!provider.hasTexture(activeSprite)) activeSprite = normalSprite;

        Identifier damagedActiveSprite = damagedSprite.withSuffix("_active");
        if (!provider.hasTexture(damagedActiveSprite)) damagedActiveSprite = damagedSprite;

        // emissive
        Identifier normalSpriteEmissive = normalSprite.withSuffix("_emissive");
        if (!provider.hasTexture(normalSpriteEmissive)) normalSpriteEmissive = null;

        Identifier activeSpriteEmissive = activeSprite.withSuffix("_emissive");
        if (!provider.hasTexture(activeSpriteEmissive)) activeSpriteEmissive = null;

        Identifier damagedSpriteEmissive = damagedSprite.withSuffix("_emissive");
        if (!provider.hasTexture(damagedSpriteEmissive)) damagedSpriteEmissive = null;

        Identifier damagedActiveSpriteEmissive = damagedActiveSprite.withSuffix("_emissive");
        if (!provider.hasTexture(damagedActiveSpriteEmissive)) damagedActiveSpriteEmissive = null;

        return new HPCAOverlay(normalSprite, activeSprite, damagedSprite, damagedActiveSprite,
                normalSpriteEmissive, activeSpriteEmissive, damagedSpriteEmissive, damagedActiveSpriteEmissive);
    }
    // spotless:on

    public static final HPCAOverlay EMPTY = new HPCAOverlay();

    private final Map<Status, @Nullable Identifier> textures = new EnumMap<>(Status.class);
    private final Map<Status, @Nullable Identifier> emissiveTextures = new EnumMap<>(Status.class);

    public HPCAOverlay(@Nullable Identifier normalSprite,
                       @Nullable Identifier activeSprite,
                       @Nullable Identifier damagedSprite,
                       @Nullable Identifier damagedActiveSprite,
                       @Nullable Identifier normalSpriteEmissive,
                       @Nullable Identifier activeSpriteEmissive,
                       @Nullable Identifier damagedSpriteEmissive,
                       @Nullable Identifier damagedActiveSpriteEmissive) {
        textures.put(Status.IDLE, normalSprite);
        emissiveTextures.put(Status.IDLE, normalSpriteEmissive);

        textures.put(Status.WORKING, activeSprite);
        emissiveTextures.put(Status.WORKING, activeSpriteEmissive);

        textures.put(Status.WAITING, damagedActiveSprite);
        emissiveTextures.put(Status.WAITING, damagedActiveSpriteEmissive);
        textures.put(Status.SUSPEND, damagedSprite);
        emissiveTextures.put(Status.SUSPEND, damagedSpriteEmissive);
    }

    private HPCAOverlay() {}

    private static Status getStatus(boolean active, boolean damaged) {
        if (damaged && active) return Status.WAITING;
        else if (damaged) return Status.SUSPEND;
        else if (active) return Status.WORKING;
        else return Status.IDLE;
    }

    public Identifier getTexture(boolean active, boolean damaged) {
        Identifier value = textures.get(getStatus(active, damaged));
        return value != null ? value : GTMachineModels.BLANK_TEXTURE;
    }

    public Identifier getEmissiveTexture(boolean active, boolean damaged) {
        Identifier value = emissiveTextures.get(getStatus(active, damaged));
        return value != null ? value : GTMachineModels.BLANK_TEXTURE;
    }
}
