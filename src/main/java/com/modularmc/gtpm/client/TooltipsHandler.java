package com.modularmc.gtpm.client;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.data.chemical.ChemicalHelper;
import com.modularmc.gtpm.api.data.chemical.material.Material;
import com.modularmc.gtpm.api.data.chemical.material.properties.HazardProperty;
import com.modularmc.gtpm.api.data.chemical.material.properties.PropertyKey;
import com.modularmc.gtpm.api.fluids.FluidConstants;
import com.modularmc.gtpm.api.fluids.FluidState;
import com.modularmc.gtpm.api.fluids.GTFluid;
import com.modularmc.gtpm.api.item.IComponentItem;
import com.modularmc.gtpm.api.item.IGTTool;
import com.modularmc.gtpm.api.item.MaterialBlockItem;
import com.modularmc.gtpm.api.item.MetaMachineItem;
import com.modularmc.gtpm.api.item.TagPrefixItem;
import com.modularmc.gtpm.api.item.component.IAddInformation;
import com.modularmc.gtpm.api.tooltip.ItemTooltipRegistry;
import com.modularmc.gtpm.api.tooltip.TipSpec;
import com.modularmc.gtpm.common.data.GTFluids;
import com.modularmc.gtpm.common.data.GTMaterials;
import com.modularmc.gtpm.common.fluid.potion.PotionFluidHelper;
import com.modularmc.gtpm.utils.FormattingUtil;
import com.modularmc.gtpm.utils.GTUtil;

import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import net.minecraft.ChatFormatting;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.*;
import net.minecraft.world.level.material.EmptyFluid;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

@TransPrefix(valuePrefix = "gtpm")
@VariantEnUS(id = "tooltip.hold_shift", value = "§7Hold SHIFT for more info")
@VariantZhCN(id = "tooltip.hold_shift", value = "§7按住§6SHIFT§7获得更多信息")
@VariantEnUS(id = "tooltip.hold_ctrl", value = "§7Hold CTRL for more info")
@VariantZhCN(id = "tooltip.hold_ctrl", value = "§7按住CTRL获得更多信息")
@VariantEnUS(id = "debug.f3_h.enabled",
             value = "GregTech has modified the debug info! For Developers: enable the misc:debug config option in the GregTech config file to see more")
@VariantZhCN(id = "debug.f3_h.enabled", value = "格雷科技修改了调试信息！对于开发人员：在GregTech配置文件中启用misc:debug以查看更多信息")
@VariantEnUS(id = "universal.kiloliters", value = "%s B")
@VariantZhCN(id = "universal.kiloliters", value = "%s B")
@VariantEnUS(id = "universal.parentheses", value = "(%s)")
@VariantZhCN(id = "universal.parentheses", value = "(%s)")
@VariantEnUS(id = "universal.spaced_parentheses", value = "( %s )")
@VariantZhCN(id = "universal.spaced_parentheses", value = "( %s )")
@VariantEnUS(id = "universal.padded_spaced_parentheses", value = " ( %s ) ")
@VariantZhCN(id = "universal.padded_spaced_parentheses", value = " ( %s ) ")
@VariantEnUS(id = "fluid.state_gas", value = "§aState: Gaseous")
@VariantZhCN(id = "fluid.state_gas", value = "§a状态：气态")
@VariantEnUS(id = "fluid.state_liquid", value = "§aState: Liquid")
@VariantZhCN(id = "fluid.state_liquid", value = "§a状态：液态")
@VariantEnUS(id = "fluid.state_plasma", value = "§aState: Plasma")
@VariantZhCN(id = "fluid.state_plasma", value = "§a状态：等离子态")
@VariantEnUS(id = "tooltip.status.trinary.false", value = "False")
@VariantZhCN(id = "tooltip.status.trinary.false", value = "假")
@VariantEnUS(id = "tooltip.status.trinary.true", value = "True")
@VariantZhCN(id = "tooltip.status.trinary.true", value = "真")
@VariantEnUS(id = "tooltip.status.trinary.unknown", value = "Unknown")
@VariantZhCN(id = "tooltip.status.trinary.unknown", value = "未知")
@VariantEnUS(id = "fluid.temperature", value = "§cTemperature: %s")
@VariantZhCN(id = "fluid.temperature", value = "§c温度：%s")
@VariantEnUS(id = "fluid.temperature.cryogenic", value = "§bCryogenic! Handle with care!")
@VariantZhCN(id = "fluid.temperature.cryogenic", value = "§b低温流体！轻拿轻放！")
public class TooltipsHandler {

    private static final String ITEM_PREFIX = "item." + GTPM.MOD_ID;
    private static final String BLOCK_PREFIX = "block." + GTPM.MOD_ID;

    public static void appendTooltips(ItemStack stack, TooltipFlag flag, List<Component> tooltips,
                                      Item.TooltipContext context) {
        var item = stack.getItem();
        // Insert item details before vanilla attributes and lore, after the stack name.
        int start = Math.min(1, tooltips.size());
        var details = tooltips.subList(start, start);
        if (item instanceof BlockItem block && block.getBlock() instanceof IAddInformation info) {
            info.appendHoverText(stack, context, details, flag);
        }
        if (item instanceof IComponentItem componentItem) {
            for (var component : componentItem.getComponents()) {
                if (component instanceof IAddInformation info) info.appendHoverText(stack, context, details, flag);
            }
        } else if (item instanceof IGTTool tool) {
            tool.definition$appendHoverText(stack, context, details, flag);
        } else if (item instanceof IAddInformation info) {
            info.appendHoverText(stack, context, details, flag);
        } else if (item instanceof MetaMachineItem machine) {
            machine.getDefinition().appendTooltips(new TipSpec.Context(stack, null, GTUtil.isShiftDown()), tooltips);
        }

        // Formula
        var materialEntry = ChemicalHelper.getMaterialEntry(item);
        if (!materialEntry.isEmpty()) {
            Component formula = chemicalFormula(materialEntry.material());
            if (formula != null) tooltips.add(1, formula);
        }
        if (item instanceof BucketItem bucket) {
            var fluid = bucket.content;
            if (!(fluid instanceof EmptyFluid)) {
                appendFluidTooltips(new FluidStack(fluid, FluidType.BUCKET_VOLUME), tooltips::add, flag, context);
            }
        } else if (stack.is(Items.MILK_BUCKET)) {
            appendFluidTooltips(GTMaterials.Milk.getFluid(FluidType.BUCKET_VOLUME), tooltips::add, flag, context);
        }

        // Block/Item custom tooltips
        String translationKey = switch (item) {
            case TagPrefixItem prefix -> prefix.tagPrefix.getUnlocalizedName(prefix.material);
            case MaterialBlockItem material -> material.tagPrefix.getUnlocalizedName(material.material);
            default -> item.getDescriptionId();
        };
        TipSpec spec = ItemTooltipRegistry.get(item);
        if (spec != TipSpec.EMPTY) {
            var lines = new ObjectArrayList<Component>();
            spec.append(stack, lines);
            tooltips.addAll(Math.min(1, tooltips.size()), lines);
        } else if (translationKey.startsWith(ITEM_PREFIX) || translationKey.startsWith(BLOCK_PREFIX)) {
            String tooltipKey = translationKey + ".tooltip";
            if (Language.getInstance().has(tooltipKey)) {
                tooltips.add(1, Component.translatable(tooltipKey));
            } else {
                tooltips.addAll(1, TipSpec.resourceLines(tooltipKey, false));
            }
        }

        Material material = HazardProperty.getValidHazardMaterial(stack);
        if (material.isNull()) {
            return;
        }
        GTUtil.appendHazardTooltips(material, tooltips);
    }

    public static void appendFluidTooltips(FluidStack fluidStack, Consumer<Component> tooltips, TooltipFlag flag,
                                           Item.TooltipContext context) {
        Fluid fluid = fluidStack.getFluid();
        int amount = fluidStack.getAmount();
        FluidType fluidType = fluid.getFluidType();

        if (fluidType == GTFluids.POTION.getType()) {
            if (fluidStack.is(FluidTags.WATER)) {
                return;
            }
            PotionFluidHelper.addPotionTooltip(fluidStack, tooltips, context);
            return;
        }

        var material = ChemicalHelper.getMaterial(fluid);
        if (!material.isNull()) {
            Component formula = chemicalFormula(material);
            if (formula != null) tooltips.accept(formula);

            if (material.hasProperty(PropertyKey.INGOT)) {
                if (GTUtil.isShiftDown() && amount >= GTValues.L) {
                    long ingots = amount / GTValues.L;
                    long remainder = amount % GTValues.L;
                    String fluidAmount = String.format(" %,d mB = %,d * %d mB", amount, ingots, GTValues.L);
                    if (remainder != 0) {
                        fluidAmount += String.format(" + %d mB", remainder);
                    }
                    tooltips.accept(Component.translatable("gtpm.gui.fluid_amount").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal(fluidAmount)));
                }
            }
        }

        if (fluid instanceof GTFluid attributedFluid) {
            FluidState state = attributedFluid.getState();
            switch (state) {
                case LIQUID -> tooltips.accept(Component.translatable("gtpm.fluid.state_liquid"));
                case GAS -> tooltips.accept(Component.translatable("gtpm.fluid.state_gas"));
                case PLASMA -> tooltips.accept(Component.translatable("gtpm.fluid.state_plasma"));
            }
            attributedFluid.getAttributes().forEach(a -> a.appendFluidTooltips(tooltips));
        } else {
            String key = "gtpm.fluid.state_" + (fluidType.isLighterThanAir() ? "gas" : "liquid");
            tooltips.accept(Component.translatable(key));
        }

        tooltips.accept(Component.translatable("gtpm.fluid.temperature",
                FormattingUtil.formatTemperature(fluidType.getTemperature())));
        if (fluidType.getTemperature() < FluidConstants.CRYOGENIC_FLUID_THRESHOLD) {
            tooltips.accept(Component.translatable("gtpm.fluid.temperature.cryogenic"));
        }
    }

    private static @Nullable Component chemicalFormula(Material material) {
        String formula = material.getChemicalFormula();
        return formula == null || formula.isEmpty() ? null :
                Component.literal(formula).withStyle(ChatFormatting.YELLOW);
    }
}
