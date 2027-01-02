package com.modularmc.gtpm.utils.data;

import com.modularmc.gtpm.api.registry.registrate.provider.GTBlockstateProvider;
import com.modularmc.gtpm.client.model.item.GTItemTintSource;
import com.modularmc.gtpm.data.pack.GTDynamicResourcePack;

import net.minecraft.client.data.models.blockstates.BlockModelDefinitionGenerator;
import net.minecraft.client.data.models.model.DelegatedModel;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelInstance;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelDispatcher;
import net.minecraft.client.renderer.item.ClientItem;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;

import java.util.Map;
import java.util.function.BiConsumer;

public final class RuntimeBlockstateProvider extends GTBlockstateProvider {

    public static final RuntimeBlockstateProvider INSTANCE = new RuntimeBlockstateProvider(GTDynamicResourcePack::addResource);

    private final Output output;
    private final BiConsumer<Identifier, JsonElement> consumer;

    public RuntimeBlockstateProvider(BiConsumer<Identifier, JsonElement> consumer) {
        this(new Output(), consumer);
    }

    private RuntimeBlockstateProvider(Output output, BiConsumer<Identifier, JsonElement> consumer) {
        super(output.models::put, state -> output.states.put(BuiltInRegistries.BLOCK.getKey(state.block()), state),
                (item, model) -> output.items.put(BuiltInRegistries.ITEM.getKey(item), model));
        this.output = output;
        this.consumer = consumer;
    }

    /** Keep the item's named geometry available to resource packs and supply both material tint layers. */
    public void materialBlock(BlockModelDefinitionGenerator generator, Identifier model) {
        state(generator);
        var item = generator.block().asItem();
        var itemId = BuiltInRegistries.ITEM.getKey(item).withPrefix("item/");
        modelOutput().accept(itemId, new DelegatedModel(model));
        item(item, ItemModelUtils.tintedModel(itemId, new GTItemTintSource(0), new GTItemTintSource(1)));
    }

    public void run() {
        try {
            output.models.forEach((id, model) -> consumer.accept(GTDynamicResourcePack.MODEL_ID_CONVERTER.idToFile(id),
                    model.get()));
            output.states.forEach((id, state) -> consumer.accept(GTDynamicResourcePack.BLOCKSTATE_ID_CONVERTER.idToFile(id),
                    BlockStateModelDispatcher.CODEC.encodeStart(JsonOps.INSTANCE, state.create()).getOrThrow()));
            output.items.forEach((id, model) -> consumer.accept(GTDynamicResourcePack.ITEM_ID_CONVERTER.idToFile(id),
                    ClientItem.CODEC.encodeStart(JsonOps.INSTANCE, new ClientItem(model, ClientItem.Properties.DEFAULT))
                            .getOrThrow()));
        } finally {
            output.models.clear();
            output.states.clear();
            output.items.clear();
        }
    }

    private static final class Output {

        private final Map<Identifier, ModelInstance> models = new Object2ObjectLinkedOpenHashMap<>();
        private final Map<Identifier, BlockModelDefinitionGenerator> states = new Object2ObjectLinkedOpenHashMap<>();
        private final Map<Identifier, ItemModel.Unbaked> items = new Object2ObjectLinkedOpenHashMap<>();
    }
}
