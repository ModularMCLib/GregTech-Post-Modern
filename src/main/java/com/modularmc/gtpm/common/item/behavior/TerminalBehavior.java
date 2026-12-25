package com.modularmc.gtpm.common.item.behavior;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.gui.factory.HeldItemUIHelper;
import com.modularmc.gtpm.api.gui.factory.HeldItemUIHolder;
import com.modularmc.gtpm.api.gui.widget.BlockChoiceList;
import com.modularmc.gtpm.api.item.component.IItemUIFactory;
import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.api.machine.MultiblockMachineDefinition;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.multiblock.autobuild.MaterialRequest;
import com.modularmc.gtpm.api.multiblock.autobuild.MaterialSources;
import com.modularmc.gtpm.api.multiblock.autobuild.batch.BatchRequest;
import com.modularmc.gtpm.api.multiblock.autobuild.batch.BuildScope;
import com.modularmc.gtpm.api.multiblock.autobuild.batch.BatchStatus;
import com.modularmc.gtpm.api.multiblock.autobuild.batch.StructureOperation;
import com.modularmc.gtpm.api.multiblock.autobuild.batch.StructureRequest;
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner;
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternAxis;
import com.modularmc.gtpm.api.multiblock.pattern.match.PatternSelections;
import com.modularmc.gtpm.api.multiblock.preview.PreviewVisibility;
import com.modularmc.gtpm.api.multiblock.preview.StructurePreview;
import com.modularmc.gtpm.api.registry.GTRegistries;
import com.modularmc.gtpm.api.sync_system.annotations.ClientFieldChangeListener;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldChangeListener;
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToServer;
import com.modularmc.gtpm.api.sync_system.managed.ItemSyncHolder;
import com.modularmc.gtpm.api.sync_system.managed.SyncItem;
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod;
import com.modularmc.gtpm.api.sync_system.rpc.RPCSender;
import com.modularmc.gtpm.client.gui.ClientMultiblockPreviewElement;
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout;
import com.modularmc.gtpm.client.gui.multiblock.MultiblockOptions;
import com.modularmc.gtpm.client.gui.multiblock.selection.PreviewMenu;
import com.modularmc.gtpm.client.renderer.MultiblockInWorldPreviewRenderer;
import com.modularmc.gtpm.common.machine.owner.MachineOwner;
import com.modularmc.gtpm.config.GTPMConfigHolder;
import com.modularmc.gtpm.data.pattern.StructurePatternRegistry;

import com.modularmc.mmclutils.api.collection.map.enums.Enum2IntMap;
import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.holder.ModularUIContainerScreen;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.math.Size;

import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import it.unimi.dsi.fastutil.objects.Reference2IntMap;
import lombok.Getter;
import lombok.Setter;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

import static com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout.*;
import static com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.*;

@TransVariants(keyPrefix = "gtpm.multiblock.autobuild",
               value = {
                       @Variant(id = "commit_material_failed",
                                source = "Could not commit material for %s.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "无法提交位置 %s 的材料。")),
                       @Variant(id = "count_overflow",
                                source = "Automatic-build material counts exceeded the supported range.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "自动搭建材料数量超出支持范围。")),
                       @Variant(id = "failed",
                                source = "Auto-build failed.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "自动搭建失败。")),
                       @Variant(id = "invalid_repeat",
                                source = "Invalid repeat count: %d.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "无效重复次数：%d。")),
                       @Variant(id = "invalid_target_level",
                                source = "The player and multiblock controller are not in the same server level.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "玩家与多方块主机不在同一个服务端维度。")),
                       @Variant(id = "invalid_tier",
                                source = "Invalid tier %2$d for category %1$s.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "类别 %1$s 的等级 %2$d 无效。")),
                       @Variant(id = "missing_material",
                                source = "Missing material for %s.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "位置 %s 缺少材料。")),
                       @Variant(id = "no_candidate",
                                source = "No placeable candidate for %s.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "位置 %s 没有可放置候选。")),
                       @Variant(id = "pattern_unavailable",
                                source = "Multiblock structure pattern is not available: %s.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "多方块结构样式不可用：%s。")),
                       @Variant(id = "player_inventory_unavailable",
                                source = "The player's inventory is unavailable.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "玩家物品栏不可用。")),
                       @Variant(id = "refund_failed",
                                source = "Committed automatic-build material could not be returned to its source.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "已提交的自动搭建材料无法返还原来源。")),
                       @Variant(id = "status.failed",
                                source = "Failed",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "失败")),
                       @Variant(id = "status.partial_success",
                                source = "Partially successful",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "部分成功")),
                       @Variant(id = "status.success",
                                source = "Successful",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "成功")),
                       @Variant(id = "success",
                                source = "Auto-build completed: placed %d, removed %d, stages %d.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "自动搭建完成：放置 %d，拆除 %d，阶段 %d。")),
                       @Variant(id = "terminal.access_denied",
                                source = "You do not have permission to use this controller.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "你没有权限操作这台主机。")),
                       @Variant(id = "terminal.controller_missing",
                                source = "The bound controller is missing or has been replaced.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "已绑定的主机不存在或已被替换。")),
                       @Variant(id = "terminal.open",
                                source = "Right-click in the air to preview, build or dismantle.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "对空右键打开预览，选择搭建或拆除。")),
                       @Variant(id = "terminal.open_failed",
                                source = "Could not open the terminal interface.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "无法打开终端界面。")),
                       @Variant(id = "terminal.out_of_range",
                                source = "The bound controller is out of reach.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "已绑定的主机超出操作范围。")),
                       @Variant(id = "terminal.unbound",
                                source = "Bind the terminal to a multiblock controller first.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "请先将终端绑定至多方块主机。")),
                       @Variant(id = "terminal.unloaded",
                                source = "The bound controller's chunk is not loaded.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "已绑定主机所在的区块尚未加载。")),
                       @Variant(id = "terminal.wrong_dimension",
                                source = "The bound controller is in another dimension.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "已绑定的主机位于其他维度。")),
                       @Variant(id = "unknown_tier_category",
                                source = "Unknown tier block category: %s.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "未知等级方块类别：%s。")),
                       @Variant(id = "unloaded",
                                source = "Target position is not loaded: %s.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "目标位置未加载：%s。")),
                       @Variant(id = "unsupported_liquid_candidate",
                                source = "Liquid candidate is not supported: %s.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "暂不支持流体候选：%s。")),
                       @Variant(id = "pattern_reloaded_incompatible",
                                source = "The multiblock pattern changed incompatibly. Reopen the terminal.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "多方块结构样式发生了不兼容变更，请重新打开终端。")),
                       @Variant(id = "execution_failed",
                                source = "Automatic building failed; the bound terminal session was closed.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "自动搭建失败，已关闭绑定的终端会话。")),
                       @Variant(id = "execution_result",
                                source = "Auto-build %s: %s placed, %s removed",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "自动搭建%s：放置%s，拆除%s")),
                       @Variant(id = "terminal.bound",
                                source = "Bound to %s at %s.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "已绑定至 %s，坐标：%s。")),
                       @Variant(id = "terminal.build_now",
                                source = "Build now",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "开始搭建")),
                       @Variant(id = "terminal.replace_now",
                                source = "Replace",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "替换搭建")),
                       @Variant(id = "terminal.replace_hint",
                                source = "Fill gaps and replace mismatches. Keep matching blocks and hatches.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "补齐缺格，只替换不符合要求的方块。保留匹配的方块和舱室。")),
                       @Variant(id = "terminal.dismantle",
                                source = "Dismantle",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "执行拆除")),
                       @Variant(id = "terminal.confirm",
                                source = "Confirm",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "确认拆除")),
                       @Variant(id = "terminal.confirm_hint",
                                source = "Click again within three seconds to dismantle the selected structures.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "请在三秒内再次点击，确认拆除所选结构。")),
                       @Variant(id = "terminal.materials",
                                source = "Need %s · Short %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "需 %s · 缺 %s")),
                       @Variant(id = "terminal.targets",
                                source = "Remove %s blocks",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "待拆 %s 个方块")),
                       @Variant(id = "terminal.build_hint",
                                source = "Fill gaps. An occupied, mismatched position blocks construction.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "补齐缺格。遇到已占用且不匹配的位置时，停止搭建。")),
                       @Variant(id = "terminal.demolish_hint",
                                source = "Only remove matching blocks. Skip the controller, air and wildcard positions.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "只拆除符合原结构规则的方块。跳过主机及标为“空气”或“任意”的位置。")),
                       @Variant(id = "terminal.result",
                                source = "%s · P:%s R:%s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "%s · 放置:%s 拆除:%s")),
               })
@NullMarked
public class TerminalBehavior extends ItemSyncHolder implements IItemUIFactory, SyncItem {

    @Getter
    @Setter
    @SaveField
    private BlockPos position = BlockPos.ZERO;
    @Getter
    @Setter
    @SaveField
    private ResourceLocation dimension = Level.OVERWORLD.location();
    @Getter
    @Setter
    @SaveField
    private @Nullable ResourceLocation definitionId;
    @Getter
    @SaveField
    @SyncBoth
    private boolean replaceMode;
    @SyncBoth
    private final ObjectSet<String> retained = new ObjectLinkedOpenHashSet<>();
    @SyncBoth
    private final ObjectSet<BlockPos> area = new ObjectLinkedOpenHashSet<>();
    @Getter
    @SaveField
    @SyncBoth
    private boolean noHatchMode = true;
    @SaveField
    @SyncBoth
    private boolean flipMode;
    @SaveField
    @SyncBoth
    private StructureOperation mode = StructureOperation.BUILD;
    @SaveField
    @SyncBoth
    private final Object2ObjectMap<String, ResourceLocation> tierChoices = new Object2ObjectLinkedOpenHashMap<>();
    @SaveField
    @SyncBoth
    private final Reference2IntMap<PatternAxis> dimensions = new Enum2IntMap<>(PatternAxis.class);
    @SaveField
    @SyncBoth
    private final Object2ObjectMap<String, String> choices = new Object2ObjectLinkedOpenHashMap<>();
    @SaveField
    @SyncBoth
    private final ObjectSet<String> selectedStructures = new ObjectLinkedOpenHashSet<>(
            ObjectList.of(MultiblockControllerMachine.DEFAULT_STRUCTURE));
    @Getter
    @SyncToClient
    private final Object2ObjectMap<String, StructureRequest> structures = new Object2ObjectLinkedOpenHashMap<>();
    @Getter
    @SyncToClient
    private final ObjectSet<String> included = new ObjectLinkedOpenHashSet<>();
    @Getter
    @SyncToClient
    private @Nullable StructurePreview preview;
    @Getter
    @SyncToClient
    private @Nullable BatchStatus status;
    @SyncToClient
    private @Nullable Component firstProblem;
    @Getter
    @SyncToClient
    private int placed;
    @Getter
    @SyncToClient
    private int removed;
    // A changed selection may resolve to the same preview, in which case field sync omits its payload.
    @SyncToServer
    private int settingsRevision;
    @SyncToClient
    private int acceptedRevision;
    private boolean refreshUI;
    private @Nullable MultiblockControllerMachine openedController;
    private @Nullable ServerPlayer openedPlayer;
    private ObjectList<MaterialRequest.Result> boundSources = ObjectList.of();
    private long patternGeneration;

    /** The registered component creates independent annotated state for each opened stack. */
    public TerminalBehavior() {
        this(ItemStack.EMPTY, RegistryAccess.EMPTY);
    }

    public TerminalBehavior(ItemStack stack, RegistryAccess registries) {
        super(stack, registries);
    }

    @ClientFieldChangeListener(fieldName = { "replaceMode", "noHatchMode", "structures", "included",
            "preview", "acceptedRevision",
            "status", "firstProblem", "placed", "removed" })
    public void onTerminalChanged() {
        refreshUI = true;
    }

    @ServerFieldChangeListener(fieldName = "settingsRevision")
    private void acknowledgeSettings() {
        acceptedRevision = settingsRevision;
    }

    @ServerFieldChangeListener(fieldName = { "flipMode", "mode", "tierChoices", "dimensions", "choices",
            "selectedStructures" })
    public void onSelectionChanged() {
        status = null;
        firstProblem = null;
        initialize(openedController.getDefinition());
        refresh();
    }

    @RPCMethod
    public void execute(RPCSender sender, long fingerprint) {
        var player = sender.asPlayer();
        if (fingerprint != Long.parseUnsignedLong(preview.fingerprint(), 16)) return;
        try {
            var result = openedController.autoBuildBatch(player, createRequest(boundSources), fingerprint);
            status = result.status();
            placed = result.placed();
            removed = result.removed();
            firstProblem = null;
            for (var structure : result.structures()) {
                if (!structure.problems().isEmpty()) {
                    firstProblem = structure.problems().getFirst().message();
                    break;
                }
            }
            player.displayClientMessage(Component.translatable("gtpm.multiblock.autobuild.execution_result",
                    Component
                            .translatable("gtpm.multiblock.autobuild.status." + status.name().toLowerCase(Locale.ROOT)),
                    placed, removed), true);
            refresh();
        } catch (RuntimeException exception) {
            GTPM.LOGGER.error("Terminal execution failed for {}", definitionId, exception);
            player.displayClientMessage(Component.translatable("gtpm.multiblock.autobuild.execution_failed"), true);
            player.closeContainer();
        }
    }

    private void initialize(MultiblockMachineDefinition definition) {
        structures.clear();
        included.clear();
        var planner = new BatchPlanner();
        for (String name : definition.getStructureOrder()) {
            var request = planner.defaultStructureOptions(definition, name);
            var pattern = definition.getPattern(name);
            for (var choice : pattern.getChoiceDescriptors()) {
                String branch = choices.get(choice.id());
                if (choice.alternatives().contains(branch)) request = request.withChoice(choice.path(), branch);
            }
            var restored = PatternSelections.of(request.choices());
            for (var entry : choices.object2ObjectEntrySet())
                restored = restored.with(entry.getKey(), entry.getValue());
            request = BatchPlanner.normalizeChoices(pattern, new StructureRequest(name, request.repetitions(),
                    request.tierChoices(), request.flipMode(), request.mode(), restored));
            int[] repetitions = request.repetitions().toIntArray();
            var axes = pattern.getSourceDefinition().getAxes();
            for (var repeat : pattern.getRepeatDescriptors()) {
                if (repeat.minimum() == repeat.maximum()) continue;
                var axis = PatternAxis.of(switch (repeat.axis()) {
                    case DEPTH -> axes.getDepth();
                    case HEIGHT -> axes.getHeight();
                    case WIDTH -> axes.getWidth();
                });
                if (dimensions.containsKey(axis)) {
                    repetitions = pattern.resizeLayout(repetitions, request.choices(), repeat.index(),
                            dimensions.getInt(axis));
                }
            }
            var tiers = new Object2ObjectLinkedOpenHashMap<>(request.tierChoices());
            tiers.putAll(tierChoices);
            request = new StructureRequest(name, new IntArrayList(repetitions), tiers,
                    definition.isAllowFlip() && flipMode, mode, request.choices());
            structures.put(name, normalize(definition, request));
            if (selectedStructures.contains(name)) included.add(name);
        }
        choices.keySet().removeIf(key -> (key.startsWith("$") || key.startsWith("@measure:")) &&
                structures.values().stream().noneMatch(request -> request.choices().containsKey(key)));
        for (var request : structures.values()) {
            for (var entry : request.choices().object2ObjectEntrySet()) {
                if (!entry.getValue().equals(choices.get(entry.getKey())))
                    choices.put(entry.getKey(), entry.getValue());
            }
        }
        if (included.isEmpty()) included.add(MultiblockControllerMachine.DEFAULT_STRUCTURE);
        for (String name : new ObjectArrayList<>(included)) includeDependencies(definition, name);
        patternGeneration = StructurePatternRegistry.generation();
    }

    private StructureRequest normalize(MultiblockMachineDefinition definition, StructureRequest request) {
        request = BatchPlanner.normalizeChoices(definition.getPattern(request.structureName()), request);
        var domains = new BatchPlanner().activeTierChoiceOptions(definition, request);
        var tiers = new Object2ObjectLinkedOpenHashMap<String, ResourceLocation>();
        for (var entry : domains.object2ObjectEntrySet()) {
            ResourceLocation current = request.tierChoices().get(entry.getKey());
            tiers.put(entry.getKey(), entry.getValue().contains(current) ? current : entry.getValue().getFirst());
        }
        return new StructureRequest(request.structureName(), request.repetitions(), tiers,
                request.flipMode(), request.mode(), request.choices());
    }

    private void includeDependencies(MultiblockMachineDefinition definition, String name) {
        if (structures.get(name).mode() != StructureOperation.BUILD) return;
        for (String dependency : definition.getRequiredStructures(name)) {
            included.add(dependency);
            structures.put(dependency, structures.get(dependency).withMode(StructureOperation.BUILD));
        }
    }

    private BatchRequest createRequest(ObjectList<MaterialRequest.Result> sources) {
        var definition = openedController.getDefinition();
        return new BatchRequest(definition.getStructureOrder().stream().filter(included::contains)
                .map(structures::get).collect(ObjectArrayList.toList()),
                new BuildScope(replaceMode, retained, area), noHatchMode, sources);
    }

    @ServerFieldChangeListener(fieldName = { "replaceMode", "noHatchMode", "retained", "area" })
    public void onBuildOptionsChanged() {
        status = null;
        firstProblem = null;
        refresh();
    }

    public void refresh() {
        var definition = openedController.getDefinition();
        if (patternGeneration != StructurePatternRegistry.generation()) initialize(definition);
        boundSources = MaterialSources.request(openedPlayer, new MaterialRequest(ObjectList.of(), getStack(), null));
        preview = StructurePreview.bound(definition.getId(),
                new BatchPlanner().resolveBatch(openedController, openedPlayer, createRequest(boundSources)));
    }

    @Override
    public TerminalBehavior createSyncHolder(ItemStack stack, RegistryAccess registries) {
        return new TerminalBehavior(stack, registries);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack itemStack, UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        BlockPos blockPos = context.getClickedPos();
        if (MetaMachine.getMachine(level, blockPos) instanceof MultiblockControllerMachine controller) {
            if (player instanceof ServerPlayer serverPlayer &&
                    !bind(controller, serverPlayer, context.getHand(), itemStack)) {
                return InteractionResult.FAIL;
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(ItemStack item, Level level, Player player,
                                                  InteractionHand usedHand) {
        if (player instanceof ServerPlayer serverPlayer &&
                !openBound(serverPlayer, usedHand, item)) {
            return InteractionResultHolder.fail(item);
        }
        return InteractionResultHolder.sidedSuccess(item, level.isClientSide);
    }

    @Override
    public boolean canCreateUI(HeldItemUIHolder holder, Player player) {
        return definitionId != null &&
                GTRegistries.MACHINES.get(definitionId) instanceof MultiblockMachineDefinition &&
                isUIStillValid(holder, player);
    }

    @Override
    public boolean isUIStillValid(HeldItemUIHolder holder, Player player) {
        if (definitionId == null || !ItemStack.isSameItem(holder.getHeld(), holder.getOpenedStack()) ||
                !dimension.equals(player.level().dimension().location())) {
            return false;
        }
        if (player.level().isClientSide) return true;
        if (!player.level().isLoaded(position)) return false;
        MultiblockControllerMachine controller = boundController(player);
        return controller != null && (openedController == null || openedController == controller) &&
                holder.getHeld() == getStack() &&
                canAccess(controller, player, holder.getHand(), holder.getHeld());
    }

    @Override
    public UI createUI(HeldItemUIHolder holder, Player player) {
        var definition = (MultiblockMachineDefinition) GTRegistries.MACHINES.get(definitionId);
        initialize(definition);
        if (player instanceof ServerPlayer serverPlayer) {
            openedController = boundController(player);
            openedPlayer = serverPlayer;
            refresh();
            var root = new UIElement() {

                private int refreshTicks;

                @Override
                public void serverTick() {
                    super.serverTick();
                    if (++refreshTicks < 20) return;
                    refreshTicks = 0;
                    try {
                        refresh();
                    } catch (RuntimeException exception) {
                        GTPM.LOGGER.error("Closed terminal after refresh failed for {}", definition.getId(),
                                exception);
                        player.closeContainer();
                    }
                }

                @Override
                protected void onRemoved() {
                    openedController = null;
                    openedPlayer = null;
                    super.onRemoved();
                }
            };
            UITemplate.setBounds(root, 0, 0, WIDTH, HEIGHT);
            return UI.of(root);
        }

        class Page extends UIElement {

            private final UIElement main = new UIElement();
            private final ClientMultiblockPreviewElement preview;
            private final BlockChoiceList blocks;
            private final MultiblockOptions options = new MultiblockOptions();
            private boolean optionsOpen;
            private final Reference2IntMap<PatternAxis> pendingDimensions = new Enum2IntMap<>(PatternAxis.class);
            private final GTButtonElement parameters = action(0, 0, 44, text("parameters"), this::toggleOptions);
            private final GTButtonElement build = action(0, 0, 42, text("mode.build"),
                    () -> setMode(StructureOperation.BUILD));
            private final GTButtonElement demolish = action(0, 0, 42, text("mode.demolish"),
                    () -> setMode(StructureOperation.DEMOLISH));
            private final GTButtonElement execute;
            private boolean required;
            private final GTButtonElement fullscreen;
            private final GTButtonElement edit;
            private final GTLabelElement title;
            private final GTLabelElement result = label(0, 0, 104, Component.empty())
                    .setFontSize(8).setTextAlignHorizontal(Horizontal.CENTER);
            private final GTButtonElement visibility;
            private @Nullable StructurePreview displayedPreview;
            private boolean expanded;
            private boolean worldVisible;
            private int confirmTicks;
            private Component summary = Component.empty();
            private int dimensionTicks;
            private int selectedStructure;
            private MultiblockLayout layout = MultiblockLayout.COMPACT;

            Page() {
                var empty = new StructurePreview(definition.getId(), "awaiting-server", false,
                        ObjectList.of(), ObjectList.of(), ObjectList.of());

                UITemplate.setBounds(this, 0, 0, WIDTH, HEIGHT);
                setOverflowVisible(true);
                main.getStyle().backgroundTexture(GuiTextures.BACKGROUND);
                main.setOverflowVisible(false);
                addChild(main);
                title = label(6, 6, 244, definition.getBlock().getName());
                title.getStyle().tooltips(Component.literal(dimension + " @ " + position.toShortString()));
                preview = new ClientMultiblockPreviewElement(180, 176, new PreviewVisibility(empty), true);
                visibility = action(0, 0, 40, text("hidden"), this::toggleProjection);
                visibility.getStyle().tooltips(text("world_preview")).zIndex(1);
                visibility.setDisplay(definition.isRenderWorldPreview());
                execute = action(0, 0, layout.sidebar(), Component.empty(), this::executeBatch);
                edit = button(0, 0, 60, text("edit"));
                blocks = new BlockChoiceList(preview, edit, (group, id) -> change(() -> tierChoices.put(group, id)));
                preview.setActions(menu -> {
                    if (TerminalBehavior.this.preview == null) return;
                    blocks.actions(menu);
                    menu.more(text("title"), this::settings);
                });
                options.setDisplay(false);
                fullscreen = button(0, 0, 40, text("fullscreen"));
                fullscreen.getStyle().tooltips(text("fullscreen"));
                fullscreen.setOnClick(event -> {
                    expanded = !expanded;
                    fullscreen.setText(text(expanded ? "compact" : "fullscreen"));
                    fullscreen.getStyle().tooltips(text(expanded ? "compact" : "fullscreen"));
                    var ui = getModularUI();
                    ui.init(ui.getScreenWidth(), ui.getScreenHeight());
                    ((ModularUIContainerScreen) ui.getScreen()).init();
                    event.stopPropagation();
                });
                main.addChildren(title, preview, options, result, build, demolish, visibility, execute, edit,
                        parameters, fullscreen);
                parameters.getStyle().zIndex(1);
                title.getStyle().zIndex(1);
                options.getStyle().zIndex(1);
                result.getStyle().zIndex(1);
                execute.getStyle().zIndex(1);
                edit.getStyle().zIndex(1);
                fullscreen.getStyle().zIndex(1);
                rebuildOptions();
                updateDisplay();
            }

            private Size resize(Size screen) {
                layout = MultiblockLayout.fit(screen, expanded);
                layout.placePage(main, preview, optionsOpen, STEP);
                rebuildOptions();
                return Size.of(layout.width(), layout.height());
            }

            private String structureName() {
                return definition.getStructureOrder().get(selectedStructure);
            }

            private void toggleOptions() {
                optionsOpen = !optionsOpen;
                options.setDisplay(optionsOpen);
                parameterButton(parameters, optionsOpen);
                layout.placePreview(preview, optionsOpen, STEP);
            }

            private void setMode(StructureOperation target) {
                if (!required && mode != target) change(() -> mode = target);
            }

            private void toggleProjection() {
                if (displayedPreview != null && settingsSettled())
                    MultiblockInWorldPreviewRenderer.togglePreview(position, displayedPreview, structureName(),
                            GTPMConfigHolder.INSTANCE.client.inWorldPreviewDuration * 20);
            }

            private void toggleReplacement() {
                replaceMode = !replaceMode;
                settingsChanged();
            }

            private void toggleCasings() {
                noHatchMode = !noHatchMode;
                settingsChanged();
            }

            private void flip() {
                change(() -> flipMode = !flipMode);
            }

            private void settings(PreviewMenu menu) {
                menu.item(text(optionsOpen ? "collapse" : "parameters"), this::toggleOptions);
                if (mode == StructureOperation.BUILD) {
                    menu.toggle(text("replace"), replaceMode, this::toggleReplacement);
                    menu.toggle(text("casings"), noHatchMode, this::toggleCasings);
                }
                if (definition.isAllowFlip()) menu.toggle(text("flip_name"), flipMode, this::flip);
                if (definition.isRenderWorldPreview() && settingsSettled())
                    menu.item(text(worldVisible ? "visible" : "hidden"), this::toggleProjection);
                if (definition.getStructureOrder().size() > 1) {
                    int index = 0;
                    for (var name : definition.getStructureOrder()) {
                        int delta = index++ - selectedStructure;
                        menu.item(displayName(name), null, delta == 0, () -> {
                            switchStructure(delta);
                            if (!optionsOpen) toggleOptions();
                        });
                    }
                }
            }

            private void rebuildOptions() {
                options.begin(layout.sidebar());
                String name = structureName();
                var structure = structures.get(name);
                required = included.stream()
                        .anyMatch(entry -> structures.get(entry).mode() == StructureOperation.BUILD &&
                                definition.getRequiredStructures(entry).contains(name));
                if (definition.getStructureOrder().size() > 1) {
                    options.step(displayName(name), () -> switchStructure(-1), () -> switchStructure(1), true, true);
                    boolean locked = required || included.contains(name) && included.size() == 1;
                    if (locked) {
                        options.caption(text("required"));
                    } else {
                        options.row(text(included.contains(name) ? "selected" : "unselected"), () -> change(() -> {
                            if (!selectedStructures.remove(name)) selectedStructures.add(name);
                        }));
                    }
                }
                if (mode == StructureOperation.BUILD) {
                    options.toggle(text("replace"), replaceMode, this::toggleReplacement)
                            .getStyle().tooltips(terminal("replace_hint"));
                    options.casings(noHatchMode, this::toggleCasings);
                }
                if (definition.isAllowFlip()) options.toggle(text("flip_name"), structure.flipMode(), this::flip);
                options.parameters(definition.getPattern(name), structure.repetitions().toIntArray(),
                        structure.choices(), pendingDimensions,
                        (dimension, value) -> pendingDimensions.put(dimension.axis(), value),
                        (key, value) -> change(() -> choices.put(key, value)), () -> {
                            confirmTicks = 0;
                            dimensionTicks = 5;
                            updateAction();
                            updateInteractivity();
                        });
                arrangeFooter(name);
                var tiers = structure.mode() == StructureOperation.BUILD ?
                        new BatchPlanner().activeTierChoiceOptions(definition, structure) :
                        Object2ObjectMaps.<String, ObjectList<ResourceLocation>>emptyMap();
                options.finish(layout.sideX(), layout.top(), layout.contentHeight() - STEP);
                blocks.configure(tiers, structure.tierChoices());
                layout.placeHeader(title, edit, parameters, fullscreen, false, optionsOpen, !tiers.isEmpty());
                updateInteractivity();
            }

            private void arrangeFooter(String name) {
                var row = layout.terminalRow(definition.isRenderWorldPreview());
                UITemplate.setBounds(build, layout.inset(), row.top(), row.modeWidth(), ROW);
                UITemplate.setBounds(demolish, layout.inset() + row.modeWidth() + GAP, row.top(), row.modeWidth(), ROW);
                selected(build, mode == StructureOperation.BUILD);
                selected(demolish, mode == StructureOperation.DEMOLISH);
                UITemplate.setBounds(execute, row.executeX(), row.top(), layout.right() - row.executeX(), ROW);
                if (definition.isRenderWorldPreview()) {
                    worldVisible = MultiblockInWorldPreviewRenderer.isPreviewVisible(position, name);
                    visibility.setText(text(worldVisible ? "visible" : "hidden"));
                    UITemplate.setBounds(visibility, row.projectionX(), row.top(), 40, ROW);
                }
                UITemplate.setBounds(result, row.summaryX(), row.top() + 3, row.summaryWidth(), 10);
                int normal = ink();
                int warning = danger();
                result.textStyle(
                        style -> style.textColor(firstProblem == null ? normal : warning).textShadow(false));
                updateAction();
            }

            private void executeBatch() {
                if (displayedPreview == null || !settingsSettled()) return;
                if (mode == StructureOperation.DEMOLISH && confirmTicks == 0) {
                    confirmTicks = 60;
                    updateAction();
                    return;
                }
                confirmTicks = 0;
                updateAction();
                rpcToServer("execute", Long.parseUnsignedLong(displayedPreview.fingerprint(), 16));
            }

            private void updateAction() {
                boolean build = mode == StructureOperation.BUILD;
                boolean confirm = confirmTicks > 0;
                if (build) {
                    execute.setText(terminal(replaceMode ? "replace_now" : "build_now"));
                    var hint = terminal(replaceMode ? "replace_hint" : "build_hint");
                    if (noHatchMode) execute.getStyle().tooltips(hint, text("casings_hint"));
                    else execute.getStyle().tooltips(hint);
                } else {
                    execute.setText(terminal(confirm ? "confirm" : "dismantle"));
                    execute.getStyle().tooltips(terminal(confirm ? "confirm_hint" : "demolish_hint"));
                }
                primary(execute, !build);
            }

            private Component terminal(String key, Object... values) {
                return Component.translatable("gtpm.multiblock.autobuild.terminal." + key, values);
            }

            private Component describe(StructurePreview plan) {
                if (mode == StructureOperation.DEMOLISH) {
                    int count = 0;
                    for (var cell : plan.cells()) {
                        if (cell.demolitionTarget()) count++;
                    }
                    return terminal("targets", count);
                }
                long total = 0;
                long missing = 0;
                for (var material : plan.materials()) {
                    total += material.required();
                    missing += material.missing();
                }
                return terminal("materials", total, missing);
            }

            private void switchStructure(int delta) {
                confirmTicks = 0;
                selectedStructure = Math.floorMod(selectedStructure + delta, definition.getStructureOrder().size());
                options.verticalScroller.setNormalizedValue(0);
                rebuildOptions();
            }

            private void change(Runnable update) {
                confirmTicks = 0;
                update.run();
                initialize(definition);
                settingsChanged();
            }

            private void settingsChanged() {
                settingsRevision++;
                rebuildOptions();
            }

            private void updateDisplay() {
                if (dimensionTicks == 0 && TerminalBehavior.this.preview != null &&
                        TerminalBehavior.this.preview != displayedPreview) {
                    if (confirmTicks > 0 && (displayedPreview == null ||
                            !displayedPreview.fingerprint().equals(TerminalBehavior.this.preview.fingerprint()))) {
                        confirmTicks = 0;
                        updateAction();
                    }
                    displayedPreview = TerminalBehavior.this.preview;
                    summary = describe(displayedPreview);
                    preview.setPreview(displayedPreview);
                    MultiblockInWorldPreviewRenderer.updatePreview(position, displayedPreview,
                            GTPMConfigHolder.INSTANCE.client.inWorldPreviewDuration * 20);
                }
                var feedback = status == null ? summary :
                        terminal("result",
                                Component.translatable("gtpm.multiblock.autobuild.status." +
                                        status.name().toLowerCase(Locale.ROOT)),
                                placed, removed);
                result.setValue(feedback);
                if (firstProblem == null) result.getStyle().tooltips(feedback);
                else if (mode == StructureOperation.BUILD && noHatchMode)
                    result.getStyle().tooltips(feedback, firstProblem, text("casings_hint"));
                else result.getStyle().tooltips(feedback, firstProblem);
                updateInteractivity();
            }

            private boolean settingsSettled() {
                return displayedPreview == TerminalBehavior.this.preview &&
                        dimensionTicks == 0 && acceptedRevision == settingsRevision;
            }

            private void updateInteractivity() {
                boolean ready = TerminalBehavior.this.preview != null;
                options.interactive(ready);
                edit.setActive(ready);
                build.setActive(ready && !required && mode != StructureOperation.BUILD);
                demolish.setActive(ready && !required && mode != StructureOperation.DEMOLISH);
                boolean settled = ready && settingsSettled();
                execute.setActive(settled);
                visibility.setActive(settled);
            }

            @Override
            public void screenTick() {
                super.screenTick();
                if (confirmTicks > 0 && --confirmTicks == 0) updateAction();
                if (dimensionTicks > 0 && !options.hasError() &&
                        --dimensionTicks == 0) {
                    if (!pendingDimensions.isEmpty()) {
                        dimensions.putAll(pendingDimensions);
                        pendingDimensions.clear();
                        settingsRevision++;
                        initialize(definition);
                        refreshUI = true;
                    }
                    updateInteractivity();
                }
                if (refreshUI) {
                    if (dimensionTicks == 0 && !options.editing()) {
                        refreshUI = false;
                        rebuildOptions();
                    }
                    updateDisplay();
                }
                if (definition.isRenderWorldPreview()) {
                    boolean visible = MultiblockInWorldPreviewRenderer.isPreviewVisible(position,
                            structureName());
                    if (worldVisible != visible) {
                        worldVisible = visible;
                        visibility.setText(text(visible ? "visible" : "hidden"));
                    }
                }
            }
        }

        var root = new Page();
        return UI.of(root, root::resize);
    }

    private static boolean bind(MultiblockControllerMachine controller, ServerPlayer player, InteractionHand hand,
                                ItemStack terminal) {
        if (!canAccess(controller, player, hand, terminal)) return reject(player, "access_denied");
        TerminalBehavior data = (TerminalBehavior) ItemSyncHolder.create(terminal, player.registryAccess());
        data.position = controller.getBlockPos().immutable();
        data.dimension = player.level().dimension().location();
        data.definitionId = controller.getDefinition().getId();
        data.saveToStack();
        player.displayClientMessage(Component.translatable("gtpm.multiblock.autobuild.terminal.bound",
                controller.getDefinition().getBlock().getName(), controller.getBlockPos().toShortString()), true);
        return true;
    }

    private static boolean openBound(ServerPlayer player, InteractionHand hand, ItemStack terminal) {
        TerminalBehavior data = (TerminalBehavior) ItemSyncHolder.create(terminal, player.registryAccess());
        if (data.definitionId == null) return reject(player, "unbound");
        if (!data.dimension.equals(player.level().dimension().location())) return reject(player, "wrong_dimension");
        if (!player.level().isLoaded(data.position)) return reject(player, "unloaded");
        MultiblockControllerMachine controller = data.boundController(player);
        if (controller == null) return reject(player, "controller_missing");
        if (player.distanceToSqr(Vec3.atCenterOf(data.position)) > 64) return reject(player, "out_of_range");
        if (!canAccess(controller, player, hand, terminal)) return reject(player, "access_denied");
        try {
            return HeldItemUIHelper.open(player, hand) || reject(player, "open_failed");
        } catch (RuntimeException exception) {
            GTPM.LOGGER.error("Failed to open terminal bound to {} at {} for {}", data.definitionId,
                    data.position, player.getGameProfile().getName(), exception);
            return reject(player, "open_failed");
        }
    }

    private @Nullable MultiblockControllerMachine boundController(Player player) {
        return MetaMachine.getMachine(player.level(),
                position) instanceof MultiblockControllerMachine controller &&
                definitionId.equals(controller.getDefinition().getId()) ? controller : null;
    }

    private static boolean canAccess(MultiblockControllerMachine controller, Player player,
                                     InteractionHand hand, ItemStack terminal) {
        return !player.isSpectator() && player.getItemInHand(hand) == terminal &&
                controller.getLevel() == player.level() &&
                player.distanceToSqr(Vec3.atCenterOf(controller.getBlockPos())) <= 64 &&
                player.level().mayInteract(player, controller.getBlockPos()) &&
                MachineOwner.canOpenOwnerMachine(player, controller) &&
                MachineOwner.canBreakOwnerMachine(player, controller);
    }

    private static boolean reject(ServerPlayer player, String reason) {
        player.displayClientMessage(Component.translatable("gtpm.multiblock.autobuild.terminal." + reason), true);
        return false;
    }
}
