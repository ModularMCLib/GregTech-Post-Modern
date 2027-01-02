package com.modularmc.gtpm.common.item.armor;

import com.modularmc.gtpm.GTPM;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.equipment.ArmorType;

import java.util.Map;

public enum GTArmorMaterials {

    LIGHT_EQUIPMENT(Map.of(), 0),
    ARMOR(Map.of(), 5),
    BAD_PPE_EQUIPMENT(Map.of(ArmorType.BOOTS, 1, ArmorType.LEGGINGS, 2, ArmorType.CHESTPLATE, 3, ArmorType.HELMET, 1), 0),
    GOOD_PPE_EQUIPMENT(Map.of(ArmorType.BOOTS, 2, ArmorType.LEGGINGS, 5, ArmorType.CHESTPLATE, 6, ArmorType.HELMET, 2), 0);

    private final Map<ArmorType, Integer> defense;
    private final float toughness;

    GTArmorMaterials(Map<ArmorType, Integer> defense, float toughness) {
        this.defense = defense;
        this.toughness = toughness;
    }

    public ItemAttributeModifiers attributes(ArmorType type) {
        var modifiers = ItemAttributeModifiers.builder();
        var slot = EquipmentSlotGroup.bySlot(type.getSlot());
        Identifier id = GTPM.id("armor." + type.getName());
        if (defense.containsKey(type)) {
            modifiers.add(Attributes.ARMOR, new AttributeModifier(id, defense.get(type), AttributeModifier.Operation.ADD_VALUE), slot);
        }
        if (toughness != 0) {
            modifiers.add(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(id, toughness, AttributeModifier.Operation.ADD_VALUE), slot);
        }
        return modifiers.build();
    }
}
