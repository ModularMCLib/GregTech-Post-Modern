package com.modularmc.gtpm.common.data;

import com.modularmc.gtpm.api.data.medicalcondition.MedicalCondition;
import com.modularmc.gtpm.api.data.medicalcondition.Symptom;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;
import com.modularmc.registrate.localization.annotation.ZhCN;

import static com.modularmc.gtpm.api.data.tag.TagPrefix.dust;
import static com.modularmc.gtpm.common.data.GTMaterials.*;

@TransPrefix(valuePrefix = "death.attack.gtpm.medical_condition")
@VariantEnUS(id = "arsenicosis", value = "%s got arsenic poisoning")
@VariantZhCN(id = "arsenicosis", value = "%s死于砷中毒")
@VariantEnUS(id = "asbestosis", value = "%s got mesothelioma")
@VariantZhCN(id = "asbestosis", value = "%s得了间皮瘤")
@VariantEnUS(id = "berylliosis", value = "%s mined emeralds a bit too greedily")
@VariantZhCN(id = "berylliosis", value = "%s贪婪地挖掘绿宝石，结果有点过火了")
@VariantEnUS(id = "carbon_monoxide_poisoning", value = "%s left the stove on")
@VariantZhCN(id = "carbon_monoxide_poisoning", value = "%s离开时炉子还开着")
@VariantEnUS(id = "carcinogen", value = "%s got leukemia")
@VariantZhCN(id = "carcinogen", value = "%s身患白血病")
@VariantEnUS(id = "chemical_burns", value = "%s had a chemical accident")
@VariantZhCN(id = "chemical_burns", value = "%s历经了一场化学事故")
@VariantEnUS(id = "irritant", value = "%s got a §n§lREALLY§r bad rash")
@VariantZhCN(id = "irritant", value = "%s身上长了§n§l极其严重§r的皮疹")
@VariantEnUS(id = "methanol_poisoning", value = "%s tried to drink moonshine during the prohibition")
@VariantZhCN(id = "methanol_poisoning", value = "%s在禁酒令下尝试饮用私酿烈酒")
@VariantEnUS(id = "nausea", value = "%s died of nausea")
@VariantZhCN(id = "nausea", value = "%s死于恶心")
@VariantEnUS(id = "none", value = "%s died of... nothing?")
@VariantZhCN(id = "none", value = "%s死于...什么都没有？")
@VariantEnUS(id = "poison", value = "%s forgot that poisonous materials are, in fact, poisonous")
@VariantZhCN(id = "poison", value = "%s忘了毒物的确有毒")
@VariantEnUS(id = "silicosis", value = "%s didn't die of tuberculosis. it was silicosis.")
@VariantZhCN(id = "silicosis", value = "%s不是死于肺结核，而是矽肺病")
@VariantEnUS(id = "weak_poison", value = "%s ate lead (or mercury!)")
@VariantZhCN(id = "weak_poison", value = "%s吞下了铅（或水银！）")
public class GTMedicalConditions {

    // General Conditions
    @TransKey("gtpm.medical_condition.none")
    @EnUS("§2Not Dangerous")
    @ZhCN("§2无害")
    public static final MedicalCondition NONE = new MedicalCondition("none", 0xffffff, 0);
    @TransKey("gtpm.medical_condition.chemical_burns")
    @EnUS("§5Chemical burns")
    @ZhCN("§5化学烧伤")
    public static final MedicalCondition CHEMICAL_BURNS = new MedicalCondition("chemical_burns", 0xbc305a, 200,
            MedicalCondition.IdleProgressionType.HEAL, 2, false,
            new Symptom.ConfiguredSymptom(Symptom.WEAKNESS))
            .setRecipeModifier(builder -> builder
                    .outputFluids(DilutedHydrochloricAcid.getFluid(500))
                    .outputFluids(DilutedSulfuricAcid.getFluid(750)));
    @TransKey("gtpm.medical_condition.poison")
    @EnUS("§2Poisonous")
    @ZhCN("§2中毒")
    public static final MedicalCondition POISON = new MedicalCondition("poison", 0xA36300, 600,
            MedicalCondition.IdleProgressionType.HEAL, 2, true,
            new Symptom.ConfiguredSymptom(Symptom.WEAK_POISONING),
            new Symptom.ConfiguredSymptom(Symptom.WEAKNESS, .5f))
            .setRecipeModifier(builder -> builder
                    .outputFluids(SulfurTrioxide.getFluid(1000)));
    @TransKey("gtpm.medical_condition.weak_poison")
    @EnUS("§aWeakly poisonous")
    @ZhCN("§a轻度中毒")
    public static final MedicalCondition WEAK_POISON = new MedicalCondition("weak_poison", 0x6D7917, 3000,
            MedicalCondition.IdleProgressionType.NONE, 0, false,
            new Symptom.ConfiguredSymptom(Symptom.WEAK_POISONING, 6, .3f))
            .setRecipeModifier(builder -> builder
                    .outputFluids(NitricOxide.getFluid(1000)));
    @TransKey("gtpm.medical_condition.irritant")
    @EnUS("§6Irritant")
    @ZhCN("§6刺激性")
    public static final MedicalCondition IRRITANT = new MedicalCondition("irritant", 0x02512f, 600,
            MedicalCondition.IdleProgressionType.HEAL, 5, false,
            new Symptom.ConfiguredSymptom(Symptom.RANDOM_DAMAGE),
            new Symptom.ConfiguredSymptom(Symptom.WEAKNESS, 0.5f))
            .setRecipeModifier(builder -> builder
                    .outputItems(dust, DarkAsh, 4));
    @TransKey("gtpm.medical_condition.nausea")
    @EnUS("§3Nauseating")
    @ZhCN("§3恶心")
    public static final MedicalCondition NAUSEA = new MedicalCondition("nausea", 0x1D4A00, 600,
            MedicalCondition.IdleProgressionType.HEAL, 5, false,
            new Symptom.ConfiguredSymptom(Symptom.NAUSEA))
            .setRecipeModifier(builder -> builder
                    .outputFluids(CarbonMonoxide.getFluid(50)));
    @TransKey("gtpm.medical_condition.carcinogen")
    @EnUS("§eCarcinogenic")
    @ZhCN("§e致癌")
    public static final MedicalCondition CARCINOGEN = new MedicalCondition("carcinogen", 0x0f570f, 20000,
            MedicalCondition.IdleProgressionType.NONE, 0, true,
            new Symptom.ConfiguredSymptom(Symptom.DEATH),
            new Symptom.ConfiguredSymptom(Symptom.HEALTH_DEBUFF, .75f),
            new Symptom.ConfiguredSymptom(Symptom.AIR_SUPPLY_DEBUFF, .5f),
            new Symptom.ConfiguredSymptom(Symptom.MINING_FATIGUE, .4f),
            new Symptom.ConfiguredSymptom(Symptom.SLOWNESS, .4f),
            new Symptom.ConfiguredSymptom(Symptom.HUNGER, .3f),
            new Symptom.ConfiguredSymptom(Symptom.WEAKNESS, .2f));

    // Material specific Conditions
    @TransKey("gtpm.medical_condition.asbestosis")
    @EnUS("§dAsbestosis")
    @ZhCN("§d石棉肺")
    public static final MedicalCondition ASBESTOSIS = new MedicalCondition("asbestosis", 0xe3e3e3, 5000,
            MedicalCondition.IdleProgressionType.HEAL, 1, true,
            new Symptom.ConfiguredSymptom(Symptom.HEALTH_DEBUFF, .6f),
            new Symptom.ConfiguredSymptom(Symptom.AIR_SUPPLY_DEBUFF, .3f),
            new Symptom.ConfiguredSymptom(Symptom.HUNGER, .2f),
            new Symptom.ConfiguredSymptom(Symptom.WEAKNESS, .2f))
            .setRecipeModifier(builder -> builder
                    .outputItems(dust, Asbestos, 4));
    @TransKey("gtpm.medical_condition.arsenicosis")
    @EnUS("§bArsenicosis")
    @ZhCN("§b砷中毒")
    public static final MedicalCondition ARSENICOSIS = new MedicalCondition("arsenicosis", 0xbd4b15, 1000,
            MedicalCondition.IdleProgressionType.HEAL, 1, true,
            new Symptom.ConfiguredSymptom(Symptom.WITHER),
            new Symptom.ConfiguredSymptom(Symptom.HEALTH_DEBUFF, .6f),
            new Symptom.ConfiguredSymptom(Symptom.SLOWNESS, 2, .5f),
            new Symptom.ConfiguredSymptom(Symptom.WEAKNESS, 2, .3f),
            new Symptom.ConfiguredSymptom(Symptom.HUNGER, 2, .2f),
            new Symptom.ConfiguredSymptom(Symptom.NAUSEA, .1f))
            .setRecipeModifier(builder -> builder
                    .outputItems(dust, Arsenic, 4));
    @TransKey("gtpm.medical_condition.silicosis")
    @EnUS("§1Silicosis")
    @ZhCN("§1矽肺病")
    public static final MedicalCondition SILICOSIS = new MedicalCondition("silicosis", 0x5d6c91, 15000,
            MedicalCondition.IdleProgressionType.HEAL, .5f, true,
            new Symptom.ConfiguredSymptom(Symptom.HEALTH_DEBUFF, 4, .75f),
            new Symptom.ConfiguredSymptom(Symptom.AIR_SUPPLY_DEBUFF, .6f))
            .setRecipeModifier(builder -> builder
                    .outputItems(dust, SiliconDioxide, 4));
    @TransKey("gtpm.medical_condition.berylliosis")
    @EnUS("§5Berylliosis")
    @ZhCN("§5铍中毒")
    public static final MedicalCondition BERYLLIOSIS = new MedicalCondition("berylliosis", 0x0c6539, 10000,
            MedicalCondition.IdleProgressionType.HEAL, .5f, true,
            new Symptom.ConfiguredSymptom(Symptom.WITHER),
            new Symptom.ConfiguredSymptom(Symptom.RANDOM_DAMAGE, 1, .7f),
            new Symptom.ConfiguredSymptom(Symptom.SLOWNESS, 2, .5f),
            new Symptom.ConfiguredSymptom(Symptom.WEAKNESS, 2, .4f))
            .setRecipeModifier(builder -> builder
                    .outputItems(dust, Beryllium, 4));
    @TransKey("gtpm.medical_condition.methanol_poisoning")
    @EnUS("§6Methanol Poisoning")
    @ZhCN("§6甲醇中毒")
    public static final MedicalCondition METHANOL_POISONING = new MedicalCondition("methanol_poisoning", 0xaa8800, 500,
            MedicalCondition.IdleProgressionType.HEAL, .5f, true,
            new Symptom.ConfiguredSymptom(Symptom.POISONING),
            new Symptom.ConfiguredSymptom(Symptom.SLOWNESS, 1, .75f),
            new Symptom.ConfiguredSymptom(Symptom.WEAKNESS, 2, .5f),
            new Symptom.ConfiguredSymptom(Symptom.BLINDNESS, 2, .25f))
            .setRecipeModifier(builder -> builder
                    .outputFluids(Methanol.getFluid(1000)));
    @TransKey("gtpm.medical_condition.carbon_monoxide_poisoning")
    @EnUS("§7Carbon Monoxide Poisoning")
    @ZhCN("§7一氧化碳污染")
    public static final MedicalCondition CARBON_MONOXIDE_POISONING = new MedicalCondition("carbon_monoxide_poisoning",
            0x041525, 2000, MedicalCondition.IdleProgressionType.HEAL, 1, true,
            new Symptom.ConfiguredSymptom(Symptom.DEATH),
            new Symptom.ConfiguredSymptom(Symptom.SLOWNESS, 2, .75f),
            new Symptom.ConfiguredSymptom(Symptom.NAUSEA, 2, .5f),
            new Symptom.ConfiguredSymptom(Symptom.WEAKNESS, 2, .25f))
            .setRecipeModifier(builder -> builder
                    .outputFluids(CarbonMonoxide.getFluid(1000)));
}
