package com.modularmc.gtpm.core.mixins.ftbchunks;

import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.integration.map.ButtonState;
import com.modularmc.gtpm.integration.map.ftbchunks.FTBChunksOptions;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

import dev.ftb.mods.ftbchunks.client.gui.map.LargeMapScreen;
import dev.ftb.mods.ftblibrary.client.gui.widget.BaseScreen;
import dev.ftb.mods.ftblibrary.client.gui.widget.Button;
import dev.ftb.mods.ftblibrary.client.gui.widget.SimpleButton;
import dev.ftb.mods.ftblibrary.icon.Icons;
import dev.ftb.mods.ftblibrary.icon.ItemIcon;
import dev.ftb.mods.ftblibrary.util.TooltipList;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@TransKey("gtpm.button.hide_depleted")
@EnUS("Hide Depleted Veins")
@ZhCN("隐藏枯竭的矿脉")
@Mixin(value = LargeMapScreen.class, remap = false)
public abstract class LargeMapScreenMixin extends BaseScreen {

    @Unique
    private final List<Button> gtceu$injectedWidgets = new ObjectArrayList<>();

    @Inject(method = "addWidgets", at = @At(value = "TAIL"))
    private void gtceu$injectAddWidgets(CallbackInfo ci) {
        if (!GTPMConfigHolder.INSTANCE.compat.minimap.toggle.ftbChunksIntegration) return;
        gtceu$injectedWidgets.clear();
        var prefix = "gtpm.button.";
        for (var button : ButtonState.getAllButtons()) {
            var icon = switch (button.name) {
                case "ore_veins" -> ItemIcon.ofItem(Items.RAW_IRON);
                case "bedrock_fluids" -> ItemIcon.ofItem(Items.BUCKET);
                default -> Icons.INFO;
            };
            var buttonWidget = new SimpleButton(this, Component.translatable(prefix + button.name),
                    icon, (b, m) -> {
                        ButtonState.toggleButton(button);
                        refreshWidgets();
                    });
            add(buttonWidget);
            gtceu$injectedWidgets.add(buttonWidget);
        }
        var hideDepletedButton = new SimpleButton(this, Component.translatable("gtpm.button.hide_depleted"),
                ItemIcon.ofItem(Items.SPYGLASS), (b, m) -> {
                    FTBChunksOptions.toggleLayer("hide_depleted", !FTBChunksOptions.showLayer("hide_depleted"));
                    refreshWidgets();
                }) {

            @Override
            public void addMouseOverText(TooltipList list) {
                var lang = prefix + (FTBChunksOptions.hideDepleted() ? "show_depleted" : "hide_depleted");
                list.add(Component.translatable(lang));
            }
        };
        add(hideDepletedButton);
        gtceu$injectedWidgets.add(hideDepletedButton);
    }

    @Inject(method = "alignWidgets", at = @At(value = "TAIL"))
    private void gtceu$injectAlignWidgets(CallbackInfo ci) {
        if (!GTPMConfigHolder.INSTANCE.compat.minimap.toggle.ftbChunksIntegration) return;
        var buttonCount = gtceu$injectedWidgets.size();
        var startHeight = (height - buttonCount * 18) / 2;
        for (int i = 0; i < buttonCount; i++) {
            var buttonWidget = gtceu$injectedWidgets.get(i);
            buttonWidget.setPosAndSize(1, startHeight + i * 18, 16, 16);
        }
    }
}
