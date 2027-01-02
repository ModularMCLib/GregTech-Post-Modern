package com.modularmc.gtpm.common.blockentity;

import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.blockentity.PipeBlockEntity;
import com.modularmc.gtpm.api.capability.GTCapability;
import com.modularmc.gtpm.api.capability.ICoverable;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.cover.CoverBehavior;
import com.modularmc.gtpm.api.data.chemical.material.properties.FluidPipeProperties;
import com.modularmc.gtpm.api.fluids.FluidConstants;
import com.modularmc.gtpm.api.fluids.FluidState;
import com.modularmc.gtpm.api.fluids.GTFluid;
import com.modularmc.gtpm.api.fluids.attribute.FluidAttribute;
import com.modularmc.gtpm.api.machine.TickableSubscription;
import com.modularmc.gtpm.api.machine.feature.IDataInfoProvider;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.transfer.fluid.CustomFluidTank;
import com.modularmc.gtpm.common.cover.FluidFilterCover;
import com.modularmc.gtpm.common.cover.PumpCover;
import com.modularmc.gtpm.common.cover.data.ManualIOMode;
import com.modularmc.gtpm.common.item.behavior.PortableScannerBehavior;
import com.modularmc.gtpm.common.pipelike.fluidpipe.FluidPipeType;
import com.modularmc.gtpm.common.pipelike.fluidpipe.PipeTankList;
import com.modularmc.gtpm.utils.EntityDamageUtil;
import com.modularmc.gtpm.utils.GTTransferUtils;
import com.modularmc.gtpm.utils.GTUtil;

import com.modularmc.mmclutils.utils.NumberUtils;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.function.Predicate;

public class FluidPipeBlockEntity extends PipeBlockEntity<FluidPipeType, FluidPipeProperties>
                                  implements IDataInfoProvider {

    public static final int FREQUENCY = 5;

    public byte lastReceivedFrom = 0, oldLastReceivedFrom = 0;
    private PipeTankList pipeTankList;
    private final EnumMap<Direction, PipeTankList> tankLists = new EnumMap<>(Direction.class);
    @SaveField(nbtKey = "Fluids")
    private CustomFluidTank[] fluidTanks;
    private long timer = 0L;
    private final int offset = GTValues.RNG.nextInt(20);

    private TickableSubscription updateSubs;

    public FluidPipeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
        createTanksList();
    }

    public long getOffsetTimer() {
        return timer + offset;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (updateSubs == null) {
            updateSubs = this.subscribeServerTick(this::update);
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (updateSubs != null) {
            this.unsubscribe(updateSubs);
            updateSubs = null;
        }
    }

    @Override
    public boolean canAttachTo(Direction side) {
        if (level != null) {
            if (level.getBlockEntity(getBlockPos().relative(side)) instanceof FluidPipeBlockEntity) {
                return false;
            }
            return GTTransferUtils.hasAdjacentFluidHandler(level, getBlockPos(), side);
        }
        return false;
    }

    private Predicate<FluidStack> getFluidCapFilter(@Nullable Direction side, IO io) {
        if (side != null) {
            var cover = getCoverContainer().getCoverAtSide(side);
            if (cover instanceof FluidFilterCover filterCover && filterCover.getFilterMode().filters(io)) {
                return filterCover.getFluidFilter();
            }
        }
        return fluid -> true;
    }

    public long getCapacityPerTank() {
        return getNodeData().getThroughput() * 20L;
    }

    public void update() {
        timer++;
        if (!level.isClientSide() && getOffsetTimer() % FREQUENCY == 0) {
            lastReceivedFrom &= 63;
            if (lastReceivedFrom == 63) {
                lastReceivedFrom = 0;
            }

            boolean shouldDistribute = (oldLastReceivedFrom == lastReceivedFrom);
            int tanks = getNodeData().getChannels();
            for (int i = 0, j = GTValues.RNG.nextInt(tanks); i < tanks; i++) {
                int index = (i + j) % tanks;
                CustomFluidTank tank = getFluidTanks()[index];
                var fluid = tank.getResource(0);
                if (fluid.isEmpty()) continue;

                if (shouldDistribute) {
                    distributeFluid(tank, fluid);
                    lastReceivedFrom = 0;
                }
            }
            oldLastReceivedFrom = lastReceivedFrom;
        }
    }

    private void distributeFluid(CustomFluidTank tank, FluidResource fluid) {
        var destinations = new ObjectArrayList<Destination>(6);
        long amount = tank.getAmountAsLong(0);
        long availableCapacity = 0;

        for (byte i = 0, j = (byte) GTValues.RNG.nextInt(6); i < 6; i++) {
            // Get a list of tanks accepting fluids, and what side they're on
            byte side = (byte) ((i + j) % 6);
            Direction facing = GTUtil.DIRECTIONS[side];

            if (!isConnected(facing) || (lastReceivedFrom & (1 << side)) != 0) {
                continue;
            }

            ResourceHandler<FluidResource> fluidHandler = getLevel().getCapability(Capabilities.Fluid.BLOCK,
                    getBlockPos().relative(facing), facing.getOpposite());
            if (fluidHandler == null) continue;

            ResourceHandler<FluidResource> pipeTank = tank;
            CoverBehavior cover = getCoverContainer().getCoverAtSide(facing);

            // pipeTank should only be determined by the cover attached to the actual pipe
            if (cover != null) {
                pipeTank = cover.getFluidHandlerCap(pipeTank);
                // Shutter covers return null capability when active, so check here to prevent NPE
                if (pipeTank == null || checkForPumpCover(cover)) continue;
            } else {
                ICoverable coverable = getLevel().getCapability(GTCapability.CAPABILITY_COVERABLE,
                        getBlockPos().relative(facing), facing.getOpposite());
                if (coverable != null) {
                    cover = coverable.getCoverAtSide(facing.getOpposite());
                    if (checkForPumpCover(cover)) continue;
                }
            }

            try (var transaction = Transaction.openRoot()) {
                long accepted = transfer(pipeTank, fluidHandler, fluid, amount, transaction);
                if (accepted > 0) {
                    destinations.add(new Destination(fluidHandler, pipeTank, accepted));
                    availableCapacity += accepted;
                }
            }
        }

        long limit = Math.min(getCapacityPerTank() / 2, amount);
        long remaining = limit;
        for (var destination : destinations) {
            if (remaining == 0) break;
            long share = availableCapacity <= limit ? destination.capacity :
                    Math.max(1, (long) ((double) destination.capacity * limit / availableCapacity));
            remaining -= transfer(destination.source, destination.target, fluid, Math.min(remaining, share), null);
        }
    }

    private static long transfer(ResourceHandler<FluidResource> source, ResourceHandler<FluidResource> target,
                                 FluidResource fluid, long limit, @Nullable TransactionContext parent) {
        long moved = 0;
        while (moved < limit) {
            int batch = (int) Math.min(limit - moved, Integer.MAX_VALUE);
            int actual = ResourceHandlerUtil.move(source, target, fluid::equals, batch, parent);
            moved += actual;
            if (actual < batch) break;
        }
        return moved;
    }

    private boolean checkForPumpCover(@Nullable CoverBehavior cover) {
        if (cover instanceof PumpCover coverPump) {
            long pipeThroughput = getCapacityPerTank();
            if (coverPump.getTransferRate() > pipeThroughput) {
                coverPump.setTransferRate((int) pipeThroughput);
            }
            return coverPump.getManualIOMode() == ManualIOMode.DISABLED;
        }
        return false;
    }

    public void checkAndDestroy(CustomFluidTank tank) {
        FluidStack stack = FluidUtil.getStack(tank, 0);
        Fluid fluid = stack.getFluid();
        FluidPipeProperties prop = getNodeData();

        boolean burning = prop.getMaxFluidTemperature() < fluid.getFluidType().getTemperature(stack);
        boolean leaking = !prop.isGasProof() && fluid.getFluidType().getDensity(stack) < 0;
        boolean shattering = !prop.isCryoProof() &&
                fluid.getFluidType().getTemperature(stack) < FluidConstants.CRYOGENIC_FLUID_THRESHOLD;
        boolean corroding = false;
        boolean melting = false;

        if (fluid instanceof GTFluid attributedFluid) {
            FluidState state = attributedFluid.getState();
            if (!prop.canContain(state)) {
                leaking = state == FluidState.GAS;
                melting = state == FluidState.PLASMA;
            }

            // carrying plasmas which are too hot when plasma proof does not burn pipes
            if (burning && state == FluidState.PLASMA && prop.canContain(FluidState.PLASMA)) {
                burning = false;
            }

            for (FluidAttribute attribute : attributedFluid.getAttributes()) {
                if (!prop.canContain(attribute)) {
                    // corrodes if the pipe can't handle the attribute, even if it's not an acid
                    corroding = true;
                }
            }
        }

        if (burning || leaking || corroding || shattering || melting) {
            long remaining = destroyPipe(stack, tank.getAmountAsLong(0), burning, leaking, corroding, shattering, melting);
            tank.set(0, tank.getResource(0), remaining);
        }
    }

    private long destroyPipe(FluidStack stack, long amount, boolean isBurning, boolean isLeaking, boolean isCorroding,
                             boolean isShattering, boolean isMelting) {
        // prevent the sound from spamming when filled from anything not a pipe
        if (getOffsetTimer() % 10 == 0) {
            level.playSound(null, this.getBlockPos(), SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1.0F, 1.0F);
        }

        if (isLeaking) {
            FluidPipeBlockEntity.spawnParticles(level, worldPosition, Direction.UP, ParticleTypes.SMOKE,
                    7 + GTValues.RNG.nextInt(2));

            // voids 10%
            amount -= Math.ceilDiv(amount, 10);

            // apply heat damage in area surrounding the pipe
            if (getOffsetTimer() % 20 == 0) {
                List<LivingEntity> entities = this.getLevel().getEntitiesOfClass(LivingEntity.class,
                        new AABB(this.getBlockPos()).inflate(2));
                for (LivingEntity entityLivingBase : entities) {
                    EntityDamageUtil.applyTemperatureDamage(entityLivingBase,
                            stack.getFluid().getFluidType().getTemperature(stack),
                            2.0F, 10);
                }
            }

            // chance to do a small explosion
            if (GTValues.RNG.nextInt(isBurning ? 3 : 7) == 0) {
                this.doExplosion(1.0f + GTValues.RNG.nextFloat());
            }
        }

        if (isCorroding) {
            FluidPipeBlockEntity.spawnParticles(this.getLevel(), this.getBlockPos(), Direction.UP, ParticleTypes.CRIT,
                    3 + GTValues.RNG.nextInt(2));

            // voids 25%
            amount -= Math.ceilDiv(amount, 4);

            // apply chemical damage in area surrounding the pipe
            if (getOffsetTimer() % 20 == 0) {
                List<LivingEntity> entities = this.getLevel().getEntitiesOfClass(LivingEntity.class,
                        new AABB(this.getBlockPos()).inflate(1));
                for (LivingEntity entityLivingBase : entities) {
                    EntityDamageUtil.applyChemicalDamage(entityLivingBase, 2);
                }
            }

            // 1/10 chance to void everything and destroy the pipe
            if (GTValues.RNG.nextInt(10) == 0) {
                amount = 0;
                level.removeBlock(this.getBlockPos(), false);
            }
        }

        if (isBurning || isMelting) {
            FluidPipeBlockEntity.spawnParticles(level, getBlockPos(), Direction.UP, ParticleTypes.FLAME,
                    (isMelting ? 7 : 3) + GTValues.RNG.nextInt(2));

            // voids 75%
            amount /= 4;

            // 1/4 chance to burn everything around it
            if (GTValues.RNG.nextInt(4) == 0) {
                FluidPipeBlockEntity.setNeighboursToFire(level, getBlockPos());
            }

            // apply heat damage in area surrounding the pipe
            if (isMelting && getOffsetTimer() % 20 == 0) {
                List<LivingEntity> entities = this.getLevel().getEntitiesOfClass(LivingEntity.class,
                        new AABB(this.getBlockPos()).inflate(2));
                for (LivingEntity entityLivingBase : entities) {
                    EntityDamageUtil.applyTemperatureDamage(entityLivingBase,
                            stack.getFluid().getFluidType().getTemperature(stack),
                            2.0F, 10);
                }
            }

            // 1/10 chance to void everything and burn the pipe
            if (GTValues.RNG.nextInt(10) == 0) {
                amount = 0;
                level.setBlockAndUpdate(getBlockPos(), Blocks.FIRE.defaultBlockState());
            }
        }

        if (isShattering) {
            FluidPipeBlockEntity.spawnParticles(level, getBlockPos(), Direction.UP, ParticleTypes.CLOUD,
                    3 + GTValues.RNG.nextInt(2));

            // voids 75%
            amount /= 4;

            // apply frost damage in area surrounding the pipe
            if (getOffsetTimer() % 20 == 0) {
                List<LivingEntity> entities = this.getLevel().getEntitiesOfClass(LivingEntity.class,
                        new AABB(this.getBlockPos()).inflate(2));
                for (LivingEntity entityLivingBase : entities) {
                    EntityDamageUtil.applyTemperatureDamage(entityLivingBase,
                            stack.getFluid().getFluidType().getTemperature(stack),
                            2.0F, 10);
                }
            }

            // 1/10 chance to void everything and freeze the pipe
            if (GTValues.RNG.nextInt(10) == 0) {
                amount = 0;
                level.removeBlock(getBlockPos(), false);
            }
        }
        return amount;
    }

    public void receivedFrom(@Nullable Direction facing) {
        if (facing != null) {
            lastReceivedFrom |= (1 << facing.ordinal());
        }
    }

    private void createTanksList() {
        fluidTanks = new CustomFluidTank[getNodeData().getChannels()];
        for (int i = 0; i < getNodeData().getChannels(); i++) {
            fluidTanks[i] = new CustomFluidTank(getCapacityPerTank());
            fluidTanks[i].setChangeListener(() -> onFieldWrite(false, true));
        }
        pipeTankList = new PipeTankList(this, null, fluidTanks);
        for (Direction facing : GTUtil.DIRECTIONS) {
            tankLists.put(facing, new PipeTankList(this, facing, fluidTanks));
        }
    }

    public PipeTankList getTankList() {
        if (pipeTankList == null || fluidTanks == null) {
            createTanksList();
        }
        return pipeTankList;
    }

    public PipeTankList getTankList(Direction facing) {
        if (tankLists.isEmpty() || fluidTanks == null) {
            createTanksList();
        }
        return tankLists.getOrDefault(facing, pipeTankList);
    }

    public CustomFluidTank[] getFluidTanks() {
        if (pipeTankList == null || fluidTanks == null) {
            createTanksList();
        }
        return fluidTanks;
    }

    public static void spawnParticles(Level worldIn, BlockPos pos, Direction direction, ParticleOptions particleType,
                                      int particleCount) {
        if (worldIn instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(particleType,
                    pos.getX() + 0.5,
                    pos.getY() + 0.5,
                    pos.getZ() + 0.5,
                    particleCount,
                    direction.getStepX() * 0.2 + GTValues.RNG.nextDouble() * 0.1,
                    direction.getStepY() * 0.2 + GTValues.RNG.nextDouble() * 0.1,
                    direction.getStepZ() * 0.2 + GTValues.RNG.nextDouble() * 0.1,
                    0.1);
        }
    }

    public static void setNeighboursToFire(Level world, BlockPos selfPos) {
        for (Direction side : GTUtil.DIRECTIONS) {
            if (!GTValues.RNG.nextBoolean()) continue;
            BlockPos blockPos = selfPos.relative(side);
            BlockState blockState = world.getBlockState(blockPos);
            if (world.isEmptyBlock(blockPos) ||
                    blockState.isFlammable(world, blockPos, side.getOpposite())) {
                world.setBlockAndUpdate(blockPos, Blocks.FIRE.defaultBlockState());
            }
        }
    }

    @Override
    public @NotNull List<Component> getDataInfo(PortableScannerBehavior.DisplayMode mode) {
        List<Component> list = new ArrayList<>();

        if (mode == PortableScannerBehavior.DisplayMode.SHOW_ALL ||
                mode == PortableScannerBehavior.DisplayMode.SHOW_MACHINE_INFO) {
            var tanks = getFluidTanks();
            for (int i = 0; i < tanks.length; i++) {
                var tank = tanks[i];
                if (tank.isEmpty()) continue;
                list.add(Component.translatable("behavior.portable_scanner.tank", i,
                        Component.literal(NumberUtils.formatGrouped(tank.getAmountAsLong(0))).withStyle(ChatFormatting.GREEN),
                        Component.literal(NumberUtils.formatGrouped(getCapacityPerTank())).withStyle(ChatFormatting.YELLOW),
                        tank.getResource(0).getHoverName().copy().withStyle(ChatFormatting.GOLD)));
            }
            if (list.isEmpty()) {
                list.add(Component.translatable("behavior.portable_scanner.tanks_empty"));
            }
        }

        return list;
    }

    private record Destination(ResourceHandler<FluidResource> target, ResourceHandler<FluidResource> source,
                               long capacity) {}
}
