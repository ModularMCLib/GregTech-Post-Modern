package com.modularmc.gtpm.integration.jade;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.block.MetaMachineBlock;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.common.blockentity.FluidPipeBlockEntity;
import com.modularmc.gtpm.common.data.GTMaterialItems;
import com.modularmc.gtpm.integration.jade.provider.*;

import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;
import com.modularmc.registrate.util.entry.ItemProviderEntry;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

import snownee.jade.api.*;
import snownee.jade.api.harvest.ToolTier;
import snownee.jade.api.harvest.ToolTypeRegistry;

import java.util.List;
import java.util.Objects;

@WailaPlugin
@TransPrefix(valuePrefix = "config")
@VariantEnUS(id = "jade.plugin_gtpm.auto_output_info", value = "[GTPM] Auto Output Info")
@VariantZhCN(id = "jade.plugin_gtpm.auto_output_info", value = "[GTCEu] 自动输出信息")
@VariantEnUS(id = "jade.plugin_gtpm.battery_info", value = "[GTPM] Battery info")
@VariantZhCN(id = "jade.plugin_gtpm.battery_info", value = "[GTCEu] 电池信息")
@VariantEnUS(id = "jade.plugin_gtpm.cable_info", value = "[GTPM] Cable Info")
@VariantZhCN(id = "jade.plugin_gtpm.cable_info", value = "[GTCEu] 线缆信息")
@VariantEnUS(id = "jade.plugin_gtpm.controllable_provider", value = "[GTPM] Controllable")
@VariantZhCN(id = "jade.plugin_gtpm.controllable_provider", value = "[GTCEu] 是否停工")
@VariantEnUS(id = "jade.plugin_gtpm.data_bank", value = "[GTPM] Data Bank Info")
@VariantZhCN(id = "jade.plugin_gtpm.data_bank", value = "[GTCEu] 数据库信息")
@VariantEnUS(id = "jade.plugin_gtpm.electric_container_provider", value = "[GTPM] Electric Container")
@VariantZhCN(id = "jade.plugin_gtpm.electric_container_provider", value = "[GTCEu] 电力槽")
@VariantEnUS(id = "jade.plugin_gtpm.energy_converter_provider", value = "[GTPM] Energy Converter Mode")
@VariantZhCN(id = "jade.plugin_gtpm.energy_converter_provider", value = "[GTCEu] 能量转换器模式")
@VariantEnUS(id = "jade.plugin_gtpm.exhaust_vent_info", value = "[GTPM] Exhaust Vent Info")
@VariantZhCN(id = "jade.plugin_gtpm.exhaust_vent_info", value = "[GTCEu] 排气口信息")
@VariantEnUS(id = "jade.plugin_gtpm.hazard_cleaner_provider", value = "[GTPM] Hazard Cleaner")
@VariantZhCN(id = "jade.plugin_gtpm.hazard_cleaner_provider", value = "[GTCEu] 污染清理")
@VariantEnUS(id = "jade.plugin_gtpm.ldp_endpoint", value = "[GTPM] Long Distance Pipeline Endpoint Info")
@VariantZhCN(id = "jade.plugin_gtpm.ldp_endpoint", value = "[GTCEu] 长距离管道接口信息")
@VariantEnUS(id = "jade.plugin_gtpm.machine_mode", value = "[GTPM] Machine Mode")
@VariantZhCN(id = "jade.plugin_gtpm.machine_mode", value = "[GTCEu] 机器模式")
@VariantEnUS(id = "jade.plugin_gtpm.maintenance_info", value = "[GTPM] Maintenance Info")
@VariantZhCN(id = "jade.plugin_gtpm.maintenance_info", value = "[GTCEu] 维护信息")
@VariantEnUS(id = "jade.plugin_gtpm.me_pattern_buffer", value = "[GTPM] Pattern Buffer Info")
@VariantZhCN(id = "jade.plugin_gtpm.me_pattern_buffer", value = "[GTCEu] 样板总成信息")
@VariantEnUS(id = "jade.plugin_gtpm.me_pattern_buffer_proxy", value = "[GTPM] Pattern Buffer Proxy Info")
@VariantZhCN(id = "jade.plugin_gtpm.me_pattern_buffer_proxy", value = "[GTCEu] 样板总成镜像信息")
@VariantEnUS(id = "jade.plugin_gtpm.multiblock_structure", value = "[GTPM] MultiBlock Structure")
@VariantZhCN(id = "jade.plugin_gtpm.multiblock_structure", value = "[GTCEu] 多方块结构")
@VariantEnUS(id = "jade.plugin_gtpm.parallel_info", value = "[GTPM] Parallel Info")
@VariantZhCN(id = "jade.plugin_gtpm.parallel_info", value = "[GTCEu] 并行信息")
@VariantEnUS(id = "jade.plugin_gtpm.primitive_pump", value = "[GTPM] Primitive Pump Info")
@VariantZhCN(id = "jade.plugin_gtpm.primitive_pump", value = "[GTCEu] 原始水泵信息")
@VariantEnUS(id = "jade.plugin_gtpm.recipe_logic_provider", value = "[GTPM] Recipe Logic")
@VariantZhCN(id = "jade.plugin_gtpm.recipe_logic_provider", value = "[GTCEu] 配方信息")
@VariantEnUS(id = "jade.plugin_gtpm.recipe_output_info", value = "[GTPM] Recipe Output Info")
@VariantZhCN(id = "jade.plugin_gtpm.recipe_output_info", value = "[GTCEu] 配方输出信息")
@VariantEnUS(id = "jade.plugin_gtpm.stained_color", value = "[GTPM] Stained Block Info")
@VariantZhCN(id = "jade.plugin_gtpm.stained_color", value = "[GTCEu] 染色方块信息")
@VariantEnUS(id = "jade.plugin_gtpm.steam_boiler_info", value = "[GTPM] Steam Boiler Info")
@VariantZhCN(id = "jade.plugin_gtpm.steam_boiler_info", value = "[GTCEu] 蒸汽锅炉信息")
@VariantEnUS(id = "jade.plugin_gtpm.transformer", value = "[GTPM] Transformer Info")
@VariantZhCN(id = "jade.plugin_gtpm.transformer", value = "[GTCEu] 变压器信息")
@VariantEnUS(id = "jade.plugin_gtpm.workable_provider", value = "[GTPM] Workable")
@VariantZhCN(id = "jade.plugin_gtpm.workable_provider", value = "[GTCEu] 工作信息")
public class GTJadePlugin implements IWailaPlugin {

    @Override
    public void register(IWailaCommonRegistration registration) {
        register(registration, new ElectricContainerBlockProvider.ServerData(),
                new WorkLogicMachineProvider.ServerData(),
                new ControllableBlockProvider.ServerData(),
                new RecipeLogicProvider.ServerData(),
                new ParallelProvider.ServerData(),
                new MultiblockStructureProvider.ServerData(),
                new MaintenanceBlockProvider.ServerData(),
                new ExhaustVentBlockProvider.ServerData(),
                new SteamBoilerBlockProvider.ServerData(),
                new AutoOutputBlockProvider.ServerData(),
                new CableBlockProvider.ServerData(),
                new MachineModeProvider.ServerData(),
                new StainedColorProvider.ServerData(),
                new HazardCleanerBlockProvider.ServerData(),
                new TransformerBlockProvider.ServerData(),
                new PrimitivePumpBlockProvider.ServerData(),
                new DataBankBlockProvider.ServerData(),
                new EnergyConverterModeProvider.ServerData(),
                new BatteryStorageInfoProvider.ServerData(),
                new LDPEndpointProvider.ServerData());

        if (GTPM.MODS.AE2.isLoaded()) {
            register(registration, MEPatternBufferProvider.ServerData.INSTANCE, MEPatternBufferProxyProvider.ServerData.INSTANCE);
        }

        registration.registerItemStorage(GTItemStorageProvider.INSTANCE, MetaMachine.class);
        registration.registerFluidStorage(GTFluidStorageProvider.INSTANCE, MetaMachine.class);
        registration.registerFluidStorage(FluidPipeStorageProvider.INSTANCE, FluidPipeBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        register(registration,
                new ElectricContainerBlockProvider(),
                new WorkLogicMachineProvider(),
                new ControllableBlockProvider(),
                new RecipeLogicProvider(),
                new ParallelProvider(),
                new RecipeOutputProvider(),
                new MultiblockStructureProvider(),
                new MaintenanceBlockProvider(),
                new ExhaustVentBlockProvider(),
                new SteamBoilerBlockProvider(),
                new AutoOutputBlockProvider(),
                new MachineModeProvider(),
                new StainedColorProvider(),
                new HazardCleanerBlockProvider(),
                new TransformerBlockProvider(),
                new PrimitivePumpBlockProvider(),
                new DataBankBlockProvider(),
                new LDPEndpointProvider(),
                new EnergyConverterModeProvider(),
                new BatteryStorageInfoProvider(),
                new CableBlockProvider());

        if (GTPM.MODS.AE2.isLoaded()) {
            register(registration, new MEPatternBufferProvider(), new MEPatternBufferProxyProvider());
        }

        registration.addHarvestPlugin(GTJadePlugin::registerHarvestTools);
        registration.registerItemStorageClient(GTItemStorageProvider.INSTANCE);
        registration.registerFluidStorageClient(GTFluidStorageProvider.INSTANCE);
        registration.registerFluidStorageClient(FluidPipeStorageProvider.INSTANCE);
    }

    @SafeVarargs
    public static void register(IWailaCommonRegistration reg, IServerDataProvider<BlockAccessor>... providers) {
        for (var provider : providers) {
            Class<? extends BlockEntity> clazz = BlockEntity.class;

            if (provider instanceof MachineInfoProvider.Data<?, ?> machineInfoProvider)
                clazz = machineInfoProvider.machineType;
            if (provider instanceof MachineTraitProvider.Data<?, ?>) clazz = MetaMachine.class;

            reg.registerBlockDataProvider(provider, clazz);
        }
    }

    public static void register(IWailaClientRegistration reg, IBlockComponentProvider... providers) {
        for (var provider : providers) {
            Class<? extends Block> clazz = Block.class;
            if (provider instanceof MachineInfoProvider<?> || provider instanceof MachineTraitProvider<?>) {
                clazz = MetaMachineBlock.class;
            }
            reg.registerBlockComponent(provider, clazz);
        }
    }

    private static void registerHarvestTools(ToolTypeRegistry registry) {
        GTMaterialItems.TOOL_ITEMS.columnMap().forEach((type, map) -> {
            if (type.toolDefinition.getTool().rules().isEmpty() || map.isEmpty()) return;

            List<Item> tools = map
                    .values()
                    .stream()
                    .filter(Objects::nonNull)
                    .filter(ItemProviderEntry::isBound)
                    .map(ItemProviderEntry::asItem)
                    .toList();
            if (tools.isEmpty()) return;
            var toolType = registry.type(GTPM.id(type.name), true);
            for (Item tool : tools) toolType.addTier(ToolTier.item(tool));
        });
    }

    @TransPrefix(valuePrefix = "gtpm.top")
    @VariantEnUS(id = "working_disabled", value = "Working Disabled")
    @VariantZhCN(id = "working_disabled", value = "已暂停工作")
    @VariantEnUS(id = "fuel_min_consume", value = "Needs")
    @VariantZhCN(id = "fuel_min_consume", value = "需要")
    @VariantEnUS(id = "fuel_none", value = "No fuel")
    @VariantZhCN(id = "fuel_none", value = "无燃料")
    @VariantEnUS(id = "obstructed_structure", value = "Structure Obstructed")
    @VariantZhCN(id = "obstructed_structure", value = "结构受阻")
    @VariantEnUS(id = "filter.label", value = "Filter:")
    @VariantZhCN(id = "filter.label", value = "过滤：")
    @VariantEnUS(id = "link_cover.color", value = "Color:")
    @VariantZhCN(id = "link_cover.color", value = "颜色：")
    @VariantEnUS(id = "mode.export", value = "Exporting")
    @VariantZhCN(id = "mode.export", value = "输出")
    @VariantEnUS(id = "mode.import", value = "Importing")
    @VariantZhCN(id = "mode.import", value = "输入")
    @VariantEnUS(id = "unit.items", value = "Items")
    @VariantZhCN(id = "unit.items", value = "物品")
    @VariantEnUS(id = "unit.fluid_milibuckets", value = "L")
    @VariantZhCN(id = "unit.fluid_milibuckets", value = "L")
    @VariantEnUS(id = "unit.fluid_buckets", value = "kL")
    @VariantZhCN(id = "unit.fluid_buckets", value = "kL")
    @VariantEnUS(id = "energy_stored", value = " / %d EU")
    @VariantZhCN(id = "energy_stored", value = " / %d EU")
    @VariantEnUS(id = "progress_computation", value = " / %s CWU")
    @VariantZhCN(id = "progress_computation", value = " / %s CWU")
    @VariantEnUS(id = "progress_sec", value = " / %s s")
    @VariantZhCN(id = "progress_sec", value = " / %s s")
    @VariantEnUS(id = "progress_tick", value = " / %s t")
    @VariantZhCN(id = "progress_tick", value = " / %s t")
    private static final class LegacyLabels {}
}
