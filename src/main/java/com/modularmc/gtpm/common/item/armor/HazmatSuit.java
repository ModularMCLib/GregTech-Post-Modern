package com.modularmc.gtpm.common.item.armor;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.item.armor.IArmorLogic;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorType;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class HazmatSuit implements IArmorLogic {

    private final ArmorType type;
    private final String armorTexture;

    public HazmatSuit(ArmorType type, String armorTexture) {
        this.type = type;
        this.armorTexture = armorTexture;
    }

    @Override
    public ArmorType getArmorType() {
        return this.type;
    }

    @Override
    public int getArmorDisplay(Player player, @NotNull ItemStack armor, EquipmentSlot slot) {
        return 0;
    }

    @Override
    public @Nullable Identifier getArmorTexture(ItemStack stack, EquipmentSlot slot) {
        return slot != EquipmentSlot.LEGS ?
                GTPM.id(String.format("textures/armor/%s_1.png", armorTexture)) :
                GTPM.id(String.format("textures/armor/%s_2.png", armorTexture));
    }

    @Override
    public boolean isPPE() {
        return true;
    }
}
