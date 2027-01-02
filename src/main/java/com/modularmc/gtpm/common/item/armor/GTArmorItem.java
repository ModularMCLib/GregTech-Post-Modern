package com.modularmc.gtpm.common.item.armor;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.data.chemical.material.Material;
import com.modularmc.gtpm.api.data.chemical.material.properties.ArmorProperty;
import com.modularmc.gtpm.client.renderer.item.ArmorItemRenderer;

import net.minecraft.core.component.DataComponents;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Unit;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.Equippable;

public class GTArmorItem extends Item {

    public final ArmorType type;
    public final Material material;
    public final ArmorProperty armorProperty;

    public GTArmorItem(ArmorType type, Properties properties, Material material, ArmorProperty armorProperty) {
        super(armorProperties(type, properties, armorProperty));
        this.type = type;
        this.material = material;
        this.armorProperty = armorProperty;
        if (GTPM.isClientSide()) {
            ArmorItemRenderer.create(this, type);
        }
    }

    private static Properties armorProperties(ArmorType type, Properties properties, ArmorProperty property) {
        var armor = property.getArmorMaterial();
        properties.attributes(armor.createAttributes(type))
                .component(DataComponents.EQUIPPABLE, Equippable.builder(type.getSlot())
                        .setEquipSound(armor.equipSound()).setAsset(armor.assetId()).build());
        if (armor.durability() == 0) {
            properties.stacksTo(1).component(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        } else {
            properties.durability(type.getDurability(armor.durability()));
        }
        if (armor.enchantmentValue() > 0) properties.enchantable(armor.enchantmentValue());
        if (!property.isNoRepair()) properties.repairable(armor.repairIngredient());
        return properties;
    }

    @Override
    public Component getName(ItemStack stack) {
        String matSpecificKey = String.format("item.%s.%s_%s",
                material.getModid(), material.getName(), type.getName());
        String key = Language.getInstance().has(matSpecificKey) ? matSpecificKey : "item.gtpm.armor." + type.getName();
        return Component.translatable(key, material.getLocalizedName());
    }
}
