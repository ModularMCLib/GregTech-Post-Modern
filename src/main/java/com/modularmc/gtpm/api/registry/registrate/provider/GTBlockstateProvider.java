package com.modularmc.gtpm.api.registry.registrate.provider;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.block.property.GTBlockStateProperties;
import com.modularmc.gtpm.api.data.RotationState;
import com.modularmc.gtpm.api.machine.MachineDefinition;
import com.modularmc.gtpm.client.model.BasicUnbakedModel;

import com.modularmc.mmclutils.client.model.BlockModelRotation;
import com.modularmc.registrate.providers.generators.RegistrateBlockModelGenerator;

import net.minecraft.client.Minecraft;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.BlockModelDefinitionGenerator;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelInstance;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.model.generators.blockstate.CustomBlockStateModelBuilder;
import net.neoforged.neoforge.data.event.GatherDataEvent;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** Shared model outputs for the Registrate generator and runtime material packs. */
@EventBusSubscriber(modid = GTPM.MOD_ID, value = Dist.CLIENT)
@RequiredArgsConstructor
public class GTBlockstateProvider {

    private static final FileToIdConverter TEXTURES = new FileToIdConverter("textures", ".png");
    private static @Nullable ResourceManager dataResources;

    @SubscribeEvent
    private static void gatherResources(GatherDataEvent.Client event) {
        dataResources = event.getResourceManager(PackType.CLIENT_RESOURCES);
    }

    private final BiConsumer<Identifier, ModelInstance> modelOutput;
    private final Consumer<BlockModelDefinitionGenerator> stateOutput;
    private final BiConsumer<Item, ItemModel.Unbaked> itemOutput;

    public GTBlockstateProvider(RegistrateBlockModelGenerator generator) {
        this(generator.modelOutput, generator.blockStateOutput, generator.itemModelOutput::accept);
    }

    public BiConsumer<Identifier, ModelInstance> modelOutput() {
        return modelOutput;
    }

    public void item(Item item, ItemModel.Unbaked model) {
        itemOutput.accept(item, model);
    }

    public void state(BlockModelDefinitionGenerator generator) {
        stateOutput.accept(generator);
    }

    /** Resolve optional overlays in the data generator's pack or the active client pack at runtime. */
    public boolean hasTexture(Identifier id) {
        var resources = dataResources != null ? dataResources : Minecraft.getInstance().getResourceManager();
        return resources.getResource(TEXTURES.idToFile(id)).isPresent();
    }

    public static MultiVariant dynamic(Variant variant) {
        return MultiVariant.of(new CustomBlockStateModelBuilder.Simple(new BasicUnbakedModel(variant)));
    }

    public void machine(Block block, MachineDefinition definition, Identifier id) {
        var rotation = definition.getRotationState();
        var variant = new Variant(id);
        if (rotation == RotationState.NONE) {
            state(MultiVariantGenerator.dispatch(block, dynamic(variant)));
        } else if (definition.isAllowExtendedFacing()) {
            state(MultiVariantGenerator.dispatch(block).with(
                    PropertyDispatch.initial(rotation.property, GTBlockStateProperties.UPWARDS_FACING)
                            .generate((front, up) -> dynamic(BlockModelRotation.get(front, up).rotate(variant)))));
        } else {
            state(MultiVariantGenerator.dispatch(block).with(PropertyDispatch.initial(rotation.property)
                    .generate(front -> dynamic(BlockModelRotation.get(front, Direction.NORTH).rotate(variant)))));
        }
    }
}
