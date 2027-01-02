package com.modularmc.gtpm.common.data.models;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.block.*;
import com.modularmc.gtpm.api.block.property.GTBlockStateProperties;
import com.modularmc.gtpm.api.data.chemical.material.properties.PropertyKey;
import com.modularmc.gtpm.api.fluids.GTFluid;
import com.modularmc.gtpm.api.fluids.store.FluidStorageKey;
import com.modularmc.gtpm.api.machine.multiblock.IBatteryData;
import com.modularmc.gtpm.api.registry.GTRegistries;
import com.modularmc.gtpm.api.registry.registrate.provider.GTBlockstateProvider;
import com.modularmc.gtpm.client.model.ItemBakedModel;
import com.modularmc.gtpm.client.model.item.FacadeUnbakedModel;
import com.modularmc.gtpm.client.model.item.GTItemProperty;
import com.modularmc.gtpm.client.model.item.GTItemTintSource;
import com.modularmc.gtpm.common.block.*;
import com.modularmc.gtpm.common.item.GTBucketItem;
import com.modularmc.gtpm.common.item.behavior.NanoSaberBehavior;
import com.modularmc.gtpm.utils.data.RuntimeBlockstateProvider;

import com.modularmc.registrate.providers.DataGenContext;
import com.modularmc.registrate.providers.generators.RegistrateBlockModelGenerator;
import com.modularmc.registrate.providers.generators.RegistrateItemModelGenerator;
import com.modularmc.registrate.util.nullness.NonNullBiConsumer;

import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.*;
import net.minecraft.client.renderer.item.RangeSelectItemModel;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.client.model.ExtraFaceData;
import net.neoforged.neoforge.client.model.item.DynamicFluidContainerModel;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

import java.util.Optional;

import static net.minecraft.client.data.models.BlockModelGenerators.*;

public class GTModels {

    public static final String ACTIVE_SUFFIX = "_active";

    public static NonNullBiConsumer<DataGenContext<Block, ? extends Block>, GTBlockstateProvider>
            createModelBlockState(Identifier model) {
        return (ctx, prov) -> prov.state(createSimpleBlock(ctx.getEntry(), plainVariant(model)));
    }

    public static NonNullBiConsumer<DataGenContext<Block, Block>, RegistrateBlockModelGenerator>
            dimensionMarker(String name) {
        return (ctx, prov) -> {
            String path = "dim_markers/" + name + "/";
            prov.generateWithTemplate(ctx.get(),
                    ModelTemplates.CUBE.extend().guiLight(UnbakedModel.GuiLight.FRONT).build(),
                    new TextureMapping()
                            .put(TextureSlot.DOWN, prov.modBlockTexture(path + "down"))
                            .put(TextureSlot.UP, prov.modBlockTexture(path + "up"))
                            .put(TextureSlot.NORTH, prov.modBlockTexture(path + "north"))
                            .put(TextureSlot.SOUTH, prov.modBlockTexture(path + "south"))
                            .put(TextureSlot.EAST, prov.modBlockTexture(path + "east"))
                            .put(TextureSlot.WEST, prov.modBlockTexture(path + "west"))
                            .copySlot(TextureSlot.NORTH, TextureSlot.PARTICLE));
        };
    }

    public static void createCrossBlockState(DataGenContext<Block, ? extends Block> ctx,
                                             RegistrateBlockModelGenerator prov) {
        prov.generateWithTemplate(ctx.get(), ModelTemplates.CROSS, TextureMapping.cross(ctx.get()));
    }

    /** The fluid sprite and tint come from the contained stack. The optional cover restores the outer casing. */
    public static <T extends Item> NonNullBiConsumer<DataGenContext<Item, T>, RegistrateItemModelGenerator>
            cellModel(boolean cover) {
        return (ctx, prov) -> {
            var base = Optional.of(prov.modItemTexture(ctx.getName() + "/base"));
            var mask = Optional.of(prov.modItemTexture(ctx.getName() + "/overlay"));
            var textures = new DynamicFluidContainerModel.Textures(Optional.empty(), base, mask,
                    cover ? base : Optional.empty());
            prov.itemModelOutput.accept(ctx.get(),
                    new DynamicFluidContainerModel.Unbaked(textures, Fluids.EMPTY, false, true, true));
        };
    }

    public static void machineItemModel(DataGenContext<Item, ? extends Item> ctx, RegistrateItemModelGenerator prov) {
        prov.itemModelOutput.accept(ctx.get(), new ItemBakedModel.Unbaked(ctx.getId().withPrefix("block/machine/")));
    }

    public static void existingItemModel(DataGenContext<Item, ? extends Item> ctx, RegistrateItemModelGenerator prov) {
        prov.createWithExistingModel(ctx.get(), ctx.getId().withPrefix("item/"));
    }

    public static void facadeModel(DataGenContext<Item, ? extends Item> ctx, RegistrateItemModelGenerator prov) {
        prov.itemModelOutput.accept(ctx.get(), new FacadeUnbakedModel.Item(ctx.getId().withPrefix("item/")));
    }

    public static void lighterModel(DataGenContext<Item, ? extends Item> ctx, RegistrateItemModelGenerator prov) {
        var id = ctx.getId().withPrefix("item/");
        prov.itemModelOutput.accept(ctx.get(), ItemModelUtils.rangeSelect(new GTItemProperty(GTPM.id("lighter_open")),
                ItemModelUtils.plainModel(id.withSuffix("_closed")),
                ItemModelUtils.override(ItemModelUtils.plainModel(id.withSuffix("_open")), 1)));
    }

    public static void nanoSaberModel(DataGenContext<Item, ? extends Item> ctx, RegistrateItemModelGenerator prov) {
        var id = ctx.getId().withPrefix("item/");
        var closed = ModelTemplates.FLAT_ITEM.create(id, TextureMapping.layer0(new Material(id.withSuffix("/normal"))),
                prov.modelOutput);
        var active = id.withSuffix("/active");
        ModelTemplates.FLAT_HANDHELD_ITEM.extend().itemLayerFaceData("layer0", new ExtraFaceData(-1, 15, false))
                .build().create(active, TextureMapping.layer0(new Material(active)), prov.modelOutput);
        prov.itemModelOutput.accept(ctx.get(), ItemModelUtils.rangeSelect(new GTItemProperty(NanoSaberBehavior.OVERRIDE_KEY_LOCATION),
                ItemModelUtils.plainModel(closed), ItemModelUtils.override(ItemModelUtils.plainModel(active), 1)));
    }

    public static void turbineModel(DataGenContext<Item, ? extends Item> ctx, RegistrateItemModelGenerator prov) {
        prov.generateFlatItem(ctx.get(), ModelTemplates.FLAT_ITEM, TextureMapping.layer0(prov.modItemTexture("tools/turbine")),
                new GTItemTintSource(0));
    }

    public static <T extends Item> NonNullBiConsumer<DataGenContext<Item, T>, RegistrateItemModelGenerator>
            rangeModel(Identifier property, int count) {
        return (ctx, prov) -> {
            var entries = new ObjectArrayList<RangeSelectItemModel.Entry>(count);
            var root = ctx.getId().withPrefix("item/");
            for (int i = 0; i < count; i++) {
                var id = ModelTemplates.FLAT_ITEM.create(root.withSuffix("/" + i),
                        TextureMapping.layer0(new Material(root.withSuffix("/" + (i + 1)))), prov.modelOutput);
                entries.add(ItemModelUtils.override(ItemModelUtils.plainModel(id), i));
            }
            prov.itemModelOutput.accept(ctx.get(), ItemModelUtils.rangeSelect(new GTItemProperty(property), entries));
        };
    }

    public static void rubberTreeSaplingModel(DataGenContext<Item, BlockItem> ctx, RegistrateItemModelGenerator prov) {
        prov.generateFlatBlockItem(ctx.get());
    }

    public static void lampItemModel(DataGenContext<Item, ? extends Item> ctx, RegistrateItemModelGenerator prov) {
        var model = ctx.getId().withPrefix("block/");
        prov.itemModelOutput.accept(ctx.get(), ItemModelUtils.rangeSelect(new GTItemProperty(GTPM.id("lamp")),
                ItemModelUtils.plainModel(model.withSuffix("_off")),
                ItemModelUtils.override(ItemModelUtils.plainModel(model), 1),
                ItemModelUtils.override(ItemModelUtils.plainModel(model.withSuffix("_bloom")), 2)));
    }

    public static NonNullBiConsumer<DataGenContext<Block, LampBlock>, RegistrateBlockModelGenerator>
            lampModel(DyeColor color, boolean border) {
        return (ctx, prov) -> {
            var block = ctx.get();
            String suffix = border ? "" : "_borderless";
            var base = GTPM.id("block/lamp" + suffix);
            var texture = GTPM.id("block/lamps/" + color.getName());
            var off = prov.getBuilder().parent(base.withSuffix("_off"))
                    .texture(TextureSlot.create("inactive"), new Material(texture.withSuffix("_off" + suffix)))
                    .build(ctx.getId().withPrefix("block/").withSuffix("_off"));
            var normal = prov.getBuilder().parent(base);
            var bloom = prov.getBuilder().parent(base);
            var active = TextureSlot.create("active");
            normal.texture(active, new Material(texture.withSuffix(suffix)));
            if (border) {
                var overlay = TextureSlot.create("active_overlay");
                normal.texture(overlay, new Material(texture));
                bloom.texture(active, new Material(texture)).texture(overlay, new Material(texture.withSuffix("_emissive")));
            } else {
                bloom.texture(active, new Material(texture.withSuffix("_borderless_emissive")));
            }
            var on = normal.build(block);
            var lit = bloom.build(on.withSuffix("_bloom"));
            prov.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(
                    PropertyDispatch.initial(LampBlock.INVERTED, LampBlock.POWERED, LampBlock.BLOOM)
                            .generate((inverted, powered, glowing) -> plainVariant(inverted == powered ? off : glowing ? lit : on))));
        };
    }

    public static NonNullBiConsumer<DataGenContext<Block, Block>, RegistrateBlockModelGenerator>
            randomRotatedModel(Identifier texture) {
        return (ctx, prov) -> {
            var mapping = TextureMapping.cube(new Material(texture));
            var normal = plainModel(ModelTemplates.CUBE_ALL.create(ctx.get(), mapping, prov.modelOutput));
            prov.blockStateOutput.accept(createMirroredCubeGenerator(ctx.get(), normal, mapping, prov.modelOutput));
        };
    }

    public static NonNullBiConsumer<DataGenContext<Block, Block>, RegistrateBlockModelGenerator>
            createSidedCasingModel(Identifier texture) {
        return (ctx, prov) -> prov.generateWithTemplate(ctx.get(), ModelTemplates.CUBE_BOTTOM_TOP,
                casing(texture, "bottom"));
    }

    private static TextureMapping casing(Identifier id, String bottom) {
        return new TextureMapping().put(TextureSlot.SIDE, new Material(id.withSuffix("/side")))
                .put(TextureSlot.BOTTOM, new Material(id.withSuffix("/" + bottom)))
                .put(TextureSlot.TOP, new Material(id.withSuffix("/top")));
    }

    public static NonNullBiConsumer<DataGenContext<Block, ? extends Block>, GTBlockstateProvider>
            cubeAllModel(Identifier texture) {
        return (ctx, prov) -> {
            var id = ModelTemplates.CUBE_ALL.create(ctx.get(), TextureMapping.cube(new Material(texture)), prov.modelOutput());
            prov.state(createSimpleBlock(ctx.get(), plainVariant(id)));
        };
    }

    public static NonNullBiConsumer<DataGenContext<Block, Block>, RegistrateBlockModelGenerator>
            createMachineCasingModel(String tierName) {
        return (ctx, prov) -> prov.create(ctx.get(), prov.getBuilder().parent(GTPM.id("block/cube/tinted/bottom_top"))
                .texture(TextureSlot.BOTTOM, prov.modBlockTexture("casings/voltage/" + tierName + "/bottom"))
                .texture(TextureSlot.TOP, prov.modBlockTexture("casings/voltage/" + tierName + "/top"))
                .texture(TextureSlot.SIDE, prov.modBlockTexture("casings/voltage/" + tierName + "/side")).build(ctx.get()));
    }

    public static NonNullBiConsumer<DataGenContext<Block, Block>, RegistrateBlockModelGenerator>
            createHermeticCasingModel(String tierName) {
        return (ctx, prov) -> prov.create(ctx.get(), prov.getBuilder().parent(GTPM.id("block/hermetic_casing"))
                .texture(TextureSlot.create("bot_bottom"), prov.modBlockTexture("casings/voltage/" + tierName + "/bottom"))
                .texture(TextureSlot.create("bot_top"), prov.modBlockTexture("casings/voltage/" + tierName + "/top"))
                .texture(TextureSlot.create("bot_side"), prov.modBlockTexture("casings/voltage/" + tierName + "/side"))
                .build(ctx.get()));
    }

    public static NonNullBiConsumer<DataGenContext<Block, Block>, RegistrateBlockModelGenerator>
            createSteamCasingModel(String material) {
        return createSidedCasingModel(GTPM.id("block/casings/steam/" + material));
    }

    public static NonNullBiConsumer<DataGenContext<Block, CoilBlock>, RegistrateBlockModelGenerator>
            createCoilModel(ICoilType type) {
        return glowingCasing(type.getTexture());
    }

    public static NonNullBiConsumer<DataGenContext<Block, BatteryBlock>, RegistrateBlockModelGenerator>
            createBatteryBlockModel(IBatteryData battery) {
        return (ctx, prov) -> prov.generateWithTemplate(ctx.get(), ModelTemplates.CUBE_BOTTOM_TOP,
                casing(GTPM.id("block/casings/battery/" + battery.getBatteryName()), "top"));
    }

    public static NonNullBiConsumer<DataGenContext<Block, FusionCasingBlock>, RegistrateBlockModelGenerator>
            createFusionCasingModel(IFusionCasingType type) {
        return glowingCasing(type.getTexture());
    }

    private static <B extends ActiveBlock> NonNullBiConsumer<DataGenContext<Block, B>, RegistrateBlockModelGenerator>
            glowingCasing(Identifier texture) {
        return (ctx, prov) -> {
            var id = ModelTemplates.CUBE_ALL.create(ctx.get(), TextureMapping.cube(new Material(texture)), prov.modelOutput);
            prov.getBuilder().parent(GTPM.id("block/cube_2_layer/all"))
                    .texture(TextureSlot.create("bot_all"), new Material(texture))
                    .texture(TextureSlot.create("top_all"), new Material(texture.withSuffix("_bloom")))
                    .build(id.withSuffix(ACTIVE_SUFFIX));
            active(ctx.get(), prov, id);
        };
    }

    public static NonNullBiConsumer<DataGenContext<Block, Block>, RegistrateBlockModelGenerator>
            createCleanroomFilterModel(IFilterType type) {
        return (ctx, prov) -> prov.generateWithTemplate(ctx.get(), ModelTemplates.CUBE_ALL,
                TextureMapping.cube(prov.modBlockTexture("casings/cleanroom/" + type.getSerializedName())));
    }

    public static NonNullBiConsumer<DataGenContext<Block, ActiveBlock>, RegistrateBlockModelGenerator>
            createActiveModel(Identifier model) {
        return (ctx, prov) -> active(ctx.get(), prov, model);
    }

    private static void active(Block block, RegistrateBlockModelGenerator prov, Identifier model) {
        prov.blockStateOutput.accept(MultiVariantGenerator.dispatch(block).with(createBooleanModelDispatch(
                GTBlockStateProperties.ACTIVE, plainVariant(model.withSuffix(ACTIVE_SUFFIX)), plainVariant(model))));
    }

    public static NonNullBiConsumer<DataGenContext<Block, ActiveBlock>, RegistrateBlockModelGenerator>
            createFireboxModel(BoilerFireboxType type) {
        return (ctx, prov) -> {
            var textures = new TextureMapping().put(TextureSlot.SIDE, new Material(type.side()))
                    .put(TextureSlot.BOTTOM, new Material(type.bottom())).put(TextureSlot.TOP, new Material(type.top()));
            var id = ModelTemplates.CUBE_BOTTOM_TOP.create(ctx.get(), textures, prov.modelOutput);
            prov.getBuilder().parent(GTPM.id("block/fire_box_active"))
                    .texture(TextureSlot.SIDE, new Material(type.side()))
                    .texture(TextureSlot.BOTTOM, new Material(type.bottom()))
                    .texture(TextureSlot.TOP, new Material(type.top())).build(id.withSuffix(ACTIVE_SUFFIX));
            active(ctx.get(), prov, id);
        };
    }

    public static void createPipeBlockModel(DataGenContext<Block, ? extends PipeBlock<?, ?, ?>> ctx,
                                            GTBlockstateProvider prov) {
        ctx.get().createPipeModel(prov).initModels();
    }

    public static void registerMaterialFluidModels() {
        var bucket = Optional.of(new Material(Identifier.withDefaultNamespace("item/bucket")));
        var mask = Optional.of(new Material(Identifier.fromNamespaceAndPath("neoforge", "item/mask/bucket_fluid")));
        var textures = new DynamicFluidContainerModel.Textures(bucket, bucket, mask, Optional.empty());
        for (var material : GTRegistries.MATERIALS) {
            var property = material.getProperty(PropertyKey.FLUID);
            if (property == null) continue;
            var storage = property.getStorage();
            for (FluidStorageKey key : FluidStorageKey.allKeys()) {
                var entry = storage.getEntry(key);
                if (entry == null) continue;
                var builder = entry.getBuilder();
                if (builder != null) builder.determineTextures(material, key);
                if (entry.getFluid().get() instanceof GTFluid fluid && fluid.getBucket() instanceof GTBucketItem item) {
                    RuntimeBlockstateProvider.INSTANCE.item(item, new DynamicFluidContainerModel.Unbaked(
                            textures, fluid, fluid.getFluidType().isLighterThanAir(), true, fluid.getFluidType().getLightLevel() > 0));
                }
            }
        }
    }
}
