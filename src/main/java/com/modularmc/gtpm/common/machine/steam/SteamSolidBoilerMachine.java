package com.modularmc.gtpm.common.machine.steam;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.ItemRecipeCapability;
import com.modularmc.gtpm.api.data.chemical.ChemicalHelper;
import com.modularmc.gtpm.api.data.tag.TagPrefix;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTItemSlotElement;
import com.modularmc.gtpm.api.gui.element.GTProgressBarElement;
import com.modularmc.gtpm.api.gui.factory.MachineUIHolder;
import com.modularmc.gtpm.api.gui.texture.ResourceTexture;
import com.modularmc.gtpm.api.machine.steam.SteamBoilerMachine;
import com.modularmc.gtpm.api.machine.trait.NotifiableItemStackHandler;
import com.modularmc.gtpm.api.recipe.RecipeHelper;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.common.data.GTMaterials;
import com.modularmc.gtpm.config.GTPMConfigHolder;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.ZhCN;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.FillDirection;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;

import it.unimi.dsi.fastutil.objects.Object2BooleanMap;
import it.unimi.dsi.fastutil.objects.Object2BooleanOpenHashMap;

import java.util.Collections;
import org.jspecify.annotations.NullMarked;

@NullMarked
@TransKey("block.gtpm.steam_solid_boiler.bronze")
@EnUS("Small Steam Solid Boiler")
@ZhCN("小型蒸汽固体燃料锅炉")
public class SteamSolidBoilerMachine extends SteamBoilerMachine {

    public static final Object2BooleanMap<Item> FUEL_CACHE = new Object2BooleanOpenHashMap<>();

    @SaveField
    public final NotifiableItemStackHandler fuelHandler, ashHandler;

    public SteamSolidBoilerMachine(BlockEntityCreationInfo info, boolean isHighPressure) {
        super(info, isHighPressure);
        this.fuelHandler = attachTrait(new NotifiableItemStackHandler(1, IO.IN, IO.IN));
        fuelHandler.setFilter(itemStack -> {
            if (!FluidUtil.getFirstStackContained(itemStack).isEmpty()) {
                return false;
            }
            return FUEL_CACHE.computeIfAbsent(itemStack.getItem(), item -> {
                if (isRemote()) return true;
                return recipeLogic.getRecipeManager().recipeMap().byType(getRecipeType()).stream().anyMatch(recipe -> {
                    var list = recipe.value().inputs.getOrDefault(ItemRecipeCapability.CAP, Collections.emptyList());
                    if (!list.isEmpty()) {
                        return ItemRecipeCapability.CAP.of(list.getFirst().content).ingredient()
                                .acceptsItem(itemStack.typeHolder());
                    }
                    return false;
                });
            });
        });
        this.ashHandler = attachTrait(new NotifiableItemStackHandler(1, IO.OUT, IO.OUT));
    }

    //////////////////////////////////////
    // ***** Initialization *****//
    //////////////////////////////////////

    @Override
    protected long getBaseSteamOutput() {
        return isHighPressure ? GTPMConfigHolder.INSTANCE.machines.smallBoilers.hpSolidBoilerBaseOutput :
                GTPMConfigHolder.INSTANCE.machines.smallBoilers.solidBoilerBaseOutput;
    }

    @Override
    public void afterWorking() {
        super.afterWorking();
        if (recipeLogic.getLastRecipe() != null) {
            var inputs = recipeLogic.getLastRecipe().inputs.getOrDefault(ItemRecipeCapability.CAP,
                    Collections.emptyList());
            if (!inputs.isEmpty()) {
                var ingredient = ItemRecipeCapability.CAP.of(inputs.getFirst().content).ingredient();
                var fuel = RecipeHelper.itemStacks(ingredient).findFirst().orElse(ItemStack.EMPTY);
                var remaining = getBurningFuelRemainder(fuel);
                if (!remaining.isEmpty()) {
                    ResourceHandlerUtil.insertStacking(ashHandler.storage, ItemResource.of(remaining), remaining.getCount(), null);
                }
            }
        }
    }

    public static ItemStack getBurningFuelRemainder(ItemStack fuelStack) {
        float remainderChance;
        ItemStack remainder;
        var materialStack = ChemicalHelper.getMaterialStack(fuelStack);
        if (materialStack.isEmpty()) {
            return ItemStack.EMPTY;
        } else if (materialStack.material() == GTMaterials.Charcoal) {
            remainder = ChemicalHelper.get(TagPrefix.dust, GTMaterials.Ash);
            remainderChance = 0.3f;
        } else if (materialStack.material() == GTMaterials.Coal) {
            remainder = ChemicalHelper.get(TagPrefix.dust, GTMaterials.DarkAsh);
            remainderChance = 0.35f;
        } else if (materialStack.material() == GTMaterials.Coke) {
            remainder = ChemicalHelper.get(TagPrefix.dust, GTMaterials.Ash);
            remainderChance = 0.5f;
        } else {
            return ItemStack.EMPTY;
        }
        return GTValues.RNG.nextFloat() <= remainderChance ? remainder : ItemStack.EMPTY;
    }

    @Override
    protected void addAdditionalWidgets(UIElement root, Player player, MachineUIHolder holder) {
        root.addChild(createFuelSlot());
        root.addChild(createAshSlot());
        root.addChild(createFuelProgressBar());
    }

    private GTItemSlotElement createFuelSlot() {
        GTItemSlotElement slot = new GTItemSlotElement(this.fuelHandler.storage, 0)
                .setBackgroundTexture(GuiTextures.group(GuiTextures.SLOT_STEAM.get(isHighPressure),
                        GuiTextures.COAL_OVERLAY_STEAM.get(isHighPressure)))
                .setCanTakeItems(true)
                .setCanPutItems(true);
        return UITemplate.setBounds(slot, 115, 62, 18, 18);
    }

    private GTItemSlotElement createAshSlot() {
        GTItemSlotElement slot = new GTItemSlotElement(this.ashHandler.storage, 0)
                .setBackgroundTexture(GuiTextures.group(GuiTextures.SLOT_STEAM.get(isHighPressure),
                        GuiTextures.DUST_OVERLAY_STEAM.get(isHighPressure)))
                .setCanTakeItems(true)
                .setCanPutItems(false);
        return UITemplate.setBounds(slot, 115, 26, 18, 18);
    }

    private GTProgressBarElement createFuelProgressBar() {
        var progressTexture = GuiTextures.progressBar(
                (ResourceTexture) GuiTextures.PROGRESS_BAR_BOILER_FUEL.get(isHighPressure));
        GTProgressBarElement progressBar = new GTProgressBarElement(recipeLogic::getProgressPercent)
                .setProgressTexture(progressTexture.getEmptyBarArea(), progressTexture.getFilledBarArea())
                .setFillDirection(FillDirection.DOWN_TO_UP);
        return UITemplate.setBounds(progressBar, 115, 44, 18, 18);
    }
}
