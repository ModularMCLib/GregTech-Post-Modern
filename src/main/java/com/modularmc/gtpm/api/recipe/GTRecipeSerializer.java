package com.modularmc.gtpm.api.recipe;

import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.recipe.category.GTRecipeCategory;
import com.modularmc.gtpm.api.recipe.chance.logic.ChanceLogic;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.registry.GTRegistries;

import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMaps;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.function.Function;

@SuppressWarnings("DataFlowIssue")
public class GTRecipeSerializer implements RecipeSerializer<GTRecipeDefinition> {

    // spotless:off
    public static final Codec<GTRecipeType> GT_RECIPE_TYPE_CODEC = BuiltInRegistries.RECIPE_TYPE.byNameCodec()
            .comapFlatMap(recipeType -> {
                if (recipeType instanceof GTRecipeType gtRecipeType) {
                    return DataResult.success(gtRecipeType);
                } else {
                    return DataResult.error(() -> "Recipe type " + recipeType + " is not a GTRecipeType");
                }
            }, Function.identity());
    public static final StreamCodec<ByteBuf, GTRecipeType> GT_RECIPE_TYPE_STREAM_CODEC = new StreamCodec<>() {

        private static final StreamCodec<ByteBuf, RecipeType<?>> STREAM_CODEC = ResourceLocation.STREAM_CODEC
                .map(BuiltInRegistries.RECIPE_TYPE::get, BuiltInRegistries.RECIPE_TYPE::getKey);

        @Override
        public @NotNull GTRecipeType decode(@NotNull ByteBuf buffer) {
            RecipeType<?> recipeType = STREAM_CODEC.decode(buffer);
            if (!(recipeType instanceof GTRecipeType gtRecipeType)) {
                throw new DecoderException("Recipe type " + recipeType + " is not a GTRecipeType");
            }
            return gtRecipeType;
        }

        @Override
        public void encode(@NotNull ByteBuf buffer, @NotNull GTRecipeType value) {
            STREAM_CODEC.encode(buffer, value);
        }
    };

    public static final Codec<Reference2ObjectMap<RecipeCapability<?>, ChanceLogic>> CHANCE_LOGIC_MAP_CODEC = Codec
            .unboundedMap(RecipeCapability.DIRECT_CODEC, GTRegistries.CHANCE_LOGICS.byNameCodec())
            .xmap(Reference2ObjectArrayMap::new, map -> map);

    public static final MapCodec<GTRecipeDefinition> CODEC = makeCodec();
    public static final StreamCodec<RegistryFriendlyByteBuf, GTRecipeDefinition> STREAM_CODEC = StreamCodec
            .of(GTRecipeSerializer::toNetwork, GTRecipeSerializer::fromNetwork);
    // spotless:on

    private static final StreamCodec<RegistryFriendlyByteBuf, DataComponentMap> DATA_COMPONENT_STREAM_CODEC = ByteBufCodecs
            .fromCodecWithRegistries(DataComponentMap.CODEC);

    @Override
    public @NotNull MapCodec<GTRecipeDefinition> codec() {
        return CODEC;
    }

    @Override
    public @NotNull StreamCodec<RegistryFriendlyByteBuf, GTRecipeDefinition> streamCodec() {
        return STREAM_CODEC;
    }

    @NotNull
    public static GTRecipeDefinition fromNetwork(@NotNull RegistryFriendlyByteBuf buf) {
        return fromNetwork(buf, false);
    }

    @NotNull
    public static GTRecipeDefinition fromNetwork(@NotNull RegistryFriendlyByteBuf buf, boolean addToRecipeCategory) {
        ResourceLocation recipeType = buf.readResourceLocation();
        ResourceLocation id = buf.readResourceLocation();
        int duration = buf.readVarInt();
        var inputs = readContents(buf);
        var tickInputs = readContents(buf);
        var outputs = readContents(buf);
        var tickOutputs = readContents(buf);

        List<RecipeCondition<?>> conditions = readCollection(buf, RecipeCondition::fromNetwork);

        var inputChanceLogics = readChanceLogics(buf);
        var outputChanceLogics = readChanceLogics(buf);
        var tickInputChanceLogics = readChanceLogics(buf);
        var tickOutputChanceLogics = readChanceLogics(buf);

        DataComponentMap data = DATA_COMPONENT_STREAM_CODEC.decode(buf);
        int groupColor = buf.readInt();
        int tier = buf.readVarInt();
        ResourceLocation categoryLoc = buf.readResourceLocation();

        GTRecipeType type = (GTRecipeType) BuiltInRegistries.RECIPE_TYPE.get(recipeType);
        GTRecipeCategory category = GTRegistries.RECIPE_CATEGORIES.get(categoryLoc);

        GTRecipeDefinition recipe = new GTRecipeDefinition(id, type,
                inputs, outputs, tickInputs, tickOutputs,
                inputChanceLogics, outputChanceLogics, tickInputChanceLogics, tickOutputChanceLogics,
                conditions, data, tier, duration, category, groupColor);

        if (addToRecipeCategory) {
            type.addClientRecipe(recipe);
        }
        return recipe;
    }

    public static void toNetwork(RegistryFriendlyByteBuf buf, GTRecipeDefinition recipe) {
        buf.writeResourceLocation(recipe.recipeType.registryName);
        buf.writeResourceLocation(recipe.id);
        buf.writeVarInt(recipe.duration);
        writeContents(buf, recipe.inputs);
        writeContents(buf, recipe.tickInputs);
        writeContents(buf, recipe.outputs);
        writeContents(buf, recipe.tickOutputs);
        writeCollection(recipe.conditions, buf, (buffer, condition) -> condition.toNetwork(buffer));

        writeChanceLogics(buf, recipe.inputChanceLogics);
        writeChanceLogics(buf, recipe.outputChanceLogics);
        writeChanceLogics(buf, recipe.tickInputChanceLogics);
        writeChanceLogics(buf, recipe.tickOutputChanceLogics);

        DATA_COMPONENT_STREAM_CODEC.encode(buf, recipe.data);
        buf.writeInt(recipe.groupColor);
        buf.writeVarInt(recipe.tier);
        buf.writeResourceLocation(recipe.recipeCategory.registryKey);
    }

    private static void writeContents(RegistryFriendlyByteBuf buf,
                                      Reference2ObjectMap<RecipeCapability<?>, List<Content>> contents) {
        buf.writeVarInt(contents.size());
        for (var it = Reference2ObjectMaps.fastIterator(contents); it.hasNext();) {
            var entry = it.next();
            var cap = entry.getKey();
            buf.writeResourceLocation(GTRegistries.RECIPE_CAPABILITIES.getKey(cap));
            writeCollection(entry.getValue(), buf, cap.serializer::toNetworkContent);
        }
    }

    private static Reference2ObjectMap<RecipeCapability<?>, List<Content>> readContents(RegistryFriendlyByteBuf buf) {
        int size = buf.readVarInt();
        if (size == 0) return Reference2ObjectMaps.emptyMap();
        var contents = new Reference2ObjectArrayMap<RecipeCapability<?>, List<Content>>(size);
        for (int i = 0; i < size; i++) {
            var id = buf.readResourceLocation();
            var cap = GTRegistries.RECIPE_CAPABILITIES.get(id);
            if (cap == null) throw new DecoderException("Unknown recipe capability " + id);
            contents.put(cap, readCollection(buf, cap.serializer::fromNetworkContent));
        }
        return contents;
    }

    private static void writeChanceLogics(RegistryFriendlyByteBuf buf,
                                          Reference2ObjectMap<RecipeCapability<?>, ChanceLogic> logics) {
        buf.writeVarInt(logics.size());
        for (var it = Reference2ObjectMaps.fastIterator(logics); it.hasNext();) {
            var entry = it.next();
            buf.writeResourceLocation(GTRegistries.RECIPE_CAPABILITIES.getKey(entry.getKey()));
            buf.writeResourceLocation(GTRegistries.CHANCE_LOGICS.getKey(entry.getValue()));
        }
    }

    private static Reference2ObjectMap<RecipeCapability<?>, ChanceLogic> readChanceLogics(RegistryFriendlyByteBuf buf) {
        int size = buf.readVarInt();
        if (size == 0) return Reference2ObjectMaps.emptyMap();
        var logics = new Reference2ObjectArrayMap<RecipeCapability<?>, ChanceLogic>(size);
        for (int i = 0; i < size; i++) {
            RecipeCapability<?> capability = GTRegistries.RECIPE_CAPABILITIES.get(buf.readResourceLocation());
            ChanceLogic logic = GTRegistries.CHANCE_LOGICS.get(buf.readResourceLocation());
            logics.put(capability, logic);
        }
        return logics;
    }

    private static <T> ObjectList<T> readCollection(RegistryFriendlyByteBuf buf,
                                                    StreamDecoder<? super RegistryFriendlyByteBuf, T> decoder) {
        int len = buf.readVarInt();
        ObjectList<T> list = new ObjectArrayList<>(len);

        for (int i = 0; i < len; i++) {
            list.add(decoder.decode(buf));
        }
        return list;
    }

    private static <T> void writeCollection(Collection<T> collection, RegistryFriendlyByteBuf buf,
                                            StreamEncoder<? super RegistryFriendlyByteBuf, T> encoder) {
        buf.writeVarInt(collection.size());

        for (T t : collection) {
            encoder.encode(buf, t);
        }
    }

    private static MapCodec<GTRecipeDefinition> makeCodec() {
        // spotless:off
            return RecordCodecBuilder.mapCodec(instance -> instance.group(
                             GT_RECIPE_TYPE_CODEC.fieldOf("type").forGetter(val -> val.recipeType),
                             RecipeCapability.CODEC.optionalFieldOf("inputs", Reference2ObjectMaps.emptyMap()).forGetter(val -> val.inputs),
                             RecipeCapability.CODEC.optionalFieldOf("outputs", Reference2ObjectMaps.emptyMap()).forGetter(val -> val.outputs),
                             RecipeCapability.CODEC.optionalFieldOf("tickInputs", Reference2ObjectMaps.emptyMap()).forGetter(val -> val.tickInputs),
                             RecipeCapability.CODEC.optionalFieldOf("tickOutputs", Reference2ObjectMaps.emptyMap()).forGetter(val -> val.tickOutputs),
                             CHANCE_LOGIC_MAP_CODEC.optionalFieldOf("inputChanceLogics", Reference2ObjectMaps.emptyMap()).forGetter(val -> val.inputChanceLogics),
                             CHANCE_LOGIC_MAP_CODEC.optionalFieldOf("outputChanceLogics", Reference2ObjectMaps.emptyMap()).forGetter(val -> val.outputChanceLogics),
                             CHANCE_LOGIC_MAP_CODEC.optionalFieldOf("tickInputChanceLogics", Reference2ObjectMaps.emptyMap()).forGetter(val -> val.tickInputChanceLogics),
                            CHANCE_LOGIC_MAP_CODEC.optionalFieldOf("tickOutputChanceLogics", Reference2ObjectMaps.emptyMap()).forGetter(val -> val.tickOutputChanceLogics),
                            RecipeCondition.CODEC.listOf().optionalFieldOf("recipeConditions", List.of()).forGetter(val -> val.conditions),
                             RecipeData.CODEC.optionalFieldOf("data", RecipeData.EMPTY)
                                      .xmap(RecipeData::toComponentMap, RecipeData::get).forGetter(val -> val.data),
                             ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("tier", 0).forGetter(val -> val.tier),
                             ExtraCodecs.NON_NEGATIVE_INT.fieldOf("duration").forGetter(val -> val.duration),
                             GTRegistries.RECIPE_CATEGORIES.byNameCodec().optionalFieldOf("category", GTRecipeCategory.DEFAULT).forGetter(val -> val.recipeCategory),
                             Codec.INT.optionalFieldOf("groupColor", -1).forGetter(val -> val.groupColor))
                    .apply(instance, (recipeType, inputs, outputs, tickInputs, tickOutputs,
                                      inputChanceLogics, outputChanceLogics, tickInputChanceLogics,
                                      tickOutputChanceLogics, conditions, data, tier, duration, recipeCategory,
                                      groupColor) -> new GTRecipeDefinition(null, recipeType, inputs, outputs,
                                              tickInputs, tickOutputs, inputChanceLogics, outputChanceLogics,
                                       tickInputChanceLogics, tickOutputChanceLogics, conditions,
                                               data, tier, duration, recipeCategory, groupColor)));
        // spotless:on
    }
}
