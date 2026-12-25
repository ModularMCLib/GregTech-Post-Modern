package com.modularmc.gtpm.api.machine.fancyconfigurator;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.element.GTLongInputElement;
import com.modularmc.gtpm.api.gui.fancy.IFancyConfigurator;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.machine.trait.multiblock.ParallelSetting;
import com.modularmc.gtpm.common.data.machines.GCYMMachines;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button.State;

import net.minecraft.network.chat.Component;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;

import java.util.List;

@TransVariants(keyPrefix = "gtpm.gui.parallel",
               value = {
                       @Variant(id = "title",
                                source = "Parallel limit",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "并行设置")),
                       @Variant(id = "capacity",
                                source = "Capacity %s  Active %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "上限 %s  运行中 %s")),
                       @Variant(id = "auto",
                                source = "Automatic",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "自动")),
                       @Variant(id = "manual",
                                source = "Manual (%s)",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "手动（%s）")),
                       @Variant(id = "hint",
                                source = "Applies to the next recipe",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "下一轮配方生效")),
                       @Variant(id = "unformed",
                                source = "Form structure first",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "请先完成结构"))
               })
@NullMarked
@RequiredArgsConstructor
public final class ParallelConfigurator implements IFancyConfigurator {

    private final ParallelSetting setting;
    private final IGuiTexture icon = GuiTextures.itemStack(GCYMMachines.PARALLEL_HATCH[GTValues.IV].asStack());

    @Override
    public Component getTitle() {
        return Component.translatable("gtpm.gui.parallel.title");
    }

    @Override
    public List<Component> getTooltips() {
        return List.of(getTitle(), Component.translatable("gtpm.gui.parallel.hint"));
    }

    @Override
    public IGuiTexture getIcon(State state) {
        return icon;
    }

    @Override
    public int getConfiguratorHeight() {
        return 56;
    }

    @Override
    public UIElement createConfigurator() {
        int width = getConfiguratorWidth();
        var label = new GTLabelElement(0, 0, width, 12).setTextColor(0x404040).setTextShadow(false);
        var input = new GTLongInputElement(0, 15, width, 18, () -> Math.max(1, setting.limit()), setting::request)
                .setMin(1);
        var mode = new GTButtonElement(0, 36, width, 18, GuiTextures.BUTTON,
                event -> setting.request(setting.getRequested() == 0 ? setting.getCapacity() : 0));

        return new UIElement() {

            private long capacity = -1;
            private long requested = -1;
            private long active = -1;

            {
                UITemplate.setBounds(this, 0, 0, width, getConfiguratorHeight());
                addChildren(label, input, mode);
                refresh();
            }

            @Override
            public void screenTick() {
                refresh();
                super.screenTick();
            }

            private void refresh() {
                var logic = setting.getMachine().getRecipeLogic();
                var recipe = logic.getLastRecipe();
                long running = logic.isActive() && recipe != null ? recipe.parallels : 0;
                if (capacity != setting.getCapacity()) {
                    capacity = setting.getCapacity();
                    input.setMax(Math.max(1, capacity));
                    input.setActive(capacity > 0);
                    mode.setActive(capacity > 0);
                } else if (active == running && requested == setting.getRequested()) {
                    return;
                }
                active = running;
                requested = setting.getRequested();
                label.setText(capacity > 0 ? Component.translatable("gtpm.gui.parallel.capacity", capacity, active) :
                        Component.translatable("gtpm.gui.parallel.unformed"));
                mode.setText(requested == 0 ? Component.translatable("gtpm.gui.parallel.auto") :
                        Component.translatable("gtpm.gui.parallel.manual", requested));
            }
        };
    }
}
