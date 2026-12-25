package com.modularmc.gtpm.integration.map.journeymap;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.config.GTPMConfigHolder.CompatibilityConfigs.MinimapCompatConfig.Direction;
import com.modularmc.gtpm.integration.map.ButtonState;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import journeymap.api.client.impl.ThemeToolbarDisplayFactory;
import journeymap.api.v2.client.event.FullscreenDisplayEvent;
import journeymap.api.v2.client.fullscreen.IThemeButton;
import journeymap.api.v2.common.event.FullscreenEventRegistry;
import journeymap.client.io.ThemeLoader;
import journeymap.client.ui.fullscreen.Fullscreen;
import journeymap.client.ui.theme.ThemeToolbar;

import java.util.List;

public class JourneymapEventListener {

    public static void init() {
        FullscreenEventRegistry.ADDON_BUTTON_DISPLAY_EVENT.subscribe(GTPM.MOD_ID,
                JourneymapEventListener::onFullscreenAddonButton);
    }

    protected static void onFullscreenAddonButton(FullscreenDisplayEvent.AddonButtonDisplayEvent event) {
        if (!GTPMConfigHolder.INSTANCE.compat.minimap.toggle.journeyMapIntegration) {
            return;
        }
        var states = ButtonState.getAllButtons();
        var options = JourneyMapPlugin.getOptions();
        for (var state : states) {
            if (state.name.equals("ore_veins") || state.name.equals("bedrock_fluids")) {
                state.enabled = options.showLayer(state.name);
            }
        }
        if (GTPMConfigHolder.INSTANCE.compat.minimap.direction == Direction.HORIZONTAL &&
                event.getFullscreen() instanceof Fullscreen fullscreen) {
            addHorizontalToolbar(fullscreen, states);
            return;
        }
        var display = event.getThemeButtonDisplay();
        List<IThemeButton> buttons = new ObjectArrayList<>(states.size());
        for (var state : states) {
            buttons.add(display.addThemeToggleButton("gtpm.button." + state.name,
                    GTPM.id("textures/gui/widget/button_" + state.name + ".png"),
                    state.enabled,
                    b -> toggleLayer(state, states, buttons)));
        }
    }

    private static void addHorizontalToolbar(Fullscreen fullscreen, List<ButtonState.Button> states) {
        var theme = ThemeLoader.getCurrentTheme();
        var builder = new ThemeToolbarDisplayFactory(theme, fullscreen);
        List<IThemeButton> buttons = new ObjectArrayList<>(states.size());
        for (var state : states) {
            var button = builder.getThemeToggleButton("gtpm.button." + state.name,
                    GTPM.id("textures/gui/widget/button_" + state.name + ".png"),
                    b -> toggleLayer(state, states, buttons));
            button.setToggled(state.enabled);
            buttons.add(button);
        }
        var toolbar = (ThemeToolbar) builder.getNewToolbar(buttons.toArray(IThemeButton[]::new));
        var spec = theme.container.toolbar.horizontal;
        // Leave the bottom row clear for JourneyMap's theme selector.
        int rowHeight = spec.inner.height + spec.margin;
        toolbar.setLayoutHorizontal(spec.margin, fullscreen.height - 2 * rowHeight, spec.padding, true);
        toolbar.addAllButtons(fullscreen);
    }

    private static void toggleLayer(ButtonState.Button state, List<ButtonState.Button> states,
                                    List<IThemeButton> buttons) {
        ButtonState.toggleButton(state);
        for (int i = 0; i < states.size(); i++) {
            buttons.get(i).setToggled(states.get(i).enabled);
        }
    }
}
