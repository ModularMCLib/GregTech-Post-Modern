package com.modularmc.gtpm.api.recipe.content;

import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.recipe.chance.boost.ChanceBoostFunction;
import com.modularmc.gtpm.api.recipe.chance.logic.ChanceLogic;
import com.modularmc.gtpm.api.recipe.chance.logic.ExclusiveGroup;
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderFluidIngredient;
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderIngredient;
import com.modularmc.gtpm.utils.FormattingUtil;
import com.modularmc.gtpm.utils.GradientUtil;

import com.modularmc.mmclutils.utils.MathUtils;
import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.utils.LocalizationUtils;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Mth;
import net.minecraft.util.valueproviders.IntProvider;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import lombok.Getter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@TransVariants(keyPrefix = "gtpm.gui.content",
               value = {
                       @Variant(id = "chance_nc_short",
                                source = "§cNC§r",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§c不消耗§r")),
                       @Variant(id = "tips.per_tick_short",
                                source = "§a/tick§r",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "§a/刻（tick）§r")),
               })
public class Content {

    @Getter
    public final Object content;
    public final int chance;
    public final int maxChance;
    public final int tierChanceBoost;

    /** Exact unit multiplier when a material total no longer fits the API's sized ingredient. */
    public final long units;
    /** Original product index in a layered machine. Ordinary recipes use -1. */
    public final int outputLayer;
    public final @Nullable ExclusiveGroup group;

    public Content(Object content, int chance, int maxChance, int tierChanceBoost) {
        this(content, chance, maxChance, tierChanceBoost, null);
    }

    public Content(Object content, int chance, int maxChance, int tierChanceBoost, @Nullable ExclusiveGroup group) {
        this(content, chance, maxChance, fixBoost(tierChanceBoost, maxChance), 1, -1, group);
    }

    // Copies and serialized entries already carry the boost in their own chance scale.
    private Content(Object content, int chance, int maxChance, int tierChanceBoost, long units, int outputLayer,
                    @Nullable ExclusiveGroup group) {
        this.units = units;
        this.content = content;
        this.chance = chance;
        this.maxChance = maxChance;
        this.tierChanceBoost = tierChanceBoost;
        this.outputLayer = outputLayer;
        this.group = group;
    }

    public static Content decoded(Object content, int chance, int maximum, int boost, long units,
                                  @Nullable ExclusiveGroup group) {
        return new Content(content, chance, maximum, boost, units, -1, group);
    }

    public static <T> Codec<Content> codec(RecipeCapability<T> capability) {
        // spotless:off
        return RecordCodecBuilder.create(instance -> instance.group(
                capability.serializer.codec().fieldOf("content").forGetter(val -> capability.of(val.content)),
                ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("chance", ChanceLogic.getMaxChancedValue()).forGetter(val -> val.chance),
                ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("maxChance", ChanceLogic.getMaxChancedValue()).forGetter(val -> val.maxChance),
                Codec.INT.optionalFieldOf("tierChanceBoost", 0).forGetter(val -> val.tierChanceBoost),
                Codec.LONG.optionalFieldOf("units", 1L).forGetter(val -> val.units),
                Codec.intRange(-1, Integer.MAX_VALUE).optionalFieldOf("layer", -1).forGetter(val -> val.outputLayer),
                ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("group", 0).forGetter(val -> val.group == null ? 0 : val.group.id()),
                ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("groupChance", 0).forGetter(val -> val.group == null ? 0 : val.group.chance()))
                .apply(instance, (resource, chance, maximum, boost, units, layer, group, weight) ->
                        new Content(resource, chance, maximum, boost, units, layer,
                                group == 0 ? null : new ExclusiveGroup(group, weight))));
        // spotless:on
    }

    /** A layer is assigned to a private execution copy before chance resolution can remove siblings. */
    public Content atLayer(int index) {
        return index == outputLayer ? this :
                new Content(content, chance, maxChance, tierChanceBoost, units, index, group);
    }

    /**
     * Directly copies a Content.
     */
    public Content copy(RecipeCapability<?> capability) {
        return new Content(capability.copyContent(content), chance, maxChance, tierChanceBoost, units, outputLayer,
                group);
    }

    /**
     * Applies a {@link ContentModifier} to a Content. Does not apply the Modifier if the Content has a Chance.
     */
    public Content copy(RecipeCapability<?> capability, @NotNull ContentModifier modifier) {
        return group != null || chance < maxChance ? copy(capability) : copyChanced(capability, modifier);
    }

    /** Scales a resolved chance result. Ranged counts are sampled once when delivery begins. */
    public Content copyChanced(RecipeCapability<?> capability, @NotNull ContentModifier modifier) {
        if (modifier == ContentModifier.IDENTITY) return copy(capability);
        if (content instanceof SizedIngredient || content instanceof SizedFluidIngredient) {
            var range = range();
            if (range == null) {
                long amount = modifier.apply(amount());
                if (amount > Integer.MAX_VALUE || units > 1) return withAmount(amount);
            } else if (modifier.addition() == 0 && modifier.multiplier() >= 1 &&
                    modifier.multiplier() == (long) modifier.multiplier() &&
                    (units > 1 || modifier.apply((long) range.getMaxValue()) > Integer.MAX_VALUE)) {
                        return new Content(capability.copyContent(content), chance, maxChance, tierChanceBoost,
                                modifier.apply(units), outputLayer, group);
                    }
        }
        return new Content(capability.copyContent(content, modifier), chance, maxChance, tierChanceBoost, units,
                outputLayer, group);
    }

    /** Scales guaranteed rolls with an integer count even when it cannot be represented exactly as a double. */
    public Content repeated(RecipeCapability<?> capability, long times) {
        if (times == 1) return this;
        if (content instanceof SizedIngredient || content instanceof SizedFluidIngredient) {
            if (range() == null) return withAmount(MathUtils.saturatedMultiplyNonNegative(amount(), times));
            if (times > Integer.MAX_VALUE) return new Content(content, chance, maxChance, tierChanceBoost,
                    MathUtils.saturatedMultiplyNonNegative(units, times), outputLayer, group);
        }
        return copyChanced(capability, ContentModifier.multiplier(times));
    }

    /** Unscaled provider, or null for a fixed product. Does not advance the random source. */
    public @Nullable IntProvider range() {
        if (content instanceof SizedIngredient item &&
                item.ingredient().getCustomIngredient() instanceof IntProviderIngredient provider)
            return provider.getCountProvider();
        if (content instanceof SizedFluidIngredient fluid &&
                fluid.ingredient() instanceof IntProviderFluidIngredient provider)
            return provider.getCountProvider();
        return null;
    }

    /** The exact total for a fixed item or fluid. Used after resolving any random range. */
    public long amount() {
        int amount = content instanceof SizedIngredient item ? item.count() : ((SizedFluidIngredient) content).amount();
        return MathUtils.saturatedMultiplyNonNegative(amount, units);
    }

    /** Materializes one fixed output without splitting a logical entry into extra rolls or output layers. */
    public Content withAmount(long amount) {
        int size = amount > Integer.MAX_VALUE ? 1 : (int) amount;
        Object scaled;
        if (content instanceof SizedIngredient item) {
            var ingredient = item.ingredient();
            if (ingredient.getCustomIngredient() instanceof IntProviderIngredient ranged)
                ingredient = ranged.getInner();
            scaled = new SizedIngredient(ingredient, size);
        } else {
            var ingredient = ((SizedFluidIngredient) content).ingredient();
            if (ingredient instanceof IntProviderFluidIngredient ranged) ingredient = ranged.getInner();
            scaled = new SizedFluidIngredient(ingredient, size);
        }
        return new Content(scaled, chance, maxChance, tierChanceBoost, amount > Integer.MAX_VALUE ? amount : 1,
                outputLayer, group);
    }

    public boolean isChanced() {
        return group != null || chance > 0 && chance < maxChance;
    }

    /**
     * Attempts to fix and round the given chance boost due to potential differences
     * between the max chance and {@link ChanceLogic#getMaxChancedValue()}.
     * <br />
     * The worst case would be {@code 5,001 / 10,000} , meaning the boost would
     * have to be halved to have the intended effect.
     *
     * @param chanceBoost the chance boost to be fixed
     * @return the fixed chance boost
     */
    private static int fixBoost(int chanceBoost, int maxChance) {
        float error = (float) ChanceLogic.getMaxChancedValue() / maxChance;
        int fixed = Math.round(Math.abs(chanceBoost) / error);
        return chanceBoost < 0 ? -fixed : fixed;
    }

    public IGuiTexture createOverlay(boolean perTick, int recipeTier, int chanceTier,
                                     @Nullable ChanceBoostFunction function) {
        return new IGuiTexture() {

            @Override
            @OnlyIn(Dist.CLIENT)
            public void draw(GuiGraphics graphics, float mouseX, float mouseY, float x, float y, float width,
                             float height, float partialTicks) {
                drawChance(graphics, x, y, (int) width, (int) height, recipeTier, chanceTier, function);
                drawRangeAmount(graphics, x, y, (int) width, (int) height);
                drawFluidAmount(graphics, x, y, (int) width, (int) height);
                if (perTick) {
                    drawTick(graphics, x, y, (int) width, (int) height);
                }
            }
        };
    }

    @OnlyIn(Dist.CLIENT)
    public void drawRangeAmount(GuiGraphics graphics, float x, float y, int width, int height) {
        if (content instanceof IntProviderIngredient ingredient) {
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 400);
            graphics.pose().scale(0.5f, 0.5f, 1);
            int min = ingredient.getCountProvider().getMinValue();
            int max = ingredient.getCountProvider().getMaxValue();
            String s = String.format("%s-%s", min, max);
            int color = 0xFFFFFF;
            Font fontRenderer = Minecraft.getInstance().font;
            // 5 == max num of characters that fit in a slot at 0.5x render size
            if (s.length() > 5) {
                s = "X-Y";
                color = ChatFormatting.GOLD.getColor(); // Orange?
            }
            graphics.drawString(fontRenderer, s, (int) ((x + (width / 3f)) * 2 - fontRenderer.width(s) + 21),
                    (int) ((y + (height / 3f) + 6) * 2), color, true);
            graphics.pose().popPose();
        }
    }

    @OnlyIn(Dist.CLIENT)
    public void drawFluidAmount(GuiGraphics graphics, float x, float y, int width, int height) {
        if (content instanceof SizedFluidIngredient ingredient) {
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 400);
            graphics.pose().scale(0.5f, 0.5f, 1);
            Font fontRenderer = Minecraft.getInstance().font;
            int color;
            String s;
            if (ingredient.ingredient() instanceof IntProviderFluidIngredient) {
                // with only 5 characters worth of space, that's not enough for a fluid range
                color = ChatFormatting.GOLD.getColor();
                s = "X-Y";
            } else {
                int amount = ingredient.amount();
                color = 0xFFFFFF;
                s = FormattingUtil.formatBuckets(amount);
                if (fontRenderer.width(s) > 32)
                    s = FormattingUtil.formatNumberReadable(amount, true, FormattingUtil.DECIMAL_FORMAT_1F, "B");
                if (fontRenderer.width(s) > 32)
                    s = FormattingUtil.formatNumberReadable(amount, true, FormattingUtil.DECIMAL_FORMAT_0F, "B");
            }
            graphics.drawString(fontRenderer, s, (int) ((x + (width / 3f)) * 2 - fontRenderer.width(s) + 22),
                    (int) ((y + (height / 3f) + 6) * 2), color, true);
            graphics.pose().popPose();
        }
    }

    @OnlyIn(Dist.CLIENT)
    public void drawChance(GuiGraphics graphics, float x, float y, int width, int height, int recipeTier,
                           int chanceTier, @Nullable ChanceBoostFunction function) {
        if (chance == ChanceLogic.getMaxChancedValue()) return;
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);
        graphics.pose().scale(0.5f, 0.5f, 1);
        var func = function == null ? ChanceBoostFunction.NONE : function;
        int chance = func.getBoostedChance(this, recipeTier, chanceTier);
        float chanceFloat = 1f * chance / this.maxChance;
        String percent = FormattingUtil.formatNumber2Places(100 * chanceFloat);

        String s = chance == 0 ? LocalizationUtils.format("gtpm.gui.content.chance_nc_short") :
                percent + "%";

        int color = chance == 0 ? 0xFF0000 : GradientUtil.toRGB(Mth.lerp(chanceFloat, 29f, 167f), 100f, 50f);
        Font fontRenderer = Minecraft.getInstance().font;
        graphics.drawString(fontRenderer, s, (int) ((x + (width / 3f)) * 2 - fontRenderer.width(s) + 23),
                (int) ((y + (height / 3f) + 6) * 2 - height), color, true);
        graphics.pose().popPose();
    }

    @OnlyIn(Dist.CLIENT)
    public void drawTick(GuiGraphics graphics, float x, float y, int width, int height) {
        graphics.pose().pushPose();
        RenderSystem.disableDepthTest();
        graphics.pose().translate(0, 0, 400);
        graphics.pose().scale(0.5f, 0.5f, 1);
        String s = LocalizationUtils.format("gtpm.gui.content.tips.per_tick_short");
        int color = 0xFFFF00;
        Font fontRenderer = Minecraft.getInstance().font;
        graphics.drawString(fontRenderer, s, (int) ((x + (width / 3f)) * 2 - fontRenderer.width(s) + 23),
                (int) ((y + (height / 3f) + 6) * 2 - height + (chance == ChanceLogic.getMaxChancedValue() ? 0 : 10)),
                color);
        graphics.pose().popPose();
    }

    @Override
    public String toString() {
        return "Content{" +
                "content=" + content +
                ", chance=" + chance +
                ", maxChance=" + maxChance +
                ", tierChanceBoost=" + tierChanceBoost +
                '}';
    }
}
