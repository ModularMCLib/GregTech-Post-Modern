package com.modularmc.gtpm.client.renderer.item;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.client.model.item.GTItemTintSource;
import com.modularmc.gtpm.utils.data.RuntimeBlockstateProvider;

import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.model.DelegatedModel;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.ArmorType;
import net.neoforged.neoforge.client.model.item.TrimmedArmorModel;

import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;

import java.util.Set;

public class ArmorItemRenderer {

    private static final Set<ArmorItemRenderer> MODELS = new ObjectOpenHashSet<>();

    public static void reinitModels() {
        var provider = RuntimeBlockstateProvider.INSTANCE;
        for (ArmorItemRenderer model : MODELS) {
            var slot = model.armorType.getName();
            var itemId = BuiltInRegistries.ITEM.getKey(model.item).withPrefix("item/");
            provider.modelOutput().accept(itemId, new DelegatedModel(GTPM.id("item/armor/" + slot)));
            var base = ItemModelUtils.tintedModel(itemId, new GTItemTintSource(0));
            provider.item(model.item, new TrimmedArmorModel.Unbaked(base, ItemModelGenerators.prefixForSlotTrim(slot)));
        }
    }

    private final Item item;
    private final ArmorType armorType;

    protected ArmorItemRenderer(Item item, ArmorType armorType) {
        this.item = item;
        this.armorType = armorType;
    }

    public static void create(Item item, ArmorType armorType) {
        MODELS.add(new ArmorItemRenderer(item, armorType));
    }
}
