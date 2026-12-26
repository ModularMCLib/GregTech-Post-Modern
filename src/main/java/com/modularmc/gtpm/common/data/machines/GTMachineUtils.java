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
import com.modularmc.gtpm.api.registry.registrate.GTRegistrate;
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
import com.modularmc.registrate.localization.annotation.Trans;
import com.modularmc.registrate.localization.annotation.Translation;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.FluidType;

import it.unimi.dsi.fastutil.Pair;
import it.unimi.dsi.fastutil.ints.Int2IntFunction;
import it.unimi.dsi.fastutil.objects.Object2IntArrayMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.function.BiConsumer;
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

    public static Object2IntMap<MachineDefinition> DRUM_CAPACITY = new Object2IntArrayMap<>();

    public static final PartAbility[] DUAL_INPUT_HATCH_ABILITIES = new PartAbility[] {
            PartAbility.IMPORT_ITEMS, PartAbility.IMPORT_FLUIDS,
    };

    public static final PartAbility[] DUAL_OUTPUT_HATCH_ABILITIES = new PartAbility[] {
            PartAbility.EXPORT_ITEMS, PartAbility.EXPORT_FLUIDS,
    };

    public static MachineDefinition[] registerSimpleMachines(String name, GTRecipeType recipeType,
                                                             Int2IntFunction tankScalingFunction,
                                                             boolean hasPollutionDebuff) {
        return registerSimpleMachines(REGISTRATE, name, recipeType, tankScalingFunction, hasPollutionDebuff);
    }

    public static MachineDefinition[] registerSimpleMachines(GTRegistrate registrate, String name,
                                                             GTRecipeType recipeType,
                                                             Int2IntFunction tankScalingFunction,
                                                             boolean hasPollutionDebuff) {
        return registerSimpleMachines(registrate, name, recipeType, tankScalingFunction, hasPollutionDebuff,
                ELECTRIC_TIERS);
    }

    public static MachineDefinition[] registerSimpleMachines(String name, GTRecipeType recipeType,
                                                             Int2IntFunction tankScalingFunction) {
        return registerSimpleMachines(REGISTRATE, name, recipeType, tankScalingFunction);
    }

    public static MachineDefinition[] registerSimpleMachines(GTRegistrate registrate, String name,
                                                             GTRecipeType recipeType,
                                                             Int2IntFunction tankScalingFunction) {
        return registerSimpleMachines(registrate, name, recipeType, tankScalingFunction, false);
    }

    public static MachineDefinition[] registerSimpleMachines(String name, GTRecipeType recipeType) {
        return registerSimpleMachines(REGISTRATE, name, recipeType);
    }

    public static MachineDefinition[] registerSimpleMachines(GTRegistrate registrate, String name,
                                                             GTRecipeType recipeType) {
        return registerSimpleMachines(registrate, name, recipeType, defaultTankSizeFunction);
    }

    public static MachineDefinition[] registerSimpleMachines(GTRegistrate registrate,
                                                             String name,
                                                             GTRecipeType recipeType,
                                                             Int2IntFunction tankScalingFunction,
                                                             boolean hasPollutionDebuff,
                                                             int... tiers) {
        return registerSimpleMachines(registrate, name, recipeType, tankScalingFunction, hasPollutionDebuff,
                tier -> null, tiers);
    }

    public static MachineDefinition[] registerSimpleMachines(GTRegistrate registrate,
                                                             String name,
                                                             GTRecipeType recipeType,
                                                             Int2IntFunction tankScalingFunction,
                                                             boolean hasPollutionDebuff,
                                                             IntFunction<@Nullable Consumer<LocalizationDeclaration.Builder>> primaryTooltip,
                                                             int... tiers) {
        return registerTieredMachines(registrate, name,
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
        return registerTieredMachines(REGISTRATE, name, factory, builder, tiers);
    }

    public static MachineDefinition[] registerTieredMachines(GTRegistrate registrate,
                                                             String name,
                                                             Function<BlockEntityCreationInfo, MetaMachine> factory,
                                                             BiFunction<Integer, MachineBuilder<MachineDefinition, ?>, MachineDefinition> builder,
                                                             int... tiers) {
        MachineDefinition[] definitions = new MachineDefinition[GTValues.TIER_COUNT];
        for (int tier : tiers) {
            var register = registrate
                    .machine(GTValues.VN[tier].toLowerCase(Locale.ROOT) + "_" + name, factory)
                    .tier(tier);
            definitions[tier] = builder.apply(tier, register);
        }
        return definitions;
    }

    public static Pair<MachineDefinition, MachineDefinition> registerSteamMachines(String name,
                                                                                   BiFunction<BlockEntityCreationInfo, Boolean, MetaMachine> factory,
                                                                                   BiFunction<Boolean, MachineBuilder<MachineDefinition, ?>, MachineDefinition> builder) {
        return registerSteamMachines(REGISTRATE, name, factory, builder);
    }

    public static Pair<MachineDefinition, MachineDefinition> registerSteamMachines(GTRegistrate registrate, String name,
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
                registrate.machine("lp_%s".formatted(name), holder -> factory.apply(holder, false))
                        .localization(text -> {
                            text.source("Low Pressure " + FormattingUtil.toEnglishName(name));
                            if (chinese != null) text.translation(MinecraftLocale.ZH_CN, "低压" + chinese);
                        })
                        .tier(0));
        MachineDefinition highTier = builder.apply(true,
                registrate.machine("hp_%s".formatted(name), holder -> factory.apply(holder, true))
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
        return registerFluidHatches(REGISTRATE, name, displayName, description, io, initialCapacity, slots, tiers,
                abilities);
    }

    public static MachineDefinition[] registerFluidHatches(GTRegistrate registrate, String name, String displayName,
                                                           TipSpec description,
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
        return registerTieredMachines(registrate, name,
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

    @Trans(source = "§7Transforms Energy between voltage tiers",
           translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§7转换能量的电压等级"))
    private static final String TRANSFORMER_DESCRIPTION_KEY = "gtpm.machine.transformer.description";

    @Trans(source = "Starts as §fTransform Down§7, use Screwdriver to change",
           translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                       text = "默认§f降压§r，使用螺丝刀切换。"))
    private static final String TRANSFORMER_TOOL_USAGE_KEY = "gtpm.machine.transformer.tooltip_tool_usage";

    @Trans(source = "§aTransform Down: §f%sA %s EU (%s§7) -> %sA %s EU (%s§7)",
           translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                       text = "§a降压：§f%sA %s EU（%s§7）-> %sA %s EU（%s§7）"))
    private static final String TRANSFORMER_STEP_DOWN_KEY = "gtpm.machine.transformer.tooltip_transform_down";

    @Trans(source = "§cTransform Up: §f%sA %s EU (%s§7) -> %sA %s EU (%s§7)",
           translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                       text = "§c升压：§f%sA %s EU（%s§7）-> %sA %s EU（%s§7）"))
    private static final String TRANSFORMER_STEP_UP_KEY = "gtpm.machine.transformer.tooltip_transform_up";

    public static MachineDefinition[] registerTransformerMachines(String langName, int baseAmp) {
        return registerTransformerMachines(REGISTRATE, langName, baseAmp);
    }

    public static MachineDefinition[] registerTransformerMachines(GTRegistrate registrate, String langName,
                                                                  int baseAmp) {
        return registerTieredMachines(registrate, "transformer_%da".formatted(baseAmp),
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
                        .tip(TipRole.FEATURE, TRANSFORMER_DESCRIPTION_KEY)
                        .tip(TipRole.STAT, TRANSFORMER_STEP_DOWN_KEY,
                                baseAmp, NumberUtils.formatGrouped(GTValues.V[tier + 1]),
                                GTValues.VNF[tier + 1],
                                baseAmp * 4, NumberUtils.formatGrouped(GTValues.V[tier]),
                                GTValues.VNF[tier])
                        .tip(TipRole.STAT, TRANSFORMER_STEP_UP_KEY,
                                baseAmp * 4, NumberUtils.formatGrouped(GTValues.V[tier]), GTValues.VNF[tier],
                                baseAmp, NumberUtils.formatGrouped(GTValues.V[tier + 1]),
                                GTValues.VNF[tier + 1])
                        .tip(TipRole.KEY, TRANSFORMER_TOOL_USAGE_KEY)
                        .register(),
                GTValues.tiersBetween(ULV, OpV));
        // UHV not needed, as a UV transformer transforms up to UHV
    }

    public static MachineDefinition[] registerSimpleGenerator(String name,
                                                              GTRecipeType recipeType,
                                                              Int2IntFunction tankScalingFunction,
                                                              float hazardStrengthPerOperation,
                                                              int... tiers) {
        return registerSimpleGenerator(REGISTRATE, name, recipeType, tankScalingFunction, hazardStrengthPerOperation,
                tiers);
    }

    public static MachineDefinition[] registerSimpleGenerator(GTRegistrate registrate, String name,
                                                              GTRecipeType recipeType,
                                                              Int2IntFunction tankScalingFunction,
                                                              float hazardStrengthPerOperation,
                                                              int... tiers) {
        return registerTieredMachines(registrate, name,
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
        return registerSimpleSteamMachines(REGISTRATE, name, recipeType);
    }

    public static Pair<MachineDefinition, MachineDefinition> registerSimpleSteamMachines(GTRegistrate registrate,
                                                                                         String name,
                                                                                         GTRecipeType recipeType) {
        return registerSteamMachines(registrate, "steam_" + name, SimpleSteamMachine::new,
                (pressure, builder) -> builder
                        .rotationState(RotationState.ALL)
                        .recipeType(recipeType)
                        .recipeModifier(SimpleSteamMachine::recipeModifier)
                        .modelProperty(GTMachineModelProperties.VENT_DIRECTION, RelativeDirection.BACK)
                        .workableSteamHullModel(pressure, GTPM.id("block/machines/" + name))
                        .register());
    }

    @Trans(source = "§eAmperage IN up to: §f%sA",
           translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§e输入电流上限：§f%sA"))
    private static final String AMPERAGE_INPUT_LIMIT_KEY = "gtpm.universal.tooltip.amperage_in_till";

    @Trans(source = "§eAmperage OUT up to: §f%sA",
           translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§e输出电流上限：§f%sA"))
    private static final String AMPERAGE_OUTPUT_LIMIT_KEY = "gtpm.universal.tooltip.amperage_out_till";

    public static MachineDefinition[] registerBatteryBuffer(int batterySlotSize) {
        return registerBatteryBuffer(REGISTRATE, batterySlotSize);
    }

    public static MachineDefinition[] registerBatteryBuffer(GTRegistrate registrate, int batterySlotSize) {
        return registerTieredMachines(registrate, "battery_buffer_" + batterySlotSize + "x",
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
                        .tip(TipRole.STAT, AMPERAGE_INPUT_LIMIT_KEY,
                                batterySlotSize * BatteryBufferMachine.AMPS_PER_BATTERY_NORMAL)
                        .tip(TipRole.STAT, AMPERAGE_OUTPUT_LIMIT_KEY, batterySlotSize)
                        .register(),
                ALL_TIERS);
    }

    public static MachineDefinition[] registerCharger(int itemSlotSize) {
        return registerCharger(REGISTRATE, itemSlotSize);
    }

    public static MachineDefinition[] registerCharger(GTRegistrate registrate, int itemSlotSize) {
        return registerTieredMachines(registrate, "charger_" + itemSlotSize + "x",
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
                        .tip(TipRole.STAT, AMPERAGE_INPUT_LIMIT_KEY,
                                itemSlotSize * BatteryBufferMachine.AMPS_PER_BATTERY_CHARGER)
                        .register(),
                ALL_TIERS);
    }

    @Trans(source = "Converts Energy between EU and FE",
           translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "在EU和FE之间转换能量形式。"))
    private static final String CONVERTER_DESCRIPTION_KEY = "gtpm.machine.energy_converter.description";

    @Trans(source = "§aEU Conversion: §f%sA %s EU (%s§f) -> %s Native",
           translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                       text = "§aEU转换：§f%sA %s EU（%s§f）§7 -> %s FE"))
    private static final String CONVERTER_FROM_EU_KEY = "gtpm.machine.energy_converter.tooltip_conversion_eu";

    @Trans(source = "§cNative Conversion: §f%s FE -> %sA %s EU (%s§f)",
           translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                       text = "§cFE转换：§f%s FE -> %sA %s EU （%s§f）"))
    private static final String CONVERTER_TO_EU_KEY = "gtpm.machine.energy_converter.tooltip_conversion_native";

    @Trans(source = "Starts as §fFE Converter§7, use Soft Mallet to change",
           translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                       text = "默认§f转换为FE§r，使用软锤切换。"))
    private static final String CONVERTER_TOOL_USAGE_KEY = "gtpm.machine.energy_converter.tooltip_tool_usage";

    public static MachineDefinition[] registerConverter(int amperage) {
        return registerConverter(REGISTRATE, amperage);
    }

    public static MachineDefinition[] registerConverter(GTRegistrate registrate, int amperage) {
        final var tab = registrate.creativeModeTab();

        if (!GTPMConfigHolder.INSTANCE.compat.energy.enableFEConverters) {
            // REGISTRATE.creativeModeTab(null);
            registrate.creativeModeTab(() -> null);
        }

        MachineDefinition[] converters = registerTieredMachines(registrate, amperage + "a_energy_converter",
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
                        .tip(TipRole.FEATURE, CONVERTER_DESCRIPTION_KEY)
                        .tip(TipRole.STAT, CONVERTER_TO_EU_KEY,
                                FeCompat.toFeLong(V[tier] * amperage,
                                        FeCompat.ratio(true)),
                                amperage, V[tier], GTValues.VNF[tier])
                        .tip(TipRole.STAT, CONVERTER_FROM_EU_KEY, amperage,
                                V[tier], GTValues.VNF[tier],
                                FeCompat.toFeLong(V[tier] * amperage,
                                        FeCompat.ratio(false)))
                        .tip(TipRole.KEY, CONVERTER_TOOL_USAGE_KEY)
                        .register(),
                ALL_TIERS);

        if (!GTPMConfigHolder.INSTANCE.compat.energy.enableFEConverters) {
            // REGISTRATE.creativeModeTab(MACHINE);
            registrate.creativeModeTab(() -> tab);
        }
        return converters;
    }

    public static MachineDefinition[] registerLaserHatch(IO io, int amperage, PartAbility ability) {
        return registerLaserHatch(REGISTRATE, io, amperage, ability);
    }

    public static MachineDefinition[] registerLaserHatch(GTRegistrate registrate, IO io, int amperage,
                                                         PartAbility ability) {
        String name = io == IN ? "target" : "source";
        return registerTieredMachines(registrate, amperage + "a_laser_" + name + "_hatch",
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

    public static MachineDefinition registerCrate(Material material, int capacity, String lang) {
        return registerCrate(REGISTRATE, material, capacity, lang);
    }

    public static MachineDefinition registerCrate(GTRegistrate registrate, Material material, int capacity,
                                                  String lang) {
        return crate(registrate, material, capacity).langValue(lang).register();
    }

    public static MachineBuilder<MachineDefinition, ?> crate(GTRegistrate registrate, Material material, int capacity) {
        final boolean wooden = material.hasProperty(PropertyKey.WOOD);

        return registrate.machine(material.getName() + "_crate", holder -> new CrateMachine(holder, material, capacity))
                .rotationState(RotationState.NONE)
                .tip(TipRole.STAT, "gtpm.universal.tooltip.item_storage_capacity", capacity)
                .modelProperty(GTMachineModelProperties.IS_TAPED, false)
                .model(GTMachineModels.createCrateModel(wooden))
                .paintingColor(wooden ? 0xFFFFFF : material.getMaterialRGB())
                .itemColor((s, t) -> wooden ? 0xFFFFFF : material.getMaterialRGB());
    }

    public static MachineDefinition registerDrum(Material material, int capacity, String lang) {
        return registerDrum(REGISTRATE, material, capacity, lang);
    }

    public static MachineDefinition registerDrum(GTRegistrate registrate, Material material, int capacity,
                                                 String lang) {
        return registerDrum(registrate, material, builder -> builder.langValue(lang), capacity);
    }

    public static MachineDefinition registerDrum(Material material,
                                                 Consumer<MachineBuilder<MachineDefinition, ?>> configure,
                                                 int capacity) {
        return registerDrum(REGISTRATE, material, configure, capacity);
    }

    private static MachineDefinition registerDrum(GTRegistrate registrate, Material material,
                                                  Consumer<MachineBuilder<MachineDefinition, ?>> configure,
                                                  int capacity) {
        boolean wooden = material.hasProperty(PropertyKey.WOOD);
        var builder = registrate
                .machine(material.getName() + "_drum", MachineDefinition::new,
                        MetaMachineBlock::new,
                        (holder, prop) -> DrumMachineItem.create(holder, prop, material),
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
        configure.accept(builder);
        var definition = builder.register();
        DRUM_CAPACITY.put(definition, capacity);
        return definition;
    }

    public static MachineDefinition[] registerQuantumTanks(String name, int... tiers) {
        return registerQuantumTanks(REGISTRATE, name, tiers);
    }

    public static MachineDefinition[] registerQuantumTanks(GTRegistrate registrate, String name, int... tiers) {
        MachineDefinition[] definitions = new MachineDefinition[GTValues.TIER_COUNT];
        for (int tier : tiers) {
            long maxAmount = 4000 * FluidType.BUCKET_VOLUME * (long) Math.pow(2, tier - 1);
            var register = registrate.machine(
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
        return registerQuantumChests(REGISTRATE, name, tiers);
    }

    public static MachineDefinition[] registerQuantumChests(GTRegistrate registrate, String name, int... tiers) {
        return registerTieredMachines(registrate, name,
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

    public static MultiblockMachineDefinition registerMultiblockTank(String name, String displayName, int capacity,
                                                                     Supplier<Block> casing,
                                                                     Supplier<MetaMachineBlock> valve,
                                                                     @Nullable PropertyFluidFilter filter,
                                                                     BiConsumer<MultiblockMachineBuilder<?, ?>, ResourceLocation> rendererSetup) {
        return registerMultiblockTank(REGISTRATE, name, displayName, capacity, casing, valve, filter, rendererSetup);
    }

    public static MultiblockMachineDefinition registerMultiblockTank(GTRegistrate registrate, String name,
                                                                     String displayName, int capacity,
                                                                     Supplier<Block> casing,
                                                                     Supplier<MetaMachineBlock> valve,
                                                                     @Nullable PropertyFluidFilter filter,
                                                                     BiConsumer<MultiblockMachineBuilder<?, ?>, ResourceLocation> rendererSetup) {
        var builder = multiblockTank(registrate, name, capacity, casing, filter).langValue(displayName);
        rendererSetup.accept(builder, MULTIBLOCK_TANK_OVERLAY);
        return builder.register();
    }

    @Trans(source = "Fill and drain through the controller or tank valves.",
           translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "通过控制器或储罐阀门进行吞吐。"))
    private static final String MULTIBLOCK_TANK_TOOLTIP_KEY = "gtpm.machine.multiblock.tank.tooltip";

    @Trans(source = "§cTemperature Limit: §f%s",
           translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§c温度上限：§f%s"))
    private static final String FLUID_MAX_TEMPERATURE_KEY = "gtpm.fluid_pipe.max_temperature";

    static MultiblockMachineBuilder<?, ?> multiblockTank(GTRegistrate registrate, String name, int capacity,
                                                         Supplier<Block> casing, @Nullable PropertyFluidFilter filter) {
        var builder = registrate.multiblock(name, holder -> new MultiblockTankMachine(holder, capacity, filter))
                .tip(TipRole.FEATURE, MULTIBLOCK_TANK_TOOLTIP_KEY)
                .tip(TipRole.STAT, "gtpm.universal.tooltip.fluid_storage_capacity",
                        NumberUtils.formatGrouped(capacity));
        if (filter != null) {
            builder.tip(TipRole.STAT, FLUID_MAX_TEMPERATURE_KEY,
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

    public static MachineDefinition registerTankValve(String name, String displayName, boolean isMetal,
                                                      BiConsumer<MachineBuilder<?, ?>, ResourceLocation> rendererSetup) {
        return registerTankValve(REGISTRATE, name, displayName, isMetal, rendererSetup);
    }

    public static MachineDefinition registerTankValve(GTRegistrate registrate, String name, String displayName,
                                                      boolean isMetal,
                                                      BiConsumer<MachineBuilder<?, ?>, ResourceLocation> rendererSetup) {
        var builder = tankValve(registrate, name, isMetal).langValue(displayName);
        rendererSetup.accept(builder, TANK_VALVE_OVERLAY);
        return builder.register();
    }

    static MachineBuilder<MachineDefinition, ?> tankValve(GTRegistrate registrate, String name, boolean isMetal) {
        return registrate
                .machine(name, holder -> new TankValvePartMachine(holder, isMetal))
                .tips(PartTooltips.TANK_VALVE)
                .rotationState(RotationState.ALL);
    }

    public static MultiblockMachineDefinition[] registerTieredMultis(String name,
                                                                     Function<BlockEntityCreationInfo, MultiblockControllerMachine> factory,
                                                                     BiFunction<Integer, MultiblockMachineBuilder<?, ?>, MultiblockMachineDefinition> builder,
                                                                     int... tiers) {
        return registerTieredMultis(REGISTRATE, name, factory, builder, tiers);
    }

    public static MultiblockMachineDefinition[] registerTieredMultis(GTRegistrate registrate, String name,
                                                                     Function<BlockEntityCreationInfo, MultiblockControllerMachine> factory,
                                                                     BiFunction<Integer, MultiblockMachineBuilder<?, ?>, MultiblockMachineDefinition> builder,
                                                                     int... tiers) {
        MultiblockMachineDefinition[] definitions = new MultiblockMachineDefinition[GTValues.TIER_COUNT];
        for (int tier : tiers) {
            var register = registrate
                    .multiblock(GTValues.VN[tier].toLowerCase(Locale.ROOT) + "_" + name, factory::apply)
                    .tier(tier);
            definitions[tier] = builder.apply(tier, register);
        }
        return definitions;
    }

    public static MultiblockMachineDefinition registerLargeBoiler(String name, Supplier<? extends Block> casing,
                                                                  Supplier<? extends Block> pipe,
                                                                  Supplier<? extends Block> fireBox,
                                                                  ResourceLocation texture, BoilerFireboxType firebox,
                                                                  int maxTemperature, int heatSpeed) {
        return registerLargeBoiler(REGISTRATE, name, casing, pipe, fireBox, texture, firebox, maxTemperature,
                heatSpeed);
    }

    public static MultiblockMachineDefinition registerLargeBoiler(GTRegistrate registrate, String name,
                                                                  Supplier<? extends Block> casing,
                                                                  Supplier<? extends Block> pipe,
                                                                  Supplier<? extends Block> fireBox,
                                                                  ResourceLocation texture, BoilerFireboxType firebox,
                                                                  int maxTemperature, int heatSpeed) {
        return largeBoiler(registrate, name, casing, fireBox, texture, firebox, maxTemperature, heatSpeed)
                .langValue("Large %s Boiler".formatted(FormattingUtil.toEnglishName(name)))
                .register();
    }

    @Trans(source = "Max Temperature: %sK, Steam Production: %smB/t",
           translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                       text = "最高温度：%sK，蒸汽产量：%smB/t"))
    private static final String BOILER_MAX_TEMPERATURE_KEY = "gtpm.multiblock.large_boiler.max_temperature";

    @Trans(source = "§7Takes §f%s seconds §7to boiling up",
           translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§7需要§f%s秒§7预热"))
    private static final String BOILER_HEAT_TIME_KEY = "gtpm.multiblock.large_boiler.heat_time_tooltip";

    @Trans(source = "Will explode if provided Fuel with no Water",
           translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "无水时提供燃料将爆炸"))
    private static final String BOILER_EXPLOSION_KEY = "gtpm.multiblock.large_boiler.explosion_tooltip";

    static MultiblockMachineBuilder<?, ?> largeBoiler(GTRegistrate registrate, String name,
                                                      Supplier<? extends Block> casing,
                                                      Supplier<? extends Block> fireBox,
                                                      ResourceLocation texture, BoilerFireboxType firebox,
                                                      int maxTemperature, int heatSpeed) {
        // spotless:off
        return registrate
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
                .tip(TipRole.STAT, BOILER_MAX_TEMPERATURE_KEY,
                        TipSpec.count(maxTemperature + 274), TipSpec.count(maxTemperature))
                .tip(TipRole.REQUIREMENT, BOILER_HEAT_TIME_KEY,
                        TipSpec.count(maxTemperature / heatSpeed / 20))
                .tip(TipRole.WARNING, BOILER_EXPLOSION_KEY);
        // spotless:on
    }

    public static MultiblockMachineDefinition registerLargeCombustionEngine(String name, int tier,
                                                                            Supplier<? extends Block> casing,
                                                                            Supplier<? extends Block> gear,
                                                                            Supplier<? extends Block> intake,
                                                                            ResourceLocation casingTexture,
                                                                            ResourceLocation overlayModel) {
        return registerLargeCombustionEngine(REGISTRATE, name, tier, casing, gear, intake, casingTexture, overlayModel);
    }

    public static MultiblockMachineDefinition registerLargeCombustionEngine(GTRegistrate registrate,
                                                                            String name, int tier,
                                                                            Supplier<? extends Block> casing,
                                                                            Supplier<? extends Block> gear,
                                                                            Supplier<? extends Block> intake,
                                                                            ResourceLocation casingTexture,
                                                                            ResourceLocation overlayModel) {
        return largeCombustionEngine(registrate, name, tier, casing, casingTexture, overlayModel).register();
    }

    @Trans(source = "Power generation",
           translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "发电效率"))
    private static final String GENERATOR_PRODUCTION_KEY = "gtpm.machine.generator.production";

    @Trans(source = "Base Production: %s",
           translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "基础产能功率：%s"))
    private static final String BASE_EU_PRODUCTION_KEY = "gtpm.universal.tooltip.base_production_eut";

    @Trans(source = "Consumes %s mB of Lubricant per hour",
           translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "每小时消耗%s mB润滑油"))
    private static final String LUBRICANT_USAGE_KEY = "gtpm.universal.tooltip.uses_per_hour_lubricant";

    @Trans(source = "Supply 80 mB/s of Liquid Oxygen to produce up to %s at §42×§a fuel consumption.",
           translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                       text = "供给80mB/s液氧，燃料消耗§4翻倍§a，最高输出 %s。"))
    private static final String EXTREME_ENGINE_BOOST_KEY = "gtpm.machine.large_combustion_engine.tooltip.boost_extreme";

    @Trans(source = "Supply 20 mB/s of Oxygen to produce up to %s at §42×§a fuel consumption.",
           translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                       text = "供给20mB/s氧气，燃料消耗§4翻倍§a，最高输出 %s。"))
    private static final String REGULAR_ENGINE_BOOST_KEY = "gtpm.machine.large_combustion_engine.tooltip.boost_regular";

    static MultiblockMachineBuilder<?, ?> largeCombustionEngine(GTRegistrate registrate, String name, int tier,
                                                                Supplier<? extends Block> casing,
                                                                ResourceLocation casingTexture,
                                                                ResourceLocation overlayModel) {
        return registrate.multiblock(name, LargeCombustionEngineMachine::new)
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
                .tip(TipRole.HEADING, GENERATOR_PRODUCTION_KEY)
                .tip(TipRole.FEATURE, BASE_EU_PRODUCTION_KEY, production(V[tier]))
                .tip(TipRole.REQUIREMENT, LUBRICANT_USAGE_KEY, FluidType.BUCKET_VOLUME)
                .tip(TipRole.BONUS, tier > EV ? EXTREME_ENGINE_BOOST_KEY :
                        REGULAR_ENGINE_BOOST_KEY,
                        production(V[tier] * (tier > EV ? 4 : 3)));
    }

    public static MultiblockMachineDefinition registerLargeTurbine(String name, int tier, GTRecipeType recipeType,
                                                                   Supplier<? extends Block> casing,
                                                                   Supplier<? extends Block> gear,
                                                                   ResourceLocation casingTexture,
                                                                   ResourceLocation overlayModel) {
        return registerLargeTurbine(REGISTRATE, name, tier, recipeType, casing, gear, casingTexture, overlayModel);
    }

    public static MultiblockMachineDefinition registerLargeTurbine(GTRegistrate registrate,
                                                                   String name, int tier, GTRecipeType recipeType,
                                                                   Supplier<? extends Block> casing,
                                                                   Supplier<? extends Block> gear,
                                                                   ResourceLocation casingTexture,
                                                                   ResourceLocation overlayModel) {
        return registerLargeTurbine(registrate, name, tier, recipeType, casing, gear, casingTexture, overlayModel,
                true);
    }

    public static MultiblockMachineDefinition registerLargeTurbine(String name, int tier, GTRecipeType recipeType,
                                                                   Supplier<? extends Block> casing,
                                                                   Supplier<? extends Block> gear,
                                                                   ResourceLocation casingTexture,
                                                                   ResourceLocation overlayModel,
                                                                   boolean needsMuffler) {
        return registerLargeTurbine(REGISTRATE, name, tier, recipeType, casing, gear, casingTexture, overlayModel,
                needsMuffler);
    }

    public static MultiblockMachineDefinition registerLargeTurbine(GTRegistrate registrate,
                                                                   String name, int tier, GTRecipeType recipeType,
                                                                   Supplier<? extends Block> casing,
                                                                   Supplier<? extends Block> gear,
                                                                   ResourceLocation casingTexture,
                                                                   ResourceLocation overlayModel,
                                                                   boolean needsMuffler) {
        return registerLargeTurbine(registrate, name, tier, recipeType, casing, gear, casingTexture, overlayModel,
                needsMuffler, null);
    }

    @Trans(source = "Each rotor holder tier above %s adds 10%% efficiency and doubles EU/t.",
           translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                       text = "转子座等级每超过%s一级，效率增加10%%，输出功率翻倍。"))
    private static final String TURBINE_EFFICIENCY_KEY = "gtpm.multiblock.turbine.efficiency_tooltip";

    public static MultiblockMachineDefinition registerLargeTurbine(
                                                                   GTRegistrate registrate, String name, int tier,
                                                                   GTRecipeType recipeType,
                                                                   Supplier<? extends Block> casing,
                                                                   Supplier<? extends Block> gear,
                                                                   ResourceLocation casingTexture,
                                                                   ResourceLocation overlayModel, boolean needsMuffler,
                                                                   @Nullable Consumer<LocalizationDeclaration.Builder> localization) {
        var builder = registrate.multiblock(name, LargeTurbineMachine::new).tier(tier);
        if (localization != null) {
            builder.localization(localization);
        }
        return builder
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
                .tip(TipRole.HEADING, GENERATOR_PRODUCTION_KEY)
                .tip(TipRole.FEATURE, BASE_EU_PRODUCTION_KEY, production(V[tier] * 2))
                .tip(TipRole.BONUS, TURBINE_EFFICIENCY_KEY, VNF[tier])
                .register();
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

    @Trans(source = "This Machine will not explode when exposed to the Elements",
           translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "该机器不会在暴露于恶劣天气时爆炸"))
    private static final String TERRAIN_RESISTANCE_KEY = "gtpm.universal.tooltip.terrain_resist";

    public static Component explosion() {
        if (GTPMConfigHolder.INSTANCE.machines.shouldWeatherOrTerrainExplosion)
            return Component.translatable(TERRAIN_RESISTANCE_KEY);
        return null;
    }

    public static Component environmentRequirement(MedicalCondition condition) {
        return Component.translatable("gtpm.recipe.environmental_hazard.reverse",
                Component.translatable("gtpm.medical_condition." + condition.name));
    }

    public static Component defaultEnvironmentRequirement() {
        return environmentRequirement(GTMedicalConditions.CARBON_MONOXIDE_POISONING);
    }

    @Trans(source = "§eOutput current: %s",
           translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§e输出电流：%s"))
    private static final String GENERATOR_OUTPUT_CURRENT_KEY = "gtpm.machine.generator.output_current";

    @Trans(source = "Fluid Capacity: %s",
           translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "流体容量：%s"))
    private static final String WORKABLE_FLUID_CAPACITY_KEY = "gtpm.machine.workable.fluid_capacity";

    public static TipSpec workableTiered(int tier, long voltage, long energyCapacity, GTRecipeType recipeType,
                                         long tankCapacity, boolean input) {
        var tips = TipSpec.builder()
                .line(TipRole.STAT, Component.translatable(input ? "gtpm.universal.tooltip.voltage_in" :
                        "gtpm.universal.tooltip.voltage_out", NumberUtils.formatGrouped(voltage), GTValues.VNF[tier])
                        .withStyle(ChatFormatting.WHITE));
        if (!input) {
            tips.line(TipRole.STAT, Component.translatable(GENERATOR_OUTPUT_CURRENT_KEY,
                    TipSpec.value(TieredEnergyMachine.DEFAULT_AMPERAGE + " A")));
        }
        tips.line(TipRole.STAT, Component.translatable("gtpm.universal.tooltip.energy_storage_capacity",
                NumberUtils.formatGrouped(energyCapacity)).withStyle(ChatFormatting.WHITE));
        if (recipeType.getMaxInputs(FluidRecipeCapability.CAP) > 0 ||
                recipeType.getMaxOutputs(FluidRecipeCapability.CAP) > 0) {
            tips.line(TipRole.STAT, Component.translatable(WORKABLE_FLUID_CAPACITY_KEY,
                    TipSpec.value(NumberUtils.formatGrouped(tankCapacity) + " mB")).withColor(0x7A8CFF));
        }
        if (input) tips.include(SimpleTieredMachine.OVERCLOCK.tips());
        return tips.build();
    }

    public static void init() {}
}
