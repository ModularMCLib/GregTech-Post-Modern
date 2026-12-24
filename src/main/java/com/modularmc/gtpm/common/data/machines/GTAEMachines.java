package com.modularmc.gtpm.common.data.machines;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.data.RotationState;
import com.modularmc.gtpm.api.machine.MachineDefinition;
import com.modularmc.gtpm.api.machine.multiblock.PartAbility;
import com.modularmc.gtpm.api.machine.property.GTMachineModelProperties;
import com.modularmc.gtpm.api.sync_system.FieldCodecs;
import com.modularmc.gtpm.common.data.machines.tooltip.AEPartTooltips;
import com.modularmc.gtpm.common.data.models.GTMachineModels;
import com.modularmc.gtpm.integration.ae2.machine.*;

import com.modularmc.registrate.localization.MinecraftLocale;

import appeng.api.stacks.AEKey;

import static com.modularmc.gtpm.api.GTValues.*;
import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;

@SuppressWarnings("unused")
public class GTAEMachines {

    public final static MachineDefinition ITEM_IMPORT_BUS_ME = REGISTRATE
            .machine("me_input_bus", MEInputBusPartMachine::new)
            .localization(text -> text
                    .source("ME Input Bus")
                    .translation(MinecraftLocale.ZH_CN, "ME输入总线"))
            .tier(EV)
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.IMPORT_ITEMS)
            .colorOverlayTieredHullModel(GTPM.id("block/overlay/appeng/me_input_bus"))
            .tips(AEPartTooltips.ITEM_INPUT)
            .register();

    public final static MachineDefinition STOCKING_IMPORT_BUS_ME = REGISTRATE
            .machine("me_stocking_input_bus", MEStockingBusPartMachine::new)
            .localization(text -> text
                    .source("ME Stocking Input Bus")
                    .translation(MinecraftLocale.ZH_CN, "ME库存输入总线"))
            .tier(LuV)
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.IMPORT_ITEMS)
            .colorOverlayTieredHullModel(GTPM.id("block/overlay/appeng/me_input_bus"))
            .tips(AEPartTooltips.STOCKING_ITEMS)
            .register();

    public final static MachineDefinition ITEM_EXPORT_BUS_ME = REGISTRATE
            .machine("me_output_bus", MEOutputBusPartMachine::new)
            .localization(text -> text
                    .source("ME Output Bus")
                    .translation(MinecraftLocale.ZH_CN, "ME输出总线"))
            .tier(EV)
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.EXPORT_ITEMS)
            .colorOverlayTieredHullModel(GTPM.id("block/overlay/appeng/me_output_bus"))
            .tips(AEPartTooltips.ITEM_OUTPUT)
            .register();

    public final static MachineDefinition FLUID_IMPORT_HATCH_ME = REGISTRATE
            .machine("me_input_hatch", MEInputHatchPartMachine::new)
            .localization(text -> text
                    .source("ME Input Hatch")
                    .translation(MinecraftLocale.ZH_CN, "ME输入仓"))
            .tier(EV)
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.IMPORT_FLUIDS)
            .colorOverlayTieredHullModel(GTPM.id("block/overlay/appeng/me_input_hatch"))
            .tips(AEPartTooltips.FLUID_INPUT)
            .register();

    public final static MachineDefinition STOCKING_IMPORT_HATCH_ME = REGISTRATE
            .machine("me_stocking_input_hatch", MEStockingHatchPartMachine::new)
            .localization(text -> text
                    .source("ME Stocking Input Hatch")
                    .translation(MinecraftLocale.ZH_CN, "ME库存输入仓"))
            .tier(LuV)
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.IMPORT_FLUIDS)
            .colorOverlayTieredHullModel(GTPM.id("block/overlay/appeng/me_input_hatch"))
            .tips(AEPartTooltips.STOCKING_FLUIDS)
            .register();

    public final static MachineDefinition FLUID_EXPORT_HATCH_ME = REGISTRATE
            .machine("me_output_hatch", MEOutputHatchPartMachine::new)
            .localization(text -> text
                    .source("ME Output Hatch")
                    .translation(MinecraftLocale.ZH_CN, "ME输出仓"))
            .tier(EV)
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.EXPORT_FLUIDS)
            .colorOverlayTieredHullModel(GTPM.id("block/overlay/appeng/me_output_hatch"))
            .tips(AEPartTooltips.FLUID_OUTPUT)
            .register();
    public static final MachineDefinition ME_REQUEST_INPUT_BUS = REGISTRATE
            .machine("me_request_input_bus", info -> new MEInputBusPartMachine(info, true))
            .tier(LuV)
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.IMPORT_ITEMS)
            .colorOverlayTieredHullModel(GTPM.id("block/overlay/appeng/me_input_bus"))
            .localization(text -> text.source("ME Request Input Bus")
                    .translation(MinecraftLocale.ZH_CN, "ME可请求输入总线"))
            .register();

    public static final MachineDefinition ME_REQUEST_INPUT_HATCH = REGISTRATE
            .machine("me_request_input_hatch", info -> new MEInputHatchPartMachine(info, true))
            .tier(LuV)
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.IMPORT_FLUIDS)
            .colorOverlayTieredHullModel(GTPM.id("block/overlay/appeng/me_input_hatch"))
            .localization(text -> text.source("ME Request Input Hatch")
                    .translation(MinecraftLocale.ZH_CN, "ME可请求输入仓"))
            .register();

    public static final MachineDefinition ME_TAG_INPUT_BUS = REGISTRATE
            .machine("me_tag_input_bus", info -> new MEBufferedTagInputPartMachine(info, false))
            .tier(EV)
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.IMPORT_ITEMS)
            .colorOverlayTieredHullModel(GTPM.id("block/overlay/appeng/me_input_bus"))
            .localization(text -> text.source("ME Tag Filter Input Bus")
                    .translation(MinecraftLocale.ZH_CN, "ME标签过滤输入总线"))
            .register();

    public static final MachineDefinition ME_TAG_INPUT_HATCH = REGISTRATE
            .machine("me_tag_input_hatch", info -> new MEBufferedTagInputPartMachine(info, true))
            .tier(EV)
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.IMPORT_FLUIDS)
            .colorOverlayTieredHullModel(GTPM.id("block/overlay/appeng/me_input_hatch"))
            .localization(text -> text.source("ME Tag Filter Input Hatch")
                    .translation(MinecraftLocale.ZH_CN, "ME标签过滤输入仓"))
            .register();

    public static final MachineDefinition ME_TAG_STOCKING_INPUT_BUS = REGISTRATE
            .machine("me_tag_stocking_input_bus", info -> new MEStockingTagInputPartMachine(info, false))
            .tier(LuV)
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.IMPORT_ITEMS)
            .colorOverlayTieredHullModel(GTPM.id("block/overlay/appeng/me_input_bus"))
            .localization(text -> text.source("ME Tag Stocking Input Bus")
                    .translation(MinecraftLocale.ZH_CN, "ME标签过滤库存输入总线"))
            .register();

    public static final MachineDefinition ME_TAG_STOCKING_INPUT_HATCH = REGISTRATE
            .machine("me_tag_stocking_input_hatch", info -> new MEStockingTagInputPartMachine(info, true))
            .tier(LuV)
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.IMPORT_FLUIDS)
            .colorOverlayTieredHullModel(GTPM.id("block/overlay/appeng/me_input_hatch"))
            .localization(text -> text.source("ME Tag Stocking Input Hatch")
                    .translation(MinecraftLocale.ZH_CN, "ME标签过滤库存输入仓"))
            .register();

    public static final MachineDefinition ME_OUTPUT_ASSEMBLY = REGISTRATE
            .machine("me_output_assembly", MEOutputAssemblyPartMachine::new)
            .localization(text -> text.source("ME Output Assembly").translation(MinecraftLocale.ZH_CN, "ME输出总成"))
            .tier(LuV)
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.EXPORT_ITEMS, PartAbility.EXPORT_FLUIDS)
            .modelProperty(GTMachineModelProperties.IS_FORMED, false)
            .model((context, provider, builder) -> {
                var model = provider.models().nested()
                        .parent(provider.models().getExistingFile(GTPM.id("block/overlay/front_emissive_color_ring")))
                        .texture("overlay_emissive", GTPM.id("block/overlay/appeng/me_output_bus"));
                GTMachineModels.tieredHullTextures(model, builder.getOwner().getTier());
                builder.forAllStatesModels(state -> model);
                builder.addReplaceableTextures("bottom", "top", "side");
            })
            .register();

    public static final MachineDefinition ME_PATTERN_BUFFER = REGISTRATE
            .machine("me_pattern_buffer", MEPatternBufferPartMachine::new)
            .tier(LuV)
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.IMPORT_ITEMS, PartAbility.IMPORT_FLUIDS)
            .rotationState(RotationState.ALL)
            .colorOverlayTieredHullModel(GTPM.id("block/overlay/appeng/me_buffer_hatch"))
            .localization(text -> text
                    .source("ME Pattern Buffer")
                    .translation(MinecraftLocale.ZH_CN, "ME样板总成"))
            .tips(AEPartTooltips.PATTERN_BUFFER)
            .register();
    public static final MachineDefinition ME_SIMPLE_PATTERN_BUFFER = REGISTRATE
            .machine("me_simple_pattern_buffer", info -> new MEPatternBufferPartMachine(info, 9, false))
            .tier(MV)
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.IMPORT_ITEMS, PartAbility.IMPORT_FLUIDS)
            .colorOverlayTieredHullModel(GTPM.id("block/overlay/appeng/me_buffer_hatch"))
            .localization(text -> text.source("ME Simple Pattern Buffer")
                    .translation(MinecraftLocale.ZH_CN, "ME简单样板总成"))
            .register();

    public static final MachineDefinition ME_EXTENDED_PATTERN_BUFFER = REGISTRATE
            .machine("me_extended_pattern_buffer", info -> new MEPatternBufferPartMachine(info, 108, false))
            .tier(UV)
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.IMPORT_ITEMS, PartAbility.IMPORT_FLUIDS)
            .colorOverlayTieredHullModel(GTPM.id("block/overlay/appeng/me_buffer_hatch"))
            .localization(text -> text.source("ME Extended Pattern Buffer")
                    .translation(MinecraftLocale.ZH_CN, "ME扩展样板总成"))
            .register();

    public static final MachineDefinition ME_ULTRA_PATTERN_BUFFER = REGISTRATE
            .machine("me_ultra_pattern_buffer", info -> new MEPatternBufferPartMachine(info, 324, false))
            .tier(UHV)
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.IMPORT_ITEMS, PartAbility.IMPORT_FLUIDS)
            .colorOverlayTieredHullModel(GTPM.id("block/overlay/appeng/me_buffer_hatch"))
            .localization(text -> text.source("ME Ultra Pattern Buffer")
                    .translation(MinecraftLocale.ZH_CN, "ME扩展样板总成 Ultra"))
            .register();

    public static final MachineDefinition ME_CATALYST_PATTERN_BUFFER = REGISTRATE
            .machine("me_catalyst_pattern_buffer", info -> new MEPatternBufferPartMachine(info, 36, true))
            .tier(ZPM)
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.IMPORT_ITEMS, PartAbility.IMPORT_FLUIDS)
            .colorOverlayTieredHullModel(GTPM.id("block/overlay/appeng/me_buffer_hatch"))
            .localization(text -> text.source("ME Catalyst Pattern Buffer")
                    .translation(MinecraftLocale.ZH_CN, "ME催化剂样板总成"))
            .register();

    public static final MachineDefinition ME_WILDCARD_PATTERN_BUFFER = REGISTRATE
            .machine("me_wildcard_pattern_buffer", MEWildcardPatternBufferPartMachine::new)
            .tier(UHV)
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.IMPORT_ITEMS, PartAbility.IMPORT_FLUIDS)
            .colorOverlayTieredHullModel(GTPM.id("block/overlay/appeng/me_buffer_hatch"))
            .localization(text -> text.source("ME Wildcard Pattern Buffer")
                    .translation(MinecraftLocale.ZH_CN, "ME通配符样板总成"))
            .register();

    public static final MachineDefinition ME_PATTERN_CONFIG_INPUT = REGISTRATE
            .machine("me_pattern_config_input", MEPatternConfigInputPartMachine::new)
            .tier(LuV)
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.IMPORT_ITEMS, PartAbility.IMPORT_FLUIDS)
            .colorOverlayTieredHullModel(GTPM.id("block/overlay/appeng/me_buffer_hatch"))
            .localization(text -> text.source("ME Pattern Config Input Assembly")
                    .translation(MinecraftLocale.ZH_CN, "ME样板配置输入总成"))
            .register();

    public static final MachineDefinition ME_PATTERN_BUFFER_PROXY = REGISTRATE
            .machine("me_pattern_buffer_proxy", MEPatternBufferProxyPartMachine::new)
            .tier(LuV)
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.IMPORT_ITEMS, PartAbility.IMPORT_FLUIDS)
            .rotationState(RotationState.ALL)
            .colorOverlayTieredHullModel(GTPM.id("block/overlay/appeng/me_buffer_hatch_proxy"))
            .localization(text -> text
                    .source("ME Pattern Buffer Proxy")
                    .translation(MinecraftLocale.ZH_CN, "ME样板总成镜像"))
            .tips(AEPartTooltips.PATTERN_BUFFER_PROXY)
            .register();

    public static void init() {
        FieldCodecs.registerImmutable(AEKey.class, AEKey.CODEC, AEKey.STREAM_CODEC);
    }
}
