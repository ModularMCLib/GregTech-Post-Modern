package com.modularmc.gtpm.common.item.tool.behavior;

import com.modularmc.gtpm.api.item.IGTTool;
import com.modularmc.gtpm.api.item.component.IComponentCapability;
import com.modularmc.gtpm.api.item.component.IInteractionItem;
import com.modularmc.gtpm.api.item.tool.ToolHelper;
import com.modularmc.gtpm.api.item.tool.behavior.IToolBehavior;
import com.modularmc.gtpm.api.item.tool.behavior.ToolBehaviorType;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.sync_system.FieldCodecs;
import com.modularmc.gtpm.common.data.GTToolBehaviors;

import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.VoidingResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import io.netty.buffer.ByteBuf;
import org.jspecify.annotations.NullMarked;

import java.util.List;

@NullMarked
public class PlungerBehavior implements IToolBehavior<PlungerBehavior>, IComponentCapability, IInteractionItem {

    public static final PlungerBehavior INSTANCE = PlungerBehavior.create();
    public static final Codec<PlungerBehavior> CODEC = MapCodec.unitCodec(INSTANCE);
    public static final StreamCodec<ByteBuf, PlungerBehavior> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    static {
        FieldCodecs.register(PlungerBehavior.class, CODEC, STREAM_CODEC);
    }

    protected PlungerBehavior() {/**/}

    protected static PlungerBehavior create() {
        return new PlungerBehavior();
    }

    @Override
    public boolean shouldOpenUIAfterUse(UseOnContext context) {
        return !(context.getPlayer() != null && context.getPlayer().isShiftKeyDown());
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        if (player != null && !player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }

        ResourceHandler<FluidResource> fluidHandler;
        if (level.getBlockEntity(context.getClickedPos()) instanceof MetaMachine machine) {
            fluidHandler = machine.getFluidHandlerCap(context.getClickedFace(), false);
        } else {
            fluidHandler = level.getCapability(Capabilities.Fluid.BLOCK, context.getClickedPos(), context.getClickedFace());
        }

        try (var transaction = Transaction.openRoot()) {
            if (ResourceHandlerUtil.extractFirst(fluidHandler, fluid -> true, FluidType.BUCKET_VOLUME,
                    transaction) == null) return InteractionResult.PASS;
            if (level.isClientSide()) {
                var sound = ((IGTTool) stack.getItem()).getSound();
                var pos = context.getClickLocation();
                if (sound != null) level.playSound(player, pos.x, pos.y, pos.z, sound.getMainEvent(),
                        SoundSource.PLAYERS, 1.0F, 1.0F);
                return InteractionResult.SUCCESS;
            }
            transaction.commit();
        }
        ToolHelper.onActionDone(player, stack, level, context.getClickLocation());
        return InteractionResult.CONSUME;
    }

    @Override
    public void addInformation(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                               TooltipFlag flag) {
        tooltip.add(Component.translatable("item.gtpm.tool.behavior.plunger"));
    }

    @Override
    public ToolBehaviorType<PlungerBehavior> getType() {
        return GTToolBehaviors.PLUNGER;
    }

    @Override
    public void attachCapabilities(RegisterCapabilitiesEvent event, Item item) {
        event.registerItem(Capabilities.Fluid.ITEM, (stack, access) -> new VoidingResourceHandler<>(FluidResource.EMPTY) {

            @Override
            public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
                int accepted = super.insert(index, resource, amount, transaction);
                var tool = access.getResource();
                if (accepted == 0 || !tool.is(item)) return 0;
                var damaged = tool.toStack();
                ToolHelper.damageItem(damaged, null);
                int changed = damaged.isEmpty() ? access.extract(tool, 1, transaction) :
                        access.exchange(ItemResource.of(damaged), 1, transaction);
                return changed == 1 ? accepted : 0;
            }
        }, item);
    }
}
