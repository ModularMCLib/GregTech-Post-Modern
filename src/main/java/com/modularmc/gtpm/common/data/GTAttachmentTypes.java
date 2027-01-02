package com.modularmc.gtpm.common.data;

import com.modularmc.gtpm.api.multiblock.MultiblockWorldSavedData;
import com.modularmc.gtpm.common.capability.MedicalConditionTracker;

import net.minecraft.core.component.DataComponentMap;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import com.mojang.serialization.MapCodec;

import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;

public class GTAttachmentTypes {

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<MedicalConditionTracker>> MEDICAL_CONDITION_TRACKER = REGISTRATE
            .generic("hazard_tracker", NeoForgeRegistries.Keys.ATTACHMENT_TYPES,
                    () -> AttachmentType.builder(GTAttachmentTypes::newMedicalConditionTracker)
                            .serialize(new MedicalConditionTrackerSerializer())
                            .build())
            .register();

    // Formed structures rebuild their spatial indexes from the loaded controllers in each level.
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<MultiblockWorldSavedData>> MULTIBLOCKS = REGISTRATE
            .generic("multiblocks", NeoForgeRegistries.Keys.ATTACHMENT_TYPES,
                    () -> AttachmentType.builder(MultiblockWorldSavedData::new).build())
            .register();

    public static void init() {}

    private static MedicalConditionTracker newMedicalConditionTracker(IAttachmentHolder holder) {
        if (holder instanceof Player player) {
            return new MedicalConditionTracker(player);
        }
        throw new IllegalArgumentException("Medical condition tracker attachment requires a player holder");
    }

    private static class MedicalConditionTrackerSerializer implements IAttachmentSerializer<MedicalConditionTracker> {

        // Keep the original component map at the root of the attachment.
        private static final MapCodec<DataComponentMap> COMPONENTS = MapCodec.assumeMapUnsafe(DataComponentMap.CODEC);

        @Override
        public MedicalConditionTracker read(IAttachmentHolder holder, ValueInput input) {
            var tracker = newMedicalConditionTracker(holder);
            tracker.importComponents(input.read(COMPONENTS).orElseThrow());
            return tracker;
        }

        @Override
        public boolean write(MedicalConditionTracker attachment, ValueOutput output) {
            var components = attachment.exportComponents();
            if (components.isEmpty()) return false;
            output.store(COMPONENTS, components);
            return true;
        }
    }
}
