package com.modularmc.gtpm.common;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.capability.GTCapabilityHelper;
import com.modularmc.gtpm.api.capability.IElectricItem;
import com.modularmc.gtpm.api.capability.IMedicalConditionTracker;
import com.modularmc.gtpm.api.cosmetics.CapeRegistry;
import com.modularmc.gtpm.api.cosmetics.event.RegisterGTCapesEvent;
import com.modularmc.gtpm.api.data.chemical.material.Material;
import com.modularmc.gtpm.api.data.chemical.material.properties.HazardProperty;
import com.modularmc.gtpm.api.data.chemical.material.properties.PropertyKey;
import com.modularmc.gtpm.api.data.medicalcondition.MedicalCondition;
import com.modularmc.gtpm.api.item.IGTTool;
import com.modularmc.gtpm.api.item.armor.ArmorComponentItem;
import com.modularmc.gtpm.api.item.tool.ToolHelper;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.misc.virtualregistry.VirtualEnderRegistry;
import com.modularmc.gtpm.api.multiblock.MultiblockWorldSavedData;
import com.modularmc.gtpm.api.multiblock.scheduling.FormationExecutors;
import com.modularmc.gtpm.api.registry.GTRegistries;
import com.modularmc.gtpm.api.sync_system.SyncChanges;
import com.modularmc.gtpm.api.sync_system.managed.ManagedSyncBlockEntity;
import com.modularmc.gtpm.api.team.MachineAction;
import com.modularmc.gtpm.client.TooltipsHandler;
import com.modularmc.gtpm.common.capability.EnvironmentalHazardSavedData;
import com.modularmc.gtpm.common.capability.LocalizedHazardSavedData;
import com.modularmc.gtpm.common.capability.WorldIDSaveData;
import com.modularmc.gtpm.common.commands.GTCommands;
import com.modularmc.gtpm.common.commands.HazardCommands;
import com.modularmc.gtpm.common.commands.MedicalConditionCommands;
import com.modularmc.gtpm.common.computation.ComputationNetworkManager;
import com.modularmc.gtpm.common.cosmetics.GTCapes;
import com.modularmc.gtpm.common.data.GTAttributeModifierIds;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.data.GTItems;
import com.modularmc.gtpm.common.item.armor.IJetpack;
import com.modularmc.gtpm.common.item.armor.IStepAssist;
import com.modularmc.gtpm.common.item.armor.QuarkTechSuite;
import com.modularmc.gtpm.common.item.behavior.ToggleEnergyConsumerBehavior;
import com.modularmc.gtpm.common.item.datacomponents.FormatStringList;
import com.modularmc.gtpm.common.network.MachineObservers;
import com.modularmc.gtpm.common.network.MachineSyncBatch;
import com.modularmc.gtpm.common.network.packets.SPacketSendWorldID;
import com.modularmc.gtpm.common.network.packets.hazard.SPacketAddHazardZone;
import com.modularmc.gtpm.common.network.packets.hazard.SPacketRemoveHazardZone;
import com.modularmc.gtpm.common.network.packets.hazard.SPacketSyncLevelHazards;
import com.modularmc.gtpm.common.team.machine.MachineInteractions;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.data.loader.PostRegistryListener;
import com.modularmc.gtpm.data.recipe.CustomTags;
import com.modularmc.gtpm.integration.map.ClientCacheManager;
import com.modularmc.gtpm.integration.map.WaypointManager;
import com.modularmc.gtpm.integration.map.cache.server.ServerCache;
import com.modularmc.gtpm.utils.GTStringUtils;
import com.modularmc.gtpm.utils.GlobalPosWithRot;
import com.modularmc.gtpm.utils.TaskHandler;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.client.event.AddAttributeTooltipsEvent;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkDataEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.network.PacketDistributor;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

@TransVariants(keyPrefix = "gtpm",
               value = {
                       @Variant(id = "direction.tooltip.back",
                                source = "Back",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "背面")),
                       @Variant(id = "direction.tooltip.down",
                                source = "Down",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "底面")),
                       @Variant(id = "direction.tooltip.front",
                                source = "Front",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "正面")),
                       @Variant(id = "direction.tooltip.left",
                                source = "Left",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "左面")),
                       @Variant(id = "direction.tooltip.right",
                                source = "Right",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "右面")),
                       @Variant(id = "direction.tooltip.up",
                                source = "Up",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "顶面")),
                       @Variant(id = "tooltip.computer_monitor_data",
                                source = "Storing data: %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "保存数据：%s")),
                       @Variant(id = "tooltip.proxy_bind",
                                source = "§fBinding to a Pattern Buffer at %s %s %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "§f绑定到%s %s %s处的样板总成")),
                       @Variant(id = "tooltip.wireless_transmitter_bind",
                                source = "Binding to a transmitter cover at %s %s %s facing %s in %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "绑定至无线发信器，其位于%5$s，%1$s %2$s %3$s，朝向%4$s")),
               })
@EventBusSubscriber(modid = GTPM.MOD_ID)
public class CommonEventListener {

    private static int multiblockLevelStart;

    @SubscribeEvent
    public static void registerCapes(RegisterGTCapesEvent event) {
        GTCapes.registerGTCapes(event);
        GTCapes.giveDevCapes(event);
    }

    @SubscribeEvent
    public static void tickPlayerInventoryHazards(PlayerTickEvent.Post event) {
        if (event.getEntity().level().isClientSide) {
            return;
        }

        Player player = event.getEntity();
        IMedicalConditionTracker tracker = GTCapabilityHelper.getMedicalConditionTracker(player);
        if (!GTPMConfigHolder.INSTANCE.gameplay.hazardsEnabled) {
            for (MedicalCondition medicalCondition : tracker.getMedicalConditions().keySet()) {
                tracker.removeMedicalCondition(medicalCondition);
            }
            return;
        }

        IItemHandler inventory = player.getCapability(Capabilities.ItemHandler.ENTITY, null);
        if (inventory == null) {
            return;
        }
        tracker.tick();

        for (int i = 0; i < inventory.getSlots(); ++i) {
            ItemStack stack = inventory.getStackInSlot(i);
            Material material = HazardProperty.getValidHazardMaterial(stack);
            if (material.isNull() || !material.hasProperty(PropertyKey.HAZARD)) {
                continue;
            }
            HazardProperty property = material.getProperty(PropertyKey.HAZARD);
            if (property.hazardTrigger.protectionType().isProtected(player)) {
                // entity has proper safety equipment, so damage it per material every 5 seconds.
                property.hazardTrigger.protectionType().damageEquipment(player, 1);
                // don't progress this material condition if entity is protected
                continue;
            }
            tracker.progressRelatedCondition(material);
        }
    }

    @SubscribeEvent
    public static void onMobEffectEvent(MobEffectEvent.Applicable event) {
        if (event.getEntity() instanceof Player player) {
            ItemStack item = player.getItemBySlot(EquipmentSlot.HEAD);
            IElectricItem helmet = GTCapabilityHelper.getElectricItem(item);
            if (item.is(GTItems.QUANTUM_HELMET.asItem()) && helmet != null) {
                MobEffectInstance effect = event.getEffectInstance();
                int cost = QuarkTechSuite.potionRemovalCost.getOrDefault(effect.getEffect(), -1);
                if (cost != -1) {
                    cost = cost * (effect.getAmplifier() + 1);
                    if (helmet.canUse(cost)) {
                        helmet.discharge(cost, helmet.getTier(), true, false, false);
                        event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void onBlockStartBreak(BlockEvent.BreakEvent event) {
        if (ToolHelper.IS_AOE_BREAKING_BLOCKS.get()) {
            return;
        }

        ItemStack toolStack = event.getPlayer().getItemInHand(event.getPlayer().getUsedItemHand());
        if (toolStack.getItem() instanceof IGTTool tool) {
            tool.definition$onBlockStartBreak(toolStack, event.getPos(), event.getPlayer());
        }
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        var machine = MetaMachine.getMachine(event.getLevel(), event.getPos());
        if (machine != null && MachineInteractions.allowed(event.getEntity(), machine, MachineAction.EXTRACT)) {
            event.setCanceled(machine.onLeftClick(event.getEntity(), event.getHand(), event.getFace()));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBreakEvent(BlockEvent.BreakEvent event) {
        var machine = MetaMachine.getMachine(event.getLevel(), event.getPos());
        if (machine != null && !MachineInteractions.canBreak(event.getPlayer(), machine)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void registerCommand(RegisterCommandsEvent event) {
        GTCommands.register(event.getDispatcher(), event.getBuildContext());
        MedicalConditionCommands.register(event.getDispatcher(), event.getBuildContext());
        HazardCommands.register(event.getDispatcher(), event.getBuildContext());
    }

    @SubscribeEvent
    public static void registerReloadListeners(AddReloadListenerEvent event) {
        GTRegistries.updateFrozenRegistry(event.getRegistryAccess());
        event.addListener(PostRegistryListener.INSTANCE);
    }

    @SubscribeEvent
    public static void levelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            TaskHandler.onTickUpdate(serverLevel);
            ComputationNetworkManager.tick(serverLevel);
            if (GTPMConfigHolder.INSTANCE.gameplay.environmentalHazards) {
                EnvironmentalHazardSavedData.getOrCreate(serverLevel).tick();
                LocalizedHazardSavedData.getOrCreate(serverLevel).tick();
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void syncFields(ServerTickEvent.Post event) {
        SyncChanges.flush();
        MachineSyncBatch.flush();
    }

    @SubscribeEvent
    public static void multiblockTick(ServerTickEvent.Post event) {
        ObjectArrayList<ServerLevel> levels = new ObjectArrayList<>();
        event.getServer().getAllLevels().forEach(levels::add);
        if (levels.isEmpty()) return;
        int start = Math.floorMod(multiblockLevelStart++, levels.size());
        for (int index = 0; index < levels.size(); index++) {
            ServerLevel level = levels.get((start + index) % levels.size());
            MultiblockWorldSavedData.getOrCreate(level).tickFormationChecks(level);
        }
    }

    @SubscribeEvent
    public static void multiblockChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk) {
            MultiblockWorldSavedData.getOrCreate(level).rebuildChunkIndex(chunk);
        }
    }

    @SubscribeEvent
    public static void onChunkSaved(ChunkDataEvent.Save event) {
        var source = event.getChunk();
        if (source instanceof ImposterProtoChunk proto) source = proto.getWrapped();
        if (!(source instanceof LevelChunk chunk)) return;
        var entities = chunk.getBlockEntities();
        if (entities.isEmpty()) return;
        for (var entry : event.getData().getList("block_entities", Tag.TAG_COMPOUND)) {
            var tag = (CompoundTag) entry;
            if (entities.get(BlockEntity.getPosFromTag(tag)) instanceof ManagedSyncBlockEntity machine) {
                machine.rememberStoredContents(tag);
            }
        }
    }

    @SubscribeEvent
    public static void multiblockChunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk) {
            ManagedSyncBlockEntity.checkStoredContents(chunk);
            MultiblockWorldSavedData.getOrCreate(level).clearChunkIndex(chunk);
        }
    }

    @SubscribeEvent
    public static void worldLoad(LevelEvent.Load event) {
        if (event.getLevel().isClientSide()) {
            WaypointManager.updateDimension(event.getLevel());
        } else if (event.getLevel() instanceof ServerLevel serverLevel) {
            ServerCache.instance.maybeInitWorld(serverLevel);
        }
    }

    @SubscribeEvent
    public static void worldUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            TaskHandler.onWorldUnLoad(serverLevel);
            ComputationNetworkManager.unload(serverLevel);
            MultiblockWorldSavedData.getOrCreate(serverLevel).clear();
            ServerCache.instance.invalidateWorld(serverLevel);
        } else if (event.getLevel().isClientSide()) {
            ClientCacheManager.saveCaches(event.getLevel().registryAccess());
        }
    }

    @SubscribeEvent
    public static void serverStarting(ServerStartingEvent event) {
        ServerLevel mainLevel = event.getServer().overworld();
        WorldIDSaveData.init(mainLevel);
        CapeRegistry.registerToServer(mainLevel);
    }

    @SubscribeEvent
    public static void serverStopped(ServerStoppedEvent event) {
        MachineSyncBatch.clear();
        FormationExecutors.release(event.getServer());
        ServerCache.instance.clear();
        VirtualEnderRegistry.release();
    }

    @SubscribeEvent
    public static void serverStopping(ServerStoppingEvent event) {
        var levels = event.getServer().getAllLevels();
        for (var level : levels) {
            if (!level.isClientSide()) {
                MultiblockWorldSavedData.getOrCreate(level).clear();
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerJoinServer(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer)) {
            return;
        }
        PacketDistributor.sendToPlayer(serverPlayer, new SPacketSendWorldID());

        if (GTPMConfigHolder.INSTANCE.gameplay.environmentalHazards) {
            ServerLevel level = serverPlayer.serverLevel();
            var data = EnvironmentalHazardSavedData.getOrCreate(level);
            PacketDistributor.sendToPlayer(serverPlayer, new SPacketSyncLevelHazards(data.getHazardZones()));
        }
        CapeRegistry.detectNewCapes(serverPlayer);
        CapeRegistry.loadCurrentCapesOnLogin(serverPlayer);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onEntityLivingFallEvent(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (player.fallDistance < 3.2f)
                return;

            ItemStack boots = player.getItemBySlot(EquipmentSlot.FEET);
            ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);

            if (boots.is(CustomTags.STEP_BOOTS) && boots.getItem() instanceof ArmorComponentItem armor) {
                armor.getArmorLogic().damageArmor(player, boots,
                        (int) (player.fallDistance - 1.2f), EquipmentSlot.FEET);
                player.fallDistance = 0;
                event.setCanceled(true);
            } else if (chest.getItem() instanceof ArmorComponentItem armor &&
                    armor.getArmorLogic() instanceof IJetpack jetpack &&
                    jetpack.canUseEnergy(chest, jetpack.getEnergyPerUse()) &&
                    player.fallDistance >= player.getHealth() + 3.2f) {
                        IJetpack.performEHover(chest, player);
                        player.fallDistance = 0;
                        event.setCanceled(true);
                    }
        }
    }

    @SubscribeEvent
    public static void stepAssistHandler(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof LivingEntity entity)) {
            return;
        }
        AttributeInstance stepHeightAttribute = entity.getAttribute(Attributes.STEP_HEIGHT);
        if (stepHeightAttribute == null) {
            return;
        }
        if (!entity.isShiftKeyDown() && entity.getItemBySlot(EquipmentSlot.FEET).is(CustomTags.STEP_BOOTS)) {
            stepHeightAttribute.addOrUpdateTransientModifier(IStepAssist.STEP_ASSIST_MODIFIER);
        } else {
            stepHeightAttribute.removeModifier(IStepAssist.STEP_ASSIST_MODIFIER);
        }
    }

    @SubscribeEvent
    public static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if (!event.getSlot().isArmor()) return;
        if (!(event.getEntity() instanceof Player player)) return;

        if (!event.getFrom().isEmpty() && event.getFrom().getItem() instanceof ArmorComponentItem armor) {
            armor.getArmorLogic().onUnequip(player);
        }
        if (!event.getTo().isEmpty() && event.getTo().getItem() instanceof ArmorComponentItem armor) {
            armor.getArmorLogic().onEquip(player);
        }
    }

    @SubscribeEvent
    public static void onEntityDie(LivingDeathEvent event) {
        if (event.getEntity() instanceof Player player) {
            IMedicalConditionTracker tracker = GTCapabilityHelper.getMedicalConditionTracker(player);
            if (tracker == null) {
                return;
            }
            for (MedicalCondition condition : tracker.getMedicalConditions().keySet()) {
                tracker.removeMedicalCondition(condition);
            }
        }
    }

    @SubscribeEvent
    public static void onEntitySpawn(FinalizeSpawnEvent event) {
        Mob entity = event.getEntity();
        Difficulty difficulty = entity.level().getDifficulty();
        if (difficulty == Difficulty.HARD && entity.getRandom().nextFloat() <= 0.03f) {
            if (entity instanceof Zombie zombie && GTPMConfigHolder.INSTANCE.tools.nanoSaber.zombieSpawnWithSabers) {
                ItemStack itemStack = GTItems.NANO_SABER.get().getInfiniteChargedStack();
                ToggleEnergyConsumerBehavior.setItemActive(itemStack, true);
                entity.setItemSlot(EquipmentSlot.MAINHAND, itemStack);
                zombie.setDropChance(EquipmentSlot.MAINHAND, 0.0f);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLevelChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!GTPMConfigHolder.INSTANCE.gameplay.environmentalHazards) {
            return;
        }

        ServerLevel newLevel = event.getEntity().getServer().getLevel(event.getTo());
        var data = EnvironmentalHazardSavedData.getOrCreate(newLevel);
        PacketDistributor.sendToPlayer((ServerPlayer) event.getEntity(),
                new SPacketSyncLevelHazards(data.getHazardZones()));
    }

    @SubscribeEvent
    public static void onChunkWatch(ChunkWatchEvent.Watch event) {
        ChunkPos pos = event.getPos();
        ServerPlayer player = event.getPlayer();
        var data = EnvironmentalHazardSavedData.getOrCreate(event.getLevel());

        var zone = data.getZoneByPos(pos);
        if (zone != null) {
            PacketDistributor.sendToPlayer(player, new SPacketAddHazardZone(pos, zone));
        }
    }

    @SubscribeEvent
    public static void onMachineMenuChange(PlayerContainerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            MachineObservers.clear();
            if (event instanceof PlayerContainerEvent.Close) MachineSyncBatch.closeMenu(player, event.getContainer());
        }
    }

    @SubscribeEvent
    public static void onChunkSent(ChunkWatchEvent.Sent event) {
        MachineObservers.clear();
        ServerPlayer player = event.getPlayer();
        ServerLevel level = event.getLevel();
        for (var blockEntity : event.getChunk().getBlockEntities().values()) {
            if (!(blockEntity instanceof ManagedSyncBlockEntity syncBlockEntity)) {
                continue;
            }

            var data = syncBlockEntity.getSyncDataHolder()
                    .collectClientNetworkChanges(level.registryAccess(), true);
            if (data.isEmpty()) {
                continue;
            }
            MachineSyncBatch.enqueue(player, syncBlockEntity, data, true);
        }
    }

    @SubscribeEvent
    public static void onChunkUnWatch(ChunkWatchEvent.UnWatch event) {
        MachineSyncBatch.unwatch(event.getPlayer(), event.getLevel(), event.getPos());
        ChunkPos pos = event.getPos();
        ServerPlayer player = event.getPlayer();
        var data = EnvironmentalHazardSavedData.getOrCreate(event.getLevel());

        var zone = data.getZoneByPos(pos);
        if (zone != null) {
            PacketDistributor.sendToPlayer(player, new SPacketRemoveHazardZone(pos));
        }
    }

    @SubscribeEvent
    public static void onTooltipEvent(ItemTooltipEvent event) {
        TooltipsHandler.appendTooltips(event.getItemStack(), event.getFlags(), event.getToolTip(), event.getContext());
    }

    @SubscribeEvent
    public static void onAttributeTooltipEvent(AddAttributeTooltipsEvent event) {
        ItemStack stack = event.getStack();

        stack.addToTooltip(GTDataComponents.BINDING_DATA, event.getContext(),
                event::addTooltipLines, event.getContext().flag());
        stack.addToTooltip(GTDataComponents.COMPUTER_MONITOR_CONFIG, event.getContext(),
                event::addTooltipLines, event.getContext().flag());

        if (stack.has(GTDataComponents.MONITOR_TARGET)) {
            GlobalPosWithRot target = stack.get(GTDataComponents.MONITOR_TARGET);
            BlockPos pos = target.pos();
            event.addTooltipLines(Component.translatable(
                    "gtpm.tooltip.wireless_transmitter_bind",
                    Component.literal("" + pos.getX()).withStyle(ChatFormatting.GOLD),
                    Component.literal("" + pos.getY()).withStyle(ChatFormatting.GOLD),
                    Component.literal("" + pos.getZ()).withStyle(ChatFormatting.GOLD),
                    Component.translatable("gtpm.direction.tooltip." + target.side().getName())
                            .withStyle(ChatFormatting.DARK_PURPLE),
                    Component.translatable(target.dimension().location().toLanguageKey(Level.TRANSLATION_PREFIX))
                            .withStyle(ChatFormatting.DARK_PURPLE)));
        }
        if (!stack.has(GTDataComponents.RESEARCH_ITEM) && stack.has(GTDataComponents.DATA_COPY_POS)) {
            BlockPos pos = stack.get(GTDataComponents.DATA_COPY_POS);
            event.addTooltipLines(Component.translatable("gtpm.tooltip.proxy_bind",
                    Component.literal("" + pos.getX()).withStyle(ChatFormatting.LIGHT_PURPLE),
                    Component.literal("" + pos.getY()).withStyle(ChatFormatting.LIGHT_PURPLE),
                    Component.literal("" + pos.getZ()).withStyle(ChatFormatting.LIGHT_PURPLE)));
        }
        if (stack.has(GTDataComponents.COMPUTER_MONITOR_DATA)) {
            FormatStringList list = stack.getOrDefault(GTDataComponents.COMPUTER_MONITOR_DATA, FormatStringList.EMPTY);
            event.addTooltipLines(Component.translatable("gtpm.tooltip.computer_monitor_data",
                    GTStringUtils.toCompactedComponent(list.lines())));
        }
        if (!stack.has(GTDataComponents.DATA_COPY_POS)) {
            stack.addToTooltip(GTDataComponents.RESEARCH_ITEM, event.getContext(),
                    event::addTooltipLines, event.getContext().flag());
        }
    }

    @SubscribeEvent
    public static void breakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        for (ItemStack stack : player.getArmorSlots()) {
            if (stack.getItem() instanceof ArmorComponentItem componentItem) {
                if (componentItem.getArmorLogic() instanceof IJetpack jetpack && jetpack.removeMiningSpeedPenalty()) {
                    if (!player.onGround() || player.isUnderWater()) event.setNewSpeed(event.getOriginalSpeed() * 5);
                }
            }
        }
    }

    @SubscribeEvent
    public static void playerTickEvent(PlayerTickEvent.Pre event) {
        Player player = event.getEntity();
        if (!player.level().isClientSide) {
            if (player instanceof ServerPlayer serverPlayer &&
                    !MachineInteractions.canUseMenu(serverPlayer, MachineAction.VIEW)) {
                serverPlayer.closeContainer();
            }
            var speedAttrib = player.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speedAttrib == null) return;
            var speedMod = speedAttrib.getModifier(GTAttributeModifierIds.BLOCK_SPEED_BOOST);

            float speedBoost = 0.0f;
            if (player.onGround() && !player.isInWater() && !player.isCrouching()) {
                BlockState state = player.level().getBlockState(player.getOnPos());
                if (state.is(CustomTags.VERY_FAST_WALKABLE_BLOCKS)) {
                    speedBoost = 0.6f; // value that is added to the base MC speed
                } else if (state.is(CustomTags.FAST_WALKABLE_BLOCKS)) {
                    speedBoost = 0.25f; // slower to walk on studs
                } else if (state.is(CustomTags.SLOW_WALKABLE_BLOCKS)) {
                    speedBoost = -0.20f; // slower on frames
                }
            }
            if (speedMod != null) {
                if (speedBoost == speedMod.amount()) {
                    return;
                } else {
                    speedAttrib.removeModifier(speedMod);
                }
            }
            if (speedBoost == 0.0f) {
                return;
            }
            speedAttrib.addOrUpdateTransientModifier(
                    new AttributeModifier(GTAttributeModifierIds.BLOCK_SPEED_BOOST,
                            speedBoost, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }
}
