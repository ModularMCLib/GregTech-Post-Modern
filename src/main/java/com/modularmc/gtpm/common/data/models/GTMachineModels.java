package com.modularmc.gtpm.common.data.models;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.data.chemical.material.Material;
import com.modularmc.gtpm.api.machine.MachineDefinition;
import com.modularmc.gtpm.api.machine.trait.WorkLogic;
import com.modularmc.gtpm.api.multiblock.util.RelativeDirection;
import com.modularmc.gtpm.api.registry.registrate.MachineBuilder;
import com.modularmc.gtpm.api.registry.registrate.provider.GTBlockstateProvider;
import com.modularmc.gtpm.client.model.machine.MachineRenderState;
import com.modularmc.gtpm.client.model.machine.overlays.EnergyIOOverlay;
import com.modularmc.gtpm.client.model.machine.overlays.HPCAOverlay;
import com.modularmc.gtpm.client.model.machine.overlays.WorkableOverlays;
import com.modularmc.gtpm.common.data.GTMaterials;
import com.modularmc.gtpm.common.machine.electric.BatteryBufferMachine;
import com.modularmc.gtpm.common.machine.multiblock.part.DiodePartMachine;
import com.modularmc.gtpm.data.model.builder.MachineModelBuilder;
import com.modularmc.gtpm.data.model.builder.MachinePart;

import com.modularmc.mmclutils.client.model.BlockModelRotation;
import com.modularmc.registrate.providers.DataGenContext;
import com.modularmc.registrate.util.nullness.NonNullBiConsumer;

import net.minecraft.client.data.models.blockstates.ConditionBuilder;
import net.minecraft.client.data.models.blockstates.PropertyValueList;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.level.block.Block;

import com.google.common.collect.ImmutableMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

import static com.modularmc.gtpm.api.machine.property.GTMachineModelProperties.*;
import static com.modularmc.gtpm.client.model.machine.overlays.EnergyIOOverlay.*;
import static com.modularmc.gtpm.common.data.models.GTModels.*;

public class GTMachineModels {

    public static final String OVERLAY_PREFIX = "overlay_";
    public static final String EMISSIVE_SUFFIX = "_emissive";

    // spotless:off
    public static final Identifier BLANK_TEXTURE = GTPM.id("block/void");
    public static final Identifier SIDED_SIDED_OVERLAY_MODEL = GTPM.id("block/machine/template/sided/sided");
    public static final Identifier SIDED_SINGLE_OVERLAY_MODEL = GTPM.id("block/machine/template/sided/single");
    public static final Identifier CUBE_ALL_SIDED_OVERLAY_MODEL = GTPM.id("block/machine/template/cube_all/sided");
    public static final Identifier CUBE_ALL_SINGLE_OVERLAY_MODEL = GTPM.id("block/machine/template/cube_all/single");

    public static final Int2ObjectMap<Identifier> TIERED_HULL_MODELS = Util.make(new Int2ObjectOpenHashMap<>(), map -> {
        for (int tier : GTValues.ALL_TIERS) {
            String vn = GTValues.VN[tier].toLowerCase(Locale.ROOT);
            map.put(tier, GTPM.id("block/casings/voltage/" + vn));
        }
        map.defaultReturnValue(GTPM.id("block/casings/voltage/lv"));
    });
    public static final Identifier LP_STEAM_HULL_MODEL = GTPM.id("block/casings/steam/bricked_bronze");
    public static final Identifier HP_STEAM_HULL_MODEL = GTPM.id("block/casings/steam/bricked_steel");

    public static final Identifier HATCH_PART_MODEL = GTPM.id("block/machine/template/part/hatch_machine");
    public static final Identifier HATCH_PART_COLOR_RING_MODEL = GTPM.id("block/machine/template/part/hatch_machine_color_ring");
    public static final Identifier HATCH_PART_EMISSIVE_MODEL = GTPM.id("block/machine/template/part/hatch_machine_emissive");
    public static final Identifier HATCH_PART_EMISSIVE_COLOR_RING_MODEL = GTPM.id("block/machine/template/part/hatch_machine_emissive_color_ring");
    // spotless:on

    // region generic models

    public static MachineBuilder.ModelInitializer createBasicMachineModel(Identifier baseModel) {
        return (ctx, prov, builder) -> {
            var model = MachinePart.reference(baseModel);
            builder.forAllStatesModels(state -> model);
        };
    }

    public static MachineBuilder.ModelInitializer createBasicReplaceableTextureMachineModel(Identifier baseModel) {
        return (ctx, prov, builder) -> {
            var model = MachinePart.reference(baseModel);
            builder.forAllStatesModels(state -> model);
            builder.addReplaceableTextures("bottom", "top", "side");
        };
    }

    public static MachineBuilder.ModelInitializer createTieredHullMachineModel(Identifier parentModel) {
        return (ctx, prov, builder) -> {
            MachinePart model = MachinePart.inline(parentModel);
            tieredHullTextures(model, builder.getOwner().getTier());

            builder.forAllStatesModels(state -> model);
        };
    }

    public static MachineBuilder.ModelInitializer createOverlayTieredHullMachineModel(Identifier overlayModel) {
        return (ctx, prov, builder) -> {
            MachinePart model = MachinePart.inline(overlayModel);
            tieredHullTextures(model, builder.getOwner().getTier());
            builder.forAllStatesModels(state -> model);

            builder.addReplaceableTextures("bottom", "top", "side");
        };
    }

    public static MachineBuilder.ModelInitializer createOverlayCasingMachineModel(Identifier baseCasingTexture,
                                                                                  Identifier overlayModel) {
        return (ctx, prov, builder) -> {
            MachinePart model = MachinePart.inline(overlayModel);
            model.texture("all", baseCasingTexture);

            builder.forAllStatesModels(state -> model);
            builder.addReplaceableTextures("all");
        };
    }

    public static MachineBuilder.ModelInitializer createColorOverlayTieredHullMachineModel(Identifier overlay,
                                                                                           @Nullable Identifier pipeOverlay,
                                                                                           @Nullable Identifier emissiveOverlay) {
        return (ctx, prov, builder) -> {
            builder.forAllStatesModels(state -> {
                MachinePart model = colorOverlayHullModel(overlay, pipeOverlay, emissiveOverlay, state);
                return tieredHullTextures(model, builder.getOwner().getTier());
            });

            builder.addReplaceableTextures("bottom", "top", "side");
        };
    }

    public static MachineBuilder.ModelInitializer createSingleOverlayTieredHullMachineModel(Identifier overlayTexture,
                                                                                            Identifier emissiveOverlayTexture) {
        return (ctx, prov, builder) -> {
            MachinePart model = MachinePart.inline(SIDED_SINGLE_OVERLAY_MODEL)
                    .texture("overlay", overlayTexture)
                    .texture("overlay_emissive", emissiveOverlayTexture);
            tieredHullTextures(model, builder.getOwner().getTier());
            builder.forAllStatesModels(state -> model);

            builder.addReplaceableTextures("bottom", "top", "side");
        };
    }

    public static MachineBuilder.ModelInitializer createWorkableTieredHullMachineModel(Identifier overlayDir) {
        return (ctx, prov, builder) -> {
            WorkableOverlays overlays = WorkableOverlays.get(overlayDir, prov);

            builder.forAllStates(state -> {
                WorkLogic.Status status = state.getValue(RECIPE_LOGIC_STATUS);

                MachinePart model = MachinePart.inline(TIERED_HULL_MODELS.get(builder.getOwner().getTier()));
                return addWorkableOverlays(overlays, status, model);
            });
        };
    }

    public static MachineBuilder.ModelInitializer createOverlaySteamHullMachineModel(Identifier overlayModel) {
        return (ctx, prov, builder) -> {
            builder.forAllStatesModels(state -> {
                boolean steel = state.getOptionalValue(IS_STEEL_MACHINE).orElse(false);

                MachinePart model = MachinePart.inline(overlayModel);
                steamCasingTextures(model, steel);
                return model;
            });

            builder.addReplaceableTextures("bottom", "top", "side");
        };
    }

    public static MachineBuilder.ModelInitializer createColorOverlaySteamHullMachineModel(Identifier overlay,
                                                                                          @Nullable Identifier pipeOverlay,
                                                                                          @Nullable Identifier emissiveOverlay) {
        return (ctx, prov, builder) -> {
            builder.forAllStatesModels(state -> {
                MachinePart model = colorOverlayHullModel(overlay, pipeOverlay, emissiveOverlay, state);
                steamCasingTextures(model, state.getOptionalValue(IS_STEEL_MACHINE).orElse(false));
                return model;
            });

            builder.addReplaceableTextures("bottom", "top", "side");
        };
    }

    public static final Identifier VENT_OVERLAY = GTPM.id("block/overlay/machine/overlay_steam_vent");

    // spotless:off
    public static MachineBuilder.ModelInitializer createWorkableSteamHullMachineModel(boolean highPressure, Identifier overlayDir) {
        return (ctx, prov, builder) -> {
            WorkableOverlays overlays = WorkableOverlays.get(overlayDir, prov);
            Identifier parent = highPressure ? HP_STEAM_HULL_MODEL : LP_STEAM_HULL_MODEL;

            makeWorkableOverlayPart(builder, parent, overlays, WorkLogic.Status.IDLE);
            makeWorkableOverlayPart(builder, parent, overlays, WorkLogic.Status.WORKING);
            makeWorkableOverlayPart(builder, parent, overlays, WorkLogic.Status.WAITING);
            makeWorkableOverlayPart(builder, parent, overlays, WorkLogic.Status.SUSPEND);

            if (!builder.getOwner().defaultRenderState().hasProperty(VENT_DIRECTION)) {
                return;
            }

            for (RelativeDirection relative : RelativeDirection.VALUES) {
                Direction dir = relative.global;
                builder.part(new ConditionBuilder().term(VENT_DIRECTION, relative).build(),
                        MachinePart.reference(BlockModelRotation.get(dir, Direction.NORTH).rotate(new Variant(VENT_OVERLAY))));
            }
        };
    }
    // spotless:on

    private static void makeWorkableOverlayPart(MachineModelBuilder builder, Identifier parentModel,
                                                WorkableOverlays overlays, WorkLogic.Status status) {
        MachinePart model = MachinePart.inline(parentModel);
        addWorkableOverlays(overlays, status, model);
        builder.part(new ConditionBuilder().term(RECIPE_LOGIC_STATUS, status).build(), model);
    }

    public static MachineBuilder.ModelInitializer createWorkableCasingMachineModel(Identifier baseCasingTexture,
                                                                                   Identifier overlayDir) {
        return (ctx, prov, builder) -> {
            WorkableOverlays overlays = WorkableOverlays.get(overlayDir, prov);

            builder.forAllStates(state -> {
                WorkLogic.Status status = state.getValue(RECIPE_LOGIC_STATUS);

                MachinePart model = MachinePart.inline(CUBE_ALL_SIDED_OVERLAY_MODEL)
                        .texture("all", baseCasingTexture);
                return addWorkableOverlays(overlays, status, model);
            });
            builder.addTextureOverride("all", baseCasingTexture);
        };
    }

    // spotless:off
    public static MachineBuilder.ModelInitializer createSidedOverlayCasingMachineModel(Identifier baseCasingTexture,
                                                                                       Identifier overlayModel) {
        return (ctx, prov, builder) -> {
            MachinePart model = MachinePart.inline(overlayModel);
            casingTextures(model, baseCasingTexture);
            builder.forAllStatesModels(state -> model);

            builder.addReplaceableTextures("bottom", "top", "side");
        };
    }

    public static MachineBuilder.ModelInitializer createSidedWorkableCasingMachineModel(Identifier baseCasingTexture,
                                                                                        Identifier overlayDir) {
        return (ctx, prov, builder) -> {
            WorkableOverlays overlays = WorkableOverlays.get(overlayDir, prov);

            builder.forAllStates(state -> {
                WorkLogic.Status status = state.getValue(RECIPE_LOGIC_STATUS);

                MachinePart model = MachinePart.inline(SIDED_SIDED_OVERLAY_MODEL);
                casingTextures(model, baseCasingTexture);
                return addWorkableOverlays(overlays, status, model);
            });

            var texturePath = baseCasingTexture;
            if (!texturePath.getPath().endsWith("/")) {
                texturePath = texturePath.withSuffix("/");
            }
            builder.addTextureOverride("bottom", texturePath.withSuffix("bottom"));
            builder.addTextureOverride("top", texturePath.withSuffix("top"));
            builder.addTextureOverride("side", texturePath.withSuffix("side"));
        };
    }

    // endregion

    // region per-machine models

    public static final String OVERLAY_FLUID_HATCH_INPUT = "overlay_fluid_hatch_input";
    public static final String OVERLAY_FLUID_HATCH_OUTPUT = "overlay_fluid_hatch_output";
    public static final String OVERLAY_ITEM_HATCH_INPUT = "overlay_item_hatch_input";
    public static final String OVERLAY_ITEM_HATCH_OUTPUT = "overlay_item_hatch_output";

    // @deprecated use {@link #OVERLAY_FLUID_HATCH_INPUT} or {@link #OVERLAY_FLUID_HATCH_OUTPUT} instead.
    @Deprecated
    public static final String OVERLAY_FLUID_HATCH_TEX = "overlay_fluid_hatch";
    // @deprecated use {@link #OVERLAY_FLUID_HATCH_INPUT} or {@link #OVERLAY_FLUID_HATCH_OUTPUT} instead.
    @Deprecated
    public static final String OVERLAY_FLUID_HATCH_HALF_PX_TEX = "overlay_fluid_hatch_half_px_out";
    // @deprecated use {@link #OVERLAY_ITEM_HATCH_INPUT} or {@link #OVERLAY_ITEM_HATCH_OUTPUT} instead.
    @Deprecated
    public static final String OVERLAY_ITEM_HATCH = "overlay_item_hatch";

    public static final Identifier GENERATOR_MODEL = GTPM.id("block/machine/template/generator_machine");

    public static MachineBuilder.ModelInitializer createSimpleGeneratorModel(Identifier overlayDir) {
        return (ctx, prov, builder) -> {
            WorkableOverlays overlays = WorkableOverlays.get(overlayDir, prov);

            builder.forAllStatesModels(state -> {
                WorkLogic.Status status = state.getValue(RECIPE_LOGIC_STATUS);

                MachinePart model = MachinePart.inline(GENERATOR_MODEL);
                tieredHullTextures(model, builder.getOwner().getTier());
                addWorkableOverlays(overlays, status, model);

                return model;
            });
        };
    }

    public static MachineBuilder.ModelInitializer createBatteryBufferModel(int inventorySize) {
        return (ctx, prov, builder) -> {
            var overlay = OUT_OVERLAYS_FOR_AMP.get(inventorySize);

            MachinePart model = MachinePart.inline(TRANSFORMER_LIKE)
                    .texture("overlay_in_io", overlay.getIoPart())
                    .texture("overlay_in_tinted", overlay.getTintedPart())
                    .texture("overlay_out_io", BLANK_TEXTURE);
            tieredHullTextures(model, builder.getOwner().getTier());

            builder.forAllStatesModels(state -> model);
        };
    }

    // spotless:off
    public static final Identifier CHARGER_IDLE = GTPM.id("block/machines/charger/overlay_charger_idle");
    public static final Identifier CHARGER_RUNNING = GTPM.id("block/machines/charger/overlay_charger_running");
    public static final Identifier CHARGER_RUNNING_EMISSIVE = GTPM.id("block/machines/charger/overlay_charger_running_emissive");
    public static final Identifier CHARGER_FINISHED = GTPM.id("block/machines/charger/overlay_charger_finished");
    public static final Identifier CHARGER_FINISHED_EMISSIVE = GTPM.id("block/machines/charger/overlay_charger_finished_emissive");
    
    public static MachineBuilder.ModelInitializer createChargerModel() {
        return (ctx, prov, builder) -> {
            builder.forAllStatesModels(renderState -> {
                BatteryBufferMachine.State state = renderState.getValue(CHARGER_STATE);

                MachinePart model = MachinePart.inline(SIDED_SIDED_OVERLAY_MODEL);
                tieredHullTextures(model, builder.getOwner().getTier());

                switch (state) {
                    case IDLE -> {
                        model.texture("overlay_front", CHARGER_IDLE);
                    }
                    case RUNNING -> {
                        model.texture("overlay_front", CHARGER_RUNNING);
                        model.texture("overlay_front_emissive", CHARGER_RUNNING_EMISSIVE);
                    }
                    case FINISHED -> {
                        model.texture("overlay_front", CHARGER_FINISHED);
                        model.texture("overlay_front_emissive", CHARGER_FINISHED_EMISSIVE);
                    }
                }
                return model;
            });
        };
    }
    // spotless:on

    public static final Identifier TRANSFORMER_LIKE = GTPM.id("block/machine/template/transformer_like_machine");

    public static final Identifier CONVERTER_FE_IN = GTPM.id("block/overlay/converter/converter_native_in");
    public static final Identifier CONVERTER_FE_OUT = GTPM.id("block/overlay/converter/converter_native_out");

    public static final Identifier CONVERTER_FE_IN_EMISSIVE = GTPM
            .id("block/overlay/converter/converter_native_in_emissive");
    public static final Identifier CONVERTER_FE_OUT_EMISSIVE = GTPM
            .id("block/overlay/converter/converter_native_out_emissive");

    public static MachineBuilder.ModelInitializer createConverterModel(int amperage) {
        return (ctx, prov, builder) -> {
            final EnergyIOOverlay energyIn = IN_OVERLAYS_FOR_AMP.get(amperage);
            final EnergyIOOverlay energyOut = OUT_OVERLAYS_FOR_AMP.get(amperage);

            MachinePart euToFeModel = MachinePart.inline(TRANSFORMER_LIKE)
                    .texture("overlay_in_io", energyIn.getIoPart())
                    .texture("overlay_in_tinted", energyIn.getTintedPart())
                    .texture("overlay_in_io_emissive", energyIn.getIoPartEmissive())
                    .texture("overlay_out_io_emissive", CONVERTER_FE_OUT_EMISSIVE)
                    .texture("overlay_out_io", CONVERTER_FE_OUT);
            tieredHullTextures(euToFeModel, builder.getOwner().getTier());

            MachinePart feToEuModel = MachinePart.inline(TRANSFORMER_LIKE)
                    .texture("overlay_in_io", energyOut.getIoPart())
                    .texture("overlay_in_tinted", energyOut.getTintedPart())
                    .texture("overlay_in_io_emissive", energyOut.getIoPartEmissive())
                    .texture("overlay_out_io_emissive", CONVERTER_FE_IN_EMISSIVE)
                    .texture("overlay_out_io", CONVERTER_FE_IN);
            tieredHullTextures(feToEuModel, builder.getOwner().getTier());

            builder.variant(PropertyValueList.of(IS_FE_TO_EU.value(false)), euToFeModel);
            builder.variant(PropertyValueList.of(IS_FE_TO_EU.value(true)), feToEuModel);
        };
    }

    public static MachineBuilder.ModelInitializer createCrateModel(boolean wooden) {
        return (ctx, prov, builder) -> {
            String modelPath = "block/machine/template/crate/" + (wooden ? "wooden" : "metal") + "_crate";
            MachinePart baseModel = MachinePart.reference(GTPM.id(modelPath));
            MachinePart tapedModel = MachinePart.reference(GTPM.id(modelPath + "_taped"));

            builder.forAllStatesModels(state -> {
                if (state.getOptionalValue(IS_TAPED).orElse(false)) {
                    return tapedModel;
                } else {
                    return baseModel;
                }
            });
        };
    }

    public static MachineBuilder.ModelInitializer createDiodeModel() {
        return (ctx, prov, builder) -> {
            builder.forAllStatesModels(renderState -> {
                DiodePartMachine.AmpMode mode = renderState.getValue(DIODE_AMP_MODE);
                final EnergyIOOverlay energyIn = IN_OVERLAYS_FOR_AMP.get(mode.getAmpValue());
                final EnergyIOOverlay energyOut = OUT_OVERLAYS_FOR_AMP.get(mode.getAmpValue());

                MachinePart model = MachinePart.inline(TRANSFORMER_LIKE)
                        .texture("overlay_in_io_emissive", energyIn.getIoPartEmissive())
                        .texture("overlay_in_io", energyIn.getIoPart())
                        .texture("overlay_in_tinted", energyIn.getTintedPart())
                        .texture("overlay_out_io_emissive", energyOut.getIoPartEmissive())
                        .texture("overlay_out_io", energyOut.getIoPart())
                        .texture("overlay_out_tinted", energyOut.getTintedPart());
                tieredHullTextures(model, builder.getOwner().getTier());
                return model;
            });

            builder.addReplaceableTextures("bottom", "top", "side");
        };
    }

    public static MachineBuilder.ModelInitializer createTransformerModel(int baseAmp) {
        return (ctx, prov, builder) -> {
            builder.forAllStatesModels(renderState -> {
                boolean transformUp = renderState.getValue(IS_TRANSFORM_UP);
                EnergyIOOverlay frontFace = (transformUp ? OUT_OVERLAYS_FOR_AMP : IN_OVERLAYS_FOR_AMP)
                        .get(baseAmp);
                EnergyIOOverlay otherFace = (transformUp ? IN_OVERLAYS_FOR_AMP : OUT_OVERLAYS_FOR_AMP)
                        .get(baseAmp * 4);

                MachinePart model = MachinePart.inline(TRANSFORMER_LIKE)
                        .texture("overlay_in_io", frontFace.getIoPart())
                        .texture("overlay_in_io_emissive", frontFace.getIoPartEmissive())
                        .texture("overlay_in_tinted", frontFace.getTintedPart())
                        .texture("overlay_out_io", otherFace.getIoPart())
                        .texture("overlay_out_io_emissive", otherFace.getIoPartEmissive())
                        .texture("overlay_out_tinted", otherFace.getTintedPart());
                tieredHullTextures(model, builder.getOwner().getTier());
                return model;
            });
        };
    }

    // spotless:off
    public static final Identifier ROTOR_HOLDER_BLOCK = GTPM.id("block/machine/template/rotor_holder/block");
    public static final Identifier ROTOR_HOLDER_OVERLAY = GTPM.id("block/machine/template/rotor_holder/overlay");
    public static final Identifier ROTOR_HOLDER_ROTOR_IDLE = GTPM.id("block/machine/template/rotor_holder/rotor_idle");
    public static final Identifier ROTOR_HOLDER_ROTOR_SPINNING = GTPM.id("block/machine/template/rotor_holder/rotor_spinning");
    // spotless:on

    public static MachineBuilder.ModelInitializer createRotorHolderModel() {
        return (ctx, prov, builder) -> {
            var blockModel = MachinePart.inline(ROTOR_HOLDER_BLOCK);
            tieredHullTextures(blockModel, builder.getOwner().getTier());

            builder.part(null, blockModel);
            builder.part(new ConditionBuilder().term(IS_FORMED, true).build(), MachinePart.reference(ROTOR_HOLDER_OVERLAY));

            makeRotorHolderState(builder, ROTOR_HOLDER_ROTOR_IDLE, false, false);
            makeRotorHolderState(builder, ROTOR_HOLDER_ROTOR_IDLE.withSuffix(EMISSIVE_SUFFIX), false, true);
            makeRotorHolderState(builder, ROTOR_HOLDER_ROTOR_SPINNING, true, false);
            makeRotorHolderState(builder, ROTOR_HOLDER_ROTOR_SPINNING.withSuffix(EMISSIVE_SUFFIX), true, true);

            builder.addReplaceableTextures("bottom", "top", "side");
        };
    }

    private static void makeRotorHolderState(MachineModelBuilder builder,
                                             Identifier model,
                                             boolean spinning, boolean emissive) {
        builder.variant(PropertyValueList.of(IS_FORMED.value(true), HAS_ROTOR.value(true),
                IS_ROTOR_SPINNING.value(spinning), IS_EMISSIVE_ROTOR.value(emissive)), MachinePart.reference(model));
    }

    public static final ImmutableMap<Material, Identifier> MATERIALS_TO_CASING_TEXTURES = Util.make(() -> {
        ImmutableMap.Builder<Material, Identifier> builder = ImmutableMap.builder();
        builder.put(GTMaterials.Bronze, GTPM.id("block/casings/solid/machine_casing_bronze_plated_bricks"));
        builder.put(GTMaterials.Invar, GTPM.id("block/casings/solid/machine_casing_heatproof"));
        builder.put(GTMaterials.Aluminium, GTPM.id("block/casings/solid/machine_casing_frost_proof"));
        builder.put(GTMaterials.Steel, GTPM.id("block/casings/solid/machine_casing_solid_steel"));
        builder.put(GTMaterials.StainlessSteel, GTPM.id("block/casings/solid/machine_casing_clean_stainless_steel"));
        builder.put(GTMaterials.Titanium, GTPM.id("block/casings/solid/machine_casing_stable_titanium"));
        builder.put(GTMaterials.TungstenSteel, GTPM.id("block/casings/solid/machine_casing_robust_tungstensteel"));
        builder.put(GTMaterials.Polytetrafluoroethylene, GTPM.id("block/casings/solid/machine_casing_inert_ptfe"));
        builder.put(GTMaterials.HSSE, GTPM.id("block/casings/solid/machine_casing_sturdy_hsse"));

        return builder.build();
    });

    // spotless:off
    public static MachineBuilder.ModelInitializer createWorldAcceleratorModel(Identifier beModeModelPath, Identifier rtModeModelPath) {
        return (ctx, prov, builder) -> {
            WorkableOverlays rtOverlays = WorkableOverlays.get(rtModeModelPath, prov);
            WorkableOverlays beOverlays = WorkableOverlays.get(beModeModelPath, prov);

            builder.forAllStates(state -> {
                boolean rtMode = state.getValue(IS_RANDOM_TICK_MODE);
                WorkableOverlays overlays = rtMode ? rtOverlays : beOverlays;

                boolean active = state.getValue(IS_ACTIVE);
                boolean workingEnabled = state.getValue(IS_WORKING_ENABLED);
                WorkLogic.Status status = active ?
                        workingEnabled ?
                                WorkLogic.Status.WORKING :
                                WorkLogic.Status.SUSPEND :
                        WorkLogic.Status.IDLE;

                MachinePart model = MachinePart.inline(SIDED_SIDED_OVERLAY_MODEL);
                tieredHullTextures(model, builder.getOwner().getTier());

                return addWorkableOverlays(overlays, status, model);
            });
        };
    }

    public static final Identifier MAINTENANCE_TAPED_OVERLAY = GTPM.id("block/overlay/machine/overlay_maintenance_taped");
    // spotless:on

    public static MachineBuilder.ModelInitializer createMaintenanceModel(Identifier overlayModel) {
        return (ctx, prov, builder) -> {
            builder.forAllStatesModels(state -> {
                var baseModel = MachinePart.inline(overlayModel);
                tieredHullTextures(baseModel, builder.getOwner().getTier());

                if (state.getValue(IS_TAPED)) {
                    baseModel.texture("overlay_2", MAINTENANCE_TAPED_OVERLAY);
                }
                return baseModel;
            });

            builder.addReplaceableTextures("bottom", "top", "side");
        };
    }

    // spotless:off
    public static final Identifier HPCA_PART_MODEL = GTPM.id("block/machine/template/part/hpca_part_machine");
    public static final Identifier COMPUTER_CASING_TEXTURE = GTPM.id("block/casings/hpca/computer_casing/");
    public static final Identifier ADVANCED_COMPUTER_CASING_TEXTURE = GTPM.id("block/casings/hpca/advanced_computer_casing/");

    public static MachineBuilder.ModelInitializer createHPCAPartModel(boolean advanced,
                                                                      Identifier normalTexture,
                                                                      Identifier damagedTexture) {
        return (ctx, prov, builder) -> {
            Identifier textures = advanced ? ADVANCED_COMPUTER_CASING_TEXTURE : COMPUTER_CASING_TEXTURE;
            HPCAOverlay overlay = HPCAOverlay.get(normalTexture, damagedTexture, prov);

            var baseId = ctx.getId().withPrefix("block/").withSuffix("_base");
            var baseModel = MachinePart.inline(HPCA_PART_MODEL);
            casingTexture(baseModel, "bottom", textures);
            casingTexture(baseModel, "top", textures);
            casingTexture(baseModel, "front", textures);
            casingTexture(baseModel, "back", textures);
            casingTexture(baseModel, "side", textures);
            baseModel.generate(baseId, prov.modelOutput());

            builder.forAllStatesModels(state -> {
                boolean damaged = state.getValue(IS_HPCA_PART_DAMAGED);
                boolean active = state.getValue(IS_ACTIVE);

                return MachinePart.inline(baseId)
                        .texture("overlay", overlay.getTexture(active, damaged))
                        .texture("overlay_emissive", overlay.getEmissiveTexture(active, damaged));
            });
        };
    }

    public static final Identifier OVERLAY_SCREEN_TEXTURE = GTPM.id("block/overlay/machine/overlay_screen");
    public static final Identifier OVERLAY_QTANK_EMISSIVE_TEXTURE = GTPM.id("block/overlay/machine/overlay_qtank_emissive");

    public static MachineBuilder.ModelInitializer createFisherModel() {
        return (ctx, prov, builder) -> {
            MachinePart model = MachinePart.inline(GTPM.id("block/overlay/2_layer/top_emissive"))
                    .texture("overlay", OVERLAY_SCREEN_TEXTURE)
                    .texture("overlay_emissive", OVERLAY_QTANK_EMISSIVE_TEXTURE);
            tieredHullTextures(model, builder.getOwner().getTier());

            builder.forAllStatesModels(state -> model);
        };
    }

    public static MachineBuilder.ModelInitializer createItemCollectorModel(Identifier overlayDir) {
        return (ctx, prov, builder) -> {
            WorkableOverlays overlays = WorkableOverlays.get(overlayDir, prov);

            builder.forAllStates(state -> {
                boolean active = state.getValue(IS_ACTIVE);
                boolean workingEnabled = state.getValue(IS_WORKING_ENABLED);
                WorkLogic.Status status = active ?
                                            workingEnabled ?
                                            WorkLogic.Status.WORKING :
                                            WorkLogic.Status.SUSPEND :
                                            WorkLogic.Status.IDLE;

                MachinePart model = MachinePart.inline(SIDED_SIDED_OVERLAY_MODEL);
                tieredHullTextures(model, builder.getOwner().getTier());

                return addWorkableOverlays(overlays, status, model);
            });
        };
    }

    // endregion

    // region helper functions

    public static NonNullBiConsumer<DataGenContext<Block, ? extends Block>, GTBlockstateProvider>
            createMachineModel(MachineDefinition definition, MachineBuilder.ModelInitializer modelInitializer) {
        return (ctx, prov) -> {
            Identifier model = ctx.getId().withPrefix("block/machine/");
            var builder = new MachineModelBuilder(definition);
            modelInitializer.configureModel(ctx, prov, builder);
            prov.modelOutput().accept(model, builder::toJson);
            prov.machine(ctx.getEntry(), definition, model);
        };
    }
    // spotless:on

    public static MachinePart[] addWorkableOverlays(WorkableOverlays overlays, WorkLogic.Status status,
                                                    MachinePart model) {
        for (var entry : overlays.getTextures().entrySet()) {
            var face = entry.getKey();
            var textures = entry.getValue();

            Identifier overlay = textures.getTexture(status);
            Identifier overlayEmissive = textures.getEmissiveTexture(status);

            if (!BLANK_TEXTURE.equals(overlay)) {
                model.texture(OVERLAY_PREFIX + face.getName(), overlay);
            }
            if (!BLANK_TEXTURE.equals(overlayEmissive)) {
                model.texture(OVERLAY_PREFIX + face.getName() + EMISSIVE_SUFFIX, overlayEmissive);
            }
        }
        return new MachinePart[] { model };
    }

    public static MachinePart colorOverlayHullModel(Identifier overlay,
                                                    @Nullable Identifier pipeOverlay,
                                                    @Nullable Identifier emissiveOverlay,
                                                    MachineRenderState state) {
        Identifier parent;
        if (state.getOptionalValue(IS_PAINTED).orElse(false)) {
            parent = emissiveOverlay != null ? HATCH_PART_EMISSIVE_COLOR_RING_MODEL : HATCH_PART_COLOR_RING_MODEL;
        } else {
            parent = emissiveOverlay != null ? HATCH_PART_EMISSIVE_MODEL : HATCH_PART_MODEL;
        }
        MachinePart model = MachinePart.inline(parent)
                .texture("overlay", overlay);
        if (emissiveOverlay != null) {
            model.texture("overlay_emissive", emissiveOverlay);
        }
        if (pipeOverlay != null) {
            model.texture("overlay_pipe", pipeOverlay);
        }
        return model;
    }

    public static Identifier getTieredHullTexture(int tier) {
        return GTPM.id("block/casings/voltage/%s/".formatted(GTValues.VN[tier].toLowerCase(Locale.ROOT)));
    }

    public static MachinePart tieredHullTextures(MachinePart model, int tier) {
        return casingTextures(model, getTieredHullTexture(tier));
    }

    public static Identifier getSteamCasingTexture(boolean steel) {
        return GTPM.id("block/casings/steam/%s/".formatted(steel ? "steel" : "bronze"));
    }

    public static MachinePart steamCasingTextures(MachinePart model, boolean steel) {
        return casingTextures(model, getSteamCasingTexture(steel));
    }

    public static void casingTexture(MachinePart model, String key, Identifier texturePath) {
        model.texture(key, texturePath.withSuffix(key));
    }

    public static MachinePart casingTextures(MachinePart model, Identifier texturePath) {
        if (!texturePath.getPath().endsWith("/")) {
            texturePath = texturePath.withSuffix("/");
        }
        casingTexture(model, "bottom", texturePath);
        casingTexture(model, "top", texturePath);
        casingTexture(model, "side", texturePath);
        return model;
    }

    // endregion
}
