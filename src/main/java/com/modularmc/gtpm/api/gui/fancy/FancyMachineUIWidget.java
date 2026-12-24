package com.modularmc.gtpm.api.gui.fancy;

import com.modularmc.gtpm.api.capability.ICoverable;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.factory.GTMachineUIContainerMenu;
import com.modularmc.gtpm.api.gui.factory.MachineUIHolder;
import com.modularmc.gtpm.api.gui.factory.MachineUIHolderContext;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.fancyconfigurator.CombinedDirectionalFancyConfigurator;
import com.modularmc.gtpm.config.GTPMConfigHolder;

import com.lowdragmc.lowdraglib2.gui.holder.ModularUIContainerScreen;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEventListener;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;

import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import lombok.Getter;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.stream.Stream;

/**
 * LDLib2 Fancy shell that owns local navigation, title bar, side tabs, configurator panel, and tooltip panel.
 */
public class FancyMachineUIWidget extends UIElement {

    private static final int MIN_PAGE_WIDTH = 172;
    private static final int MIN_PAGE_HEIGHT = 86;
    private static final int PLAYER_INVENTORY_WIDTH = 162;
    private static final int PLAYER_INVENTORY_ELEMENT_HEIGHT = 76;
    private static final int PLAYER_INVENTORY_FRAME_HEIGHT = 86;
    private static final int PLAYER_INVENTORY_TOP_INSET = 5;
    private static final int DEFAULT_BORDER = 4;

    private final IFancyUIProvider mainPage;
    /**
     * Player whose inventory was captured when this Fancy screen opened.
     */
    @Getter
    private final Player openingPlayer;
    @Getter
    private final MachineUIHolder holder;
    private final Reference2ObjectOpenHashMap<MetaMachine, MachineUIHolder> machineHolders = new Reference2ObjectOpenHashMap<>(
            2);
    private final UIElement pageContainer;
    private final TitleBarWidget titleBar;
    @Getter
    private final TabsWidget sideTabsElement;
    @Getter
    private ConfiguratorPanel configuratorPanel;
    private final Reference2ObjectOpenHashMap<IFancyUIProvider, ConfiguratorPanel> cornerPanels = new Reference2ObjectOpenHashMap<>(
            2);
    private @Nullable ConfiguratorPanel cornerPanel;
    @Getter
    private final TooltipsPanel tooltipsPanel;
    private final PageSwitcher pageSwitcher;
    /**
     * Holds side pages that belong to this opened UI context, such as pages that capture its validated holder.
     */
    private final List<IFancyUIProvider> contextualSubTabs;
    private final Reference2ObjectOpenHashMap<IFancyUIProvider, UIElement> pageCache = new Reference2ObjectOpenHashMap<>(
            2);
    private final Reference2ObjectOpenHashMap<IFancyUIProvider, ConfiguratorPanel> configuratorPanels = new Reference2ObjectOpenHashMap<>(
            2);
    private final Deque<NavigationEntry> previousPages = new ArrayDeque<>();

    @Nullable
    private final UIElement playerInventory;
    private int border = DEFAULT_BORDER;
    private IFancyUIProvider currentPage;
    private IFancyUIProvider currentHomePage;
    private List<IFancyUIProvider> allPages = List.of();

    private record NavigationEntry(IFancyUIProvider page, IFancyUIProvider homePage,
                                   Runnable onNavigation) {}

    private record LocalSubPage(Component title, IGuiTexture icon, int width, int height,
                                UIElement content)
            implements IFancyUIProvider {

        @Override
        public UIElement createUIWidget(FancyMachineUIWidget shell) {
            return content;
        }

        @Override
        public IGuiTexture getTabIcon() {
            return icon;
        }

        @Override
        public Component getTitle() {
            return title;
        }

        @Override
        public int getPageWidth() {
            return width;
        }

        @Override
        public int getPageHeight() {
            return height;
        }
    }

    public FancyMachineUIWidget(IFancyUIProvider mainPage, Inventory inventory, MachineUIHolder holder,
                                int width, int height) {
        this(mainPage, inventory, holder, width, height, List.of());
    }

    /**
     * Creates a Fancy shell with side pages scoped to this opened holder rather than shared machine state.
     */
    public FancyMachineUIWidget(IFancyUIProvider mainPage, Inventory inventory, MachineUIHolder holder,
                                int width, int height,
                                List<? extends IFancyUIProvider> contextualSubTabs) {
        this.mainPage = mainPage;
        this.openingPlayer = inventory.player;
        this.holder = holder;
        this.contextualSubTabs = List.copyOf(contextualSubTabs);
        UITemplate.setBounds(this, 0, 0, width, height);
        int color = Long.decode(GTPMConfigHolder.INSTANCE.client.defaultUIColor).intValue() | 0xFF000000;
        UITemplate.setBackgroundTexture(this, GuiTextures.BACKGROUND.copy().setColor(color));
        style(style -> style.overflowVisible(true));

        this.pageContainer = UITemplate.setBounds(new UIElement(), 0, 0, width, height);
        addChild(pageContainer);

        if (mainPage.hasPlayerInventory()) {
            this.playerInventory = UITemplate.bindPlayerInventory(inventory, GuiTextures.SLOT, 0, 0, true);
            addChild(playerInventory);
        } else {
            this.playerInventory = null;
        }

        this.titleBar = new TitleBarWidget(width, event -> navigateBack(), event -> openPageSwitcher());
        this.sideTabsElement = new TabsWidget(this::navigate, inventory.player, holder, -20, 0, 24, height, true);
        this.tooltipsPanel = new TooltipsPanel(width + 2, 2);
        this.pageSwitcher = new PageSwitcher(this::switchPage);
        addChildren(titleBar, sideTabsElement, tooltipsPanel);
        this.configuratorPanel = getOrCreateConfiguratorPanel(mainPage);

        initializePages();
    }

    /**
     * Returns the machine holder captured when this LDLib2 Fancy screen was opened.
     */
    public MachineUIHolder getHolder(MetaMachine machine) {
        return machine == holder.getMachine() ? holder :
                machineHolders.computeIfAbsent(machine, (MetaMachine key) -> {
                    if (openingPlayer.level().isClientSide()) {
                        UIEventListener sync = event -> key.sendServerSyncChanges();
                        addEventListener(UIEvents.TICK, sync);
                        addEventListener(UIEvents.REMOVED, sync);
                    }
                    return new MachineUIHolderContext(key);
                });
    }

    /** Attaches an optional control to the controller home page without displacing the left panel. */
    public void attachCornerConfigurator(IFancyConfigurator configurator) {
        attachCornerConfigurator(mainPage, configurator);
    }

    /** Keeps each part's bottom-right controls bound to that part, even in a controller's shared menu. */
    public void attachCornerConfigurator(IFancyUIProvider page, IFancyConfigurator configurator) {
        if (cornerPanels.containsKey(page)) throw new IllegalStateException("Duplicate corner configurator");
        var pageHolder = page instanceof MetaMachine machine ? getHolder(machine) : holder;
        var panel = new ConfiguratorPanel(openingPlayer, pageHolder, 0, 0);
        panel.attachConfigurators(configurator);
        panel.setVisible(false);
        panel.setActive(false);
        cornerPanels.put(page, panel);
        addChild(panel);
    }

    public FancyMachineUIWidget setBorder(int border) {
        this.border = border;
        setupFancyUI(currentPage, currentPage.hasPlayerInventory());
        return this;
    }

    /** Returns the current upper frame, excluding the player inventory, before a side page is built. */
    public UITemplate.Bounds getPageBounds() {
        return UITemplate.getBounds(pageContainer);
    }

    /**
     * Opens an editor from the active page on the logical client. The editor may use the existing player inventory
     * and send actions through the open menu, but cannot bind new menu slots. Back restores the cached parent page.
     */
    public void openLocalSubPage(Component title, int width, int height, UIElement content) {
        if (!openingPlayer.level().isClientSide() || currentPage instanceof LocalSubPage) {
            throw new IllegalStateException("A local editor must be opened from a machine page on the client");
        }
        if (getModularUI() != null) getModularUI().clearFocus();
        navigate(new LocalSubPage(title, currentPage.getTabIcon(), width, height, content));
    }

    /** Returns to the parent if this editor still owns the active subpage, for example after its slot changes. */
    public void closeLocalSubPage(UIElement content) {
        if (currentPage instanceof LocalSubPage subPage && subPage.content() == content) {
            navigateBack();
        }
    }

    protected void navigate(IFancyUIProvider newPage) {
        navigate(newPage, currentHomePage);
    }

    /** Checks whether the current local direction page can accept the requested editor. */
    public boolean isShowingDirection(BlockPos pos, Direction side) {
        return currentPage instanceof CombinedDirectionalFancyConfigurator directional &&
                directional.isSelectedDirection(pos, side);
    }

    /** Authorizes covers belonging to the opening machine or one of its current part pages. */
    public boolean hasCoverPage(ICoverable coverable) {
        MetaMachine machine = holder.getMachine();
        if (machine != null && machine.getCoverContainer() == coverable) return true;
        return mainPage.getSubTabs().stream()
                .anyMatch(page -> page instanceof MetaMachine part && part.getCoverContainer() == coverable);
    }

    protected void navigate(IFancyUIProvider nextPage, IFancyUIProvider nextHomePage) {
        if (nextPage != mainPage) {
            if (!previousPages.isEmpty() && previousPages.peek().page == nextPage) {
                previousPages.pop();
            } else {
                previousPages.push(new NavigationEntry(currentPage, currentHomePage, () -> {}));
            }
        } else {
            previousPages.clear();
        }
        performNavigation(nextPage, nextHomePage);
    }

    protected void navigateBack() {
        NavigationEntry navigationEntry = previousPages.pop();
        performNavigation(navigationEntry.page, navigationEntry.homePage);
        navigationEntry.onNavigation.run();
    }

    protected void performNavigation(IFancyUIProvider nextPage, IFancyUIProvider nextHomePage) {
        if (currentPage instanceof LocalSubPage subPage && currentPage != nextPage) {
            if (getModularUI() != null) getModularUI().clearFocus();
            pageContainer.removeChild(pageCache.remove(subPage));
            removeChild(configuratorPanels.remove(subPage));
            sideTabsElement.setVisible(true);
            sideTabsElement.setActive(true);
        }
        if (currentHomePage != nextHomePage) {
            setupSideTabs(nextHomePage);
        }

        currentPage = nextPage;
        currentHomePage = nextHomePage;

        if (currentPage != currentHomePage && !(currentPage instanceof LocalSubPage)) {
            setupFancyUI(currentHomePage);
        }
        setupFancyUI(nextPage, nextPage.hasPlayerInventory());
    }

    protected void openPageSwitcher() {
        if (currentPage instanceof LocalSubPage) return;
        pageSwitcher.setPageList(allPages, currentHomePage);
        if (currentPage != currentHomePage && !previousPages.isEmpty()) {
            previousPages.pop();
        }

        sideTabsElement.setVisible(false);
        sideTabsElement.setActive(false);

        previousPages.push(new NavigationEntry(currentHomePage, currentHomePage, () -> {
            sideTabsElement.setVisible(true);
            sideTabsElement.setActive(true);
        }));

        currentPage = pageSwitcher;
        currentHomePage = pageSwitcher;
        setupFancyUI(pageSwitcher);
    }

    protected void switchPage(IFancyUIProvider nextHomePage) {
        currentHomePage = mainPage;
        currentPage = mainPage;
        previousPages.clear();
        sideTabsElement.setVisible(true);
        sideTabsElement.setActive(true);
        setupSideTabs(currentHomePage);
        navigate(nextHomePage, nextHomePage);
    }

    protected void setupFancyUI(IFancyUIProvider fancyUI) {
        setupFancyUI(fancyUI, fancyUI.hasPlayerInventory());
    }

    protected void setupFancyUI(IFancyUIProvider fancyUI, boolean showInventory) {
        if (openingPlayer.level().isClientSide() && getModularUI() != null &&
                getModularUI().getMenu() instanceof GTMachineUIContainerMenu menu) {
            menu.closeDirectionalCover();
        }
        clearUI();
        boolean localSubPage = fancyUI instanceof LocalSubPage;
        if (localSubPage) {
            sideTabsElement.setVisible(false);
            sideTabsElement.setActive(false);
        }
        sideTabsElement.selectTab(fancyUI);
        titleBar.updateState(fancyUI, !previousPages.isEmpty(),
                allPages.size() > 1 && currentPage != pageSwitcher && !localSubPage);

        UIElement page = getOrCreatePage(fancyUI);
        int pageWidth = fancyUI.getPageWidth();
        int pageHeight = fancyUI.getPageHeight();
        int contentWidth = Math.max(MIN_PAGE_WIDTH, pageWidth + border * 2);
        int contentHeight = Math.max(MIN_PAGE_HEIGHT, pageHeight + border * 2);
        int rootHeight = contentHeight + (showInventory && playerInventory != null ? PLAYER_INVENTORY_FRAME_HEIGHT : 0);

        // The machine screen owns root positioning; page rebuilds only update the shell dimensions.
        getLayout().width(contentWidth).height(rootHeight);
        UITemplate.setBounds(pageContainer, 0, 0, contentWidth, contentHeight);
        UITemplate.setBounds(sideTabsElement, -20, 0, 24, contentHeight);
        tooltipsPanel.moveTo(contentWidth + 2, 2);
        titleBar.resize(contentWidth);

        setupInventoryPosition(showInventory, contentWidth, contentHeight);

        page.setVisible(true);
        page.setActive(true);
        UITemplate.setBounds(page, (contentWidth - pageWidth) / 2, (contentHeight - pageHeight) / 2,
                pageWidth, pageHeight);

        configuratorPanel = getOrCreateConfiguratorPanel(fancyUI);
        configuratorPanel.setVisible(true);
        configuratorPanel.setActive(true);
        configuratorPanel.moveTo(-26, rootHeight - configuratorPanel.getPanelContentHeight() - border);
        fancyUI.attachTooltips(tooltipsPanel);
        cornerPanel = cornerPanels.get(fancyUI);
        if (cornerPanel != null) {
            cornerPanel.anchorBottomRight(contentWidth, rootHeight, border);
            cornerPanel.setVisible(true);
            cornerPanel.setActive(true);
        }

        if (openingPlayer.level().isClientSide) {
            ModularUI modularUI = getModularUI();
            if (modularUI != null && modularUI.getScreen() instanceof ModularUIContainerScreen screen) {
                modularUI.init(screen.width, screen.height);
                screen.init();
            }
        }
    }

    protected void clearUI() {
        for (UIElement page : pageCache.values()) {
            page.setVisible(false);
            page.setActive(false);
        }
        configuratorPanel.collapseTab();
        configuratorPanel.setVisible(false);
        configuratorPanel.setActive(false);
        if (cornerPanel != null) {
            cornerPanel.collapseTab();
            cornerPanel.setVisible(false);
            cornerPanel.setActive(false);
        }
        tooltipsPanel.clear();
    }

    protected void initializePages() {
        allPages = Stream.concat(Stream.of(mainPage), mainPage.getSubTabs().stream()).toList();
        for (IFancyUIProvider page : allPages) {
            UIElement createdPage = getOrCreatePage(page);
            createdPage.setVisible(false);
            createdPage.setActive(false);
            // Navigation is client-local. Bind each home page's real slots on both sides before the menu opens.
            getOrCreateConfiguratorPanel(page);
        }
        performNavigation(mainPage, mainPage);
    }

    protected UIElement getOrCreatePage(IFancyUIProvider fancyUI) {
        return pageCache.computeIfAbsent(fancyUI, (IFancyUIProvider key) -> {
            UIElement createdPage = key.createUIWidget(this);
            pageContainer.addChild(createdPage);
            return createdPage;
        });
    }

    private ConfiguratorPanel getOrCreateConfiguratorPanel(IFancyUIProvider page) {
        return configuratorPanels.computeIfAbsent(page, (IFancyUIProvider key) -> {
            var pageHolder = key instanceof MetaMachine machine ? getHolder(machine) : holder;
            var panel = new ConfiguratorPanel(openingPlayer, pageHolder, -26, 0);
            key.attachConfigurators(panel);
            panel.setVisible(false);
            panel.setActive(false);
            addChild(panel);
            return panel;
        });
    }

    protected void setupSideTabs(IFancyUIProvider homePage) {
        sideTabsElement.setHolder(homePage instanceof MetaMachine machine ? getHolder(machine) : holder);
        sideTabsElement.setMainTab(homePage);
        sideTabsElement.clearSubTabs();
        homePage.attachSideTabs(sideTabsElement);
        if (homePage == mainPage) {
            contextualSubTabs.forEach(sideTabsElement::attachSubTab);
        }
    }

    private void setupInventoryPosition(boolean showInventory, int contentWidth, int contentHeight) {
        if (playerInventory == null) {
            return;
        }
        UITemplate.setBounds(playerInventory, (contentWidth - PLAYER_INVENTORY_WIDTH) / 2,
                contentHeight + PLAYER_INVENTORY_TOP_INSET,
                PLAYER_INVENTORY_WIDTH, PLAYER_INVENTORY_ELEMENT_HEIGHT);
        playerInventory.setVisible(showInventory);
        playerInventory.setActive(showInventory);
    }
}
