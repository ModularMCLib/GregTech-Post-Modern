package com.modularmc.gtpm.common.commands;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.cosmetics.CapeRegistry;
import com.modularmc.gtpm.api.data.worldgen.GTOreDefinition;
import com.modularmc.gtpm.api.data.worldgen.ores.GeneratedVeinMetadata;
import com.modularmc.gtpm.api.data.worldgen.ores.OreGenerator;
import com.modularmc.gtpm.api.data.worldgen.ores.OrePlacer;
import com.modularmc.gtpm.api.gui.factory.GTUIEditorMenu;
import com.modularmc.gtpm.api.machine.MachineDefinition;
import com.modularmc.gtpm.api.machine.MultiblockMachineDefinition;
import com.modularmc.gtpm.api.registry.GTRegistries;
import com.modularmc.gtpm.core.mixins.ResourceKeyArgumentAccessor;
import com.modularmc.gtpm.data.pattern.StructureCache;
import com.modularmc.gtpm.data.pattern.StructureDefinitionType;
import com.modularmc.gtpm.data.pattern.StructurePatternRegistry;
import com.modularmc.gtpm.common.team.TeamCommands;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.Trans;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceKeyArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.BulkSectionAccess;
import net.minecraft.world.level.levelgen.structure.templatesystem.AlwaysTrueTest;

import com.google.common.collect.Sets;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.Dynamic2CommandExceptionType;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;

import java.util.*;
import java.util.concurrent.CompletableFuture;

import static net.minecraft.commands.Commands.*;

@TransVariants(keyPrefix = "command.gtpm",
               value = {
                       @Variant(id = "dump_data.success",
                                source = "Dumped %s resources from registry %s to %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "已将注册表%2$s中的%1$s个资源转储到%3$s")),
                       @Variant(id = "cape.failure.does_not_exist",
                                source = "Cape %s does not exist",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "披风%s不存在")),
                       @Variant(id = "cape.give.failed",
                                source = "No new capes were unlocked",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "没有解锁新的披风")),
                       @Variant(id = "cape.give.success.multiple",
                                source = "Unlocked %s capes for %s players",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "为%2$s名玩家解锁了%1$s件披风")),
                       @Variant(id = "cape.give.success.single",
                                source = "Unlocked %s capes for %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "为%2$s解锁了%1$s件披风")),
                       @Variant(id = "cape.take.failed",
                                source = "No capes could be removed",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "没有可以被移除的披风")),
                       @Variant(id = "cape.take.success.multiple",
                                source = "Took %s capes from %s players",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "为%2$s名玩家移除了%1$s件披风")),
                       @Variant(id = "cape.take.success.single",
                                source = "Took %s capes from %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "为%2$s移除了%1$s件披风")),
                       @Variant(id = "cape.use.failed",
                                source = "%s can't use cape %s because they don't have it (or it doesn't exist)!",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "%s无法使用披风%s，因为他没有此披风（或者此披风不存在）！")),
                       @Variant(id = "cape.use.success",
                                source = "%s is now using cape %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "%s已装备披风%s")),
                       @Variant(id = "cape.use.success.none",
                                source = "%s is no longer using a cape",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "%s不再装备披风")),
                       @Variant(id = "place_vein.failure",
                                source = "Failed to place vein %s at position %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "无法放置%s矿脉于%s")),
                       @Variant(id = "place_vein.success",
                                source = "Placed vein %s at position %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "成功放置%s矿脉于%s")),
                       @Variant(id = "ui_editor.open.failed",
                                source = "Failed to open the GT UI editor",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "无法打开 GT 界面编辑器")),
               })
public class GTCommands {

    public static final SuggestionProvider<CommandSourceStack> OWNED_CAPES = (ctx, builder) -> {
        return SharedSuggestionProvider.suggestResource(findOwnedCapesFor(ctx), builder);
    };
    public static final SuggestionProvider<CommandSourceStack> NOT_OWNED_CAPES = (ctx, builder) -> {
        return SharedSuggestionProvider.suggestResource(findNotOwnedCapesFor(ctx), builder);
    };
    public static final SuggestionProvider<CommandSourceStack> STRUCTURE_IDS = (ctx, builder) -> {
        return SharedSuggestionProvider.suggestResource(
                GTRegistries.MACHINES.stream()
                        .filter(MultiblockMachineDefinition.class::isInstance)
                        .map(MachineDefinition::getId),
                builder);
    };
    public static final DynamicCommandExceptionType ERROR_NO_SUCH_CAPE = new DynamicCommandExceptionType(
            id -> Component.translatable("command.gtpm.cape.failure.does_not_exist", id));

    private static final SimpleCommandExceptionType ERROR_GIVE_FAILED = new SimpleCommandExceptionType(
            Component.translatable("command.gtpm.cape.give.failed"));
    private static final SimpleCommandExceptionType ERROR_TAKE_FAILED = new SimpleCommandExceptionType(
            Component.translatable("command.gtpm.cape.take.failed"));
    private static final SimpleCommandExceptionType ERROR_UI_EDITOR_OPEN_FAILED = new SimpleCommandExceptionType(
            Component.translatable("command.gtpm.ui_editor.open.failed"));
    private static final Dynamic2CommandExceptionType ERROR_USE_FAILED = new Dynamic2CommandExceptionType(
            (player, cape) -> Component.translatable("command.gtpm.cape.use.failed", player, cape));

    private static final Dynamic2CommandExceptionType VEIN_PLACE_FAILURE = new Dynamic2CommandExceptionType(
            (id, sourcePos) -> Component.translatable("command.gtpm.place_vein.failure", id, sourcePos));
    private static final DynamicCommandExceptionType ERROR_INVALID_VEIN = new DynamicCommandExceptionType(
            id -> Component.translatableEscape("command.gtpm.place_vein.invalid", id));

    // spotless:off
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext buildContext) {
        var root = literal("gtpm")
                .then(literal("ui_editor")
                        .requires(ctx -> ctx.hasPermission(LEVEL_ADMINS))
                        .executes(context -> {
                            if (!GTUIEditorMenu.open(context.getSource().getPlayerOrException())) {
                                throw ERROR_UI_EDITOR_OPEN_FAILED.create();
                            }
                            return 1;
                        }))
                .then(literal("place_vein")
                        .requires(ctx -> ctx.hasPermission(LEVEL_ADMINS))
                        .then(argument("vein", ResourceKeyArgument.key(GTRegistries.ORE_VEIN_REGISTRY))
                                .executes(context -> {
                                    return GTCommands.placeVein(context, BlockPos.containing(context.getSource().getPosition()));
                                })
                                .then(argument("position", BlockPosArgument.blockPos())
                                        .executes(context -> {
                                            return GTCommands.placeVein(context, BlockPosArgument.getBlockPos(context, "position"));
                                        }))))
                .then(literal("structure_cache")
                        .requires(ctx -> GTPM.isDev() && GTPM.isClientSide() && ctx.hasPermission(LEVEL_ADMINS))
                        .then(literal("reload")
                                .executes(ctx -> reloadStructureCache(ctx.getSource()))
                                .then(literal("binary")
                                        .executes(ctx -> reloadStructureCacheType(ctx.getSource(),
                                                StructureDefinitionType.BINARY_ZSTD))
                                        .then(argument("id", ResourceLocationArgument.id())
                                                .suggests(STRUCTURE_IDS)
                                                .executes(ctx -> reloadStructureCacheEntry(ctx.getSource(),
                                                        StructureDefinitionType.BINARY_ZSTD,
                                                        ResourceLocationArgument.getId(ctx, "id")))))
                                .then(literal("json")
                                        .executes(ctx -> reloadStructureCacheType(ctx.getSource(),
                                                StructureDefinitionType.JSON))
                                        .then(argument("id", ResourceLocationArgument.id())
                                                .suggests(STRUCTURE_IDS)
                                                .executes(ctx -> reloadStructureCacheEntry(ctx.getSource(),
                                                        StructureDefinitionType.JSON,
                                                        ResourceLocationArgument.getId(ctx, "id")))))))
                .then(literal("cape")
                        .then(literal("give")
                                .requires(ctx -> ctx.hasPermission(LEVEL_GAMEMASTERS))
                                .then(argument("targets", EntityArgument.players())
                                        .then(argument("cape", ResourceLocationArgument.id())
                                                .suggests(NOT_OWNED_CAPES)
                                                .executes(ctx -> {
                                                    Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "targets");
                                                    Collection<ResourceLocation> cape = Collections.singleton(ResourceLocationArgument.getId(ctx, "cape"));
                                                    return giveCapes(ctx.getSource(), players, cape);
                                                }))
                                        .then(literal("*")
                                                .executes(ctx -> {
                                                    Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "targets");
                                                    return giveCapes(ctx.getSource(), players, CapeRegistry.ALL_CAPES.keySet());
                                                }))))
                        .then(literal("take")
                                .requires(ctx -> ctx.hasPermission(LEVEL_GAMEMASTERS))
                                .then(argument("targets", EntityArgument.players())
                                        .then(argument("cape", ResourceLocationArgument.id())
                                                .suggests(OWNED_CAPES)
                                                .executes(ctx -> {
                                                    Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "targets");
                                                    Collection<ResourceLocation> cape = Collections.singleton(ResourceLocationArgument.getId(ctx, "cape"));
                                                    return takeCapes(ctx.getSource(), players, cape);
                                                }))
                                        .then(literal("*")
                                                .executes(ctx -> {
                                                    Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "targets");
                                                    return takeCapes(ctx.getSource(), players, CapeRegistry.ALL_CAPES.keySet());
                                                }))))
                        .then(literal("use")
                                .then(argument("target", EntityArgument.player())
                                        .requires(ctx -> ctx.hasPermission(LEVEL_ADMINS))
                                        .then(argument("cape", ResourceLocationArgument.id())
                                                .suggests(OWNED_CAPES)
                                                .executes(ctx -> {
                                                    ServerPlayer player = EntityArgument.getPlayer(ctx, "target");
                                                    ResourceLocation cape = ResourceLocationArgument.getId(ctx, "cape");
                                                    return setActiveCape(ctx.getSource(), player, cape);
                                                }))
                                        .then(literal("none")
                                                .executes(ctx -> {
                                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                                    return setActiveCape(ctx.getSource(), player, null);
                                                })))
                                .then(argument("cape", ResourceLocationArgument.id())
                                        .suggests(OWNED_CAPES)
                                        .executes(ctx -> {
                                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                                            ResourceLocation cape = ResourceLocationArgument.getId(ctx, "cape");
                                            return setActiveCape(ctx.getSource(), player, cape);
                                        }))
                                .then(literal("none")
                                        .executes(ctx -> {
                                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                                            return setActiveCape(ctx.getSource(), player, null);
                                        }))));
        TeamCommands.attach(root);
        dispatcher.register(root);
    }
    // spotless:on

    public static Collection<ServerPlayer> findPlayersFrom(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        // go through all variants of the used player target selectors to find the targeted players
        try {
            return EntityArgument.getPlayers(ctx, "targets");
        } catch (IllegalArgumentException | CommandSyntaxException e) {
            try {
                return EntityArgument.getPlayers(ctx, "target");
            } catch (IllegalArgumentException | CommandSyntaxException ignored) {
                return Collections.singleton(ctx.getSource().getPlayerOrException());
            }
        }
    }

    public static Collection<ResourceLocation> findOwnedCapesFor(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Collection<ServerPlayer> players = findPlayersFrom(ctx);
        if (players.isEmpty()) {
            return CapeRegistry.ALL_CAPES.keySet();
        }

        Set<ResourceLocation> validCapes = new HashSet<>();
        for (ServerPlayer player : players) {
            validCapes.addAll(CapeRegistry.getUnlockedCapes(player.getUUID()));
        }
        return validCapes;
    }

    public static Collection<ResourceLocation> findNotOwnedCapesFor(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Collection<ServerPlayer> players = findPlayersFrom(ctx);
        if (players.isEmpty()) {
            return CapeRegistry.ALL_CAPES.keySet();
        }

        Set<ResourceLocation> allCapes = CapeRegistry.ALL_CAPES.keySet();
        Set<ResourceLocation> validCapes = new HashSet<>();
        for (ServerPlayer player : players) {
            Set<ResourceLocation> unlockedCapes = new HashSet<>(CapeRegistry.getUnlockedCapes(player.getUUID()));
            // find all capes this player *doesn't* have
            validCapes.addAll(Sets.difference(allCapes, unlockedCapes));
        }
        return validCapes;
    }

    public static int giveCapes(CommandSourceStack source,
                                Collection<ServerPlayer> targets, Collection<ResourceLocation> capes)
                                                                                                      throws CommandSyntaxException {
        int successes = 0;

        for (var player : targets) {
            int playerSuccesses = 0;
            for (var cape : capes) {
                if (CapeRegistry.unlockCape(player.getUUID(), cape)) {
                    successes++;
                    playerSuccesses++;
                }
            }
            if (playerSuccesses > 0) {
                player.sendSystemMessage(Component.translatable("gtpm.chat.cape"));
            }
        }

        if (successes == 0) {
            throw ERROR_GIVE_FAILED.create();
        }
        if (targets.size() == 1) {
            source.sendSuccess(() -> Component.translatable(
                    "command.gtpm.cape.give.success.single", capes.size(),
                    targets.iterator().next().getDisplayName()),
                    true);
        } else {
            source.sendSuccess(() -> Component.translatable(
                    "command.gtpm.cape.give.success.multiple", capes.size(), targets.size()),
                    true);
        }
        CapeRegistry.save();
        return successes;
    }

    private static int takeCapes(CommandSourceStack source,
                                 Collection<ServerPlayer> targets, Collection<ResourceLocation> capes)
                                                                                                       throws CommandSyntaxException {
        int successes = 0;

        for (var player : targets) {
            for (var cape : capes) {
                if (CapeRegistry.removeCape(player.getUUID(), cape)) {
                    successes++;
                }
            }
        }

        if (successes == 0) {
            throw ERROR_TAKE_FAILED.create();
        }
        if (targets.size() == 1) {
            source.sendSuccess(() -> Component.translatable(
                    "command.gtpm.cape.take.success.single", capes.size(),
                    targets.iterator().next().getDisplayName()),
                    true);
        } else {
            source.sendSuccess(() -> Component.translatable(
                    "command.gtpm.cape.take.success.multiple", capes.size(), targets.size()),
                    true);
        }
        CapeRegistry.save();
        return successes;
    }

    private static int setActiveCape(CommandSourceStack source, ServerPlayer player, ResourceLocation cape)
                                                                                                            throws CommandSyntaxException {
        if (CapeRegistry.setActiveCape(player.getUUID(), cape)) {
            if (cape != null) {
                source.sendSuccess(() -> Component.translatable(
                        "command.gtpm.cape.use.success", player.getDisplayName(), cape.toString()),
                        true);
            } else {
                source.sendSuccess(() -> Component.translatable(
                        "command.gtpm.cape.use.success.none", player.getDisplayName()),
                        true);
            }
            return 1;
        } else {
            throw ERROR_USE_FAILED.create(player.getDisplayName(), cape);
        }
    }

    private static int placeVein(CommandContext<CommandSourceStack> context,
                                 BlockPos sourcePos) throws CommandSyntaxException {
        Holder.Reference<GTOreDefinition> vein = ResourceKeyArgumentAccessor.callResolveKey(context, "vein",
                GTRegistries.ORE_VEIN_REGISTRY, ERROR_INVALID_VEIN);
        ResourceLocation id = vein.key().location();

        ChunkPos chunkPos = new ChunkPos(sourcePos);
        ServerLevel level = context.getSource().getLevel();

        GeneratedVeinMetadata metadata = new GeneratedVeinMetadata(chunkPos, sourcePos, vein);
        RandomSource random = level.random;

        OrePlacer placer = new OrePlacer();
        OreGenerator generator = placer.getOreGenCache().getOreGenerator();

        try (BulkSectionAccess access = new BulkSectionAccess(level)) {
            var generated = generator.generateOres(new OreGenerator.VeinConfiguration(metadata, random), level,
                    chunkPos);
            if (generated.isEmpty()) {
                throw VEIN_PLACE_FAILURE.create(id.toString(), sourcePos.toString());
            }
            for (ChunkPos pos : generated.get().getGeneratedChunks()) {
                placer.placeVein(pos, random, access, generated.get(), AlwaysTrueTest.INSTANCE);
                level.getChunk(pos.x, pos.z).setUnsaved(true);
            }
            context.getSource().sendSuccess(() -> Component.translatable("command.gtpm.place_vein.success",
                    id.toString(), sourcePos.toString()), true);
        }

        return 1;
    }

    private static int reloadStructureCache(CommandSourceStack source) {
        try {
            int total = StructureCache.reloadAll();
            schedulePatternReload(source, StructurePatternRegistry.reloadAllPatternsAsync());
            source.sendSuccess(() -> Component.literal("Reloaded structure cache: " +
                    StructureCache.getBinaryCacheSize() + " binary, " +
                    StructureCache.getJsonCacheSize() + " json, " +
                    total + " total, refreshing patterns asynchronously"), true);
            return total;
        } catch (Exception e) {
            source.sendFailure(Component.literal("Failed to reload structure cache: " + e.getMessage()));
            return 0;
        }
    }

    private static int reloadStructureCacheType(CommandSourceStack source, StructureDefinitionType type) {
        try {
            int count = StructureCache.reloadType(type);
            schedulePatternReload(source, StructurePatternRegistry.reloadTypePatternsAsync(type));
            source.sendSuccess(() -> Component.literal("Reloaded " + type.getDirectoryName() +
                    " structure cache: " + count + " entries, refreshing patterns asynchronously"), true);
            return count;
        } catch (Exception e) {
            source.sendFailure(Component.literal("Failed to reload " + type.getDirectoryName() +
                    " structure cache: " + e.getMessage()));
            return 0;
        }
    }

    private static int reloadStructureCacheEntry(CommandSourceStack source, StructureDefinitionType type,
                                                 ResourceLocation id) {
        try {
            int count = StructureCache.reloadMachine(type, id);
            schedulePatternReload(source, StructurePatternRegistry.reloadPatternAsync(type, id));
            source.sendSuccess(() -> Component.literal("Reloaded " + type.getDirectoryName() +
                    " structure cache entries for " + id + ": " + count +
                    " entries, refreshing patterns asynchronously"), true);
            return count;
        } catch (Exception e) {
            source.sendFailure(Component.literal("Failed to reload " + type.getDirectoryName() +
                    " structure cache entry " + id + ": " + e.getMessage()));
            return 0;
        }
    }

    private static void schedulePatternReload(CommandSourceStack source, CompletableFuture<Integer> reloadFuture) {
        reloadFuture.whenComplete((patterns, throwable) -> source.getServer().execute(() -> {
            if (throwable != null) {
                source.sendFailure(
                        Component.literal("Failed to refresh structure patterns: " + throwable.getMessage()));
            } else {
                source.sendSuccess(() -> Component.literal("Refreshed " + patterns + " structure patterns"), true);
            }
        }));
    }

    @Trans(key = "gtpm.chat.cape",
           source = "§5Congrats: you just unlocked a new cape! See the Cape Selector terminal app to use it.§r",
           translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                       text = "§5恭喜你：你刚刚解锁了一件新披风！查看终端应用程序“披风选择器”来使用它。§r"))
    private static final class GtpmTranslations {}
}
