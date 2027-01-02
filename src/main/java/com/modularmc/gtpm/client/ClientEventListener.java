package com.modularmc.gtpm.client;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.GTValues;
import com.modularmc.gtpm.api.cosmetics.CapeRegistry;
import com.modularmc.gtpm.api.item.armor.ArmorComponentItem;
import com.modularmc.gtpm.api.item.datacomponents.GTArmor;
import com.modularmc.gtpm.client.renderer.BlockHighlightRenderer;
import com.modularmc.gtpm.client.renderer.MultiblockInWorldRenderer;
import com.modularmc.gtpm.client.renderer.cover.FacadeCoverRenderer;
import com.modularmc.gtpm.client.util.TooltipHelper;
import com.modularmc.gtpm.common.commands.GTClientCommands;
import com.modularmc.gtpm.common.data.GTAttributeModifierIds;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.data.GTMobEffects;
import com.modularmc.gtpm.common.item.armor.IJetpack;
import com.modularmc.gtpm.common.item.armor.QuarkTechSuite;
import com.modularmc.gtpm.data.recipe.CustomTags;
import com.modularmc.gtpm.integration.map.ClientCacheManager;
import com.modularmc.gtpm.integration.xei.RecipeDisplayReload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.ClientAsset;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.event.entity.player.FluidTooltipEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@EventBusSubscriber(modid = GTPM.MOD_ID, value = Dist.CLIENT)
public class ClientEventListener {

    @SubscribeEvent
    public static void onRenderLevelStageEvent(RenderLevelStageEvent.AfterOpaqueFeatures event) {
        // Draw the preview before translucent blocks so it remains visible through glass.
        MultiblockInWorldRenderer.renderInWorldPreview(event.getPoseStack(), event.getLevelRenderState().cameraRenderState,
                Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
    }

    @SubscribeEvent
    public static void onFluidTooltip(FluidTooltipEvent event) {
        TooltipsHandler.appendFluidTooltips(event.getFluidStack(), event.getToolTip()::add, event.getFlags(),
                event.getContext());
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        FacadeCoverRenderer.clearItemModelCache();
    }

    @SubscribeEvent
    public static void registerCapeModifier(RegisterRenderStateModifiersEvent event) {
        event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {

            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                Identifier cape = CapeRegistry.getPlayerCapeTexture(avatar.getUUID());
                if (cape == null) return;

                PlayerSkin skin = state.skin;
                state.skin = new PlayerSkin(skin.body(), new ClientAsset.ResourceTexture(cape, cape),
                        skin.elytra(), skin.model(), skin.secure());
            }
        });
    }

    @SubscribeEvent
    public static void updateFOV(ComputeFovModifierEvent event) {
        Player player = event.getPlayer();

        AttributeInstance speedAttribute = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speedAttribute == null || !speedAttribute.hasModifier(GTAttributeModifierIds.BLOCK_SPEED_BOOST)) {
            return;
        }

        float multiplier = 1.0f;
        BlockState state = player.level().getBlockState(player.getOnPos());

        // inverse of the math done with the speed attribute in AbstractClientPlayer
        if (state.is(CustomTags.VERY_FAST_WALKABLE_BLOCKS)) {
            // base speed is 0.1, boost is 0.1*0.6 -> boosted speed = 0.16
            // the FOV modifier is `1 + (speed / base speed + 1) / 2`, so `1 + (0.16 / 0.1 + 1) / 2 = 1.3`
            // thus, divide by 1.3 to get back to original FOV before the 'fast block boost' modifier
            multiplier /= 1.3f;
        } else if (state.is(CustomTags.FAST_WALKABLE_BLOCKS)) {
            // same as above but the speed boost is 0.25
            multiplier /= 1.125f;
        }

        multiplier = (float) Mth.lerp(Minecraft.getInstance().options.fovEffectScale().get(), 1.0, multiplier);
        event.setNewFovModifier(event.getNewFovModifier() * multiplier);
    }

    private static double getValueWithoutWalkingBoost(AttributeInstance attribute) {
        double base = attribute.getBaseValue();
        Map<AttributeModifier.Operation, List<AttributeModifier>> modifiers = attribute.getModifiers().stream()
                .collect(Collectors.groupingBy(AttributeModifier::operation));

        for (AttributeModifier mod : modifiers.get(AttributeModifier.Operation.ADD_VALUE)) {
            base += mod.amount();
        }

        double applied = base;
        for (AttributeModifier mod : modifiers.get(AttributeModifier.Operation.ADD_MULTIPLIED_BASE)) {
            if (mod.id() == GTAttributeModifierIds.BLOCK_SPEED_BOOST) continue;
            applied += base * mod.amount();
        }

        for (AttributeModifier mod : modifiers.get(AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)) {
            applied *= 1 + mod.amount();
        }

        return attribute.getAttribute().value().sanitizeValue(applied);
    }

    @SubscribeEvent
    public static void onBlockHighlightEvent(ExtractBlockOutlineRenderStateEvent event) {
        BlockHighlightRenderer.extractBlockHighlight(event);
    }

    @SubscribeEvent
    public static void onRenderPlayerHearts(PlayerHeartTypeEvent event) {
        if (event.getEntity().hasEffect(GTMobEffects.WEAK_POISON)) {
            event.setType(Gui.HeartType.POISIONED);
        }
    }

    @SubscribeEvent
    public static void onLocalArmorTick(PlayerTickEvent.Post event) {
        var player = event.getEntity();
        if (!player.isLocalPlayer()) return;

        // Item.inventoryTick is server-only. Predict movement here without ticking equipment or spending energy.
        for (var slot : EquipmentSlot.VALUES) {
            if (slot != EquipmentSlot.CHEST && slot != EquipmentSlot.LEGS && slot != EquipmentSlot.FEET) continue;
            var stack = player.getItemBySlot(slot);
            if (!(stack.getItem() instanceof ArmorComponentItem armor)) continue;
            var logic = armor.getArmorLogic();
            if (logic.getArmorType().getSlot() != slot) continue;
            if (logic instanceof IJetpack jetpack) {
                var data = stack.getOrDefault(GTDataComponents.ARMOR_DATA, GTArmor.EMPTY);
                jetpack.performFlying(player, data.enabled(), data.hover(), stack);
            } else if (logic instanceof QuarkTechSuite suit) {
                suit.tickLocalMovement(player, stack);
            }
        }
    }

    @SubscribeEvent
    public static void onClientTickEvent(ClientTickEvent.Post event) {
        TooltipHelper.onClientTick();
        MultiblockInWorldRenderer.onClientTick();
        EnvironmentalHazardClientHandler.INSTANCE.onClientTick();
        GTValues.CLIENT_TIME++;
    }

    @SubscribeEvent
    public static void onLevelUnloadEvent(LevelEvent.Unload event) {
        FacadeCoverRenderer.clearItemModelCache();
    }

    @SubscribeEvent
    public static void onClientDisconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientCacheManager.allowReinit();
    }

    @SubscribeEvent
    public static void registerClientCommand(RegisterClientCommandsEvent event) {
        GTClientCommands.register(event.getDispatcher(), event.getBuildContext());
    }

    @SubscribeEvent
    public static void serverStopped(ServerStoppedEvent event) {
        ClientCacheManager.clearCaches();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void recipesSynced(RecipesReceivedEvent event) {
        RecipeDisplayReload.replaceRecipes(event.getRecipeMap(), BuiltInRegistries.RECIPE_TYPE);
    }
}
