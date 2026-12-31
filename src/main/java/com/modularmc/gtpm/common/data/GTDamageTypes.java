package com.modularmc.gtpm.common.data;

import com.modularmc.gtpm.api.data.medicalcondition.MedicalCondition;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageEffects;
import net.minecraft.world.damagesource.DamageScaling;
import net.minecraft.world.damagesource.DamageType;

import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;

@TransPrefix(valuePrefix = "death.attack.gtpm")
@VariantEnUS(id = "axe", value = "%s has been chopped by %s")
@VariantZhCN(id = "axe", value = "%s被%s用斧子砍死了")
@VariantEnUS(id = "butchery_knife", value = "%s was butchered by %s")
@VariantZhCN(id = "butchery_knife", value = "%s死在了%s的屠刀之下")
@VariantEnUS(id = "chainsaw_lv", value = "%s was massacred by %s")
@VariantZhCN(id = "chainsaw_lv", value = "%2$s的链锯切碎了%1$s")
@VariantEnUS(id = "crowbar", value = "%s lost half a life to %s")
@VariantZhCN(id = "crowbar", value = "%s被%s用撬棍撬走了半条命")
@VariantEnUS(id = "drill_ev", value = "%s was drilled with 2048V by %s")
@VariantZhCN(id = "drill_ev", value = "%2$s的超高压电钻洞穿了%1$s")
@VariantEnUS(id = "drill_hv", value = "%s was drilled with 512V by %s")
@VariantZhCN(id = "drill_hv", value = "%2$s的高压电钻洞穿了%1$s")
@VariantEnUS(id = "drill_iv", value = "%s was drilled with 8192V by %s")
@VariantZhCN(id = "drill_iv", value = "%2$s的强导压电钻洞穿了%1$s")
@VariantEnUS(id = "drill_lv", value = "%s was drilled with 32V by %s")
@VariantZhCN(id = "drill_lv", value = "%2$s的低压电钻洞穿了%1$s")
@VariantEnUS(id = "drill_mv", value = "%s was drilled with 128V by %s")
@VariantZhCN(id = "drill_mv", value = "%2$s的中压电钻洞穿了%1$s")
@VariantEnUS(id = "explosion", value = "%s exploded")
@VariantZhCN(id = "explosion", value = "%s爆炸了")
@VariantEnUS(id = "explosion.player", value = "%s exploded with help of %s")
@VariantZhCN(id = "explosion.player", value = "拜%2$s所赐，%1$s爆炸了")
@VariantEnUS(id = "file", value = "%s has been filed D for 'Dead' by %s")
@VariantZhCN(id = "file", value = "%s历尽了%s的“锉”折")
@VariantEnUS(id = "frost", value = "%s explored cryogenics")
@VariantZhCN(id = "frost", value = "%s探索到了低温的奥秘")
@VariantEnUS(id = "hammer", value = "%s was squashed by %s")
@VariantZhCN(id = "hammer", value = "%s被%s锤死了")
@VariantEnUS(id = "hoe", value = "%s had their head tilled by %s")
@VariantZhCN(id = "hoe", value = "%s被%s锄死了")
@VariantEnUS(id = "knife", value = "%s was gently poked by %s")
@VariantZhCN(id = "knife", value = "%2$s绅士地捅了%1$s几刀")
@VariantEnUS(id = "lv_buzzsaw", value = "%s got buzzed by %s")
@VariantZhCN(id = "lv_buzzsaw", value = "%2$s手中圆锯的嗞嗞声成为了%1$s生命中最后听到的声音")
@VariantEnUS(id = "mallet", value = "%s got hammered to death by %s")
@VariantZhCN(id = "mallet", value = "%s被%s用锤头活活敲死了")
@VariantEnUS(id = "mining_hammer", value = "%s was mistaken for Ore by %s")
@VariantZhCN(id = "mining_hammer", value = "%s被%s当成矿石砸死了")
@VariantEnUS(id = "mortar", value = "%s was ground to dust by %s")
@VariantZhCN(id = "mortar", value = "%s被%s用研钵磨成了粉")
@VariantEnUS(id = "pickaxe", value = "%s got mined by %s")
@VariantZhCN(id = "pickaxe", value = "%s被%s用镐子凿死了")
@VariantEnUS(id = "screwdriver", value = "%s has screwed with %s for the last time!")
@VariantZhCN(id = "screwdriver", value = "%s被%s用螺丝刀钻死了")
@VariantEnUS(id = "screwdriver_lv", value = "%s had their screws removed by %s")
@VariantZhCN(id = "screwdriver_lv", value = "%s的螺丝被%s扭掉了")
@VariantEnUS(id = "scythe", value = "%s had their soul taken by %s")
@VariantZhCN(id = "scythe", value = "%s一镰刀下去，%s的灵魂灰飞烟灭")
@VariantEnUS(id = "shovel", value = "%s got dug up by %s")
@VariantZhCN(id = "shovel", value = "%s被%s用锹掏死了")
@VariantEnUS(id = "spade", value = "%s got excavated by %s")
@VariantZhCN(id = "spade", value = "%s被%s用铲子挖死了")
@VariantEnUS(id = "wire_cutter", value = "%s has cut the cable for the Life Support Machine of %s")
@VariantZhCN(id = "wire_cutter", value = "%s用剪线钳剪断了%s的血管")
@VariantEnUS(id = "wrench", value = "%s gave %s a whack with the Wrench!")
@VariantZhCN(id = "wrench", value = "%s被%s用扳手夯死了！")
@VariantEnUS(id = "wrench_hv", value = "%s's pipes were loosened by %s")
@VariantZhCN(id = "wrench_hv", value = "%s的血管被%s狠狠拧松了")
@VariantEnUS(id = "wrench_iv", value = "%s had a Monkey Wrench thrown into their plans by %s")
@VariantZhCN(id = "wrench_iv", value = "%2$s一扳手下去，扳倒了%1$s的美好人生")
@VariantEnUS(id = "wrench_lv", value = "%s's pipes were loosened by %s")
@VariantZhCN(id = "wrench_lv", value = "%s的血管被%s狠狠拧松了")
public class GTDamageTypes {

    public static final ResourceKey<DamageType> HEAT = REGISTRATE.damageType("heat")
            .localization(text -> text.source("%s was boiled alive").translation(MinecraftLocale.ZH_CN, "%s被活活煮熟了"))
            .localizationVariant("player",
                    text -> text.source("%s was boiled alive by %s").translation(MinecraftLocale.ZH_CN, "%s被%s活活煮熟了"))
            .register();
    public static final ResourceKey<DamageType> CHEMICAL = REGISTRATE.damageType("chemical")
            .localization(
                    text -> text.source("%s had a chemical accident").translation(MinecraftLocale.ZH_CN, "%s历经了一场化学事故"))
            .register();
    public static final ResourceKey<DamageType> ELECTRIC = REGISTRATE.damageType("electric")
            .localization(text -> text.source("%s was electrocuted").translation(MinecraftLocale.ZH_CN, "%s触电身亡"))
            .register();
    public static final ResourceKey<DamageType> RADIATION = REGISTRATE.damageType("radiation")
            .localization(
                    text -> text.source("%s glows with joy now").translation(MinecraftLocale.ZH_CN, "%s放射出了喜悦的光芒"))
            .register();
    public static final ResourceKey<DamageType> TURBINE = REGISTRATE.damageType("turbine")
            .localization(text -> text.source("%s put their head into a turbine").translation(MinecraftLocale.ZH_CN,
                    "%s一头扎进了涡轮里"))
            .register();

    public static void init() {}

    public static void bootstrap(BootstrapContext<DamageType> ctx) {
        ctx.register(HEAT, new DamageType("gtpm.heat", 0, DamageEffects.BURNING));
        ctx.register(CHEMICAL, new DamageType("gtpm.chemical", 0));
        ctx.register(ELECTRIC, new DamageType("gtpm.electric", 0));
        ctx.register(RADIATION, new DamageType("gtpm.radiation", 0));
        ctx.register(TURBINE, new DamageType("gtpm.turbine", 0));

        for (var entry : MedicalCondition.CONDITIONS.entrySet()) {
            String name = entry.getKey();
            MedicalCondition condition = entry.getValue();
            ctx.register(condition.getDamageType(),
                    new DamageType("gtpm.medical_condition." + name, DamageScaling.NEVER, 0));
        }
    }
}
