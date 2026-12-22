package com.modularmc.gtpm.common.data.machines;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.block.MetaMachineBlock;
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.compat.FeCompat;
import com.modularmc.gtpm.api.capability.recipe.FluidRecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.ItemRecipeCapability;
import com.modularmc.gtpm.api.data.RotationState;
import com.modularmc.gtpm.api.data.chemical.material.Material;
import com.modularmc.gtpm.api.data.chemical.material.properties.FluidPipeProperties;
import com.modularmc.gtpm.api.data.chemical.material.properties.PropertyKey;
import com.modularmc.gtpm.api.data.medicalcondition.MedicalCondition;
import com.modularmc.gtpm.api.data.tag.TagPrefix;
import com.modularmc.gtpm.api.fluids.PropertyFluidFilter;
import com.modularmc.gtpm.api.machine.*;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.machine.multiblock.PartAbility;
import com.modularmc.gtpm.api.machine.property.GTMachineModelProperties;
import com.modularmc.gtpm.api.machine.steam.SimpleSteamMachine;
import com.modularmc.gtpm.api.machine.trait.WorkLogic;
import com.modularmc.gtpm.api.multiblock.pattern.dsl.PatternBuilder;
import com.modularmc.gtpm.api.multiblock.util.RelativeDirection;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.api.registry.registrate.MachineBuilder;
import com.modularmc.gtpm.api.registry.registrate.MultiblockMachineBuilder;
import com.modularmc.gtpm.api.tooltip.TipLine;
import com.modularmc.gtpm.api.tooltip.TipRole;
import com.modularmc.gtpm.api.tooltip.TipSlot;
import com.modularmc.gtpm.api.tooltip.TipSpec;
import com.modularmc.gtpm.client.renderer.machine.*;
import com.modularmc.gtpm.common.block.BoilerFireboxType;
import com.modularmc.gtpm.common.data.GTMaterialItems;
import com.modularmc.gtpm.common.data.GTMaterials;
import com.modularmc.gtpm.common.data.GTMedicalConditions;
import com.modularmc.gtpm.common.data.GTRecipeModifiers;
import com.modularmc.gtpm.common.data.GTRecipeTypes;
import com.modularmc.gtpm.common.data.machines.tooltip.EnergyHatchTooltips;
import com.modularmc.gtpm.common.data.machines.tooltip.PartTooltips;
import com.modularmc.gtpm.common.data.machines.tooltip.StorageTooltips;
import com.modularmc.gtpm.common.data.models.GTMachineModels;
import com.modularmc.gtpm.common.item.DrumMachineItem;
import com.modularmc.gtpm.common.item.QuantumTankMachineItem;
import com.modularmc.gtpm.common.machine.electric.BatteryBufferMachine;
import com.modularmc.gtpm.common.machine.electric.ConverterMachine;
import com.modularmc.gtpm.common.machine.electric.TransformerMachine;
import com.modularmc.gtpm.common.machine.multiblock.electric.MultiblockTankMachine;
import com.modularmc.gtpm.common.machine.multiblock.generator.LargeCombustionEngineMachine;
import com.modularmc.gtpm.common.machine.multiblock.generator.LargeTurbineMachine;
import com.modularmc.gtpm.common.machine.multiblock.part.*;
import com.modularmc.gtpm.common.machine.multiblock.steam.LargeBoilerMachine;
import com.modularmc.gtpm.common.machine.storage.CrateMachine;
import com.modularmc.gtpm.common.machine.storage.DrumMachine;
import com.modularmc.gtpm.common.machine.storage.QuantumChestMachine;
import com.modularmc.gtpm.common.machine.storage.QuantumTankMachine;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.utils.FormattingUtil;

import com.modularmc.mmclutils.utils.NumberUtils;
import com.modularmc.registrate.localization.LocalizationDeclaration;
import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.FluidType;

import it.unimi.dsi.fastutil.Pair;
import it.unimi.dsi.fastutil.ints.Int2IntFunction;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Supplier;

import static com.modularmc.gtpm.api.GTValues.*;
import static com.modularmc.gtpm.api.capability.recipe.IO.*;
import static com.modularmc.gtpm.api.machine.property.GTMachineModelProperties.IS_FORMED;
import static com.modularmc.gtpm.common.data.GTRecipeTypes.DUMMY_RECIPES;
import static com.modularmc.gtpm.common.data.models.GTMachineModels.*;
import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;
import static com.modularmc.gtpm.utils.FormattingUtil.toEnglishName;

@TransVariants(keyPrefix = "gtpm",
               value = {
                       @Variant(id = "machine.generator.output_current",
                                source = "§eOutput current: %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§e输出电流：%s")),
                       @Variant(id = "machine.workable.fluid_capacity",
                                source = "Fluid Capacity: %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "流体容量：%s")),
                       @Variant(id = "machine.generator.production",
                                source = "Power generation",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "发电效率")),
                       @Variant(id = "fluid_pipe.max_temperature",
                                source = "§cTemperature Limit: §f%s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§c温度上限：§f%s")),
                       @Variant(id = "machine.energy_converter.description",
                                source = "Converts Energy between EU and FE",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "在EU和FE之间转换能量形式。")),
                       @Variant(id = "machine.energy_converter.tooltip_conversion_eu",
                                source = "§aEU Conversion: §f%sA %s EU (%s§f) -> %s Native",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "§aEU转换：§f%sA %s EU（%s§f）§7 -> %s FE")),
                       @Variant(id = "machine.energy_converter.tooltip_conversion_native",
                                source = "§cNative Conversion: §f%s FE -> %sA %s EU (%s§f)",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "§cFE转换：§f%s FE -> %sA %s EU （%s§f）")),
                       @Variant(id = "machine.energy_converter.tooltip_tool_usage",
                                source = "Starts as §fFE Converter§7, use Soft Mallet to change",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "默认§f转换为FE§r，使用软锤切换。")),
                       @Variant(id = "machine.large_combustion_engine.tooltip.boost_extreme",
                                source = "Supply 80 mB/s of Liquid Oxygen to produce up to %s at §42×§a fuel consumption.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "供给80mB/s液氧，燃料消耗§4翻倍§a，最高输出 %s。")),
                       @Variant(id = "machine.large_combustion_engine.tooltip.boost_regular",
                                source = "Supply 20 mB/s of Oxygen to produce up to %s at §42×§a fuel consumption.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "供给20mB/s氧气，燃料消耗§4翻倍§a，最高输出 %s。")),
                       @Variant(id = "machine.multiblock.tank.tooltip",
                                source = "Fill and drain through the controller or tank valves.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "通过控制器或储罐阀门进行吞吐。")),
                       @Variant(id = "machine.quantum_chest.tooltip",
                                source = "§7Better than Storage Drawers",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§7比储物抽屉好")),
                       @Variant(id = "machine.quantum_tank.tooltip",
                                source = "§7Compact place to store all your fluids",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§7小小身体，大大肚量")),
                       @Variant(id = "machine.transformer.description",
                                source = "§7Transforms Energy between voltage tiers",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§7转换能量的电压等级")),
                       @Variant(id = "machine.transformer.tooltip_tool_usage",
                                source = "Starts as §fTransform Down§7, use Screwdriver to change",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "默认§f降压§r，使用螺丝刀切换。")),
                       @Variant(id = "machine.transformer.tooltip_transform_down",
                                source = "§aTransform Down: §f%sA %s EU (%s§7) -> %sA %s EU (%s§7)",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "§a降压：§f%sA %s EU（%s§7）-> %sA %s EU（%s§7）")),
                       @Variant(id = "machine.transformer.tooltip_transform_up",
                                source = "§cTransform Up: §f%sA %s EU (%s§7) -> %sA %s EU (%s§7)",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "§c升压：§f%sA %s EU（%s§7）-> %sA %s EU（%s§7）")),
                       @Variant(id = "multiblock.large_boiler.explosion_tooltip",
                                source = "Will explode if provided Fuel with no Water",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "无水时提供燃料将爆炸")),
                       @Variant(id = "multiblock.large_boiler.heat_time_tooltip",
                                source = "§7Takes §f%s seconds §7to boiling up",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§7需要§f%s秒§7预热")),
                       @Variant(id = "multiblock.large_boiler.max_temperature",
                                source = "Max Temperature: %sK, Steam Production: %smB/t",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "最高温度：%sK，蒸汽产量：%smB/t")),
                       @Variant(id = "multiblock.turbine.efficiency_tooltip",
                                source = "Each rotor holder tier above %s adds 10%% efficiency and doubles EU/t.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "转子座等级每超过%s一级，效率增加10%%，输出功率翻倍。")),
                       @Variant(id = "universal.tooltip.amperage_in_till",
                                source = "§eAmperage IN up to: §f%sA",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§e输入电流上限：§f%sA")),
                       @Variant(id = "universal.tooltip.amperage_out_till",
                                source = "§eAmperage OUT up to: §f%sA",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§e输出电流上限：§f%sA")),
                       @Variant(id = "universal.tooltip.base_production_eut",
                                source = "Base Production: %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "基础产能功率：%s")),
                       @Variant(id = "universal.tooltip.item_storage_total",
                                source = "§6Item Capacity: §f%s items",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§6物品容量：§f%s物品")),
                       @Variant(id = "universal.tooltip.terrain_resist",
                                source = "This Machine will not explode when exposed to the Elements",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "该机器不会在暴露于恶劣天气时爆炸")),
                       @Variant(id = "universal.tooltip.uses_per_hour_lubricant",
                                source = "Consumes %s mB of Lubricant per hour",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "每小时消耗%s mB润滑油")),
               })
public class GTMachineUtils {

    public static final int[] ALL_TIERS = GTValues.tiersBetween(ULV, MAX);
    public static final int[] ELECTRIC_TIERS = GTValues.tiersBetween(LV, OpV);
    public static final int[] LOW_TIERS = GTValues.tiersBetween(LV, EV);
    public static final int[] HIGH_TIERS = GTValues.tiersBetween(IV, OpV);
    public static final int[] MULTI_HATCH_TIERS = GTValues.tiersBetween(EV, MAX);
    public static final int[] DUAL_HATCH_TIERS = GTValues.tiersBetween(LuV, MAX);

    public static final Int2IntFunction defaultTankSizeFunction = tier -> (tier <= GTValues.LV ? 8 :
            tier == GTValues.MV ? 12 : tier == GTValues.HV ? 16 : tier == GTValues.EV ? 32 : 64) *
            FluidType.BUCKET_VOLUME;
    public static final Int2IntFunction hvCappedTankSizeFunction = tier -> (tier <= GTValues.LV ? 8 :
            tier == GTValues.MV ? 12 : 16) * FluidType.BUCKET_VOLUME;
    public static final Int2IntFunction largeTankSizeFunction = tier -> (tier <= GTValues.LV ? 32 :
            tier == GTValues.MV ? 48 : 64) * FluidType.BUCKET_VOLUME;
    public static final Int2IntFunction steamGeneratorTankSizeFunction = tier -> Math.min(16 * (1 << (tier - 1)), 64) *
            FluidType.BUCKET_VOLUME;
    public static final Int2IntFunction genericGeneratorTankSizeFunction = tier -> Math.min(4 * (1 << (tier - 1)),
            16) * FluidType.BUCKET_VOLUME;

    public static final PartAbility[] DUAL_INPUT_HATCH_ABILITIES = new PartAbility[] {
            PartAbility.IMPORT_ITEMS, PartAbility.IMPORT_FLUIDS,
    };

    public static final PartAbility[] DUAL_OUTPUT_HATCH_ABILITIES = new PartAbility[] {
            PartAbility.EXPORT_ITEMS, PartAbility.EXPORT_FLUIDS,
    };

    public static MachineDefinition[] registerSimpleMachines(String name, GTRecipeType recipeType,
                                                             Int2IntFunction tankScalingFunction,
                                                             boolean hasPollutionDebuff) {
        return registerSimpleMachines(name, recipeType, tankScalingFunction, hasPollutionDebuff,
                ELECTRIC_TIERS);
    }

    public static MachineDefinition[] registerSimpleMachines(String name, GTRecipeType recipeType,
                                                             Int2IntFunction tankScalingFunction) {
        return registerSimpleMachines(name, recipeType, tankScalingFunction, false);
    }

    public static MachineDefinition[] registerSimpleMachines(String name, GTRecipeType recipeType) {
        return registerSimpleMachines(name, recipeType, defaultTankSizeFunction);
    }

    public static MachineDefinition[] registerSimpleMachines(String name,
                                                             GTRecipeType recipeType,
                                                             Int2IntFunction tankScalingFunction,
                                                             boolean hasPollutionDebuff,
                                                             int... tiers) {
        return registerSimpleMachines(name, recipeType, tankScalingFunction, hasPollutionDebuff,
                tier -> null, tiers);
    }

    public static MachineDefinition[] registerSimpleMachines(String name,
                                                             GTRecipeType recipeType,
                                                             Int2IntFunction tankScalingFunction,
                                                             boolean hasPollutionDebuff,
                                                             IntFunction<@Nullable Consumer<LocalizationDeclaration.Builder>> primaryTooltip,
                                                             int... tiers) {
        return registerTieredMachines(name,
                info -> new SimpleTieredMachine(info, tankScalingFunction), (tier, builder) -> {
                    if (hasPollutionDebuff) {
                        builder.recipeModifiers(GTRecipeModifiers.ENVIRONMENT_REQUIREMENT
                                .apply(GTMedicalConditions.CARBON_MONOXIDE_POISONING, 100 * tier),
                                GTRecipeModifiers.PROCESSING)
                                .conditionalTooltip(defaultEnvironmentRequirement(),
                                        GTPMConfigHolder.INSTANCE.gameplay.environmentalHazards);
                    }
                    return builder
                            .primaryTooltip(primaryTooltip.apply(tier))
                            .localization(text -> {
                                text.source("%s %s %s".formatted(VLVH[tier], toEnglishName(name), VLVT[tier]));
                                var recipeName = recipeType.getLocalization();
                                if (recipeName != null) {
                                    String chinese = recipeName.translations().get(MinecraftLocale.ZH_CN);
                                    if (chinese != null) {
                                        text.translation(MinecraftLocale.ZH_CN,
                                                VLVH_ZH[tier] + chinese + VLVT_ZH[tier]);
                                    }
                                }
                            })
                            .editableUI(SimpleTieredMachine.EDITABLE_UI_CREATOR.apply(GTPM.id(name), recipeType))
                            .rotationState(RotationState.NON_Y_AXIS)
                            .recipeType(recipeType)
                            .workableTieredHullModel(GTPM.id("block/machines/" + name))
                            .tips(workableTiered(tier, GTValues.V[tier], GTValues.V[tier] * 64, recipeType,
                                    tankScalingFunction.applyAsInt(tier), true))
                            .register();
                },
                tiers);
    }

    public static MachineDefinition[] registerTieredMachines(String name,
                                                             Function<BlockEntityCreationInfo, MetaMachine> factory,
                                                             BiFunction<Integer, MachineBuilder<MachineDefinition, ?>, MachineDefinition> builder,
                                                             int... tiers) {
        MachineDefinition[] definitions = new MachineDefinition[GTValues.TIER_COUNT];
        for (int tier : tiers) {
            var register = REGISTRATE
                    .machine(GTValues.VN[tier].toLowerCase(Locale.ROOT) + "_" + name, factory)
                    .tier(tier);
            definitions[tier] = builder.apply(tier, register);
        }
        return definitions;
    }

    public static Pair<MachineDefinition, MachineDefinition> registerSteamMachines(String name,
                                                                                   BiFunction<BlockEntityCreationInfo, Boolean, MetaMachine> factory,
                                                                                   BiFunction<Boolean, MachineBuilder<MachineDefinition, ?>, MachineDefinition> builder) {
        String chinese = switch (name) {
            case "steam_alloy_smelter" -> "蒸汽合金炉";
            case "steam_compressor" -> "蒸汽压缩机";
            case "steam_extractor" -> "蒸汽提取机";
            case "steam_forge_hammer" -> "蒸汽锻造锤";
            case "steam_furnace" -> "蒸汽熔炉";
            case "steam_liquid_boiler" -> "蒸汽液体燃料锅炉";
            case "steam_macerator" -> "蒸汽研磨机";
            case "steam_miner" -> "蒸汽采矿机";
            case "steam_rock_crusher" -> "蒸汽碎岩机";
            case "steam_solar_boiler" -> "蒸汽太阳能锅炉";
            case "steam_solid_boiler" -> "蒸汽固体燃料锅炉";
            default -> null;
        };
        MachineDefinition lowTier = builder.apply(false,
                REGISTRATE.machine("lp_%s".formatted(name), holder -> factory.apply(holder, false))
                        .localization(text -> {
                            text.source("Low Pressure " + FormattingUtil.toEnglishName(name));
                            if (chinese != null) text.translation(MinecraftLocale.ZH_CN, "低压" + chinese);
                        })
                        .tier(0));
        MachineDefinition highTier = builder.apply(true,
                REGISTRATE.machine("hp_%s".formatted(name), holder -> factory.apply(holder, true))
                        .localization(text -> {
                            text.source("High Pressure " + FormattingUtil.toEnglishName(name));
                            if (chinese != null) text.translation(MinecraftLocale.ZH_CN, "高压" + chinese);
                        })
                        .tier(1));
        return Pair.of(lowTier, highTier);
    }

    public static MachineDefinition[] registerFluidHatches(String name, String displayName, TipSpec description,
                                                           IO io, int initialCapacity, int slots,
                                                           int[] tiers, PartAbility... abilities) {
        final String pipeOverlay;
        if (slots >= 9) {
            pipeOverlay = "overlay_pipe_9x";
        } else if (slots >= 4) {
            pipeOverlay = "overlay_pipe_4x";
        } else {
            pipeOverlay = null;
        }
        final String ioOverlay = io == OUT ? OVERLAY_FLUID_HATCH_OUTPUT : OVERLAY_FLUID_HATCH_INPUT;
        final String emissiveOverlay = io == OUT ? "overlay_pipe_out_emissive" : "overlay_pipe_in_emissive";
        return registerTieredMachines(name,
                holder -> new FluidHatchPartMachine(holder, io, initialCapacity, slots),
                (tier, builder) -> builder
                        .localization(text -> {
                            text.source(VNF[tier] + ' ' + displayName);
                            String chinese = switch (displayName) {
                                case "Input Hatch" -> "输入仓";
                                case "Quadruple Input Hatch" -> "四重输入仓";
                                case "Nonuple Input Hatch" -> "九重输入仓";
                                case "Output Hatch" -> "输出仓";
                                case "Quadruple Output Hatch" -> "四重输出仓";
                                case "Nonuple Output Hatch" -> "九重输出仓";
                                default -> null;
                            };
                            if (chinese != null) text.translation(MinecraftLocale.ZH_CN, VNF[tier] + "§r" + chinese);
                        })
                        .rotationState(RotationState.ALL)
                        .colorOverlayTieredHullModel(ioOverlay, pipeOverlay, emissiveOverlay)
                        .abilities(abilities)
                        .modelProperty(IS_FORMED, false)
                        .tips(PartTooltips.fluidHatch(description, tier, initialCapacity, slots))
                        .allowCoverOnFront(true)
                        .register(),
                tiers);
    }

    public static MachineDefinition[] registerTransformerMachines(String langName, int baseAmp) {
        return registerTieredMachines("transformer_%da".formatted(baseAmp),
                holder -> new TransformerMachine(holder, baseAmp),
                (tier, builder) -> builder
                        .rotationState(RotationState.ALL)
                        .itemColor((itemStack, index) -> switch (index) {
                            case 1 -> GTPMConfigHolder.INSTANCE.client.getDefaultPaintingColor();
                            case 2 -> VC[tier + 1];
                            case 3 -> VC[tier];
                            default -> -1;
                        })
                        .modelProperty(GTMachineModelProperties.IS_TRANSFORM_UP, false)
                        .model(createTransformerModel(baseAmp))
                        .localization(text -> {
                            text.source(
                                    "%s %sTransformer".formatted(VCF[tier] + VOLTAGE_NAMES[tier] + ChatFormatting.RESET,
                                            langName.isEmpty() ? "" : langName + " "));
                            String type = switch (langName) {
                                case "" -> "变压器";
                                case "Hi-Amp (2x)" -> "进阶变压器";
                                case "Hi-Amp (4x)" -> "高流变压器";
                                case "Power" -> "高能变压器";
                                default -> null;
                            };
                            if (type != null) {
                                text.translation(MinecraftLocale.ZH_CN,
                                        "%s%s（%s§r）".formatted(VOLTAGE_NAMES_ZH[tier], type,
                                                VNF[tier].replace("§l", "")));
                            }
                        })
                        .tip(TipRole.FEATURE, "gtpm.machine.transformer.description")
                        .tip(TipRole.STAT, "gtpm.machine.transformer.tooltip_transform_down",
                                baseAmp, NumberUtils.formatGrouped(GTValues.V[tier + 1]),
                                GTValues.VNF[tier + 1],
                                baseAmp * 4, NumberUtils.formatGrouped(GTValues.V[tier]),
                                GTValues.VNF[tier])
                        .tip(TipRole.STAT, "gtpm.machine.transformer.tooltip_transform_up",
                                baseAmp * 4, NumberUtils.formatGrouped(GTValues.V[tier]), GTValues.VNF[tier],
                                baseAmp, NumberUtils.formatGrouped(GTValues.V[tier + 1]),
                                GTValues.VNF[tier + 1])
                        .tip(TipRole.KEY, "gtpm.machine.transformer.tooltip_tool_usage")
                        .register(),
                GTValues.tiersBetween(ULV, OpV));
        // UHV not needed, as a UV transformer transforms up to UHV
    }

    public static MachineDefinition[] registerSimpleGenerator(String name,
                                                              GTRecipeType recipeType,
                                                              Int2IntFunction tankScalingFunction,
                                                              float hazardStrengthPerOperation,
                                                              int... tiers) {
        return registerTieredMachines(name,
                holder -> new SimpleGeneratorMachine(holder, hazardStrengthPerOperation * holder.machineTier(),
                        tankScalingFunction),
                (tier, builder) -> builder
                        .localization(text -> {
                            text.source("%s %s Generator %s".formatted(VLVH[tier], toEnglishName(name), VLVT[tier]));
                            String chinese = switch (name) {
                                case "combustion" -> "内燃发电机";
                                case "steam_turbine" -> "蒸汽轮机";
                                case "gas_turbine" -> "燃气轮机";
                                default -> null;
                            };
                            if (chinese != null)
                                text.translation(MinecraftLocale.ZH_CN, VLVH_ZH[tier] + chinese + VLVT_ZH[tier]);
                        })
                        .editableUI(SimpleGeneratorMachine.EDITABLE_UI_CREATOR.apply(GTPM.id(name), recipeType))
                        .rotationState(RotationState.ALL)
                        .recipeType(recipeType)
                        .recipeModifier(SimpleGeneratorMachine::recipeModifier, true)
                        .addOutputLimit(ItemRecipeCapability.CAP, 0)
                        .addOutputLimit(FluidRecipeCapability.CAP, 0)
                        .simpleGeneratorModel(GTPM.id("block/generators/" + name))
                        .tips(workableTiered(tier, GTValues.V[tier], GTValues.V[tier] * 64, recipeType,
                                tankScalingFunction.applyAsInt(tier), false))
                        .register(),
                tiers);
    }

    public static Pair<MachineDefinition, MachineDefinition> registerSimpleSteamMachines(String name,
                                                                                         GTRecipeType recipeType) {
        return registerSteamMachines("steam_" + name, SimpleSteamMachine::new,
                (pressure, builder) -> builder
                        .rotationState(RotationState.ALL)
                        .recipeType(recipeType)
                        .recipeModifier(SimpleSteamMachine::recipeModifier)
                        .modelProperty(GTMachineModelProperties.VENT_DIRECTION, RelativeDirection.BACK)
                        .workableSteamHullModel(pressure, GTPM.id("block/machines/" + name))
                        .register());
    }

    public static MachineDefinition[] registerBatteryBuffer(int batterySlotSize) {
        return registerTieredMachines("battery_buffer_" + batterySlotSize + "x",
                holder -> new BatteryBufferMachine(holder, batterySlotSize),
                (tier, builder) -> builder
                        .rotationState(RotationState.ALL)
                        .model(GTMachineModels.createBatteryBufferModel(batterySlotSize))
                        .localization(text -> text
                                .source("%s %sx Battery Buffer".formatted(
                                        VCF[tier] + VOLTAGE_NAMES[tier] + ChatFormatting.RESET,
                                        batterySlotSize))
                                .translation(MinecraftLocale.ZH_CN,
                                        "%sx%s电池箱（%s§r）".formatted(batterySlotSize, VOLTAGE_NAMES_ZH[tier],
                                                VNF[tier])))
                        .tip(TipRole.STAT, "gtpm.universal.tooltip.item_storage_capacity",
                                batterySlotSize)
                        .tip(TipRole.STAT, "gtpm.universal.tooltip.voltage_in_out",
                                NumberUtils.formatGrouped(GTValues.V[tier]),
                                GTValues.VNF[tier])
                        .tip(TipRole.STAT, "gtpm.universal.tooltip.amperage_in_till",
                                batterySlotSize * BatteryBufferMachine.AMPS_PER_BATTERY_NORMAL)
                        .tip(TipRole.STAT, "gtpm.universal.tooltip.amperage_out_till", batterySlotSize)
                        .register(),
                ALL_TIERS);
    }

    public static MachineDefinition[] registerCharger(int itemSlotSize) {
        return registerTieredMachines("charger_" + itemSlotSize + "x",
                holder -> new BatteryBufferMachine(holder, itemSlotSize,
                        BatteryBufferMachine.AMPS_PER_BATTERY_CHARGER, 0),
                (tier, builder) -> builder
                        .rotationState(RotationState.ALL)
                        .modelProperty(GTMachineModelProperties.CHARGER_STATE, BatteryBufferMachine.State.IDLE)
                        .model(GTMachineModels.createChargerModel())
                        .localization(text -> text
                                .source("%s %sx Turbo Charger".formatted(
                                        VCF[tier] + VOLTAGE_NAMES[tier] + ChatFormatting.RESET,
                                        itemSlotSize))
                                .translation(MinecraftLocale.ZH_CN,
                                        "%sx%s闪聚充电箱（%s§r）".formatted(itemSlotSize, VOLTAGE_NAMES_ZH[tier],
                                                VNF[tier])))
                        .tip(TipRole.STAT, "gtpm.universal.tooltip.item_storage_capacity", itemSlotSize)
                        .tip(TipRole.STAT, "gtpm.universal.tooltip.voltage_in_out",
                                NumberUtils.formatGrouped(GTValues.V[tier]),
                                GTValues.VNF[tier])
                        .tip(TipRole.STAT, "gtpm.universal.tooltip.amperage_in_till",
                                itemSlotSize * BatteryBufferMachine.AMPS_PER_BATTERY_CHARGER)
                        .register(),
                ALL_TIERS);
    }

    public static MachineDefinition[] registerConverter(int amperage) {
        final var tab = REGISTRATE.creativeModeTab();

        if (!GTPMConfigHolder.INSTANCE.compat.energy.enableFEConverters) {
            REGISTRATE.creativeModeTab(() -> null);
        }

        MachineDefinition[] converters = registerTieredMachines(amperage + "a_energy_converter",
                holder -> new ConverterMachine(holder, amperage),
                (tier, builder) -> builder
                        .rotationState(RotationState.ALL)
                        .localization(text -> text
                                .source("%s %s§eA§r Energy Converter".formatted(
                                        VCF[tier] + VN[tier] + ChatFormatting.RESET,
                                        amperage))
                                .translation(MinecraftLocale.ZH_CN, "%d§e安§r%s§r能量转换器".formatted(amperage, VNF[tier])))
                        .modelProperty(GTMachineModelProperties.IS_FE_TO_EU, false)
                        .model(GTMachineModels.createConverterModel(amperage))
                        .tip(TipRole.FEATURE, "gtpm.machine.energy_converter.description")
                        .tip(TipRole.STAT, "gtpm.machine.energy_converter.tooltip_conversion_native",
                                FeCompat.toFeLong(V[tier] * amperage,
                                        FeCompat.ratio(true)),
                                amperage, V[tier], GTValues.VNF[tier])
                        .tip(TipRole.STAT, "gtpm.machine.energy_converter.tooltip_conversion_eu", amperage,
                                V[tier], GTValues.VNF[tier],
                                FeCompat.toFeLong(V[tier] * amperage,
                                        FeCompat.ratio(false)))
                        .tip(TipRole.KEY, "gtpm.machine.energy_converter.tooltip_tool_usage")
                        .register(),
                ALL_TIERS);

        if (!GTPMConfigHolder.INSTANCE.compat.energy.enableFEConverters) {
            REGISTRATE.creativeModeTab(() -> tab);
        }
        return converters;
    }

    public static MachineDefinition[] registerLaserHatch(IO io, int amperage, PartAbility ability) {
        String name = io == IN ? "target" : "source";
        return registerTieredMachines(amperage + "a_laser_" + name + "_hatch",
                holder -> new LaserHatchPartMachine(holder, io, amperage), (tier, builder) -> builder
                        .localization(text -> text
                                .source(VNF[tier] + "§r " + NumberUtils.formatGrouped(amperage) + "§eA§r Laser " +
                                        FormattingUtil.toEnglishName(name) + " Hatch")
                                .translation(MinecraftLocale.ZH_CN, "%d§e安§r%s§r激光%s仓".formatted(amperage, VNF[tier],
                                        io == IN ? "靶" : "源")))
                        .rotationState(RotationState.ALL)
                        .tips(EnergyHatchTooltips.laserHatch(tier, io, amperage))
                        .abilities(ability)
                        .modelProperty(IS_FORMED, false)
                        .overlayTieredHullModel("laser_" + name + "_hatch")
                        .register(),
                HIGH_TIERS);
    }

    public static MachineBuilder<MachineDefinition, ?> crate(Material material, int capacity) {
        final boolean wooden = material.hasProperty(PropertyKey.WOOD);

        return REGISTRATE.machine(material.getName() + "_crate", holder -> new CrateMachine(holder, material, capacity))
                .rotationState(RotationState.NONE)
                .tip(TipRole.STAT, "gtpm.universal.tooltip.item_storage_capacity", capacity)
                .modelProperty(GTMachineModelProperties.IS_TAPED, false)
                .model(GTMachineModels.createCrateModel(wooden))
                .paintingColor(wooden ? 0xFFFFFF : material.getMaterialRGB())
                .itemColor((s, t) -> wooden ? 0xFFFFFF : material.getMaterialRGB());
    }

    public static MachineBuilder<MachineDefinition, ?> drum(Material material, int capacity) {
        boolean wooden = material.hasProperty(PropertyKey.WOOD);
        var builder = REGISTRATE
                .machine(material.getName() + "_drum", MachineDefinition::new,
                        MetaMachineBlock::new,
                        (holder, prop) -> new DrumMachineItem(holder, prop, material, capacity),
                        info -> new DrumMachine(info, material, capacity))
                .rotationState(RotationState.NONE)
                .simpleModel(GTPM.id("block/machine/template/drum/" + (wooden ? "wooden" : "metal") + "_drum"))
                .tips(StorageTooltips.tank(capacity))
                .paintingColor(wooden ? 0xFFFFFF : material.getMaterialRGB())
                .itemColor((s, i) -> wooden ? 0xFFFFFF : material.getMaterialRGB());
        if (material.hasProperty(PropertyKey.FLUID_PIPE)) {
            FluidPipeProperties filter = material.getProperty(PropertyKey.FLUID_PIPE);
            builder.tips(TipSpec.builder().dynamic((context, lines) -> {
                int first = lines.size();
                filter.appendTooltips(lines, false, true);
                TipRole role = context.expanded() ? TipRole.STAT : TipRole.KEY;
                for (int i = first; i < lines.size(); i++) {
                    lines.set(i, new TipLine(lines.get(i), role, null, TipSlot.CONTROLS));
                }
            }).build());
        }
        return builder;
    }

    public static MachineDefinition[] registerQuantumTanks(String name, int... tiers) {
        MachineDefinition[] definitions = new MachineDefinition[GTValues.TIER_COUNT];
        for (int tier : tiers) {
            long maxAmount = 4000 * FluidType.BUCKET_VOLUME * (long) Math.pow(2, tier - 1);
            var register = REGISTRATE.machine(
                    GTValues.VN[tier].toLowerCase(Locale.ROOT) + "_" + name,
                    MachineDefinition::new,
                    MetaMachineBlock::new, QuantumTankMachineItem::new,
                    holder -> new QuantumTankMachine(holder, maxAmount))
                    .localization(text -> {
                        text.source(toEnglishName(name) + " " + LVT[tier]);
                        String chinese = switch (name) {
                            case "quantum_tank" -> "量子缸";
                            case "super_tank" -> "超级缸";
                            default -> null;
                        };
                        if (chinese != null) text.translation(MinecraftLocale.ZH_CN, chinese + " " + LVT[tier]);
                    })
                    .blockProp(Block.Properties::dynamicShape)
                    .rotationState(RotationState.ALL)
                    .allowExtendedFacing(true)
                    .model(createTieredHullMachineModel(GTPM.id("block/machine/template/quantum/quantum_tank"))
                            .andThen(b -> b.addDynamicRenderer(DynamicRenderHelper::createQuantumTankRender)))
                    .hasBER(true)
                    .tips(StorageTooltips.tank(maxAmount))
                    .tier(tier)
                    .register();
            QuantumTankMachine.TANK_CAPACITY.put(register, maxAmount);
            definitions[tier] = register;
        }
        return definitions;
    }

    public static MachineDefinition[] registerQuantumChests(String name, int... tiers) {
        return registerTieredMachines(name,
                holder -> {
                    int tier = holder.machineTier();
                    return new QuantumChestMachine(holder,
                            tier == MAX ? Long.MAX_VALUE : 4_000_000 * (long) Math.pow(2, tier - 1));
                },
                (tier, builder) -> builder
                        .localization(text -> {
                            text.source(toEnglishName(name) + " " + LVT[tier]);
                            String chinese = switch (name) {
                                case "quantum_chest" -> "量子箱";
                                case "super_chest" -> "超级箱";
                                default -> null;
                            };
                            if (chinese != null) text.translation(MinecraftLocale.ZH_CN, chinese + " " + LVT[tier]);
                        })
                        .blockProp(Block.Properties::dynamicShape)
                        .rotationState(RotationState.ALL)
                        .allowExtendedFacing(true)
                        .model(createTieredHullMachineModel(GTPM.id("block/machine/template/quantum/quantum_chest"))
                                .andThen(
                                        b -> b.addDynamicRenderer(DynamicRenderHelper::createQuantumChestRender)))
                        .hasBER(true)
                        .tips(StorageTooltips.chest(tier == MAX ? Long.MAX_VALUE :
                                4_000_000 * (long) Math.pow(2, tier - 1)))
                        .register(),
                tiers);
    }

    //////////////////////////////////////
    // ********** Misc **********//
    //////////////////////////////////////
    // multi register helpers

    static final ResourceLocation MULTIBLOCK_TANK_OVERLAY = GTPM.id("block/multiblock/multiblock_tank");
    static final ResourceLocation TANK_VALVE_OVERLAY = GTPM.id("block/multiblock/tank_valve");

    static MultiblockMachineBuilder<?, ?> multiblockTank(String name, int capacity,
                                                         Supplier<Block> casing, @Nullable PropertyFluidFilter filter) {
        var builder = REGISTRATE.multiblock(name, holder -> new MultiblockTankMachine(holder, capacity, filter))
                .tip(TipRole.FEATURE, "gtpm.machine.multiblock.tank.tooltip")
                .tip(TipRole.STAT, "gtpm.universal.tooltip.fluid_storage_capacity",
                        NumberUtils.formatGrouped(capacity));
        if (filter != null) {
            builder.tip(TipRole.STAT, "gtpm.fluid_pipe.max_temperature",
                    FormattingUtil.formatTemperature(filter.getMaxFluidTemperature()));
        }
        return builder
                .rotationState(RotationState.ALL)
                .recipeType(DUMMY_RECIPES)
                .pattern(MultiblockControllerMachine.DEFAULT_STRUCTURE,
                        definition -> PatternBuilder.start(definition)
                                .appendDefinition()
                                .build())
                .appearanceBlock(casing);
    }

    static MachineBuilder<MachineDefinition, ?> tankValve(String name, boolean isMetal) {
        return REGISTRATE
                .machine(name, holder -> new TankValvePartMachine(holder, isMetal))
                .tips(PartTooltips.TANK_VALVE)
                .rotationState(RotationState.ALL);
    }

    public static MultiblockMachineDefinition[] registerTieredMultis(String name,
                                                                     Function<BlockEntityCreationInfo, MultiblockControllerMachine> factory,
                                                                     BiFunction<Integer, MultiblockMachineBuilder<?, ?>, MultiblockMachineDefinition> builder,
                                                                     int... tiers) {
        MultiblockMachineDefinition[] definitions = new MultiblockMachineDefinition[GTValues.TIER_COUNT];
        for (int tier : tiers) {
            var register = REGISTRATE
                    .multiblock(GTValues.VN[tier].toLowerCase(Locale.ROOT) + "_" + name, factory::apply)
                    .tier(tier);
            definitions[tier] = builder.apply(tier, register);
        }
        return definitions;
    }

    static MultiblockMachineBuilder<?, ?> largeBoiler(String name,
                                                      Supplier<? extends Block> casing,
                                                      Supplier<? extends Block> fireBox,
                                                      ResourceLocation texture, BoilerFireboxType firebox,
                                                      int maxTemperature, int heatSpeed) {
        // spotless:off
        return REGISTRATE
                .multiblock("%s_large_boiler".formatted(name),
                        holder -> new LargeBoilerMachine(holder, maxTemperature, heatSpeed))
                .allowExtendedFacing(false)
                .rotationState(RotationState.NON_Y_AXIS)
                .recipeType(GTRecipeTypes.LARGE_BOILER_RECIPES)
                .recipeModifier(LargeBoilerMachine::recipeModifier, true)
                .appearanceBlock(casing)
                .partAppearance((controller, part, side) ->
                        controller.self().getBlockPos().below().getY() == part.self().getBlockPos().getY() ?
                                         fireBox.get().defaultBlockState() : casing.get().defaultBlockState())
                .pattern(MultiblockControllerMachine.DEFAULT_STRUCTURE, definition -> PatternBuilder.start(definition)
                        .appendDefinition()
                        .build())
                .recoveryItems(
                        () -> new ItemLike[] {
                                GTMaterialItems.MATERIAL_ITEMS.get(TagPrefix.dustTiny, GTMaterials.Ash).get() })
                .modelProperty(GTMachineModelProperties.RECIPE_LOGIC_STATUS, WorkLogic.Status.IDLE)
                .model(createWorkableCasingMachineModel(texture,
                        GTPM.id("block/multiblock/generator/large_%s_boiler".formatted(name)))
                        .andThen(b -> b.addDynamicRenderer(() -> DynamicRenderHelper.makeBoilerPartRender(firebox, casing))))
                .tip(TipRole.STAT, "gtpm.multiblock.large_boiler.max_temperature",
                        TipSpec.count(maxTemperature + 274), TipSpec.count(maxTemperature))
                .tip(TipRole.REQUIREMENT, "gtpm.multiblock.large_boiler.heat_time_tooltip",
                        TipSpec.count(maxTemperature / heatSpeed / 20))
                .tip(TipRole.WARNING, "gtpm.multiblock.large_boiler.explosion_tooltip");
        // spotless:on
    }

    static MultiblockMachineBuilder<?, ?> largeCombustionEngine(String name, int tier,
                                                                Supplier<? extends Block> casing,
                                                                ResourceLocation casingTexture,
                                                                ResourceLocation overlayModel) {
        return REGISTRATE.multiblock(name, LargeCombustionEngineMachine::new)
                .tier(tier)
                .rotationState(RotationState.ALL)
                .recipeType(GTRecipeTypes.COMBUSTION_GENERATOR_FUELS)
                .generator(true)
                .recipeModifier(LargeCombustionEngineMachine::recipeModifier, true)
                .appearanceBlock(casing)
                .pattern(MultiblockControllerMachine.DEFAULT_STRUCTURE,
                        definition -> PatternBuilder.start(definition)
                                .appendDefinition()
                                .build())
                .recoveryItems(
                        () -> new ItemLike[] {
                                GTMaterialItems.MATERIAL_ITEMS.get(TagPrefix.dustTiny, GTMaterials.Ash).get() })
                .workableCasingModel(casingTexture, overlayModel)
                .tip(TipRole.HEADING, "gtpm.machine.generator.production")
                .tip(TipRole.FEATURE, "gtpm.universal.tooltip.base_production_eut", production(V[tier]))
                .tip(TipRole.REQUIREMENT, "gtpm.universal.tooltip.uses_per_hour_lubricant", FluidType.BUCKET_VOLUME)
                .tip(TipRole.BONUS, tier > EV ? "gtpm.machine.large_combustion_engine.tooltip.boost_extreme" :
                        "gtpm.machine.large_combustion_engine.tooltip.boost_regular",
                        production(V[tier] * (tier > EV ? 4 : 3)));
    }

    static MultiblockMachineBuilder<?, ?> largeTurbine(String name, int tier, GTRecipeType recipeType,
                                                       Supplier<? extends Block> casing,
                                                       ResourceLocation casingTexture, ResourceLocation overlayModel) {
        return REGISTRATE.multiblock(name, LargeTurbineMachine::new).tier(tier)
                .rotationState(RotationState.ALL)
                .recipeType(recipeType)
                .generator(true)
                .recipeModifier(LargeTurbineMachine::recipeModifier, true)
                .appearanceBlock(casing)
                .pattern(MultiblockControllerMachine.DEFAULT_STRUCTURE,
                        definition -> PatternBuilder.start(definition)
                                .appendDefinition()
                                .build())
                .recoveryItems(
                        () -> new ItemLike[] {
                                GTMaterialItems.MATERIAL_ITEMS.get(TagPrefix.dustTiny, GTMaterials.Ash).get() })
                .workableCasingModel(casingTexture, overlayModel)
                .tip(TipRole.HEADING, "gtpm.machine.generator.production")
                .tip(TipRole.FEATURE, "gtpm.universal.tooltip.base_production_eut", production(V[tier] * 2))
                .tip(TipRole.BONUS, "gtpm.multiblock.turbine.efficiency_tooltip", VNF[tier]);
    }

    private static Component production(long eut) {
        return Component.literal(NumberUtils.formatGrouped(eut) + " EU/t").withStyle(ChatFormatting.YELLOW);
    }

    public static TipSpec auxiliaryPower(int tier) {
        return TipSpec.builder()
                .line(TipSlot.FEATURES, TipRole.STAT, Component.translatable("gtpm.universal.tooltip.voltage_in",
                        NumberUtils.formatGrouped(V[tier]), VNF[tier]))
                .line(TipSlot.FEATURES, TipRole.STAT,
                        Component.translatable("gtpm.universal.tooltip.energy_storage_capacity",
                                NumberUtils.formatGrouped(V[tier] * 64L)).withStyle(ChatFormatting.WHITE))
                .build();
    }

    public static Component explosion() {
        if (GTPMConfigHolder.INSTANCE.machines.shouldWeatherOrTerrainExplosion)
            return Component.translatable("gtpm.universal.tooltip.terrain_resist");
        return null;
    }

    public static Component environmentRequirement(MedicalCondition condition) {
        return Component.translatable("gtpm.recipe.environmental_hazard.reverse",
                Component.translatable("gtpm.medical_condition." + condition.name));
    }

    public static Component defaultEnvironmentRequirement() {
        return environmentRequirement(GTMedicalConditions.CARBON_MONOXIDE_POISONING);
    }

    public static TipSpec workableTiered(int tier, long voltage, long energyCapacity, GTRecipeType recipeType,
                                         long tankCapacity, boolean input) {
        var tips = TipSpec.builder()
                .line(TipRole.STAT, Component.translatable(input ? "gtpm.universal.tooltip.voltage_in" :
                        "gtpm.universal.tooltip.voltage_out", NumberUtils.formatGrouped(voltage), GTValues.VNF[tier])
                        .withStyle(ChatFormatting.WHITE));
        if (!input) {
            tips.line(TipRole.STAT, Component.translatable("gtpm.machine.generator.output_current",
                    TipSpec.value(TieredEnergyMachine.DEFAULT_AMPERAGE + " A")));
        }
        tips.line(TipRole.STAT, Component.translatable("gtpm.universal.tooltip.energy_storage_capacity",
                NumberUtils.formatGrouped(energyCapacity)).withStyle(ChatFormatting.WHITE));
        if (recipeType.getMaxInputs(FluidRecipeCapability.CAP) > 0 ||
                recipeType.getMaxOutputs(FluidRecipeCapability.CAP) > 0) {
            tips.line(TipRole.STAT, Component.translatable("gtpm.machine.workable.fluid_capacity",
                    TipSpec.value(NumberUtils.formatGrouped(tankCapacity) + " mB")).withColor(0x7A8CFF));
        }
        if (input) tips.include(SimpleTieredMachine.OVERCLOCK.tips());
        return tips.build();
    }

    public static void init() {}
}
