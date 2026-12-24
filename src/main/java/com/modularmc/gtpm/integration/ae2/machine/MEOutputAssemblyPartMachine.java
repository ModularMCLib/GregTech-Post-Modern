package com.modularmc.gtpm.integration.ae2.machine;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTIntInputElement;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;
import com.modularmc.gtpm.api.gui.fancy.IFancyConfigurator;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth;
import com.modularmc.gtpm.common.data.GTItems;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.Trans;
import com.modularmc.registrate.localization.annotation.Translation;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button.State;

import net.minecraft.network.chat.Component;

@Trans(key = "gtpm.gui.me_pattern.output_priority",
       source = "Output priority",
       translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "输出优先级"))
public final class MEOutputAssemblyPartMachine extends MEOutputPartMachine {

    @SaveField
    @SyncBoth
    private int priority = 10000;

    public MEOutputAssemblyPartMachine(BlockEntityCreationInfo info) {
        super(info, true, true);
    }

    @Override
    protected int outputPriority() {
        return priority;
    }

    @Override
    public UIElement createUIWidget(FancyMachineUIWidget shell) {
        shell.attachCornerConfigurator(this, new IFancyConfigurator() {

            @Override
            public Component getTitle() {
                return Component.translatable("gtpm.gui.me_pattern.output_priority");
            }

            @Override
            public IGuiTexture getIcon(State state) {
                return GuiTextures.itemStack(GTItems.TOOL_DATA_STICK.asStack());
            }

            @Override
            public int getConfiguratorHeight() {
                return 25;
            }

            @Override
            public UIElement createConfigurator() {
                var root = UITemplate.setBounds(new UIElement(), 0, 0, getConfiguratorWidth(), getConfiguratorHeight());
                root.addChild(new GTIntInputElement(4, 4, 112, 17, () -> priority, value -> priority = value)
                        .setMin(Integer.MIN_VALUE + 1).useMachineInset().setFieldTooltip(getTitle()));
                return root;
            }
        });
        return super.createUIWidget(shell);
    }
}
