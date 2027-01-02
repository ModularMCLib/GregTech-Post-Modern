package com.modularmc.gtpm.common.data;

import com.modularmc.gtpm.api.data.chemical.material.Material;
import com.modularmc.gtpm.api.data.chemical.material.info.MaterialFlags;
import com.modularmc.gtpm.api.data.chemical.material.properties.ArmorProperty;
import com.modularmc.gtpm.api.data.chemical.material.properties.PropertyKey;
import com.modularmc.gtpm.api.data.chemical.material.properties.ToolProperty;
import com.modularmc.gtpm.api.data.chemical.material.stack.MaterialEntry;
import com.modularmc.gtpm.api.data.tag.TagPrefix;
import com.modularmc.gtpm.api.item.IGTTool;
import com.modularmc.gtpm.api.item.datacomponents.ToolBehaviors;
import com.modularmc.gtpm.api.item.tool.GTToolType;
import com.modularmc.gtpm.api.item.tool.IGTToolDefinition;
import com.modularmc.gtpm.api.registry.GTRegistries;
import com.modularmc.gtpm.api.registry.registrate.GTRegistrate;
import com.modularmc.gtpm.common.item.armor.GTArmorItem;

import com.modularmc.gtpm.common.item.tool.behavior.DisableShieldBehavior;
import com.modularmc.registrate.providers.core.ProviderType;
import com.modularmc.registrate.util.entry.ItemEntry;
import com.modularmc.registrate.util.entry.ItemProviderEntry;
import com.modularmc.registrate.util.nullness.NonNullBiConsumer;

import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.component.Weapon;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

import com.google.common.collect.ArrayTable;
import com.google.common.collect.ImmutableTable;
import com.google.common.collect.Table;

import java.util.*;
import java.util.function.Supplier;

import static com.modularmc.gtpm.common.data.GTCreativeModeTabs.MATERIAL_ITEM;
import static com.modularmc.gtpm.common.data.GTCreativeModeTabs.TOOL;
import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;

public class GTMaterialItems {

    // spotless:off

    // Reference Table Builders
    static ImmutableTable.Builder<TagPrefix, Material, ItemEntry<? extends Item>> MATERIAL_ITEMS_BUILDER = ImmutableTable.builder();

    // Reference Maps
    public static final Map<MaterialEntry, Supplier<? extends ItemLike>> toUnify = new HashMap<>();
    public static final Map<TagPrefix, TagPrefix> purifyMap = new HashMap<>();
    static {
        purifyMap.put(TagPrefix.crushed, TagPrefix.crushedPurified);
        purifyMap.put(TagPrefix.dustImpure, TagPrefix.dust);
        purifyMap.put(TagPrefix.dustPure, TagPrefix.dust);
    }

    // Reference Tables
    public static Table<TagPrefix, Material, ItemEntry<? extends Item>> MATERIAL_ITEMS;

    public final static Table<Material, GTToolType, ItemProviderEntry<Item, ? extends IGTTool>> TOOL_ITEMS = ArrayTable.create(
            GTRegistries.MATERIALS.stream().filter(mat -> mat.hasProperty(PropertyKey.TOOL)).toList(),
            GTToolType.getTypes().values().stream().toList());

    public static final Table<Material, ArmorType, ItemEntry<GTArmorItem>> ARMOR_ITEMS = ArrayTable.create(
            GTRegistries.MATERIALS.stream().filter(mat -> mat.hasProperty(PropertyKey.ARMOR)).toList(),
            Arrays.asList(ArmorType.values()));

    // spotless:on

    // Material Items
    public static void generateMaterialItems() {
        REGISTRATE.creativeModeTab(MATERIAL_ITEM);
        for (TagPrefix tagPrefix : GTRegistries.TAG_PREFIXES) {
            if (tagPrefix.doGenerateItem()) {
                for (Material material : GTRegistries.MATERIALS) {
                    GTRegistrate registrate = GTRegistrate.createIgnoringListenerErrors(material.getModid());
                    if (tagPrefix.doGenerateItem(material)) {
                        generateMaterialItem(tagPrefix, material, registrate);
                    }
                }
            }
        }
        MATERIAL_ITEMS = MATERIAL_ITEMS_BUILDER.build();
    }

    private static void generateMaterialItem(TagPrefix tagPrefix, Material material, GTRegistrate registrate) {
        MATERIAL_ITEMS_BUILDER.put(tagPrefix, material, registrate
                .item(tagPrefix.idPattern().formatted(material.getName()),
                        properties -> tagPrefix.itemConstructor()
                                .create(material.hasFlag(MaterialFlags.FIRE_RESISTANT) ? properties.fireResistant() :
                                        properties, tagPrefix, material))
                .setData(ProviderType.LANG, NonNullBiConsumer.noop())
                .transform(GTItems.unificationItem(tagPrefix, material))
                .properties(p -> p.stacksTo(tagPrefix.maxStackSize()))
                .removeData(ProviderType.ITEM_MODEL)
                .onRegister(GTItems::cauldronInteraction)
                .register());
    }

    // Material Tools
    public static void generateTools() {
        REGISTRATE.creativeModeTab(TOOL);
        for (GTToolType toolType : GTToolType.getTypes().values()) {
            for (Material material : GTRegistries.MATERIALS) {
                GTRegistrate registrate = GTRegistrate.createIgnoringListenerErrors(material.getModid());
                if (material.hasProperty(PropertyKey.TOOL)) {
                    var property = material.getProperty(PropertyKey.TOOL);
                    if (property.hasType(toolType)) {
                        generateTool(material, toolType, registrate);
                    }
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static void generateTool(final Material material, final GTToolType toolType, GTRegistrate registrate) {
        final ToolMaterial tier = material.getToolTier();
        // spotless:off
        TOOL_ITEMS.put(material, toolType, (ItemProviderEntry<Item, ? extends IGTTool>) (ItemProviderEntry<Item, ?>) registrate
                .item(toolType.idFormat.formatted(material.getName()), p -> toolType.constructor.create(toolType, tier, material, toolType.toolDefinition, p).asItem())
                .properties(p -> {
                    if (!toolType.toolDefinition.getAoEDefinition().isZero()) {
                        p.component(GTDataComponents.AOE, toolType.toolDefinition.getAoEDefinition());
                    }
                    return p;
                })
                .properties(p -> {
                    IGTToolDefinition toolStats = toolType.toolDefinition;
                    // Set other tool stats (durability)
                    ToolProperty toolProperty = material.getProperty(PropertyKey.TOOL);

                    Tool tool = toolStats.getTool();
                    List<Tool.Rule> rules = new ArrayList<>(tool.rules());
                    var blocks = BuiltInRegistries.acquireBootstrapRegistrationLookup(BuiltInRegistries.BLOCK);
                    rules.add(Tool.Rule.deniesDrops(blocks.getOrThrow(tier.incorrectBlocksForDrops())));

                    float harvestSpeed = toolStats.getEfficiencyMultiplier() * tier.speed() + toolStats.getBaseEfficiency();
                    for (TagKey<Block> tag : toolType.harvestTags) {
                        rules.add(Tool.Rule.minesAndDrops(blocks.getOrThrow(tag), harvestSpeed));
                    }
                    p.component(DataComponents.TOOL, new Tool(rules, tool.defaultMiningSpeed(), tool.damagePerBlock(), tool.canDestroyBlocksInCreative()));
                    p.component(GTDataComponents.TOOL_BEHAVIORS, new ToolBehaviors(toolType.toolDefinition.getBehaviors()));


                    float baseDamage = toolStats.getBaseDamage();
                    float attackDamage = 0;
                    // represents a tool that should always have an attack damage value of 0
                    // formatted like this to have attackDamage be final for the lambda.
                    if (baseDamage != Float.MIN_VALUE) {
                        attackDamage = tier.attackDamageBonus() + baseDamage;
                    }
                    ItemAttributeModifiers modifiers = ItemAttributeModifiers.builder()
                            .add(Attributes.ATTACK_DAMAGE,
                                    new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, attackDamage, AttributeModifier.Operation.ADD_VALUE),
                                    EquipmentSlotGroup.MAINHAND, ItemAttributeModifiers.Display.hidden())
                            .add(Attributes.ATTACK_SPEED,
                                    new AttributeModifier(Item.BASE_ATTACK_SPEED_ID,
                                            toolStats.getEfficiencyMultiplier() * toolProperty.getAttackSpeed() + toolStats.getAttackSpeed(),
                                            AttributeModifier.Operation.ADD_VALUE),
                                    EquipmentSlotGroup.MAINHAND, ItemAttributeModifiers.Display.hidden())
                            .build();
                    p.attributes(modifiers);

                    // Durability formula we are working with:
                    // Final Durability = (material durability * material durability
                    // multiplier) + (tool definition durability *
                    // definition durability multiplier) - 1
                    // Subtracts 1 internally since Minecraft treats "0" as a valid
                    // durability, but we don't want to display this.

                    int durability = tier.durability();

                    // Most Tool Definitions do not set a base durability, which will lead
                    // to ignoring the multiplier if present. So
                    // apply the multiplier to the material durability if that would happen
                    if (toolStats.getBaseDurability() == 0) {
                        durability *= (int) toolStats.getDurabilityMultiplier();
                    } else {
                        durability += (int) (toolStats.getBaseDurability() * toolStats.getDurabilityMultiplier());
                    }

                    p.durability(durability - 1);
                    if (tier.enchantmentValue() > 0) p.enchantable(tier.enchantmentValue());
                    p.repairable(tier.repairItems());
                    if (toolStats.getBehaviors().contains(DisableShieldBehavior.INSTANCE)) {
                        p.component(DataComponents.WEAPON, new Weapon(0, Weapon.AXE_DISABLES_BLOCKING_FOR_SECONDS));
                    }
                    if (toolProperty.isUnbreakable()) {
                        p.component(DataComponents.UNBREAKABLE, Unit.INSTANCE);
                    }

                    // Set behaviours
                    if (toolProperty.isMagnetic()) {
                        p.component(GTDataComponents.RELOCATE_MINED_BLOCKS, Unit.INSTANCE);
                        p.component(GTDataComponents.RELOCATE_MOB_DROPS, Unit.INSTANCE);
                    }
                    return p;
                })
                .setData(ProviderType.LANG, NonNullBiConsumer.noop())
                .removeData(ProviderType.ITEM_MODEL)
                .register());
        // spotless:on
    }

    // Material Armors
    public static void generateArmors() {
        REGISTRATE.creativeModeTab(TOOL);
        for (ArmorType type : ArmorType.values()) {
            if (type.getSlot().getType() != EquipmentSlot.Type.HUMANOID_ARMOR) continue;

            for (Material material : GTRegistries.MATERIALS) {
                GTRegistrate registrate = GTRegistrate.createIgnoringListenerErrors(material.getModid());
                if (material.hasProperty(PropertyKey.ARMOR)) {
                    generateArmor(material, type, registrate);
                }
            }
        }
    }

    private static void generateArmor(final Material material, final ArmorType type, GTRegistrate registrate) {
        final ArmorProperty property = material.getProperty(PropertyKey.ARMOR);
        String id = "%s_%s".formatted(material.getName(), type.getName());
        ARMOR_ITEMS.put(material, type, registrate
                .item(id, p -> new GTArmorItem(type, p, material, property))
                .setData(ProviderType.LANG, NonNullBiConsumer.noop())
                .removeData(ProviderType.ITEM_MODEL)
                .clientExtension(() -> () -> new IClientItemExtensions() {

                    @Override
                    public Identifier getArmorTexture(ItemStack stack, EquipmentClientInfo.LayerType layerType,
                                                      EquipmentClientInfo.Layer layer, Identifier defaultTexture) {
                        var custom = property.getCustomTextureGetter();
                        return custom == null ? defaultTexture : custom.getCustomTexture(stack, type.getSlot(), layer.textureId());
                    }

                    @Override
                    public int getArmorLayerTintColor(ItemStack stack, EquipmentClientInfo.Layer layer, int layerIdx, int fallbackColor) {
                        int maxColors = material.getMaterialInfo().getColors().size();
                        if (layerIdx < maxColors) {
                            return material.getLayerARGB(layerIdx);
                        }
                        return IClientItemExtensions.super.getArmorLayerTintColor(stack, layer, layerIdx,
                                fallbackColor);
                    }
                })
                .register());
    }
}
