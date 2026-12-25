package com.modularmc.gtpm.common.machine.storage;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.GTCapabilityHelper;
import com.modularmc.gtpm.api.capability.IEnergyContainer;
import com.modularmc.gtpm.api.capability.ILaserContainer;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.element.GTStringSelectorElement;
import com.modularmc.gtpm.api.gui.element.GTTextFieldElement;
import com.modularmc.gtpm.api.gui.factory.MachineUIHolder;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.feature.ITieredMachine;
import com.modularmc.gtpm.api.machine.feature.IUIMachine;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldChangeListener;
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod;
import com.modularmc.gtpm.utils.GTUtil;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Arrays;

@TransVariants(keyPrefix = "gtpm.creative.energy",
               value = {
                       @Variant(id = "amperage",
                                source = "Amperage",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "电流")),
                       @Variant(id = "sink",
                                source = "Sink",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "归零")),
                       @Variant(id = "source",
                                source = "Source",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "最大值")),
                       @Variant(id = "voltage",
                                source = "Voltage",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "电压")),
               })
public class CreativeEnergyContainerMachine extends MetaMachine implements ITieredMachine, ILaserContainer, IUIMachine {

    @SaveField
    @SyncToClient
    private long voltage = 0;
    @SaveField
    @SyncBoth
    private int amps = 1;
    @SaveField
    @SyncToClient
    private int setTier = 0;
    @SaveField
    @SyncBoth
    private boolean active = false;
    @SaveField
    @SyncBoth
    private boolean source = true;
    @SaveField
    private long energyIOPerSec = 0;
    @SyncToClient
    private long lastAverageEnergyIOPerTick = 0;
    private long ampsReceived = 0;
    private boolean doExplosion = false;

    public CreativeEnergyContainerMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    //////////////////////////////////////
    // ***** Initialization ******//
    //////////////////////////////////////

    @Override
    public void onLoad() {
        super.onLoad();
        subscribeServerTick(this::updateEnergyTick);
    }

    //////////////////////////////////////
    // ********** MISC ***********//
    //////////////////////////////////////

    protected void updateEnergyTick() {
        if (getOffsetTimer() % 20 == 0) {
            this.setIOSpeed(energyIOPerSec / 20);
            energyIOPerSec = 0;
            if (doExplosion) {
                getLevel().explode(null, getBlockPos().getX() + 0.5, getBlockPos().getY() + 0.5,
                        getBlockPos().getZ() + 0.5,
                        1, Level.ExplosionInteraction.NONE);
                doExplosion = false;
            }
        }
        ampsReceived = 0;
        if (!active || !source || voltage <= 0 || amps <= 0) return;
        long ampsUsed = 0;
        for (var facing : GTUtil.DIRECTIONS) {
            var opposite = facing.getOpposite();
            IEnergyContainer container = GTCapabilityHelper.getEnergyContainer(getLevel(),
                    getBlockPos().relative(facing),
                    opposite);
            // Try to get laser capability
            if (container == null)
                container = GTCapabilityHelper.getLaser(getLevel(), getBlockPos().relative(facing), opposite);

            if (container != null && container.inputsEnergy(opposite) && container.getEnergyCanBeInserted() > 0) {
                ampsUsed += container.acceptEnergyFromNetwork(opposite, voltage, amps - ampsUsed);
                if (ampsUsed >= amps) {
                    break;
                }
            }
        }
        energyIOPerSec += ampsUsed * voltage;
    }

    @Override
    public long acceptEnergyFromNetwork(Direction side, long voltage, long amperage) {
        if (source || !active || ampsReceived >= amps) {
            return 0;
        }
        if (voltage > this.voltage) {
            if (doExplosion)
                return 0;
            doExplosion = true;
            return Math.min(amperage, getInputAmperage() - ampsReceived);
        }
        long amperesAccepted = Math.min(amperage, getInputAmperage() - ampsReceived);
        if (amperesAccepted > 0) {
            ampsReceived += amperesAccepted;
            energyIOPerSec += amperesAccepted * voltage;
            return amperesAccepted;
        }
        return 0;
    }

    @Override
    public boolean inputsEnergy(Direction side) {
        return !source;
    }

    @Override
    public boolean outputsEnergy(Direction side) {
        return source;
    }

    @Override
    public long changeEnergy(long differenceAmount) {
        if (source || !active) {
            return 0;
        }
        energyIOPerSec += differenceAmount;
        return differenceAmount;
    }

    @Override
    public long getEnergyStored() {
        return 69;
    }

    @Override
    public long getEnergyCapacity() {
        return 420;
    }

    @Override
    public long getInputAmperage() {
        return source ? 0 : amps;
    }

    @Override
    public long getInputVoltage() {
        return source ? 0 : voltage;
    }

    @Override
    public long getOutputVoltage() {
        return source ? voltage : 0;
    }

    @Override
    public long getOutputAmperage() {
        return source ? amps : 0;
    }

    public void setIOSpeed(long energyIOPerSec) {
        if (this.lastAverageEnergyIOPerTick != energyIOPerSec) {
            this.lastAverageEnergyIOPerTick = energyIOPerSec;
            syncDataHolder.markClientSyncFieldDirty("lastAverageEnergyIOPerTick");
        }
    }

    @RPCMethod
    public void setCreativeEnergyVoltage(long voltage) {
        this.voltage = voltage;
        this.setTier = GTUtil.getTierByVoltage(voltage);
        syncDataHolder.markClientSyncFieldDirty("voltage");
        syncDataHolder.markClientSyncFieldDirty("setTier");
    }

    private void setSource(boolean source) {
        if (this.source == source) {
            return;
        }
        this.source = source;
        applySourceMode();
    }

    @ServerFieldChangeListener(fieldName = "source")
    private void applySourceMode() {
        if (source) {
            this.voltage = 0;
            this.amps = 0;
            this.setTier = 0;
        } else {
            this.voltage = GTValues.V[14];
            this.amps = Integer.MAX_VALUE;
            this.setTier = 14;
        }
    }

    @RPCMethod
    public void setCreativeEnergyTier(int tier) {
        setTier = tier;
        voltage = GTValues.VEX[tier];
        syncDataHolder.markClientSyncFieldDirty("setTier");
        syncDataHolder.markClientSyncFieldDirty("voltage");
    }

    //////////////////////////////////////
    // *********** GUI ***********//
    //////////////////////////////////////

    @Override
    public UI createUI(Player player, MachineUIHolder holder) {
        UIElement root = new UIElement();
        UITemplate.setBounds(root, 0, 0, 176, 166);
        root.style(style -> style.backgroundTexture(GuiTextures.BACKGROUND));
        root.addChild(createTierSelector(player, holder));
        root.addChild(createLabel(7, 32, 162, 10, Component.translatable("gtpm.creative.energy.voltage")));
        root.addChild(createVoltageField(player, holder));
        root.addChild(createLabel(7, 74, 162, 10, Component.translatable("gtpm.creative.energy.amperage")));
        root.addChild(createAmpsDecreaseButton());
        root.addChild(createAmpsField());
        root.addChild(createAmpsIncreaseButton());
        root.addChild(createAverageIOLabel());
        root.addChild(createActiveButton());
        root.addChild(createSourceButton());
        return UI.of(root);
    }

    private GTStringSelectorElement createTierSelector(Player player, MachineUIHolder holder) {
        return new GTStringSelectorElement(7, 7, 50, 20, Arrays.asList(GTValues.VNF),
                () -> GTValues.VNF[setTier], tierName -> setTier(player, holder, tierName));
    }

    private GTLabelElement createLabel(int x, int y, int width, int height, Component text) {
        GTLabelElement label = new GTLabelElement(x, y, width, height, text);
        label.textStyle(style -> style
                .textColor(0x404040)
                .textShadow(false)
                .textAlignHorizontal(Horizontal.LEFT)
                .textAlignVertical(Vertical.CENTER));
        return label;
    }

    private GTTextFieldElement createVoltageField(Player player, MachineUIHolder holder) {
        GTTextFieldElement field = new GTTextFieldElement(9, 47, 152, 16) {

            @Override
            public void screenTick() {
                if (!isFocused()) {
                    setText(Long.toString(voltage), false);
                }
                super.screenTick();
            }
        };
        field.setNumbersOnlyLong(0L, Long.MAX_VALUE);
        field.setText(Long.toString(voltage), false);
        field.textFieldStyle(style -> style
                .textColor(0x404040)
                .textShadow(false));
        field.setTextResponder(value -> setVoltage(player, holder, value));
        return field;
    }

    private GTTextFieldElement createAmpsField() {
        GTTextFieldElement field = new GTTextFieldElement(31, 89, 114, 16) {

            @Override
            public void screenTick() {
                if (!isFocused()) {
                    setText(Integer.toString(amps), false);
                }
                super.screenTick();
            }
        };
        field.setNumbersOnlyInt(0, Integer.MAX_VALUE);
        field.setText(Integer.toString(amps), false);
        field.textFieldStyle(style -> style
                .textColor(0x404040)
                .textShadow(false));
        field.setTextResponder(value -> {
            if (!value.isEmpty()) amps = Integer.parseInt(value);
        });
        return field;
    }

    private GTButtonElement createAmpsDecreaseButton() {
        return new GTButtonElement(7, 87, 20, 20,
                GuiTextures.group(GuiTextures.BUTTON, GuiTextures.text("-")),
                event -> amps = Math.max(0, amps - 1));
    }

    private GTButtonElement createAmpsIncreaseButton() {
        return new GTButtonElement(149, 87, 20, 20,
                GuiTextures.group(GuiTextures.BUTTON, GuiTextures.text("+")),
                event -> {
                    if (amps < Integer.MAX_VALUE) {
                        amps++;
                    }
                });
    }

    private GTLabelElement createAverageIOLabel() {
        GTLabelElement label = new GTLabelElement(7, 110, 162, 10) {

            @Override
            public void screenTick() {
                setValue(createAverageIOText());
                super.screenTick();
            }
        };
        label.setValue(createAverageIOText());
        label.textStyle(style -> style
                .textColor(0x404040)
                .textShadow(false)
                .textAlignHorizontal(Horizontal.LEFT)
                .textAlignVertical(Vertical.CENTER));
        return label;
    }

    private Component createAverageIOText() {
        return Component.literal("Average Energy I/O per tick: " + lastAverageEnergyIOPerTick);
    }

    private GTButtonElement createActiveButton() {
        return new GTButtonElement(7, 139, 77, 20, createActiveButtonTexture(),
                event -> active = !active) {

            @Override
            public void screenTick() {
                setButtonTexture(createActiveButtonTexture());
                super.screenTick();
            }
        };
    }

    private GTButtonElement createSourceButton() {
        return new GTButtonElement(85, 139, 77, 20, createSourceButtonTexture(),
                event -> setSource(!source)) {

            @Override
            public void screenTick() {
                setButtonTexture(createSourceButtonTexture());
                super.screenTick();
            }
        };
    }

    private IGuiTexture createActiveButtonTexture() {
        return GuiTextures.group(GuiTextures.BUTTON,
                GuiTextures.text(active ? "gtpm.creative.activity.on" : "gtpm.creative.activity.off"));
    }

    private IGuiTexture createSourceButtonTexture() {
        return GuiTextures.group(GuiTextures.BUTTON,
                GuiTextures.text(source ? "gtpm.creative.energy.source" : "gtpm.creative.energy.sink"));
    }

    private void setVoltage(Player player, MachineUIHolder holder, String value) {
        if (value.isEmpty()) {
            return;
        }
        long parsedValue = Long.parseLong(value);
        setCreativeEnergyVoltage(parsedValue);
        if (player.level().isClientSide()) {
            holder.getMachine().rpcToServer("setCreativeEnergyVoltage", parsedValue);
        }
    }

    private void setTier(Player player, MachineUIHolder holder, String tierName) {
        int tierIndex = getTierIndex(tierName);
        setCreativeEnergyTier(tierIndex);
        if (player.level().isClientSide()) {
            holder.getMachine().rpcToServer("setCreativeEnergyTier", tierIndex);
        }
    }

    private static int getTierIndex(String tierName) {
        for (int index = 0; index < GTValues.VNF.length; index++) {
            if (GTValues.VNF[index].equals(tierName)) {
                return index;
            }
        }
        throw new IllegalArgumentException("Unknown creative energy voltage tier: " + tierName);
    }
}
