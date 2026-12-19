package com.modularmc.gtpm.api.recipe;

import com.modularmc.gtpm.api.sync_system.FieldCodecs;
import com.modularmc.gtpm.common.data.GTRecipeDataComponents;

import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;

/** Owned JSON values are only exposed as typed reads. A change replaces the component on the edited recipe. */
@NullMarked
@EqualsAndHashCode
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class RecipeData {

    private final Object2ObjectArrayMap<String, JsonElement> values;
    private static final Gson GSON = new Gson();
    private static final int MAX_DATA_JSON_LENGTH = 1_048_576;

    public static final RecipeData EMPTY = new RecipeData(new Object2ObjectArrayMap<>());
    public static final Codec<RecipeData> CODEC = Codec.unboundedMap(Codec.STRING, ExtraCodecs.JSON)
            .xmap(values -> values.isEmpty() ? EMPTY : new RecipeData(new Object2ObjectArrayMap<>(values)),
                    data -> data.values);
    public static final StreamCodec<RegistryFriendlyByteBuf, RecipeData> STREAM_CODEC = new StreamCodec<>() {

        @Override
        public RecipeData decode(RegistryFriendlyByteBuf buffer) {
            int size = buffer.readVarInt();
            if (size == 0) return EMPTY;
            var values = new Object2ObjectArrayMap<String, JsonElement>(size);
            for (int i = 0; i < size; i++) {
                values.put(buffer.readUtf(), JsonParser.parseString(buffer.readUtf(MAX_DATA_JSON_LENGTH)));
            }
            return new RecipeData(values);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buffer, RecipeData value) {
            buffer.writeVarInt(value.values.size());
            for (var it = value.values.object2ObjectEntrySet().fastIterator(); it.hasNext();) {
                var entry = it.next();
                buffer.writeUtf(entry.getKey());
                buffer.writeUtf(GSON.toJson(entry.getValue()), MAX_DATA_JSON_LENGTH);
            }
        }
    };

    static {
        FieldCodecs.register(RecipeData.class, CODEC);
        FieldCodecs.registerStream(RecipeData.class, STREAM_CODEC);
    }

    public static RecipeData get(DataComponentMap components) {
        return components.getOrDefault(GTRecipeDataComponents.RECIPE_DATA.get(), EMPTY);
    }

    public static boolean isEmpty(DataComponentMap components) {
        return get(components).isEmpty();
    }

    public static boolean contains(DataComponentMap components, String key) {
        return get(components).contains(key);
    }

    public static int getInt(DataComponentMap components, String key) {
        return get(components).getInt(key);
    }

    public static long getLong(DataComponentMap components, String key) {
        return get(components).getLong(key);
    }

    public static String getString(DataComponentMap components, String key) {
        return get(components).getString(key);
    }

    public static boolean getBoolean(DataComponentMap components, String key) {
        return get(components).getBoolean(key);
    }

    public static DataComponentMap putInt(DataComponentMap components, String key, int value) {
        return update(components, key, new JsonPrimitive(value));
    }

    public static DataComponentMap putLong(DataComponentMap components, String key, long value) {
        return update(components, key, new JsonPrimitive(value));
    }

    public static DataComponentMap putString(DataComponentMap components, String key, String value) {
        return update(components, key, new JsonPrimitive(value));
    }

    public static DataComponentMap putFloat(DataComponentMap components, String key, float value) {
        return update(components, key, new JsonPrimitive(value));
    }

    public static DataComponentMap putDouble(DataComponentMap components, String key, double value) {
        return update(components, key, new JsonPrimitive(value));
    }

    public static DataComponentMap putBoolean(DataComponentMap components, String key, boolean value) {
        return update(components, key, new JsonPrimitive(value));
    }

    public boolean isEmpty() {
        return values.isEmpty();
    }

    public boolean contains(String key) {
        return values.containsKey(key);
    }

    public int getInt(String key) {
        JsonElement value = values.get(key);
        return value instanceof JsonPrimitive primitive && primitive.isNumber() ? primitive.getAsInt() : 0;
    }

    public long getLong(String key) {
        JsonElement value = values.get(key);
        return value instanceof JsonPrimitive primitive && primitive.isNumber() ? primitive.getAsLong() : 0L;
    }

    public String getString(String key) {
        JsonElement value = values.get(key);
        return value instanceof JsonPrimitive primitive ? primitive.getAsString() : "";
    }

    public boolean getBoolean(String key) {
        JsonElement value = values.get(key);
        if (!(value instanceof JsonPrimitive primitive)) {
            return false;
        }
        if (primitive.isBoolean()) {
            return primitive.getAsBoolean();
        }
        return primitive.isNumber() && primitive.getAsByte() != 0;
    }

    public DataComponentMap toComponentMap() {
        return values.isEmpty() ? DataComponentMap.EMPTY :
                DataComponentMap.builder().set(GTRecipeDataComponents.RECIPE_DATA.get(), this).build();
    }

    private static DataComponentMap update(DataComponentMap components, String key, JsonPrimitive value) {
        var existing = get(components).values;
        var updated = new Object2ObjectArrayMap<String, JsonElement>(existing.size() + 1);
        updated.putAll(existing);
        updated.put(key, value);
        return DataComponentMap.builder().addAll(components)
                .set(GTRecipeDataComponents.RECIPE_DATA.get(), new RecipeData(updated)).build();
    }
}
