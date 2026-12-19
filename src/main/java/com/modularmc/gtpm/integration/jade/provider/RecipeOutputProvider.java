package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.machine.trait.RecipeLogic;
import com.modularmc.gtpm.api.recipe.delivery.OutputEstimate;
import com.modularmc.gtpm.integration.jade.GTElementHelper;
import com.modularmc.gtpm.integration.jade.recipe.ThreadOutputTotals;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.Trans;
import com.modularmc.registrate.localization.annotation.Translation;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;

import org.jspecify.annotations.NullMarked;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.fluid.JadeFluidObject;
import snownee.jade.api.ui.IElementHelper;
import snownee.jade.util.FluidTextHelper;

@NullMarked
@Trans(key = "gtpm.top.recipe_output",
       source = "Recipe Outputs:",
       translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "配方输出："))
public final class RecipeOutputProvider extends MachineTraitProvider<RecipeLogic> {

    private final ThreadOutputTotals outputs = new ThreadOutputTotals();

    public RecipeOutputProvider() {
        super(GTPM.id("recipe_output_info"), RecipeLogic.TYPE);
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor block, IPluginConfig config) {
        var logic = getTrait(block);
        if (logic == null || !logic.isActive()) return;
        var output = outputs.total(logic);
        if (output.isEmpty()) return;
        tooltip.add(Component.translatable("gtpm.top.recipe_output"));
        output.forEachItem((item, estimate) -> {
            tooltip.add(IElementHelper.get().smallItem(item));
            tooltip.append(CommonComponents.space().append(item.getDisplayName()).append(" ")
                    .append(amount(estimate, false)).withStyle(ChatFormatting.WHITE));
        });
        output.forEachFluid((fluid, estimate) -> {
            tooltip.add(
                    GTElementHelper.smallFluid(JadeFluidObject.of(fluid.getFluid(), 1, fluid.getComponentsPatch())));
            tooltip.append(CommonComponents.space().append(ComponentUtils.wrapInSquareBrackets(fluid.getHoverName()))
                    .append(" ").append(amount(estimate, true)).withStyle(ChatFormatting.WHITE));
        });
    }

    private static Component amount(OutputEstimate estimate, boolean fluid) {
        long min = estimate.minimum(), max = estimate.maximum();
        if (estimate.expected() < 1)
            return Component.literal(fluid ? "<" + FluidTextHelper.getUnicodeMillibuckets(1, true) : "<1");
        String high = fluid ? FluidTextHelper.getUnicodeMillibuckets(max, true) : Long.toString(max);
        if (min == max) return Component.literal((estimate.approximate() ? "≈" : "") + high);
        String low = fluid ? FluidTextHelper.getUnicodeMillibuckets(min, true) : Long.toString(min);
        return Component.translatable("gtpm.gui.content.range", low, high);
    }
}
