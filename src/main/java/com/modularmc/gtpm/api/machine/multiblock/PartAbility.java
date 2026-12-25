package com.modularmc.gtpm.api.machine.multiblock;

import com.modularmc.gtpm.api.registry.registrate.GTRegistrate;
import com.modularmc.gtpm.api.tooltip.TipRole;
import com.modularmc.gtpm.api.tooltip.TipSpec;

import com.modularmc.mmclutils.api.function.Memoization;
import com.modularmc.registrate.localization.LocalizationDeclaration;
import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.TranslationKey;

import net.minecraft.world.level.block.Block;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import lombok.Getter;
import org.apache.commons.lang3.ArrayUtils;
import org.jspecify.annotations.NullMarked;

import java.util.Collection;
import java.util.Collections;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;

@NullMarked
public final class PartAbility {

    private static final Object2ObjectLinkedOpenHashMap<String, PartAbility> REGISTRY = new Object2ObjectLinkedOpenHashMap<>();

    public static final PartAbility EXPORT_ITEMS = REGISTRATE.partAbility("export_items")
            .localization(lang -> lang.source("Item output").translation(MinecraftLocale.ZH_CN, "物品输出"))
            .register();
    public static final PartAbility IMPORT_ITEMS = REGISTRATE.partAbility("import_items")
            .localization(lang -> lang.source("Item input").translation(MinecraftLocale.ZH_CN, "物品输入"))
            .register();
    public static final PartAbility EXPORT_FLUIDS = REGISTRATE.partAbility("export_fluids")
            .localization(lang -> lang.source("Fluid output").translation(MinecraftLocale.ZH_CN, "流体输出"))
            .register();
    public static final PartAbility IMPORT_FLUIDS = REGISTRATE.partAbility("import_fluids")
            .localization(lang -> lang.source("Fluid input").translation(MinecraftLocale.ZH_CN, "流体输入"))
            .register();

    public static final PartAbility EXPORT_FLUIDS_1X = REGISTRATE.partAbility("export_fluids_1x")
            .localization(lang -> lang.source("Fluid output (1 tank)").translation(MinecraftLocale.ZH_CN, "单仓流体输出"))
            .register();
    public static final PartAbility IMPORT_FLUIDS_1X = REGISTRATE.partAbility("import_fluids_1x")
            .localization(lang -> lang.source("Fluid input (1 tank)").translation(MinecraftLocale.ZH_CN, "单仓流体输入"))
            .register();
    public static final PartAbility EXPORT_FLUIDS_4X = REGISTRATE.partAbility("export_fluids_4x")
            .localization(lang -> lang.source("Fluid output (4 tanks)").translation(MinecraftLocale.ZH_CN, "四仓流体输出"))
            .register();
    public static final PartAbility IMPORT_FLUIDS_4X = REGISTRATE.partAbility("import_fluids_4x")
            .localization(lang -> lang.source("Fluid input (4 tanks)").translation(MinecraftLocale.ZH_CN, "四仓流体输入"))
            .register();
    public static final PartAbility EXPORT_FLUIDS_9X = REGISTRATE.partAbility("export_fluids_9x")
            .localization(lang -> lang.source("Fluid output (9 tanks)").translation(MinecraftLocale.ZH_CN, "九仓流体输出"))
            .register();
    public static final PartAbility IMPORT_FLUIDS_9X = REGISTRATE.partAbility("import_fluids_9x")
            .localization(lang -> lang.source("Fluid input (9 tanks)").translation(MinecraftLocale.ZH_CN, "九仓流体输入"))
            .register();

    public static final PartAbility INPUT_ENERGY = REGISTRATE.partAbility("input_energy")
            .localization(lang -> lang.source("Energy input").translation(MinecraftLocale.ZH_CN, "能源输入"))
            .register();
    public static final PartAbility OUTPUT_ENERGY = REGISTRATE.partAbility("output_energy")
            .localization(lang -> lang.source("Energy output").translation(MinecraftLocale.ZH_CN, "能源输出"))
            .register();
    public static final PartAbility SUBSTATION_INPUT_ENERGY = REGISTRATE.partAbility("substation_input_energy")
            .localization(lang -> lang.source("Substation energy input").translation(MinecraftLocale.ZH_CN, "变电站能源输入"))
            .register();
    public static final PartAbility SUBSTATION_OUTPUT_ENERGY = REGISTRATE.partAbility("substation_output_energy")
            .localization(lang -> lang.source("Substation energy output").translation(MinecraftLocale.ZH_CN, "变电站能源输出"))
            .register();
    public static final PartAbility ROTOR_HOLDER = REGISTRATE.partAbility("rotor_holder")
            .localization(lang -> lang.source("Rotor holder").translation(MinecraftLocale.ZH_CN, "转子座"))
            .register();
    public static final PartAbility PUMP_FLUID_HATCH = REGISTRATE.partAbility("pump_fluid_hatch")
            .localization(lang -> lang.source("Pump fluid hatch").translation(MinecraftLocale.ZH_CN, "泵流体舱"))
            .register();
    public static final PartAbility STEAM = REGISTRATE.partAbility("steam")
            .localization(lang -> lang.source("Steam input").translation(MinecraftLocale.ZH_CN, "蒸汽输入"))
            .register();
    public static final PartAbility STEAM_IMPORT_ITEMS = REGISTRATE.partAbility("steam_import_items")
            .localization(lang -> lang.source("Steam item input").translation(MinecraftLocale.ZH_CN, "蒸汽物品输入"))
            .register();
    public static final PartAbility STEAM_EXPORT_ITEMS = REGISTRATE.partAbility("steam_export_items")
            .localization(lang -> lang.source("Steam item output").translation(MinecraftLocale.ZH_CN, "蒸汽物品输出"))
            .register();
    public static final PartAbility COKE_OVEN_HATCH = REGISTRATE.partAbility("coke_oven_hatch")
            .localization(lang -> lang.source("Coke oven hatch").translation(MinecraftLocale.ZH_CN, "焦炉舱"))
            .register();
    public static final PartAbility MAINTENANCE = REGISTRATE.partAbility("maintenance")
            .localization(lang -> lang.source("Maintenance").translation(MinecraftLocale.ZH_CN, "维护"))
            .register();
    public static final PartAbility MUFFLER = REGISTRATE.partAbility("muffler")
            .localization(lang -> lang.source("Muffler").translation(MinecraftLocale.ZH_CN, "消声仓"))
            .register();
    public static final PartAbility TANK_VALVE = REGISTRATE.partAbility("tank_valve")
            .localization(lang -> lang.source("Tank valve").translation(MinecraftLocale.ZH_CN, "储罐阀门"))
            .register();
    public static final PartAbility PASSTHROUGH_HATCH = REGISTRATE.partAbility("passthrough_hatch")
            .localization(lang -> lang.source("Passthrough").translation(MinecraftLocale.ZH_CN, "贯通仓"))
            .register();
    public static final PartAbility HYPERTHREAD_HATCH = REGISTRATE.partAbility("hyperthread_hatch")
            .localization(lang -> lang.source("Hyperthread hatch").translation(MinecraftLocale.ZH_CN, "超线程仓"))
            .tips((tips, text) -> tips
                    .line(TipRole.SUPPORTED, text.line(lang -> lang.source("Can process multiple recipes at once")
                            .translation(MinecraftLocale.ZH_CN, "可同时处理多种配方")))
                    .line(TipRole.DETAIL,
                            text.line(lang -> lang.source("Install a hyperthread hatch to run independent recipes.")
                                    .translation(MinecraftLocale.ZH_CN, "允许安装超线程仓实现多线程配方并行处理。"))))
            .register();
    public static final PartAbility PARALLEL_HATCH = REGISTRATE.partAbility("parallel_hatch")
            .localization(lang -> lang.source("Parallel hatch").translation(MinecraftLocale.ZH_CN, "并行控制仓"))
            .tips((tips, text) -> {
                tips.line(TipRole.SUPPORTED, text.line(lang -> lang.source("Supports Parallel Control Hatches")
                        .translation(MinecraftLocale.ZH_CN, "支持并行控制仓")));
                var install = text
                        .line(lang -> lang.source("Install a parallel control hatch to process recipes in parallel.")
                                .translation(MinecraftLocale.ZH_CN, "允许安装并行控制仓实现并行处理。"));
                var selected = text.template(lang -> lang.source("Parallel recipes selected: %s")
                        .translation(MinecraftLocale.ZH_CN, "当前设定的并行数：%s"));
                tips.dynamicLine(TipRole.DETAIL, context -> {
                    if (context.machine() instanceof MultiblockControllerMachine controller && controller.isFormed()) {
                        var hatch = controller.getParallelHatch();
                        if (hatch != null) return selected.component(TipSpec.count(hatch.getCurrentParallel()));
                    }
                    return install;
                });
            })
            .register();

    public static final PartAbility INPUT_LASER = REGISTRATE.partAbility("input_laser")
            .localization(lang -> lang.source("Laser input").translation(MinecraftLocale.ZH_CN, "激光输入"))
            .tips((tips, text) -> tips
                    .line(TipRole.SUPPORTED, text.line(lang -> lang.source("Supports laser input")
                            .translation(MinecraftLocale.ZH_CN, "支持激光输入")))
                    .line(TipRole.DETAIL,
                            text.line(lang -> lang.source("A laser target hatch receives power for this machine.")
                                    .translation(MinecraftLocale.ZH_CN, "可安装激光靶仓接收能量。"))))
            .register();
    public static final PartAbility OUTPUT_LASER = REGISTRATE.partAbility("output_laser")
            .localization(lang -> lang.source("Laser output").translation(MinecraftLocale.ZH_CN, "激光输出"))
            .tips((tips, text) -> tips
                    .line(TipRole.SUPPORTED, text.line(lang -> lang.source("Supports laser output")
                            .translation(MinecraftLocale.ZH_CN, "支持激光输出")))
                    .line(TipRole.DETAIL,
                            text.line(lang -> lang.source("A laser source hatch transmits power from this machine.")
                                    .translation(MinecraftLocale.ZH_CN, "可安装激光源仓输出能量。"))))
            .register();

    public static final PartAbility COMPUTATION_DATA_RECEPTION = REGISTRATE.partAbility("computation_data_reception")
            .localization(lang -> lang.source("Computation reception").translation(MinecraftLocale.ZH_CN, "算力接收"))
            .register();
    public static final PartAbility COMPUTATION_DATA_TRANSMISSION = REGISTRATE
            .partAbility("computation_data_transmission")
            .localization(lang -> lang.source("Computation transmission").translation(MinecraftLocale.ZH_CN, "算力传输"))
            .register();
    public static final PartAbility OPTICAL_DATA_RECEPTION = REGISTRATE.partAbility("optical_data_reception")
            .localization(lang -> lang.source("Optical data reception").translation(MinecraftLocale.ZH_CN, "光学数据接收"))
            .register();
    public static final PartAbility OPTICAL_DATA_TRANSMISSION = REGISTRATE.partAbility("optical_data_transmission")
            .localization(lang -> lang.source("Optical data transmission").translation(MinecraftLocale.ZH_CN, "光学数据传输"))
            .register();

    public static final PartAbility DATA_ACCESS = REGISTRATE.partAbility("data_access")
            .localization(lang -> lang.source("Data access").translation(MinecraftLocale.ZH_CN, "数据访问"))
            .register();

    public static final PartAbility HPCA_COMPONENT = REGISTRATE.partAbility("hpca_component")
            .localization(lang -> lang.source("HPCA component").translation(MinecraftLocale.ZH_CN, "高性能计算组件"))
            .register();
    public static final PartAbility OBJECT_HOLDER = REGISTRATE.partAbility("object_holder")
            .localization(lang -> lang.source("Object holder").translation(MinecraftLocale.ZH_CN, "物品容器"))
            .register();

    /**
     * tier -> available blocks
     */
    private final Int2ObjectOpenHashMap<ObjectOpenHashSet<Block>> registry = new Int2ObjectOpenHashMap<>();

    private final Supplier<Collection<Block>> allBlocks = Memoization
            .memoize(() -> registry.values().stream().flatMap(Collection::stream).toList());

    @Getter
    private final String name;
    @Getter
    private final String translationKey;
    @Getter
    private final TipSpec tips;

    private PartAbility(String name, String translationKey, TipSpec tips) {
        this.name = name;
        this.translationKey = translationKey;
        this.tips = tips;
    }

    /** Publishes a named ability for structure matching after its label and optional machine tips are defined. */
    public static final class Builder {

        private final GTRegistrate registrate;
        private final String name;
        private final String translationKey;
        private TipSpec tips = TipSpec.EMPTY;

        public Builder(GTRegistrate registrate, String name) {
            this.registrate = registrate;
            this.name = name;
            this.translationKey = registrate.getModid() + ".multiblock.ability." + name;
        }

        public Builder localization(Consumer<LocalizationDeclaration.Builder> configure) {
            registrate.addLocalization(new TranslationKey(registrate.getModid(), translationKey), configure);
            return this;
        }

        public Builder tips(BiConsumer<TipSpec.Builder, TipSpec.Text> define) {
            this.tips = registrate.tips("ability." + name, define);
            return this;
        }

        public PartAbility register() {
            var ability = new PartAbility(name, translationKey, tips);
            if (REGISTRY.putIfAbsent(name, ability) != null) {
                throw new IllegalArgumentException("Duplicate part ability name: " + name);
            }
            return ability;
        }
    }

    public static Optional<PartAbility> byName(String name) {
        return Optional.ofNullable(REGISTRY.get(name));
    }

    public static Collection<PartAbility> values() {
        return Collections.unmodifiableCollection(REGISTRY.values());
    }

    public void register(int tier, Block block) {
        registry.computeIfAbsent(tier, key -> new ObjectOpenHashSet<>(1)).add(block);
    }

    public Collection<Block> getAllBlocks() {
        return allBlocks.get();
    }

    public boolean isApplicable(Block block) {
        return getAllBlocks().contains(block);
    }

    public Collection<Block> getBlocks(int... tiers) {
        return registry.int2ObjectEntrySet().stream()
                .filter(entry -> ArrayUtils.contains(tiers, entry.getIntKey()))
                .flatMap(entry -> entry.getValue().stream())
                .toList();
    }

    /**
     * [from, to]
     */
    public Collection<Block> getBlockRange(int from, int to) {
        return registry.int2ObjectEntrySet().stream()
                .filter(entry -> entry.getIntKey() <= to && entry.getIntKey() >= from)
                .flatMap(entry -> entry.getValue().stream())
                .toList();
    }

    public static void init() {}
}
