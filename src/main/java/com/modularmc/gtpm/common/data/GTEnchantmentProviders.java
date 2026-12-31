package com.modularmc.gtpm.common.data;

import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.providers.EnchantmentProvider;
import net.minecraft.world.item.enchantment.providers.SingleEnchantment;

import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;

@TransPrefix(valuePrefix = "enchantment")
@VariantEnUS(id = "damage.disjunction", value = "Disjunction")
@VariantZhCN(id = "damage.disjunction", value = "末影离析")
@VariantEnUS(id = "disjunction", value = "Disjunction")
@VariantZhCN(id = "disjunction", value = "末影离析")
@VariantEnUS(id = "gtpm.disjunction.description", value = "Applies Weakness and Slowness to Ender-related mobs.")
@VariantZhCN(id = "gtpm.disjunction.description", value = "对末影生物施加虚弱和缓慢效果。")
@VariantEnUS(id = "gtpm.hard_hammer.description", value = "Breaks blocks as if they were mined with a GregTech Hammer.")
@VariantZhCN(id = "gtpm.hard_hammer.description", value = "像格雷科技的锤一样粉碎所采掘的方块。")
@VariantEnUS(id = "hard_hammer", value = "Hammering")
@VariantZhCN(id = "hard_hammer", value = "锤碎")
public class GTEnchantmentProviders {

    // spotless:off
    public static final ResourceKey<EnchantmentProvider> SILK_TOUCH = REGISTRATE
            .datapackKey(Registries.ENCHANTMENT_PROVIDER, "silk_touch").register();

    public static void bootstrap(BootstrapContext<EnchantmentProvider> context) {
        HolderGetter<Enchantment> holdergetter = context.lookup(Registries.ENCHANTMENT);
        context.register(SILK_TOUCH, new SingleEnchantment(holdergetter.getOrThrow(Enchantments.SILK_TOUCH), ConstantInt.of(1)));
    }
    // spotless:on
}
