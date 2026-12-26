package com.modularmc.gtpm.api.gui.element;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.style.MachineUIStyles;
import com.modularmc.gtpm.api.gui.style.UIStyle.Sprite;
import com.modularmc.gtpm.api.gui.texture.GuiTextureMetadata;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.gui.texture.ResourceBorderTexture;
import com.modularmc.gtpm.api.gui.texture.ResourceTexture;
import com.modularmc.gtpm.api.gui.texture.TextTexture;

import com.lowdragmc.lowdraglib2.gui.ui.Style;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextElement.TextStyle;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEventListener;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.lowdragmc.lowdraglib2.gui.ui.style.LayoutStyle;
import com.lowdragmc.lowdraglib2.gui.ui.style.StyleOrigin;
import com.lowdragmc.lowdraglib2.gui.util.UISoundUtils;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;
import org.w3c.dom.Element;

import java.util.function.Consumer;
import java.util.function.LongSupplier;

import javax.annotation.ParametersAreNonnullByDefault;

/**
 * LDLib2 button facade for GTM pixel-positioned textured buttons.
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@LDLRegister(name = GTPM.MOD_ID + "-button", group = GTPM.MOD_ID, registry = "ldlib2:ui_element")
public class GTButtonElement extends Button {

    private static final IGuiTexture HOVER = new ResourceBorderTexture(Sprite.BUTTON_HOVER, 16, 5);
    private static final IGuiTexture DOWN = new ResourceBorderTexture(Sprite.BUTTON_DOWN, 16, 5);
    private static final IGuiTexture SELECTED = new ResourceBorderTexture(Sprite.SELECTED, 16, 5);
    private static final IGuiTexture SELECTED_HOVER = new ResourceBorderTexture(Sprite.SELECTED_HOVER, 16, 5);
    private static final IGuiTexture SELECTED_DOWN = new ResourceBorderTexture(Sprite.SELECTED_DOWN, 16, 5);
    private IGuiTexture icon = IGuiTexture.EMPTY;
    @Nullable
    private FramedButton framedButton;
    private boolean standardButton;
    private boolean selected;

    @Nullable
    private UIEventListener clickHandler;

    public GTButtonElement() {
        setButtonTexture(GuiTextures.BUTTON);
    }

    public GTButtonElement(int x, int y, int width, int height) {
        this();
        UITemplate.setBounds(this, x, y, width, height);
    }

    public GTButtonElement(int x, int y, int width, int height, IGuiTexture texture,
                           Consumer<UIEvent> clickHandler) {
        setButtonTexture(texture);
        setOnClick(clickHandler::accept);
        UITemplate.setBounds(this, x, y, width, height);
    }

    public GTButtonElement setButtonTexture(IGuiTexture texture) {
        framedButton = null;
        if (texture == GuiTextures.BUTTON || texture == GuiTextures.VANILLA_BUTTON) {
            return setButtonIcon(IGuiTexture.EMPTY, false);
        }
        return setButtonTextures(texture, texture, texture);
    }

    @Override
    public void loadXml(Element element) {
        super.loadXml(element);
        framedButton = null;
        if (!element.hasAttribute("legacy-background") && !element.hasAttribute("legacy-overlay")) return;
        var background = GuiTextureMetadata.parseImageTexture(element.getAttribute("legacy-background"));
        var overlay = GuiTextureMetadata.parseImageTexture(element.getAttribute("legacy-overlay"));
        var sprite = background instanceof ResourceTexture image && image.imageWidth == 1 && image.imageHeight == 1 ?
                image.sprite() : null;
        if (sprite == Sprite.CONFIGURATOR_BUTTON) {
            framedButton = new FramedButton(overlay);
            setButtonIcon(IGuiTexture.EMPTY, selected);
        } else if (!element.hasAttribute("legacy-background") || sprite == Sprite.BUTTON) {
            setButtonIcon(overlay, selected);
        } else {
            setButtonTexture(background);
            setIcon(overlay);
        }
    }

    // XML buttons have no surrounding ConfiguratorPanel.Tab to draw the fixed 24px frame.
    private record FramedButton(IGuiTexture inactive, IGuiTexture active) {

        private static final IGuiTexture UP = GuiTextures.group(GuiTextures.BACKGROUND, GuiTextures.CONFIGURATOR_UP);
        private static final IGuiTexture DOWN = GuiTextures.group(GuiTextures.BACKGROUND,
                GuiTextures.CONFIGURATOR_DOWN);

        private FramedButton(IGuiTexture overlay) {
            this(icon(overlay, false), icon(overlay, true));
        }

        private static IGuiTexture icon(IGuiTexture image, boolean selected) {
            if (!(image instanceof ResourceTexture resource) || resource.imageHeight != 1) return image;
            return switch (resource.sprite()) {
                case POWER, BLACKLIST, BATCH, DISTINCT_BUSES, FILTER_NBT, STRUCTURE_CHECK, AUTO_PULL -> GuiTextures
                        .buttonState(resource, selected);
                case null, default -> image;
            };
        }
    }

    /** Applies an icon to a button with custom state textures. */
    public void setIcon(IGuiTexture icon) {
        this.icon = icon;
    }

    /** Changes the artwork without moving the button or its pointer target. */
    public GTButtonElement setButtonIcon(IGuiTexture icon, boolean selected) {
        if (framedButton != null) {
            var face = selected ? FramedButton.DOWN : FramedButton.UP;
            applyButtonTextures(face, face, FramedButton.DOWN);
            this.selected = selected;
            this.icon = icon != IGuiTexture.EMPTY ? icon : selected ? framedButton.active : framedButton.inactive;
            return this;
        }
        this.icon = icon;
        if (standardButton && this.selected == selected) return this;
        standardButton = true;
        this.selected = selected;
        Style.pipeline(StyleOrigin.USER, getButtonStyle(),
                style -> style.baseTexture(selected ? SELECTED : GuiTextures.BUTTON)
                        .hoverTexture(selected ? SELECTED_HOVER : HOVER)
                        .pressedTexture(selected ? SELECTED_DOWN : DOWN));
        Style.pipeline(StyleOrigin.USER, text.getTextStyle(), style -> style
                .textColor(selected ? -1 : MachineUIStyles.palette().textColor()).textShadow(false));
        return this;
    }

    protected final int faceOffset() {
        // LDLib resets pointer state on release and leave. A selected face stays recessed.
        if (!standardButton) return 0;
        return MachineUIStyles.style().buttonOffset(selected || (getState() == State.PRESSED && isActive()));
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void drawBackgroundAdditional(GUIContext context) {
        super.drawBackgroundAdditional(context);
        if (icon == IGuiTexture.EMPTY) return;
        float w = getSizeWidth();
        float h = getSizeHeight();
        int size = Math.min(w >= 25 ? 17 : 16, (int) Math.min(w - 4, h - 7));
        if (size <= 0) return;
        context.drawTexture(icon, getPositionX() + Math.round((w - size) / 2),
                getPositionY() + (int) ((h - size) / 2) + faceOffset(), size, size);
    }

    /** Creates a step button whose label and click action share the current numeric input step. */
    @ApiStatus.Internal
    public static GTButtonElement numericStep(int x, int width, int height, String sign, LongSupplier step,
                                              Consumer<UIEvent> onClick) {
        GTButtonElement button = new GTButtonElement(x, 0, width, height, GuiTextures.VANILLA_BUTTON, onClick) {

            private final TextTexture label = GuiTextures.text("").setColor(MachineUIStyles.palette().textColor())
                    .setDropShadow(false);
            private long displayedStep;

            @Override
            @OnlyIn(Dist.CLIENT)
            public void drawBackgroundAdditional(GUIContext context) {
                super.drawBackgroundAdditional(context);
                long currentStep = step.getAsLong();
                if (displayedStep != currentStep) {
                    displayedStep = currentStep;
                    String text = sign + currentStep;
                    float available = width - 4;
                    label.updateText(text)
                            .scale(available / Math.max(available, Minecraft.getInstance().font.width(text)));
                }
                context.drawTexture(label, getPositionX(), getPositionY() + faceOffset(), getSizeWidth(),
                        getSizeHeight());
            }
        };
        button.noText();
        button.style(style -> style.tooltips(Component.translatable("gui.widget.incrementButton.default_tooltip")));
        return button;
    }

    public GTButtonElement setButtonTextures(IGuiTexture baseTexture, IGuiTexture hoverTexture,
                                             IGuiTexture pressedTexture) {
        framedButton = null;
        return applyButtonTextures(baseTexture, hoverTexture, pressedTexture);
    }

    private GTButtonElement applyButtonTextures(IGuiTexture baseTexture, IGuiTexture hoverTexture,
                                                IGuiTexture pressedTexture) {
        standardButton = false;
        selected = false;
        icon = IGuiTexture.EMPTY;
        Style.pipeline(StyleOrigin.USER, getButtonStyle(), style -> style
                .baseTexture(baseTexture)
                .hoverTexture(hoverTexture)
                .pressedTexture(pressedTexture));
        return this;
    }

    @Override
    public GTButtonElement setOnClick(@Nullable UIEventListener clickHandler) {
        this.clickHandler = clickHandler;
        return this;
    }

    @Override
    protected void onMouseDown(UIEvent event) {
        if (event.button != 0 || !isActive()) {
            return;
        }
        GTPM.runOnClient(
                () -> UISoundUtils::playButtonClickSound);
        if (clickHandler != null) {
            clickHandler.handleEvent(event);
        }
        setButtonState(State.PRESSED);
    }

    @Override
    public GTButtonElement setText(Component text) {
        super.setText(text);
        return this;
    }

    @Override
    public GTButtonElement setText(String text) {
        super.setText(text);
        return this;
    }

    @Override
    public GTButtonElement setText(String text, boolean translate) {
        super.setText(text, translate);
        return this;
    }

    @Override
    public GTButtonElement textStyle(Consumer<TextStyle> style) {
        super.textStyle(style);
        return this;
    }

    @Override
    public GTButtonElement buttonStyle(Consumer<ButtonStyle> style) {
        super.buttonStyle(style);
        return this;
    }

    @Override
    public GTButtonElement noText() {
        super.noText();
        return this;
    }

    @Override
    public GTButtonElement enableText() {
        super.enableText();
        return this;
    }

    @Override
    public GTButtonElement layout(Consumer<LayoutStyle> layout) {
        super.layout(layout);
        return this;
    }
}
