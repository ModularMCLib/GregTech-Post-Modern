package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.capability.recipe.FluidRecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.ItemRecipeCapability;
import com.modularmc.gtpm.api.machine.trait.RecipeLogic;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.RecipeHelper;
import com.modularmc.gtpm.api.recipe.delivery.OutputEstimate;
import com.modularmc.gtpm.integration.jade.GTElementHelper;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;

import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.fluid.JadeFluidObject;
import snownee.jade.api.ui.IElementHelper;
import snownee.jade.util.FluidTextHelper;

import javax.annotation.ParametersAreNonnullByDefault;

@TransVariants(keyPrefix = "gtpm",
               value = {
                       @Variant(id = "gui.content.times_item",
                                source = "x %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "x %s")),
                       @Variant(id = "top.recipe_output",
                                source = "Recipe Outputs:",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "配方输出：")),
               })
@ParametersAreNonnullByDefault
public class RecipeOutputProvider extends MachineTraitProvider<RecipeLogic, CompoundTag> {

    public RecipeOutputProvider() {
        super(GTPM.id("recipe_output_info"), RecipeLogic.TYPE);
    }

    @Override
    protected CompoundTag write(RecipeLogic recipeLogic) {
        CompoundTag data = new CompoundTag();
        if (!recipeLogic.getWorkMachine().getWorkLogic().isWorking()) {
            return data;
        }
        data.putBoolean("Working", true);
        GTRecipe recipe = recipeLogic.getLastRecipe();
        if (recipe == null) {
            return data;
        }

        int tier = RecipeHelper.getPreOCRecipeEuTier(recipe);
        var ops = recipeLogic.getMachine().getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        var items = new ListTag();
        for (var item : recipe.getOutputContents(ItemRecipeCapability.CAP)) {
            var stack = OutputEstimate.item(item);
            if (!stack.isEmpty()) {
                var key = (CompoundTag) ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
                items.add(outputTag(key, OutputEstimate.of(item, recipe, tier)));
            }
        }
        if (!items.isEmpty()) data.put("OutputItems", items);
        var fluids = new ListTag();
        for (var fluid : recipe.getOutputContents(FluidRecipeCapability.CAP)) {
            var stack = OutputEstimate.fluid(fluid);
            if (!stack.isEmpty()) {
                var key = (CompoundTag) FluidStack.CODEC.encodeStart(ops, stack).getOrThrow();
                fluids.add(outputTag(key, OutputEstimate.of(fluid, recipe, tier)));
            }
        }
        if (!fluids.isEmpty()) data.put("OutputFluids", fluids);
        return data;
    }

    private static CompoundTag outputTag(CompoundTag key, OutputEstimate output) {
        var tag = new CompoundTag();
        tag.put("key", key);
        tag.putLong("min", output.minimum());
        tag.putLong("max", output.maximum());
        return tag;
    }

    @Override
    protected void addTooltip(CompoundTag data, ITooltip tooltip, Player player, BlockAccessor block,
                              BlockEntity blockEntity, IPluginConfig config) {
        if (!data.getBoolean("Working")) return;
        var items = data.getList("OutputItems", Tag.TAG_COMPOUND);
        var fluids = data.getList("OutputFluids", Tag.TAG_COMPOUND);
        if (items.isEmpty() && fluids.isEmpty()) return;
        tooltip.add(Component.translatable("gtpm.top.recipe_output"));
        var ops = block.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        for (int i = 0; i < items.size(); i++) {
            var tag = items.getCompound(i);
            var item = ItemStack.CODEC.parse(ops, tag.getCompound("key")).getOrThrow();
            tooltip.add(IElementHelper.get().smallItem(item));
            tooltip.append(CommonComponents.space().append(amount(tag, false))
                    .append(Component.translatable("gtpm.gui.content.times_item", getItemName(item))
                            .withStyle(ChatFormatting.WHITE)));
        }
        for (int i = 0; i < fluids.size(); i++) {
            var tag = fluids.getCompound(i);
            var fluid = FluidStack.CODEC.parse(ops, tag.getCompound("key")).getOrThrow();
            tooltip.add(GTElementHelper.smallFluid(getFluid(fluid)));
            tooltip.append(CommonComponents.space().append(amount(tag, true)).append(CommonComponents.space())
                    .append(getFluidName(fluid)).withStyle(ChatFormatting.WHITE));
        }
    }

    private static Component amount(CompoundTag tag, boolean fluid) {
        long min = tag.getLong("min");
        long max = tag.getLong("max");
        String high = fluid ? FluidTextHelper.getUnicodeMillibuckets(max, true) : Long.toString(max);
        if (min == max) return Component.literal(high);
        String low = fluid ? FluidTextHelper.getUnicodeMillibuckets(min, true) : Long.toString(min);
        return Component.translatable("gtpm.gui.content.range", low, high);
    }

    private Component getItemName(ItemStack stack) {
        return stack.getDisplayName().copy().withStyle(ChatFormatting.WHITE);
    }

    private Component getFluidName(FluidStack stack) {
        return ComponentUtils.wrapInSquareBrackets(stack.getHoverName()).withStyle(ChatFormatting.WHITE);
    }

    private JadeFluidObject getFluid(FluidStack stack) {
        return JadeFluidObject.of(stack.getFluid(), stack.getAmount());
    }
}
