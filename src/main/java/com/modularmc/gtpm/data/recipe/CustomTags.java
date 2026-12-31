package com.modularmc.gtpm.data.recipe;

import com.modularmc.gtpm.api.data.chemical.material.Material;
import com.modularmc.gtpm.common.registry.GTRegistration;
import com.modularmc.gtpm.utils.TagUtil;

import com.modularmc.registrate.localization.LocalizationDeclaration;
import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.Tags;

import org.jetbrains.annotations.ApiStatus;

@TransPrefix(valuePrefix = "tag.item.c")
@VariantEnUS(id = "silicon", value = "Silicon")
@VariantZhCN(id = "silicon", value = "硅")
@VariantEnUS(id = "silicon.plates", value = "Silicon Plates")
@VariantZhCN(id = "silicon.plates", value = "硅板")
@VariantEnUS(id = "treated_wood", value = "Treated Wood")
@VariantZhCN(id = "treated_wood", value = "防腐木")
public class CustomTags {

    // Added Vanilla tags
    @TransKey("tag.item.c.pistons")
    @EnUS("Pistons")
    @ZhCN("活塞")
    public static final TagKey<Item> PISTONS = TagUtil.createItemTag("pistons");
    // common/mod compat tags
    @TransKey("tag.item.c.doughs")
    @EnUS("Doughs")
    @ZhCN("面团")
    public static final TagKey<Item> DOUGHS = TagUtil.createItemTag("doughs");
    @TransKey("tag.item.c.doughs.wheat")
    @EnUS("Wheat Doughs")
    @ZhCN("小麦面团")
    public static final TagKey<Item> WHEAT_DOUGHS = TagUtil.createItemTag("doughs/wheat");
    @TransKey("tag.item.c.grains")
    @EnUS("Grains")
    @ZhCN("谷物")
    public static final TagKey<Item> GRAINS = TagUtil.createItemTag("grains");
    @TransKey("tag.item.c.grains.wheat")
    @EnUS("Wheat Grains")
    @ZhCN("小麦谷粒")
    public static final TagKey<Item> WHEAT_GRAINS = TagUtil.createItemTag("grains/wheat");

    // Why did I put them all here? Why not? Science isn't about why, it's about why NOT!
    // Why is so much of our science dangerous? Why don't you marry safe science if you love it so much!?
    // IN FACT, WHY NOT INVENT A SAFETY DOOR THAT WON'T HIT YOU ON THE BUTT ON THE WAY OUT BECAUSE YOU'RE FIRED!!!
    // Not you test subject, you're doing fine.
    // YES, YOU. BOX. YOUR STUFF. OUT THE FRONT DOOR. PARKING LOT. CAR. GOODBYE!
    @TransKey("tag.item.c.coral_blocks.alive")
    @EnUS("Living Coral Blocks")
    @ZhCN("活珊瑚块")
    public static final TagKey<Item> ALIVE_CORAL_BLOCK_ITEMS = TagUtil.createItemTag("coral_blocks/alive");
    @TransKey("tag.item.c.coral_blocks.dead")
    @EnUS("Dead Coral Blocks")
    @ZhCN("失活珊瑚块")
    public static final TagKey<Item> DEAD_CORAL_BLOCK_ITEMS = TagUtil.createItemTag("coral_blocks/dead");
    @TransKey("tag.item.c.coral_blocks")
    @EnUS("Coral Blocks")
    @ZhCN("珊瑚块")
    public static final TagKey<Item> CORAL_BLOCK_ITEMS = TagUtil.createItemTag("coral_blocks");
    @TransKey("tag.item.c.coral_plants.alive")
    @EnUS("Living Coral Plants")
    @ZhCN("活珊瑚植株")
    public static final TagKey<Item> ALIVE_CORAL_PLANT_ITEMS = TagUtil.createItemTag("coral_plants/alive");
    @TransKey("tag.item.c.coral_plants.dead")
    @EnUS("Dead Coral Plants")
    @ZhCN("失活珊瑚植株")
    public static final TagKey<Item> DEAD_CORAL_PLANT_ITEMS = TagUtil.createItemTag("coral_plants/dead");
    @TransKey("tag.item.c.coral_plants")
    @EnUS("Coral Plants")
    @ZhCN("珊瑚植株")
    public static final TagKey<Item> CORAL_PLANT_ITEMS = TagUtil.createItemTag("coral_plants");
    @TransKey("tag.item.c.coral_fans.alive")
    @EnUS("Living Coral Fans")
    @ZhCN("活珊瑚扇")
    public static final TagKey<Item> ALIVE_CORAL_FAN_ITEMS = TagUtil.createItemTag("coral_fans/alive");
    @TransKey("tag.item.c.coral_fans.dead")
    @EnUS("Dead Coral Fans")
    @ZhCN("失活珊瑚扇")
    public static final TagKey<Item> DEAD_CORAL_FAN_ITEMS = TagUtil.createItemTag("coral_fans/dead");
    @TransKey("tag.item.c.coral_fans")
    @EnUS("Coral Fans")
    @ZhCN("珊瑚扇")
    public static final TagKey<Item> CORAL_FAN_ITEMS = TagUtil.createItemTag("coral_fans");
    @TransKey("tag.item.c.corals.alive")
    @EnUS("Living Corals")
    @ZhCN("活珊瑚")
    public static final TagKey<Item> ALIVE_CORAL_ITEMS = TagUtil.createItemTag("corals/alive");
    @TransKey("tag.item.c.corals.dead")
    @EnUS("Dead Corals")
    @ZhCN("失活珊瑚")
    public static final TagKey<Item> DEAD_CORAL_ITEMS = TagUtil.createItemTag("corals/dead");
    @TransKey("tag.item.c.corals")
    @EnUS("Corals")
    @ZhCN("珊瑚")
    public static final TagKey<Item> CORAL_ITEMS = TagUtil.createItemTag("corals");

    // Added Gregtech tags
    @TransKey("tag.item.c.transistors")
    @EnUS("Transistors")
    @ZhCN("晶体管")
    public static final TagKey<Item> TRANSISTORS = TagUtil.createItemTag("transistors");
    @TransKey("tag.item.c.resistors")
    @EnUS("Resistors")
    @ZhCN("电阻")
    public static final TagKey<Item> RESISTORS = TagUtil.createItemTag("resistors");
    @TransKey("tag.item.c.capacitors")
    @EnUS("Capacitors")
    @ZhCN("电容")
    public static final TagKey<Item> CAPACITORS = TagUtil.createItemTag("capacitors");
    @TransKey("tag.item.c.diodes")
    @EnUS("Diodes")
    @ZhCN("二极管")
    public static final TagKey<Item> DIODES = TagUtil.createItemTag("diodes");
    @TransKey("tag.item.c.inductors")
    @EnUS("Inductors")
    @ZhCN("电感")
    public static final TagKey<Item> INDUCTORS = TagUtil.createItemTag("inductors");

    @TransKey("tag.item.c.circuits")
    @EnUS("Circuits")
    @ZhCN("电路")
    public static final TagKey<Item> CIRCUITS = TagUtil.createItemTag("circuits");
    @TransKey("tag.item.c.circuits.ulv")
    @EnUS("ULV Circuits")
    @ZhCN("ULV电路")
    public static final TagKey<Item> ULV_CIRCUITS = TagUtil.createItemTag("circuits/ulv");
    @TransKey("tag.item.c.circuits.lv")
    @EnUS("LV Circuits")
    @ZhCN("LV电路")
    public static final TagKey<Item> LV_CIRCUITS = TagUtil.createItemTag("circuits/lv");
    @TransKey("tag.item.c.circuits.mv")
    @EnUS("MV Circuits")
    @ZhCN("MV电路")
    public static final TagKey<Item> MV_CIRCUITS = TagUtil.createItemTag("circuits/mv");
    @TransKey("tag.item.c.circuits.hv")
    @EnUS("HV Circuits")
    @ZhCN("HV电路")
    public static final TagKey<Item> HV_CIRCUITS = TagUtil.createItemTag("circuits/hv");
    @TransKey("tag.item.c.circuits.ev")
    @EnUS("EV Circuits")
    @ZhCN("EV电路")
    public static final TagKey<Item> EV_CIRCUITS = TagUtil.createItemTag("circuits/ev");
    @TransKey("tag.item.c.circuits.iv")
    @EnUS("IV Circuits")
    @ZhCN("IV电路")
    public static final TagKey<Item> IV_CIRCUITS = TagUtil.createItemTag("circuits/iv");
    @TransKey("tag.item.c.circuits.luv")
    @EnUS("LuV Circuits")
    @ZhCN("LuV电路")
    public static final TagKey<Item> LuV_CIRCUITS = TagUtil.createItemTag("circuits/luv");
    @TransKey("tag.item.c.circuits.zpm")
    @EnUS("ZPM Circuits")
    @ZhCN("ZPM电路")
    public static final TagKey<Item> ZPM_CIRCUITS = TagUtil.createItemTag("circuits/zpm");
    @TransKey("tag.item.c.circuits.uv")
    @EnUS("UV Circuits")
    @ZhCN("UV电路")
    public static final TagKey<Item> UV_CIRCUITS = TagUtil.createItemTag("circuits/uv");
    @TransKey("tag.item.c.circuits.uhv")
    @EnUS("UHV Circuits")
    @ZhCN("UHV电路")
    public static final TagKey<Item> UHV_CIRCUITS = TagUtil.createItemTag("circuits/uhv");
    @TransKey("tag.item.c.circuits.uev")
    @EnUS("UEV Circuits")
    @ZhCN("UEV电路")
    public static final TagKey<Item> UEV_CIRCUITS = TagUtil.createItemTag("circuits/uev");
    @TransKey("tag.item.c.circuits.uiv")
    @EnUS("UIV Circuits")
    @ZhCN("UIV电路")
    public static final TagKey<Item> UIV_CIRCUITS = TagUtil.createItemTag("circuits/uiv");
    @TransKey("tag.item.c.circuits.uxv")
    @EnUS("UXV Circuits")
    @ZhCN("UXV电路")
    public static final TagKey<Item> UXV_CIRCUITS = TagUtil.createItemTag("circuits/uxv");
    @TransKey("tag.item.c.circuits.opv")
    @EnUS("OpV Circuits")
    @ZhCN("OpV电路")
    public static final TagKey<Item> OpV_CIRCUITS = TagUtil.createItemTag("circuits/opv");
    @TransKey("tag.item.c.circuits.max")
    @EnUS("MAX Circuits")
    @ZhCN("MAX电路")
    public static final TagKey<Item> MAX_CIRCUITS = TagUtil.createItemTag("circuits/max");

    @SuppressWarnings("unchecked")
    public static final TagKey<Item>[] CIRCUITS_ARRAY = new TagKey[] {
            ULV_CIRCUITS,
            LV_CIRCUITS,
            MV_CIRCUITS,
            HV_CIRCUITS,
            EV_CIRCUITS,
            IV_CIRCUITS,
            LuV_CIRCUITS,
            ZPM_CIRCUITS,
            UV_CIRCUITS,
            UHV_CIRCUITS,
            UEV_CIRCUITS,
            UIV_CIRCUITS,
            UXV_CIRCUITS,
            OpV_CIRCUITS,
            MAX_CIRCUITS
    };

    @TransKey("tag.item.c.batteries")
    @EnUS("Batteries")
    @ZhCN("电池")
    public static final TagKey<Item> BATTERIES = TagUtil.createItemTag("batteries");
    @TransKey("tag.item.c.batteries.ulv")
    @EnUS("ULV Batteries")
    @ZhCN("ULV电池")
    public static final TagKey<Item> ULV_BATTERIES = TagUtil.createItemTag("batteries/ulv");
    @TransKey("tag.item.c.batteries.lv")
    @EnUS("LV Batteries")
    @ZhCN("LV电池")
    public static final TagKey<Item> LV_BATTERIES = TagUtil.createItemTag("batteries/lv");
    @TransKey("tag.item.c.batteries.mv")
    @EnUS("MV Batteries")
    @ZhCN("MV电池")
    public static final TagKey<Item> MV_BATTERIES = TagUtil.createItemTag("batteries/mv");
    @TransKey("tag.item.c.batteries.hv")
    @EnUS("HV Batteries")
    @ZhCN("HV电池")
    public static final TagKey<Item> HV_BATTERIES = TagUtil.createItemTag("batteries/hv");
    @TransKey("tag.item.c.batteries.ev")
    @EnUS("EV Batteries")
    @ZhCN("EV电池")
    public static final TagKey<Item> EV_BATTERIES = TagUtil.createItemTag("batteries/ev");
    @TransKey("tag.item.c.batteries.iv")
    @EnUS("IV Batteries")
    @ZhCN("IV电池")
    public static final TagKey<Item> IV_BATTERIES = TagUtil.createItemTag("batteries/iv");
    @TransKey("tag.item.c.batteries.luv")
    @EnUS("LuV Batteries")
    @ZhCN("LuV电池")
    public static final TagKey<Item> LuV_BATTERIES = TagUtil.createItemTag("batteries/luv");
    @TransKey("tag.item.c.batteries.zpm")
    @EnUS("ZPM Batteries")
    @ZhCN("ZPM电池")
    public static final TagKey<Item> ZPM_BATTERIES = TagUtil.createItemTag("batteries/zpm");
    @TransKey("tag.item.c.batteries.uv")
    @EnUS("UV Batteries")
    @ZhCN("UV电池")
    public static final TagKey<Item> UV_BATTERIES = TagUtil.createItemTag("batteries/uv");
    @TransKey("tag.item.c.batteries.uhv")
    @EnUS("UHV Batteries")
    @ZhCN("UHV电池")
    public static final TagKey<Item> UHV_BATTERIES = TagUtil.createItemTag("batteries/uhv");

    @SuppressWarnings("unchecked")
    public static final TagKey<Item>[] BATTERIES_ARRAY = new TagKey[] {
            ULV_BATTERIES,
            LV_BATTERIES,
            MV_BATTERIES,
            HV_BATTERIES,
            EV_BATTERIES,
            IV_BATTERIES,
            LuV_BATTERIES,
            ZPM_BATTERIES,
            UV_BATTERIES,
            UHV_BATTERIES
    };

    @TransKey("tag.item.c.electric_motors")
    @EnUS("Electric Motors")
    @ZhCN("电动马达")
    public static final TagKey<Item> ELECTRIC_MOTORS = TagUtil.createItemTag("electric_motors");
    @TransKey("tag.item.c.electric_pumps")
    @EnUS("Electric Pumps")
    @ZhCN("电动泵")
    public static final TagKey<Item> ELECTRIC_PUMPS = TagUtil.createItemTag("electric_pumps");
    @TransKey("tag.item.c.fluid_regulators")
    @EnUS("Fluid Regulators")
    @ZhCN("流体校准器")
    public static final TagKey<Item> FLUID_REGULATORS = TagUtil.createItemTag("fluid_regulators");
    @TransKey("tag.item.c.conveyor_modules")
    @EnUS("Conveyor Modules")
    @ZhCN("传送带")
    public static final TagKey<Item> CONVEYOR_MODULES = TagUtil.createItemTag("conveyor_modules");
    @TransKey("tag.item.c.electric_pistons")
    @EnUS("Electric Pistons")
    @ZhCN("电力活塞")
    public static final TagKey<Item> ELECTRIC_PISTONS = TagUtil.createItemTag("electric_pistons");
    @TransKey("tag.item.c.robot_arms")
    @EnUS("Robot Arms")
    @ZhCN("机械臂")
    public static final TagKey<Item> ROBOT_ARMS = TagUtil.createItemTag("robot_arms");
    @TransKey("tag.item.c.field_generators")
    @EnUS("Field Generators")
    @ZhCN("力场发生器")
    public static final TagKey<Item> FIELD_GENERATORS = TagUtil.createItemTag("field_generators");
    @TransKey("tag.item.c.emitters")
    @EnUS("Emitters")
    @ZhCN("发射器")
    public static final TagKey<Item> EMITTERS = TagUtil.createItemTag("emitters");
    @TransKey("tag.item.c.sensors")
    @EnUS("Sensors")
    @ZhCN("传感器")
    public static final TagKey<Item> SENSORS = TagUtil.createItemTag("sensors");

    @TransKey("tag.item.c.ppe_armor")
    @EnUS("Personal Protective Equipment")
    @ZhCN("个人防护装备")
    public static final TagKey<Item> PPE_ARMOR = TagUtil.createItemTag("ppe_armor");
    @TransKey("tag.item.c.step_boots")
    @EnUS("Step-Assist Boots")
    @ZhCN("辅助跨步靴")
    public static final TagKey<Item> STEP_BOOTS = TagUtil.createItemTag("step_boots");
    @TransKey("tag.item.c.rubber_logs")
    @EnUS("Rubber Logs")
    @ZhCN("橡胶原木")
    public static final TagKey<Item> RUBBER_LOGS = TagUtil.createItemTag("rubber_logs");

    public static final TagKey<Block> CLEANROOM_DOORS = TagUtil.createModBlockTag("cleanroom_doors");

    @TransKey("tag.item.c.chemical_bath_washable")
    @EnUS("Chemical Bath Washable Ores")
    @ZhCN("可化学洗浴矿石")
    public static final TagKey<Item> CHEM_BATH_WASHABLE = TagUtil.createItemTag("chemical_bath_washable");
    private static final LocalizationDeclaration CHEM_BATH_WASHABLE_NAME = new LocalizationDeclaration.Builder()
            .source("Ores Washable in %s")
            .translation(MinecraftLocale.ZH_CN, "可用%s洗浴的矿石")
            .build();

    @ApiStatus.Internal
    public static ResourceLocation chemicalBathTag(Material washFluid) {
        return CHEM_BATH_WASHABLE.location().withSuffix("/" + washFluid.getName());
    }

    @ApiStatus.Internal
    public static void localizeChemicalBathTag(Material washFluid) {
        var key = chemicalBathTag(washFluid).toLanguageKey("tag.item").replace('/', '.');
        GTRegistration.REGISTRATE.addDefaultLocalization(key,
                () -> washFluid.formatLocalization(CHEM_BATH_WASHABLE_NAME));
    }

    @TransKey("tag.item.c.skip_item_detector")
    @EnUS("Items Ignored by Item Detectors")
    @ZhCN("物品检测器忽略的物品")
    public static final TagKey<Item> SKIP_ITEM_DETECTOR = TagUtil.createItemTag("skip_item_detector");

    // Mineability tags
    public static final TagKey<Block> MINEABLE_WITH_WRENCH = TagUtil.createBlockTag("mineable/wrench");
    public static final TagKey<Block> MINEABLE_WITH_WIRE_CUTTER = TagUtil.createBlockTag("mineable/wire_cutter");
    public static final TagKey<Block> MINEABLE_WITH_SAW = TagUtil.createBlockTag("mineable/saw");
    public static final TagKey<Block> MINEABLE_WITH_HAMMER = TagUtil.createBlockTag("mineable/hammer");
    public static final TagKey<Block> MINEABLE_WITH_CROWBAR = TagUtil.createBlockTag("mineable/crowbar");
    public static final TagKey<Block> MINEABLE_WITH_KNIFE = TagUtil.createBlockTag("mineable/knife");
    public static final TagKey<Block> MINEABLE_WITH_SHEARS = TagUtil.createBlockTag("mineable/shears");
    public static final TagKey<Block> MINEABLE_WITH_CONFIG_VALID_PICKAXE_WRENCH = TagUtil
            .createModBlockTag("mineable/pickaxe_or_wrench");
    public static final TagKey<Block> MINEABLE_WITH_CONFIG_VALID_PICKAXE_WIRE_CUTTER = TagUtil
            .createModBlockTag("mineable/pickaxe_or_wire_cutter");

    public static final TagKey<Block> NEEDS_DURANIUM_TOOL = TagUtil.createModBlockTag("needs_duranium_tool");
    public static final TagKey<Block> NEEDS_NEUTRONIUM_TOOL = TagUtil.createModBlockTag("needs_neutronium_tool");
    public static final TagKey<Block> INCORRECT_FOR_DURANIUM_TOOL = TagUtil
            .createModBlockTag("incorrect_for_duranium_tool");
    public static final TagKey<Block> INCORRECT_FOR_NEUTRONIUM_TOOL = TagUtil
            .createModBlockTag("incorrect_for_neutronium_tool");

    // Tool tags
    @TransKey("tag.item.c.tools.igniter")
    @EnUS("Igniters")
    @ZhCN("打火器")
    public static final TagKey<Item> TOOLS_IGNITER = TagUtil.createItemTag("tools/igniter");
    @TransKey("tag.item.c.tools.butchery_knife")
    @EnUS("Butchery Knives")
    @ZhCN("屠刀")
    public static final TagKey<Item> TOOLS_BUTCHERY_KNIFE = TagUtil.createItemTag("tools/butchery_knife");
    @TransKey("tag.item.c.tools.buzzsaw")
    @EnUS("Buzzsaws")
    @ZhCN("圆锯")
    public static final TagKey<Item> TOOLS_BUZZSAW = TagUtil.createItemTag("tools/buzzsaw");
    @TransKey("tag.item.c.tools.chainsaw")
    @EnUS("Chainsaws")
    @ZhCN("链锯")
    public static final TagKey<Item> TOOLS_CHAINSAW = TagUtil.createItemTag("tools/chainsaw");
    @TransKey("tag.item.c.tools.crowbar")
    @EnUS("Crowbars")
    @ZhCN("撬棍")
    public static final TagKey<Item> TOOLS_CROWBAR = TagUtil.createItemTag("tools/crowbar");
    @TransKey("tag.item.c.tools.drill")
    @EnUS("Drills")
    @ZhCN("电钻")
    public static final TagKey<Item> TOOLS_DRILL = TagUtil.createItemTag("tools/drill");
    @TransKey("tag.item.c.tools.file")
    @EnUS("Files")
    @ZhCN("锉")
    public static final TagKey<Item> TOOLS_FILE = TagUtil.createItemTag("tools/file");
    @TransKey("tag.item.c.tools.hammer")
    @EnUS("Hammers")
    @ZhCN("锻造锤")
    public static final TagKey<Item> TOOLS_HAMMER = TagUtil.createItemTag("tools/hammer");
    @TransKey("tag.item.c.tools.knife")
    @EnUS("Knives")
    @ZhCN("刀")
    public static final TagKey<Item> TOOLS_KNIFE = TagUtil.createItemTag("tools/knife");
    @TransKey("tag.item.c.tools.mallet")
    @EnUS("Soft Mallets")
    @ZhCN("软锤")
    public static final TagKey<Item> TOOLS_MALLET = TagUtil.createItemTag("tools/mallet");
    @TransKey("tag.item.c.tools.mining_hammer")
    @EnUS("Mining Hammers")
    @ZhCN("采矿锤")
    public static final TagKey<Item> TOOLS_MINING_HAMMER = TagUtil.createItemTag("tools/mining_hammer");
    @TransKey("tag.item.c.tools.mortar")
    @EnUS("Mortars")
    @ZhCN("研钵")
    public static final TagKey<Item> TOOLS_MORTAR = TagUtil.createItemTag("tools/mortar");
    @TransKey("tag.item.c.tools.plunger")
    @EnUS("Plungers")
    @ZhCN("搋子")
    public static final TagKey<Item> TOOLS_PLUNGER = TagUtil.createItemTag("tools/plunger");
    @TransKey("tag.item.c.tools.saw")
    @EnUS("Saws")
    @ZhCN("锯")
    public static final TagKey<Item> TOOLS_SAW = TagUtil.createItemTag("tools/saw");
    @TransKey("tag.item.c.tools.screwdriver")
    @EnUS("Screwdrivers")
    @ZhCN("螺丝刀")
    public static final TagKey<Item> TOOLS_SCREWDRIVER = TagUtil.createItemTag("tools/screwdriver");
    @TransKey("tag.item.c.tools.scythe")
    @EnUS("Scythes")
    @ZhCN("镰刀")
    public static final TagKey<Item> TOOLS_SCYTHE = TagUtil.createItemTag("tools/scythe");
    public static final TagKey<Item> TOOLS_SHEAR = Tags.Items.TOOLS_SHEAR;
    @TransKey("tag.item.c.tools.spade")
    @EnUS("Spades")
    @ZhCN("铲")
    public static final TagKey<Item> TOOLS_SPADE = TagUtil.createItemTag("tools/spade");
    @TransKey("tag.item.c.tools.wire_cutter")
    @EnUS("Wire Cutters")
    @ZhCN("剪线钳")
    public static final TagKey<Item> TOOLS_WIRE_CUTTER = TagUtil.createItemTag("tools/wire_cutter");
    public static final TagKey<Item> TOOLS_WRENCH = Tags.Items.TOOLS_WRENCH;

    // Crafting Tool Tags
    @TransKey("tag.item.c.crafting_tools.crowbar")
    @EnUS("Crafting Crowbars")
    @ZhCN("合成用撬棍")
    public static final TagKey<Item> CRAFTING_CROWBARS = TagUtil.createItemTag("crafting_tools/crowbar");
    @TransKey("tag.item.c.crafting_tools.file")
    @EnUS("Crafting Files")
    @ZhCN("合成用锉")
    public static final TagKey<Item> CRAFTING_FILES = TagUtil.createItemTag("crafting_tools/file");
    @TransKey("tag.item.c.crafting_tools.hammer")
    @EnUS("Crafting Hammers")
    @ZhCN("合成用锻造锤")
    public static final TagKey<Item> CRAFTING_HAMMERS = TagUtil.createItemTag("crafting_tools/hammer");
    @TransKey("tag.item.c.crafting_tools.knife")
    @EnUS("Crafting Knives")
    @ZhCN("合成用刀")
    public static final TagKey<Item> CRAFTING_KNIVES = TagUtil.createItemTag("crafting_tools/knife");
    @TransKey("tag.item.c.crafting_tools.mallet")
    @EnUS("Crafting Mallets")
    @ZhCN("合成用软锤")
    public static final TagKey<Item> CRAFTING_MALLETS = TagUtil.createItemTag("crafting_tools/mallet");
    @TransKey("tag.item.c.crafting_tools.mortar")
    @EnUS("Crafting Mortars")
    @ZhCN("合成用研钵")
    public static final TagKey<Item> CRAFTING_MORTARS = TagUtil.createItemTag("crafting_tools/mortar");
    @TransKey("tag.item.c.crafting_tools.saw")
    @EnUS("Crafting Saws")
    @ZhCN("合成用锯")
    public static final TagKey<Item> CRAFTING_SAWS = TagUtil.createItemTag("crafting_tools/saw");
    @TransKey("tag.item.c.crafting_tools.screwdriver")
    @EnUS("Crafting Screwdrivers")
    @ZhCN("合成用螺丝刀")
    public static final TagKey<Item> CRAFTING_SCREWDRIVERS = TagUtil.createItemTag("crafting_tools/screwdriver");
    @TransKey("tag.item.c.crafting_tools.wire_cutter")
    @EnUS("Crafting Wire Cutters")
    @ZhCN("合成用剪线钳")
    public static final TagKey<Item> CRAFTING_WIRE_CUTTERS = TagUtil.createItemTag("crafting_tools/wire_cutter");
    @TransKey("tag.item.c.crafting_tools.wrench")
    @EnUS("Crafting Wrenches")
    @ZhCN("合成用扳手")
    public static final TagKey<Item> CRAFTING_WRENCHES = TagUtil.createItemTag("crafting_tools/wrench");

    @SuppressWarnings("unchecked")
    public static final TagKey<Block>[] TOOL_TIERS = new TagKey[] {
            Tags.Blocks.NEEDS_WOOD_TOOL,
            BlockTags.NEEDS_STONE_TOOL,
            BlockTags.NEEDS_IRON_TOOL,
            BlockTags.NEEDS_DIAMOND_TOOL,
            Tags.Blocks.NEEDS_NETHERITE_TOOL,
            NEEDS_DURANIUM_TOOL,
            NEEDS_NEUTRONIUM_TOOL,
    };

    @SuppressWarnings("unchecked")
    public static final TagKey<Block>[] INCORRECT_TOOL_TIERS = new TagKey[] {
            BlockTags.INCORRECT_FOR_WOODEN_TOOL,
            BlockTags.INCORRECT_FOR_STONE_TOOL,
            BlockTags.INCORRECT_FOR_IRON_TOOL,
            BlockTags.INCORRECT_FOR_DIAMOND_TOOL,
            BlockTags.INCORRECT_FOR_NETHERITE_TOOL,
            INCORRECT_FOR_DURANIUM_TOOL,
            INCORRECT_FOR_NEUTRONIUM_TOOL,
    };

    public static final TagKey<Block> ENDSTONE_ORE_REPLACEABLES = TagUtil.createBlockTag("end_stone_ore_replaceables");

    public static final TagKey<Block> VERY_FAST_WALKABLE_BLOCKS = TagUtil.createBlockTag("very_fast_walkable_blocks");
    public static final TagKey<Block> FAST_WALKABLE_BLOCKS = TagUtil.createBlockTag("fast_walkable_blocks");
    public static final TagKey<Block> SLOW_WALKABLE_BLOCKS = TagUtil.createBlockTag("slow_walkable_blocks");

    public static final TagKey<Block> CLEANROOM_FLOORS = TagUtil.createModBlockTag("cleanroom_floors");
    public static final TagKey<Block> CHARCOAL_PILE_IGNITER_WALLS = TagUtil.createModBlockTag(
            "charcoal_pile_igniter_walls");

    public static final TagKey<Block> TALL_PLANTS = TagUtil.createModBlockTag("tall_plants");

    public static final TagKey<Biome> HAS_RUBBER_TREE = TagUtil.createModTag(Registries.BIOME, "has_rubber_tree");

    public static final TagKey<EntityType<?>> HEAT_IMMUNE = TagUtil.createModTag(Registries.ENTITY_TYPE, "heat_immune");
    public static final TagKey<EntityType<?>> CHEMICAL_IMMUNE = TagUtil.createModTag(Registries.ENTITY_TYPE,
            "chemical_immune");
    public static final TagKey<EntityType<?>> IRON_GOLEMS = TagUtil.createTag(Registries.ENTITY_TYPE, "iron_golems",
            false);
    public static final TagKey<EntityType<?>> SPIDERS = TagUtil.createTag(Registries.ENTITY_TYPE, "spiders", false);

    @TransKey("tag.fluid.gtpm.lighter_fluids")
    @EnUS("Lighter Fluids")
    @ZhCN("打火机燃料")
    public static final TagKey<Fluid> LIGHTER_FLUIDS = TagUtil.createModFluidTag("lighter_fluids");
    public static final TagKey<Fluid> POTION_FLUIDS = TagUtil.createFluidTag("potion");

    @TransKey("tag.fluid.c.molten")
    @EnUS("Molten Fluids")
    @ZhCN("熔融流体")
    public static final TagKey<Fluid> MOLTEN_FLUIDS = TagUtil.createFluidTag("molten");
    @TransKey("tag.fluid.c.liquid")
    @EnUS("Liquid Fluids")
    @ZhCN("液态流体")
    public static final TagKey<Fluid> LIQUID_FLUIDS = TagUtil.createFluidTag("liquid");
    @TransKey("tag.fluid.c.plasmatic")
    @EnUS("Plasma Fluids")
    @ZhCN("等离子体流体")
    public static final TagKey<Fluid> PLASMA_FLUIDS = TagUtil.createFluidTag("plasmatic");

    @TransKey("tag.fluid.gtpm.hpca_coolants")
    @EnUS("HPCA Coolants")
    @ZhCN("高性能计算机冷却液")
    public static final TagKey<Fluid> HPCA_COOLANTS = TagUtil.createModFluidTag("hpca_coolants");
}
