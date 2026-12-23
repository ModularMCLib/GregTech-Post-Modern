package com.modularmc.gtpm.common.machine.electric;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.blockentity.PipeBlockEntity;
import com.modularmc.gtpm.api.capability.IControllable;
import com.modularmc.gtpm.api.item.tool.GTToolType;
import com.modularmc.gtpm.api.item.tool.GridHighlightTexture;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.TickableSubscription;
import com.modularmc.gtpm.api.machine.TieredEnergyMachine;
import com.modularmc.gtpm.api.machine.property.GTMachineModelProperties;
import com.modularmc.gtpm.api.machine.trait.NotifiableEnergyContainer;
import com.modularmc.gtpm.api.sync_system.annotations.RerenderOnChanged;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.utils.ExtendedUseOnContext;
import com.modularmc.gtpm.utils.GTUtil;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import it.unimi.dsi.fastutil.objects.Object2BooleanFunction;
import it.unimi.dsi.fastutil.objects.Object2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import lombok.Getter;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.annotation.ParametersAreNonnullByDefault;

@TransVariants(keyPrefix = "gtpm.machine.world_accelerator",
               value = {
                       @Variant(id = "mode_entity",
                                source = "Random Tick Mode",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "随机刻模式")),
                       @Variant(id = "mode_tile",
                                source = "Block Entity Mode",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "方块实体模式")),
               })
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class WorldAcceleratorMachine extends TieredEnergyMachine implements IControllable {

    private static final Map<String, Class<?>> blacklistedClasses = new Object2ObjectOpenHashMap<>();
    private static final Object2BooleanFunction<Class<? extends BlockEntity>> blacklistCache = new Object2BooleanOpenHashMap<>();
    private static boolean gatheredClasses = false;

    // Hard-coded blacklist for blockentities
    private static final List<String> blockEntityClassNamesBlackList = new ArrayList<>();

    public static final BooleanProperty RANDOM_TICK_PROPERTY = GTMachineModelProperties.IS_RANDOM_TICK_MODE;

    private static final long blockEntityAmperage = 6;
    private static final long randomTickAmperage = 3;
    // Variables for Random Tick mode optimization
    // limit = ((tier - min) / (max - min)) * 2^tier
    private static final int[] SUCCESS_LIMITS = { 1, 8, 27, 64, 125, 216, 343, 512 };

    private final int speed;
    private final int successLimit;
    private final int randRange;
    @Getter
    @SaveField
    @SyncToClient
    private boolean isWorkingEnabled = true;
    @Getter
    @SaveField
    @SyncToClient
    private boolean isRandomTickMode = true;
    @Getter
    @SaveField
    @SyncToClient
    @RerenderOnChanged
    private boolean active = false;
    private @Nullable TickableSubscription tickSubs;

    public WorldAcceleratorMachine(BlockEntityCreationInfo info) {
        super(info, machine -> {
            long voltage = machine.getTierVoltage();
            return new NotifiableEnergyContainer(voltage * 256L, voltage, 8, 0L, 0L);
        });
        int tier = getTier();
        this.speed = (int) Math.pow(2, tier);
        this.successLimit = SUCCESS_LIMITS[tier - 1];
        this.randRange = (tier << 1) + 1;
    }

    public void updateSubscription() {
        if (isWorkingEnabled && drainEnergy(true)) {
            tickSubs = subscribeServerTick(tickSubs, this::update);
            setActive(true);
        } else if (tickSubs != null) {
            tickSubs.unsubscribe();
            tickSubs = null;
            setActive(false);
        }
    }

    private void setActive(boolean active) {
        if (this.active == active) return;
        setRenderState(getRenderState().setValue(GTMachineModelProperties.IS_ACTIVE, active));
        this.active = active;
    }

    public void update() {
        drainEnergy(false);
        // handle random tick mode
        if (isRandomTickMode) {
            BlockPos cornerPos = new BlockPos(
                    getBlockPos().getX() - getTier(),
                    getBlockPos().getY() - getTier(),
                    getBlockPos().getZ() - getTier());
            int attempts = successLimit * 3;

            for (int i = 0, j = 0; i < successLimit && j < attempts; j++) {
                BlockPos randomPos = cornerPos.offset(
                        GTValues.RNG.nextInt(randRange),
                        GTValues.RNG.nextInt(randRange),
                        GTValues.RNG.nextInt(randRange));
                if (randomPos.getY() > getLevel().getMaxBuildHeight() ||
                        randomPos.getY() < getLevel().getMinBuildHeight() || !getLevel().isLoaded(randomPos) ||
                        randomPos.equals(getBlockPos()))
                    continue;
                if (getLevel().getBlockState(randomPos).isRandomlyTicking()) {
                    getLevel().getBlockState(randomPos).randomTick((ServerLevel) this.getLevel(), randomPos,
                            GTValues.RNG);
                }
                i++;
            }
        } else {
            // else handle block entity mode
            for (Direction dir : GTUtil.DIRECTIONS) {
                BlockEntity blockEntity = this.getLevel().getBlockEntity(this.getBlockPos().relative(dir));
                if (blockEntity != null && canAccelerate(blockEntity)) {
                    tickBlockEntity(blockEntity);
                }
            }
        }
        updateSubscription();
    }

    public boolean drainEnergy(boolean simulate) {
        long toDrain = (isRandomTickMode ? randomTickAmperage : blockEntityAmperage) * getTierVoltage();
        long resultEnergy = energyContainer.getEnergyStored() - toDrain;
        if (resultEnergy >= 0L && resultEnergy <= energyContainer.getEnergyCapacity()) {
            if (!simulate) {
                energyContainer.removeEnergy(toDrain);
            }
            return true;
        }
        return false;
    }

    private <T extends BlockEntity> void tickBlockEntity(T blockEntity) {
        BlockPos pos = blockEntity.getBlockPos();
        // noinspection unchecked
        BlockEntityTicker<T> blockEntityTicker = this.getLevel().getBlockState(pos).getTicker(this.getLevel(),
                (BlockEntityType<T>) blockEntity.getType());
        if (blockEntityTicker == null) return;
        for (int i = 0; i < speed - 1; i++) {
            blockEntityTicker.tick(blockEntity.getLevel(), blockEntity.getBlockPos(), blockEntity.getBlockState(),
                    blockEntity);
        }
    }

    private boolean canAccelerate(BlockEntity blockEntity) {
        if (blockEntity instanceof PipeBlockEntity || blockEntity instanceof MetaMachine) return false;

        generateWorldAcceleratorBlacklist();
        final Class<? extends BlockEntity> blockEntityClass = blockEntity.getClass();
        if (blacklistCache.containsKey(blockEntityClass)) {
            return blacklistCache.getBoolean(blockEntityClass);
        }

        for (Class<?> clazz : blacklistedClasses.values()) {
            if (clazz.isAssignableFrom(blockEntityClass)) {
                // Is a subclass, so it cannot be accelerated
                blacklistCache.put(blockEntityClass, false);
                return false;
            }
        }

        blacklistCache.put(blockEntityClass, true);
        return true;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) {
            energyContainer.addChangedListener(this::updateSubscription);
        }
    }

    @Override
    public void onUnload() {
        super.onUnload();
        if (tickSubs != null) {
            tickSubs.unsubscribe();
            tickSubs = null;
        }
    }

    public void setWorkingEnabled(boolean workingEnabled) {
        if (isWorkingEnabled == workingEnabled) return;
        isWorkingEnabled = workingEnabled;
        setRenderState(getRenderState().setValue(GTMachineModelProperties.IS_WORKING_ENABLED, isWorkingEnabled));
        updateSubscription();
    }

    void setRandomTickMode(boolean randomTickMode) {
        if (isRandomTickMode == randomTickMode) return;
        isRandomTickMode = randomTickMode;
        setRenderState(getRenderState().setValue(GTMachineModelProperties.IS_RANDOM_TICK_MODE, randomTickMode));
    }

    @Override
    public GridHighlightTexture sideTips(Player player, BlockPos pos, BlockState state, Set<GTToolType> toolTypes,
                                         ItemStack held, Direction side) {
        if (toolTypes.contains(GTToolType.SOFT_MALLET)) {
            return isWorkingEnabled ? GridHighlightTexture.TOOL_PAUSE : GridHighlightTexture.TOOL_START;
        }
        return super.sideTips(player, pos, state, toolTypes, held, side);
    }

    @Override
    protected InteractionResult onScrewdriverClick(ExtendedUseOnContext context) {
        if (!isRemote()) {
            setRandomTickMode(!isRandomTickMode);
            context.getPlayer().sendSystemMessage(Component.translatable(isRandomTickMode ?
                    "gtpm.machine.world_accelerator.mode_entity" : "gtpm.machine.world_accelerator.mode_tile"));
            scheduleRenderUpdate();
        }
        return InteractionResult.CONSUME;
    }

    private static void generateWorldAcceleratorBlacklist() {
        if (!gatheredClasses) {
            for (String name : GTPMConfigHolder.INSTANCE.machines.worldAcceleratorBlacklist) {
                if (!blacklistedClasses.containsKey(name)) {
                    try {
                        blacklistedClasses.put(name, Class.forName(name));
                    } catch (ClassNotFoundException ignored) {
                        GTPM.LOGGER.warn("Could not find class {} for World Accelerator Blacklist!", name);
                    }
                }
            }

            for (String className : blockEntityClassNamesBlackList) {
                try {
                    blacklistedClasses.put(className, Class.forName(className));
                } catch (ClassNotFoundException ignored) {}
            }

            gatheredClasses = true;
        }
    }
}
