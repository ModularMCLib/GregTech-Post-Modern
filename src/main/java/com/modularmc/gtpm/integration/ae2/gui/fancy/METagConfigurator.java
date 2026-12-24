package com.modularmc.gtpm.integration.ae2.gui.fancy;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTIntInputElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.element.GTTextFieldElement;
import com.modularmc.gtpm.api.gui.fancy.IFancyConfigurator;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.common.data.GTItems;
import com.modularmc.gtpm.integration.ae2.machine.METagInputPartMachine;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button.State;

import net.minecraft.network.chat.Component;

@TransVariants(keyPrefix = "gtpm.gui.me_tag",
               value = {
                       @Variant(id = "filter",
                                source = "Tag filter",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "标签过滤")),
                       @Variant(id = "allow",
                                source = "Include",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "允许标签")),
                       @Variant(id = "deny",
                                source = "Exclude",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "排除标签")),
                       @Variant(id = "target",
                                source = "Target",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "每种保有量")),
                       @Variant(id = "minimum",
                                source = "Minimum",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "最低可用量"))
               })
public record METagConfigurator(METagInputPartMachine machine) implements IFancyConfigurator {

    @Override
    public Component getTitle() {
        return Component.translatable("gtpm.gui.me_tag.filter");
    }

    @Override
    public IGuiTexture getIcon(State state) {
        return GuiTextures.itemStack(GTItems.TAG_FILTER.asStack());
    }

    @Override
    public int getConfiguratorHeight() {
        return machine.isStocking() ? 102 : 82;
    }

    @Override
    public UIElement createConfigurator() {
        var root = UITemplate.setBounds(new UIElement(), 0, 0, getConfiguratorWidth(), getConfiguratorHeight());
        for (int i = 0; i < 2; i++) {
            boolean exclude = i == 1;
            int top = i * 28 + 2;
            root.addChild(new GTLabelElement(4, top, 108, 10, "gtpm.gui.me_tag." + (exclude ? "deny" : "allow"), true));
            var field = new GTTextFieldElement(4, top + 10, 112, 15).setAnyString().useMachineInset();
            field.getStyle().tooltips(Component.translatable("gtpm.gui.me_tag." + (exclude ? "deny" : "allow")));
            field.setText(exclude ? machine.getExcludedTag() : machine.getAllowedTag(), false);
            field.setTextResponder(value -> {
                if (machine.isRemote()) machine.rpcToServer("configureTag", exclude, value);
            });
            root.addChild(field);
        }
        var title = Component.translatable("gtpm.gui.me_tag." + (machine.isStocking() ? "minimum" : "target"));
        if (machine.isFluid()) title.append(" (mB)");
        root.addChild(new GTLabelElement(4, 63, 60, 12, title));
        var amount = machine.isStocking() ?
                new GTIntInputElement(66, 60, 50, 16, machine::getMinStackSize, machine::setMinStackSize) :
                new GTIntInputElement(66, 60, 50, 16, machine::getTarget, machine::setTarget);
        root.addChild(amount.setMin(1).useMachineInset().setFieldTooltip(title));
        if (machine.isStocking()) {
            root.addChild(
                    new GTLabelElement(4, 83, 60, 12, "gtpm.gui.title.adv_stocking_config.ticks_per_cycle", true));
            root.addChild(new GTIntInputElement(66, 80, 50, 16, machine::getTicksPerCycle, machine::setTicksPerCycle)
                    .setMin(1).useMachineInset()
                    .setFieldTooltip(Component.translatable("gtpm.gui.title.adv_stocking_config.ticks_per_cycle")));
        }
        return root;
    }
}
