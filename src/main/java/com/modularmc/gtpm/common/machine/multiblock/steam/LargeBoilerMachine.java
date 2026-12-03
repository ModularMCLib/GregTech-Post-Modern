package com.modularmc.gtpm.common.machine.multiblock.steam;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.recipe.*;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTComponentPanelElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.element.GTScrollerViewElement;
import com.modularmc.gtpm.api.gui.factory.MachineUIHolder;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.TickableSubscription;
import com.modularmc.gtpm.api.machine.feature.IUIMachine;
import com.modularmc.gtpm.api.machine.multiblock.WorkableMultiblockMachine;
import com.modularmc.gtpm.api.machine.trait.RecipeLogic;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.modifier.ModifierFunction;
import com.modularmc.gtpm.api.recipe.modifier.RecipeModifier;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod;
import com.modularmc.gtpm.common.data.GTMaterials;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.utils.GTUtil;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import lombok.Getter;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

@TransVariants(keyPrefix = "gtpm.multiblock.large_boiler",
               value = {
                       @Variant(id = "steam_output",
                                source = "Steam Output: %s mB/t",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "蒸汽输出：%s mB/t")),
                       @Variant(id = "throttle",
                                source = "Throttle: %d",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "节流：%d")),
                       @Variant(id = "throttle_modify",
                                source = "Modify Throttle:",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "修改节流：")),
                       @Variant(id = "throttle.tooltip",
                                source = "Boiler can output less Steam and consume less fuel (efficiency is not lost, does not affect heat-up time)",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "锅炉可以节流，以减少燃料消耗与蒸汽产出，并且不损失效率，不影响加热时间。")),
                       @Variant(id = "efficiency",
                                source = "Efficiency: %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "效率：%s")),
                       @Variant(id = "temperature",
                                source = "Temperature: %sK / %sK",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "温度：%sK / %sK")),
               })
public class LargeBoilerMachine extends WorkableMultiblockMachine
                                implements IUIMachine {

    public static final int TICKS_PER_STEAM_GENERATION = 5;
    private static final int THROTTLE_STEP = 5;
    private static final int MIN_THROTTLE = 25;
    private static final int MAX_THROTTLE = 100;
    @Getter
    public final int maxTemperature, heatSpeed;
    @SaveField
    @SyncToClient
    @Getter
    private int currentTemperature, throttle;
    @Nullable
    protected TickableSubscription temperatureSubs;
    @SyncToClient
    private int steamGenerated;

    public LargeBoilerMachine(BlockEntityCreationInfo info, int maxTemperature, int heatSpeed) {
        super(info, new LargeBoilerRecipeLogic());
        this.maxTemperature = maxTemperature;
        this.heatSpeed = heatSpeed;
        this.throttle = 100;
    }

    //////////////////////////////////////
    // ****** Recipe Logic ******//
    //////////////////////////////////////

    @Override
    public LargeBoilerMachine.LargeBoilerRecipeLogic getRecipeLogic() {
        return (LargeBoilerMachine.LargeBoilerRecipeLogic) super.getRecipeLogic();
    }

    @Override
    public void formStructure(String structureName) {
        super.formStructure(structureName);
        if (!DEFAULT_STRUCTURE.equals(structureName)) return;
        updateSteamSubscription();
    }

    @Override
    public void invalidateStructure(String structureName) {
        super.invalidateStructure(structureName);
        if (!DEFAULT_STRUCTURE.equals(structureName)) return;
        updateSteamSubscription();
    }

    @Override
    public void onUnload() {
        if (temperatureSubs != null) {
            temperatureSubs.unsubscribe();
            temperatureSubs = null;
        }
        super.onUnload();
    }

    protected void updateSteamSubscription() {
        if (currentTemperature > 0) {
            temperatureSubs = subscribeServerTick(temperatureSubs, this::updateCurrentTemperature);
        } else if (temperatureSubs != null) {
            temperatureSubs.unsubscribe();
            temperatureSubs = null;
        }
    }

    @SuppressWarnings("unchecked")
    protected void updateCurrentTemperature() {
        if (getWorkLogic().isWorking()) {
            if (getOffsetTimer() % 10 == 0) {
                if (currentTemperature < getMaxTemperature()) {
                    setCurrentTemperature(Mth.clamp(currentTemperature + heatSpeed * 10, 0, getMaxTemperature()));
                }
            }
        } else if (currentTemperature > 0) {
            setCurrentTemperature(currentTemperature - getCoolDownRate());
        }

        if (isFormed() && getOffsetTimer() % TICKS_PER_STEAM_GENERATION == 0) {
            var maxDrain = currentTemperature * throttle * TICKS_PER_STEAM_GENERATION /
                    (GTPMConfigHolder.INSTANCE.machines.largeBoilers.steamPerWater * 100);
            if (currentTemperature < 100) {
                setSteamGenerated(0);
            } else if (maxDrain > 0) { // if maxDrain is 0 because throttle is too low, skip trying to make steam
                // drain water
                var drainWater = List.of(SizedFluidIngredient.of(Fluids.WATER, maxDrain));
                List<IRecipeHandler<?>> inputTanks = new ArrayList<>();
                inputTanks.addAll(getCapabilitiesFlat(IO.IN, FluidRecipeCapability.CAP));
                inputTanks.addAll(getCapabilitiesFlat(IO.BOTH, FluidRecipeCapability.CAP));
                for (IRecipeHandler<?> tank : inputTanks) {
                    drainWater = (List<SizedFluidIngredient>) tank.handleRecipe(IO.IN, null, drainWater, false);
                    if (drainWater == null || drainWater.isEmpty()) {
                        break;
                    }
                }
                var drained = (drainWater == null || drainWater.isEmpty()) ? maxDrain :
                        maxDrain - drainWater.getFirst().amount();

                setSteamGenerated(drained * GTPMConfigHolder.INSTANCE.machines.largeBoilers.steamPerWater);

                if (drained > 0) {
                    // fill steam
                    var fillSteam = List.of(SizedFluidIngredient.of(GTMaterials.Steam.getFluid(steamGenerated)));
                    List<IRecipeHandler<?>> outputTanks = new ArrayList<>();
                    outputTanks.addAll(getCapabilitiesFlat(IO.OUT, FluidRecipeCapability.CAP));
                    outputTanks.addAll(getCapabilitiesFlat(IO.BOTH, FluidRecipeCapability.CAP));
                    for (IRecipeHandler<?> tank : outputTanks) {
                        fillSteam = (List<SizedFluidIngredient>) tank.handleRecipe(IO.OUT, null, fillSteam, false);
                        if (fillSteam == null) break;
                    }
                }

                // check explosion
                if (drained < maxDrain) {
                    GTUtil.doExplosion(getLevel(), getBlockPos(), 2f);
                    var center = getBlockPos().below().relative(getFrontFacing().getOpposite());
                    if (GTValues.RNG.nextInt(100) > 80) {
                        GTUtil.doExplosion(getLevel(), center, 2f);
                    }
                    for (Direction x : Direction.Plane.HORIZONTAL) {
                        for (Direction y : Direction.Plane.HORIZONTAL) {
                            if (GTValues.RNG.nextInt(100) > 80) {
                                GTUtil.doExplosion(getLevel(), center.relative(x).relative(y), 2f);
                            }
                        }
                    }
                }
            }
        }
        updateSteamSubscription();
    }

    protected int getCoolDownRate() {
        return 1;
    }

    @Override
    public boolean onWorking() {
        boolean value = super.onWorking();
        if (currentTemperature < getMaxTemperature()) {
            setCurrentTemperature(Math.max(1, currentTemperature));
            updateSteamSubscription();
        }
        return value;
    }

    /**
     * Recipe Modifier for <b>Large Boiler Machines</b> - can be used as a valid {@link RecipeModifier}
     * <p>
     * Does not modify recipe. Real recipe duration is determined by
     * {@link LargeBoilerRecipeLogic#modifyFuelBurnTime(int)}
     * </p>
     *
     * @param machine a {@link LargeBoilerMachine}
     * @param recipe  recipe
     * @return A {@link ModifierFunction} for the given Large Boiler and recipe
     */
    public static ModifierFunction recipeModifier(MetaMachine machine, GTRecipe recipe) {
        return ModifierFunction.IDENTITY;
    }

    public void addDisplayText(List<Component> textList) {
        for (var part : getParts()) {
            part.addMultiText(textList);
        }
        if (isFormed()) {
            textList.add(Component.translatable("gtpm.multiblock.large_boiler.temperature",
                    currentTemperature + 274, maxTemperature + 274));
            textList.add(Component.translatable("gtpm.multiblock.large_boiler.steam_output",
                    steamGenerated / TICKS_PER_STEAM_GENERATION));

            var throttleText = Component.translatable("gtpm.multiblock.large_boiler.throttle",
                    ChatFormatting.AQUA.toString() + getThrottle() + "%")
                    .withStyle(Style.EMPTY.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                            Component.translatable("gtpm.multiblock.large_boiler.throttle.tooltip"))));
            textList.add(throttleText);

            var buttonText = Component.translatable("gtpm.multiblock.large_boiler.throttle_modify");
            buttonText.append(" ");
            buttonText.append(GTComponentPanelElement.withButton(Component.literal("[-]"), "sub"));
            buttonText.append(" ");
            buttonText.append(GTComponentPanelElement.withButton(Component.literal("[+]"), "add"));
            textList.add(buttonText);
        }
    }

    public IGuiTexture getScreenTexture() {
        return GuiTextures.DISPLAY_STEAM.get(maxTemperature > 800);
    }

    @Override
    public UI createUI(Player player, MachineUIHolder holder) {
        UIElement root = new UIElement();
        int inventoryY = 116;
        UITemplate.setBounds(root, 0, 0, 176, inventoryY + UITemplate.PLAYER_INVENTORY_HEIGHT + 6);
        root.style(style -> style.backgroundTexture(GuiTextures.BACKGROUND));
        root.addChild(createDisplayScreen(player, holder));
        root.addChild(UITemplate.bindPlayerInventory(player.getInventory(), GuiTextures.SLOT, 7, inventoryY, true));
        return UI.of(root);
    }

    private GTScrollerViewElement createDisplayScreen(Player player, MachineUIHolder holder) {
        GTScrollerViewElement screen = new GTScrollerViewElement(7, 6, 162, 104);
        screen.style(style -> style.backgroundTexture(getScreenTexture()));
        screen.viewPort(viewPort -> viewPort
                .layout(layout -> layout.paddingAll(0))
                .style(style -> style.backgroundTexture(getScreenTexture())));
        screen.scrollerStyle(style -> style
                .mode(ScrollerMode.VERTICAL)
                .verticalScrollDisplay(ScrollDisplay.AUTO)
                .horizontalScrollDisplay(ScrollDisplay.NEVER));
        screen.addScrollViewChild(createTitleLabel());
        screen.addScrollViewChild(createDisplayTextPanel(player, holder));
        return screen;
    }

    private GTLabelElement createTitleLabel() {
        GTLabelElement label = new GTLabelElement(4, 5, 148, 10,
                self().getBlockState().getBlock().getDescriptionId(), true);
        label.textStyle(style -> style
                .textColor(0xE0E0E0)
                .textShadow(false)
                .textWrap(TextWrap.HOVER_ROLL)
                .textAlignHorizontal(Horizontal.LEFT)
                .textAlignVertical(Vertical.CENTER));
        label.getStyle().overflowVisible(false);
        return label;
    }

    private GTComponentPanelElement createDisplayTextPanel(Player player, MachineUIHolder holder) {
        return new GTComponentPanelElement(4, 17, this::addDisplayText)
                .setMaxWidthLimit(148)
                .clickHandler((componentData, clickData) -> adjustThrottle(player, holder, componentData));
    }

    private void adjustThrottle(Player player, MachineUIHolder holder, String componentData) {
        int direction = readThrottleButtonDirection(componentData);
        if (player.level().isClientSide()) {
            holder.getMachine().rpcToServer("adjustLargeBoilerThrottle", direction);
        }
    }

    @RPCMethod
    @ApiStatus.Internal
    public void adjustLargeBoilerThrottle(int direction) {
        setThrottle(Mth.clamp(throttle + direction * THROTTLE_STEP, MIN_THROTTLE, MAX_THROTTLE));
    }

    void setThrottle(int throttle) {
        if (this.throttle != throttle) {
            this.throttle = throttle;
        }
        this.getRecipeLogic().modifyFuelBurnTime(this.throttle);
    }

    void setCurrentTemperature(int currentTemperature) {
        if (this.currentTemperature == currentTemperature) {
            return;
        }
        this.currentTemperature = currentTemperature;
    }

    void setSteamGenerated(int steamGenerated) {
        if (this.steamGenerated == steamGenerated) {
            return;
        }
        this.steamGenerated = steamGenerated;
    }

    private static int readThrottleButtonDirection(String componentData) {
        return switch (componentData) {
            case "sub" -> -1;
            case "add" -> 1;
            default -> throw new IllegalArgumentException("Unknown large boiler throttle action: " + componentData);
        };
    }

    public static class LargeBoilerRecipeLogic extends RecipeLogic {

        @SaveField
        @SyncToClient
        @Getter
        int currentThrottle;

        public LargeBoilerRecipeLogic() {
            super();
            currentThrottle = 100;
        }

        @Override
        public LargeBoilerMachine getMachine() {
            return (LargeBoilerMachine) super.getMachine();
        }

        @Override
        protected List<Class<?>> validMachineClasses() {
            return List.of(LargeBoilerMachine.class);
        }

        public void setCurrentThrottle(int currentThrottle) {
            if (this.currentThrottle == currentThrottle) {
                return;
            }
            this.currentThrottle = currentThrottle;
        }

        @Override
        public void setupRecipe(GTRecipe recipe) {
            super.setupRecipe(recipe);
            if (lastRecipe != null) {
                setCurrentThrottle(getMachine().getThrottle());
                duration = (int) Math.round(lastRecipe.duration / (currentThrottle / 100.0));
            }
        }

        public void modifyFuelBurnTime(int newThrottle) {
            if (lastRecipe != null) {
                double newThrottleMultiplier = (double) currentThrottle / newThrottle;
                duration = (int) Math.round(lastRecipe.duration / (newThrottle / 100.0));
                progress = (int) Math.round(newThrottleMultiplier * progress);
            }
            setCurrentThrottle(newThrottle);
        }
    }
}
