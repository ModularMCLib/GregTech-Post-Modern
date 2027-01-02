package com.modularmc.gtpm.client.renderer.machine.impl;

import com.modularmc.gtpm.api.capability.recipe.ItemRecipeCapability;
import com.modularmc.gtpm.api.machine.feature.IRecipeLogicMachine;
import com.modularmc.gtpm.api.machine.trait.RecipeLogic;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.client.model.GTModelProperties;
import com.modularmc.gtpm.client.model.ModelSubmission;
import com.modularmc.gtpm.client.model.machine.IMachineRendererModel;
import com.modularmc.gtpm.client.renderer.machine.DynamicRender;
import com.modularmc.gtpm.client.renderer.machine.DynamicRenderType;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.core.mixins.GrowingPlantBlockAccessor;
import com.modularmc.gtpm.core.mixins.StemBlockAccessor;
import com.modularmc.gtpm.data.recipe.CustomTags;

import com.modularmc.mmclutils.api.function.Memoization;
import com.modularmc.mmclutils.utils.MathUtils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.Getter;
import org.apache.commons.lang3.function.TriFunction;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;

public class GrowingPlantRender extends DynamicRender<IRecipeLogicMachine, GrowingPlantRender>
        implements IMachineRendererModel<IRecipeLogicMachine> {

    // spotless:off
    public static final MapCodec<GrowingPlantRender> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ExtraCodecs.VECTOR3F.listOf().fieldOf("offsets").forGetter(GrowingPlantRender::getOffsets),
            BuiltInRegistries.BLOCK.byNameCodec().optionalFieldOf("growing_block").forGetter(GrowingPlantRender::getGrowingBlock),
            GrowthMode.CODEC.optionalFieldOf("growth_mode").forGetter(GrowingPlantRender::getGrowthMode)
    ).apply(instance, GrowingPlantRender::new));
    public static final DynamicRenderType<IRecipeLogicMachine, GrowingPlantRender> TYPE = new DynamicRenderType<>(GrowingPlantRender.CODEC);
    // spotless:on

    private static final BlockDisplayContext DISPLAY = BlockDisplayContext.create();

    @Getter
    private final List<Vector3fc> offsets;
    @Getter
    private final Optional<Block> growingBlock;
    @Getter
    private final Optional<GrowthMode> growthMode;

    public GrowingPlantRender(List<Vector3f> offsets) {
        this(offsets, Optional.empty(), Optional.empty());
    }

    public GrowingPlantRender(List<? extends Vector3fc> offsets, Optional<Block> growingBlock, Optional<GrowthMode> growthMode) {
        this.offsets = List.copyOf(offsets);
        this.growingBlock = growingBlock;
        this.growthMode = growthMode;
    }

    @Override
    public DynamicRenderType<IRecipeLogicMachine, GrowingPlantRender> getType() {
        return TYPE;
    }

    @Override
    public int getViewDistance() {
        return 32;
    }

    @Override
    public AABB getRenderBoundingBox(IRecipeLogicMachine machine) {
        var block = machine.self();
        var center = block.getBlockPos();
        var bounds = IMachineRendererModel.super.getRenderBoundingBox(machine);
        for (var offset : offsets) {
            var at = rotate(offset, block.getFrontFacing().getRotation());
            bounds = bounds.minmax(new AABB(center).move(at.x(), at.y(), at.z()).expandTowards(0, 1, 0));
        }
        return bounds;
    }

    private static Vector3f rotate(Vector3fc offset, Quaternionfc rotation) {
        return rotation.transform(new Vector3f(offset).rotateX(-Mth.HALF_PI));
    }

    @Override
    public @Nullable ModelSubmission extract(IRecipeLogicMachine rlm, float partialTick) {
        if (!GTPMConfigHolder.INSTANCE.client.renderer.renderGrowingPlants || !rlm.isActive()) return null;
        final RecipeLogic recipeLogic = rlm.getRecipeLogic();

        Optional<Block> currentBlock = this.growingBlock
                .or(() -> Optional.ofNullable(recipeLogic.getLastRecipe()).flatMap(this::findGrowing));
        if (currentBlock.isEmpty()) return null;
        Block growing = currentBlock.get();
        BlockState state = growing.defaultBlockState();

        double progress = recipeLogic.getProgressPercent();
        GrowthMode mode = this.growthMode.orElseGet(() -> getGrowthModeForBlock(growing));

        // a couple of special case replacements in case of small mistakes in manual configuration
        if (this.growthMode.isPresent() && !mode.predicate().test(growing)) {
            if (mode == GrowthMode.GROWING_PLANT && GrowthMode.DOUBLE_TRANSLATE.predicate.test(growing)) {
                mode = GrowthMode.DOUBLE_TRANSLATE;
            } else if (mode == GrowthMode.AGE_4 && GrowthMode.PICKLES.predicate().test(growing)) {
                // special case the pickles property to work if using age_4
                mode = GrowthMode.PICKLES;
            } else if (mode == GrowthMode.AGE_4 && GrowthMode.FLOWER_AMOUNT.predicate().test(growing)) {
                // special case the flower amount property to work if using age_4
                mode = GrowthMode.FLOWER_AMOUNT;
            } else if (mode == GrowthMode.AGE_7 && GrowthMode.STEM.predicate().test(growing)) {
                // special case stem plants to show stems
                mode = GrowthMode.STEM;
            } else {
                // generic incompatibility, use default mode
                mode = GrowthMode.SCALE;
            }
        }

        var machine = rlm.self();
        var level = GTModelProperties.view(machine.getLevel());
        var resolver = Minecraft.getInstance().getBlockModelResolver();
        var rotation = machine.getFrontFacing().getRotation();
        var states = mode.renderFunction().configureState(state, progress);
        if (states.isEmpty()) return null;
        var plants = new ObjectArrayList<ModelSubmission>(offsets.size() * states.size());
        var growth = mode == GrowthMode.GROWING_PLANT ?
                ((GrowingPlantBlockAccessor) growing).gtceu$getGrowthDirection().getRotation() : null;
        float scale = mode == GrowthMode.SCALE ? (float) progress : 1;
        for (var offset : offsets) {
            var rotated = rotate(offset, rotation);
            var pos = machine.getBlockPos().offset(BlockPos.containing(rotated.x(), rotated.y(), rotated.z()));
            for (var part : states) {
                var at = new Vector3f(rotated).add(part.offset);
                var model = new BlockModelRenderState();
                resolver.update(model, part.state, DISPLAY);
                model.tintLayers().clear();
                for (var tint : Minecraft.getInstance().getBlockColors().getTintSources(part.state)) {
                    model.tintLayers().add(tint.colorInWorld(part.state, level, pos));
                }
                int light = LevelRenderer.getLightCoords(LevelRenderer.BrightnessGetter.DEFAULT, level, part.state, pos);
                plants.add((pose, collector, packedLight, overlay) -> {
                    pose.pushPose();
                    pose.translate(at.x(), at.y(), at.z());
                    if (growth != null) pose.rotateAround(growth, .5f, .5f, .5f);
                    if (scale != 1) {
                        pose.translate(.5f, 0, .5f);
                        pose.scale(scale, scale, scale);
                        pose.translate(-.5f, 0, -.5f);
                    }
                    model.submitMultiLayer(pose, collector, light, overlay, 0);
                    pose.popPose();
                });
            }
        }
        return ModelSubmission.sequence(plants);
    }

    protected Optional<Block> findGrowing(GTRecipe recipe) {
        return RECIPE_BLOCK_CACHE.apply(recipe);
    }

    private static final Function<GTRecipe, Optional<Block>> RECIPE_BLOCK_CACHE = Memoization
            .memoizeFunctionWeakIdent(recipe -> {
                List<Content> allItemContents = new ObjectArrayList<>();
                allItemContents.addAll(recipe.getInputContents(ItemRecipeCapability.CAP));
                allItemContents.addAll(recipe.getTickInputContents(ItemRecipeCapability.CAP));
                allItemContents.addAll(recipe.getOutputContents(ItemRecipeCapability.CAP));
                allItemContents.addAll(recipe.getTickOutputContents(ItemRecipeCapability.CAP));
                return allItemContents.stream()
                        .map(content -> ItemRecipeCapability.CAP.of(content.content))
                        .map(SizedIngredient::ingredient).flatMap(ingredient -> ingredient.items())
                        .map(Holder::value)
                        .filter(BlockItem.class::isInstance)
                        .findFirst()
                        .map(BlockItem.class::cast)
                        .map(BlockItem::getBlock);
            });

    protected GrowthMode getGrowthModeForBlock(Block block) {
        if (block instanceof GrowingPlantBlock) {
            return GrowthMode.GROWING_PLANT;
        }
        if (block instanceof StemBlock) {
            return GrowthMode.STEM;
        }

        BlockState state = block.defaultBlockState();
        IntegerProperty ageProp = findAgeProperty(state.getProperties());
        if (ageProp != null) {
            GrowthMode mode = GrowthMode.MODE_BY_PROPERTY.get(ageProp);
            if (mode != null) return mode;
        }

        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) ||
                state.hasProperty(BlockStateProperties.HALF) ||
                state.is(CustomTags.TALL_PLANTS)) {
            return GrowthMode.DOUBLE_TRANSLATE;
        } else if (state.is(BlockTags.FLOWERS)) {
            return GrowthMode.TRANSLATE;
        }
        // default to SCALE
        return GrowthMode.SCALE;
    }

    public static @Nullable IntegerProperty findAgeProperty(Collection<Property<?>> properties) {
        for (Property<?> prop : properties) {
            if ((prop.getName().equals("age") || prop.getName().equals("pickles") ||
                    prop.getName().equals("flower_amount")) &&
                    prop instanceof IntegerProperty intProp) {
                return intProp;
            }
        }
        return null;
    }

    public record GrowthMode(String name,
                             Predicate<Block> predicate,
                             RenderFunction renderFunction) {

        public static final Map<String, GrowthMode> VALUES = new Object2ObjectOpenHashMap<>();
        public static final Map<IntegerProperty, GrowthMode> MODE_BY_PROPERTY = new Object2ObjectOpenHashMap<>();

        public static final GrowthMode NONE = new GrowthMode("none", RenderFunction.NO_OP);
        public static final GrowthMode SCALE = new GrowthMode("scale", RenderFunction.SCALE);
        public static final GrowthMode TRANSLATE = new GrowthMode("translate", RenderFunction.TRANSLATE);

        public static final GrowthMode DOUBLE_TRANSLATE = new GrowthMode("double_translate",
                RenderFunction.DOUBLE_BLOCK);
        public static final GrowthMode GROWING_PLANT = new GrowthMode("growing_plant",
                block -> block instanceof GrowingPlantBlock, RenderFunction.GROWING_PLANT);

        public static final GrowthMode STEM = new GrowthMode("stem", block -> block instanceof StemBlock,
                RenderFunction.STEM);

        // all the different age properties. not going to add extras, though.
        public static final GrowthMode AGE_1 = ofIntegerProperty("age_1", BlockStateProperties.AGE_1);
        public static final GrowthMode AGE_2 = ofIntegerProperty("age_2", BlockStateProperties.AGE_2);
        public static final GrowthMode AGE_3 = ofIntegerProperty("age_3", BlockStateProperties.AGE_3);
        public static final GrowthMode AGE_4 = ofIntegerProperty("age_4", BlockStateProperties.AGE_4);
        public static final GrowthMode AGE_5 = ofIntegerProperty("age_5", BlockStateProperties.AGE_5);
        public static final GrowthMode AGE_7 = ofIntegerProperty("age_7", BlockStateProperties.AGE_7);
        public static final GrowthMode AGE_15 = ofIntegerProperty("age_15", BlockStateProperties.AGE_15);
        public static final GrowthMode AGE_25 = ofIntegerProperty("age_25", BlockStateProperties.AGE_25);

        public static final GrowthMode PICKLES = ofIntegerProperty("pickles", BlockStateProperties.PICKLES, 0, 4);
        public static final GrowthMode FLOWER_AMOUNT = ofIntegerProperty("flower_amount",
                BlockStateProperties.FLOWER_AMOUNT, 0, 4);

        private static final Codec<GrowthMode> CODEC = Codec.STRING.comapFlatMap(name -> {
            GrowthMode mode = VALUES.get(name);
            if (mode != null) {
                return DataResult.success(mode);
            } else {
                // default to SCALE in case of an error
                return DataResult.error(() -> "Could not find growth mode named " + name, SCALE);
            }
        }, GrowthMode::name);

        public GrowthMode {
            VALUES.put(name, this);
        }

        public GrowthMode(String name, RenderFunction renderFunction) {
            this(name, block -> true, renderFunction);
        }

        public static GrowthMode ofIntegerProperty(String name, IntegerProperty property) {
            return ofIntegerProperty(name, property, OptionalInt.empty(), OptionalInt.empty());
        }

        public static GrowthMode ofIntegerProperty(String name, IntegerProperty property, int min, int max) {
            return ofIntegerProperty(name, property, OptionalInt.of(min), OptionalInt.of(max));
        }

        public static GrowthMode ofIntegerProperty(String name, IntegerProperty property, OptionalInt min,
                                                   OptionalInt max) {
            GrowthMode mode = new GrowthMode(name,
                    block -> block.getStateDefinition().getProperties().contains(property),
                    RenderFunction.byIntegerProperty(property, min, max));
            MODE_BY_PROPERTY.put(property, mode);
            return mode;
        }
    }

    /** Determines the visible growth stages on the client thread, without drawing into a live buffer. */
    @FunctionalInterface
    public interface RenderFunction {

        /** Return the blocks and local offsets at this recipe progress, or an empty list before sprouting. */
        List<StateWithOffset> configureState(BlockState state, double progress);

        RenderFunction NO_OP = (state, progress) -> List.of();

        RenderFunction SCALE = (state, progress) -> List.of(new StateWithOffset(state));

        RenderFunction TRANSLATE = (state, progress) -> {
            Vector3fc translation = new Vector3f(0, (float) (progress - 1), 0);
            return List.of(new StateWithOffset(state, translation));
        };

        RenderFunction DOUBLE_BLOCK = (state, progress) -> {
            Vector3fc translation = new Vector3f(0, (float) (progress * 2 - 1), 0);

            if (progress > 0.5) {
                Vector3fc bottomTranslation = new Vector3f(translation.x(), translation.y() - 1, translation.z());

                BlockState topState = state;
                if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
                    topState = topState.trySetValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
                } else if (state.hasProperty(BlockStateProperties.HALF)) {
                    topState = topState.trySetValue(BlockStateProperties.HALF, Half.TOP);
                }

                return Arrays.asList(new StateWithOffset(state, bottomTranslation),
                        new StateWithOffset(topState, translation));
            } else {
                if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
                    state = state.trySetValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
                } else if (state.hasProperty(BlockStateProperties.HALF)) {
                    state = state.trySetValue(BlockStateProperties.HALF, Half.TOP);
                }

                return List.of(new StateWithOffset(state, translation));
            }
        };

        RenderFunction GROWING_PLANT = (state, progress) -> {
            var plant = (GrowingPlantBlockAccessor) state.getBlock();
            var translation = new Vector3f(0, (float) (progress * 2 - 1), 0);
            var head = plant.gtceu$getHeadBlock().defaultBlockState();
            var age = findAgeProperty(head.getProperties());
            if (age != null) {
                int max = age.getPossibleValues().getLast();
                int stage = progress < .5 ? MathUtils.lerpInt(progress, age.getPossibleValues().getFirst(), max + 1) : max;
                head = head.trySetValue(age, stage);
            }
            if (progress >= .25) head = head.trySetValue(CaveVines.BERRIES, true);
            var tip = new StateWithOffset(head, translation);
            if (progress < .5) return List.of(tip);

            var body = plant.gtceu$getBodyBlock().defaultBlockState();
            if (progress >= .75) body = body.trySetValue(CaveVines.BERRIES, true);
            return List.of(new StateWithOffset(body, new Vector3f(translation).sub(0, 1, 0)), tip);
        };

        RenderFunction STEM = (state, progress) -> {
            int stage = MathUtils.lerpInt(progress, 0, StemBlock.MAX_AGE + 2);
            if (stage > StemBlock.MAX_AGE) {
                var fruit = ((StemBlockAccessor) state.getBlock()).gtceu$getFruit();
                return List.of(new StateWithOffset(BuiltInRegistries.BLOCK.getValueOrThrow(fruit).defaultBlockState()));
            }
            return List.of(new StateWithOffset(state.trySetValue(StemBlock.AGE, stage)));
        };

        TriFunction<IntegerProperty, OptionalInt, OptionalInt, RenderFunction> PROPERTY_FUNCTION_CACHE = Memoization
                .memoize((property, setMin, setMax) -> {
                    final int presumedMinValue = property.getPossibleValues().getFirst();
                    final int presumedMaxValue = property.getPossibleValues().getLast();
                    return (state, progress) -> {
                        final int min = setMin.orElse(presumedMinValue);
                        final int betterMaxValue = state.getBlock() instanceof CropBlock crop ?
                                Math.max(presumedMaxValue, crop.getMaxAge()) : presumedMaxValue;
                        final int max = setMax.orElse(betterMaxValue);
                        int growthStage = MathUtils.lerpInt(progress, min, max + 1);
                        if (growthStage < presumedMinValue) {
                            return List.of();
                        }
                        if (state.getBlock() instanceof CropBlock crop) {
                            state = crop.getStateForAge(Math.min(growthStage, betterMaxValue));
                        } else {
                            state = state.trySetValue(property, Math.min(growthStage, betterMaxValue));
                        }
                        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
                            final var topState = state.trySetValue(BlockStateProperties.DOUBLE_BLOCK_HALF,
                                    DoubleBlockHalf.UPPER);
                            return List.of(new StateWithOffset(state),
                                    new StateWithOffset(topState, new Vector3f(0, 1, 0)));
                        }
                        if (state.hasProperty(BlockStateProperties.HALF)) {
                            final var topState = state.trySetValue(BlockStateProperties.HALF, Half.TOP);
                            return List.of(new StateWithOffset(state),
                                    new StateWithOffset(topState, new Vector3f(0, 1, 0)));
                        }

                        return List.of(new StateWithOffset(state));
                    };
                });

        static RenderFunction byIntegerProperty(IntegerProperty property, OptionalInt min,
                                                              OptionalInt max) {
            return PROPERTY_FUNCTION_CACHE.apply(property, min, max);
        }

    }

    public record StateWithOffset(BlockState state, Vector3fc offset) {

        private static final Vector3fc ZERO_VECTOR = new Vector3f();

        public StateWithOffset(BlockState state) {
            this(state, ZERO_VECTOR);
        }
    }
}
