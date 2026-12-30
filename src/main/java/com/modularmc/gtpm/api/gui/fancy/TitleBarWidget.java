package com.modularmc.gtpm.api.gui.fancy;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.element.GTImageElement;
import com.modularmc.gtpm.api.gui.style.MachineUIStyles;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.gui.texture.TextTexture;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.Trans;
import com.modularmc.registrate.localization.annotation.Translation;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;

import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/**
 * LDLib2 title bar for Fancy pages.
 */
@Trans(key = "gtpm.gui.title_bar.back",
       source = "Back",
       translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "返回"))
public class TitleBarWidget extends UIElement {

    private static final int BORDER_SIZE = 3;
    private static final int HORIZONTAL_MARGIN = 8;
    private static final int HEIGHT = 16;
    private static final int FRAME_HEIGHT = HEIGHT + 2;
    private static final int BUTTON_WIDTH = 18;
    private static final float ROLL_SPEED = 0.7f;

    private final int innerHeight = HEIGHT - BORDER_SIZE;
    private final UIElement buttonGroup;
    private final GTButtonElement backButton;
    private final GTButtonElement menuButton;
    private final UIElement mainSection;
    private final GTImageElement tabIcon;
    private final GTImageElement tabTitle;

    private int width;
    private boolean showBackButton;
    private boolean showMenuButton;
    private TextTexture titleText = GuiTextures.text("");

    public TitleBarWidget(int parentWidth, Consumer<UIEvent> onBackClicked,
                          Consumer<UIEvent> onMenuClicked) {
        UITemplate.setBounds(this, HORIZONTAL_MARGIN, -HEIGHT, parentWidth, HEIGHT);
        style(style -> style.overflowVisible(true));
        this.width = parentWidth - 2 * HORIZONTAL_MARGIN;

        this.buttonGroup = UITemplate.setBounds(new UIElement(), 0, BORDER_SIZE, width, innerHeight);
        addChild(buttonGroup);

        this.backButton = createTextButton(0, onBackClicked, Component.literal("<"),
                Component.translatable("gtpm.gui.title_bar.back"));
        this.menuButton = createTextButton(width - BUTTON_WIDTH, onMenuClicked, Component.literal("+"),
                Component.translatable("gtpm.gui.title_bar.page_switcher"));
        buttonGroup.addChildren(backButton, menuButton);

        this.mainSection = UITemplate.setBounds(new UIElement(), BUTTON_WIDTH, 0, width, FRAME_HEIGHT);
        mainSection.setAllowHitTest(false);
        UITemplate.setBackgroundTexture(mainSection,
                GuiTextures.TITLE_BAR_BACKGROUND.copy().setColor(MachineUIStyles.windowTint()));
        addChild(mainSection);

        this.tabIcon = new GTImageElement(BORDER_SIZE + 1, BORDER_SIZE + 1,
                innerHeight - 2, innerHeight - 2, IGuiTexture.EMPTY);
        this.tabTitle = new GTImageElement(BORDER_SIZE + innerHeight, BORDER_SIZE, 0, HEIGHT - BORDER_SIZE,
                IGuiTexture.EMPTY);
        tabIcon.setAllowHitTest(false);
        tabTitle.setAllowHitTest(false);
        mainSection.addChildren(tabIcon, tabTitle);
    }

    public void updateState(IFancyUIProvider currentPage, boolean showBackButton, boolean showMenuButton) {
        this.showBackButton = showBackButton;
        this.showMenuButton = showMenuButton;

        titleText = GuiTextures.text(currentPage.getTitle().copy().getString())
                .setDropShadow(false)
                .setColor(MachineUIStyles.palette().textColor())
                .setType(TextTexture.TextType.ROLL);
        titleText.setRollSpeed(ROLL_SPEED);

        tabIcon.setTexture(currentPage.getTabIcon());
        tabTitle.setTexture(titleText);

        backButton.setVisible(showBackButton);
        backButton.setActive(showBackButton);
        menuButton.setVisible(showMenuButton);
        menuButton.setActive(showMenuButton);

        resize(getSizeWidthValue() + 2 * HORIZONTAL_MARGIN);
    }

    public void resize(int parentWidth) {
        this.width = parentWidth - 2 * HORIZONTAL_MARGIN;
        UITemplate.setBounds(this, HORIZONTAL_MARGIN, -HEIGHT, parentWidth, HEIGHT);

        int hiddenButtons = 2;
        if (showBackButton) {
            hiddenButtons--;
        }
        if (showMenuButton) {
            hiddenButtons--;
        }

        int buttonGroupWidth = this.width - BUTTON_WIDTH * hiddenButtons;
        UITemplate.setBounds(buttonGroup, showBackButton ? 0 : BUTTON_WIDTH, BORDER_SIZE,
                buttonGroupWidth, innerHeight);
        UITemplate.setBounds(menuButton, buttonGroupWidth - BUTTON_WIDTH, 0, BUTTON_WIDTH, innerHeight);

        int mainSectionWidth = this.width - BUTTON_WIDTH * 2;
        int titleWidth = mainSectionWidth - 2 * BORDER_SIZE - innerHeight;
        UITemplate.setBounds(mainSection, BUTTON_WIDTH, 0, mainSectionWidth, FRAME_HEIGHT);
        UITemplate.setBounds(tabTitle, BORDER_SIZE + innerHeight, BORDER_SIZE, titleWidth,
                HEIGHT - BORDER_SIZE);
        titleText.setWidth(titleWidth);
    }

    private int getSizeWidthValue() {
        return width;
    }

    private static GTButtonElement createTextButton(int x, Consumer<UIEvent> clickHandler, Component text,
                                                    Component tooltip) {
        GTButtonElement button = new GTButtonElement(x, 0, BUTTON_WIDTH, HEIGHT - BORDER_SIZE,
                GuiTextures.BUTTON, clickHandler);
        button.setText(text);
        button.textStyle(style -> style
                .textAlignHorizontal(Horizontal.CENTER)
                .textAlignVertical(Vertical.CENTER));
        button.style(style -> style.tooltips(tooltip));
        return button;
    }
}
