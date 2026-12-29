package com.modularmc.gtpm.common.machine.multiblock.electric;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.capability.GTCapabilityHelper;
import com.modularmc.gtpm.api.capability.IMonitorComponent;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.factory.DynamicItemSlotMachineUIHolder;
import com.modularmc.gtpm.api.gui.factory.DynamicItemSlotMachineUIProvider;
import com.modularmc.gtpm.api.gui.factory.MachineUIHolder;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;
import com.modularmc.gtpm.api.gui.texture.IGuiTexture;
import com.modularmc.gtpm.api.item.IComponentItem;
import com.modularmc.gtpm.api.item.component.IItemComponent;
import com.modularmc.gtpm.api.item.component.IMonitorModuleItem;
import com.modularmc.gtpm.api.machine.feature.IDataInfoProvider;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockDisplayText;
import com.modularmc.gtpm.api.machine.multiblock.PartAbility;
import com.modularmc.gtpm.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.modularmc.gtpm.api.misc.EnergyContainerList;
import com.modularmc.gtpm.api.multiblock.*;
import com.modularmc.gtpm.api.multiblock.pattern.dsl.PatternBuilder;
import com.modularmc.gtpm.api.multiblock.pattern.match.MultiBlockPattern;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode;
import com.modularmc.gtpm.api.multiblock.structurepredicate.PatternPredicate;
import com.modularmc.gtpm.api.multiblock.util.RelativeDirection;
import com.modularmc.gtpm.api.sync_system.FieldCodecs;
import com.modularmc.gtpm.api.sync_system.annotations.RerenderOnChanged;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod;
import com.modularmc.gtpm.api.sync_system.rpc.RPCSender;
import com.modularmc.gtpm.api.team.MachineAction;
import com.modularmc.gtpm.common.data.GTBlocks;
import com.modularmc.gtpm.common.data.GTDataComponents;
import com.modularmc.gtpm.common.data.GTMachines;
import com.modularmc.gtpm.common.item.behavior.PortableScannerBehavior;
import com.modularmc.gtpm.common.item.datacomponents.TextLineList;
import com.modularmc.gtpm.common.item.modules.ImageModuleBehaviour;
import com.modularmc.gtpm.common.item.modules.TextModuleBehaviour;
import com.modularmc.gtpm.common.machine.multiblock.electric.monitor.CentralMonitorGroupTargetState;
import com.modularmc.gtpm.common.machine.multiblock.electric.monitor.MonitorGroup;
import com.modularmc.gtpm.common.network.packets.SCPacketMonitorGroupDataChange;
import com.modularmc.gtpm.common.team.machine.MachineInteractions;
import com.modularmc.gtpm.common.team.machine.MonitorViews;
import com.modularmc.gtpm.data.pattern.StructurePatternKey;
import com.modularmc.gtpm.data.pattern.StructurePatternResolver;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UI;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import lombok.Getter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.List;
import java.util.stream.Stream;

import javax.annotation.ParametersAreNonnullByDefault;

@TransVariants(keyPrefix = "gtpm",
               value = {
                       @Variant(id = "central_monitor.size",
                                source = "Size: (%d+1+%d)x(%d+1+%d)",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "尺寸：（%d+1+%d）x（%d+1+%d）")),
                       @Variant(id = "gui.central_monitor.group_default_name",
                                source = "Group #%d",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "组#%d")),
                       @Variant(id = "multiblock.central_monitor.low_power",
                                source = "Low Power",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "供能不足")),
                       @Variant(id = "multiblock.central_monitor.height",
                                source = "Screen Height:",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "屏幕高度：%d")),
                       @Variant(id = "multiblock.central_monitor.width",
                                source = "Screen Width: %d",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "屏幕宽度：%d")),
                       @Variant(id = "multiblock.central_monitor.height_modify",
                                source = "Modify Height: %d",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "调整高度：%d")),
               })
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class CentralMonitorMachine extends WorkableElectricMultiblockMachine
                                   implements IMonitorComponent, IDataInfoProvider,
                                   DynamicItemSlotMachineUIProvider {

    static {
        FieldCodecs.registerFactory(MonitorGroup.class, MonitorGroup::new);
    }

    private static final String MONITOR_GROUPS_SYNC_FIELD = "monitorGroups";
    private static final String MONITOR_GROUP_MEMBERSHIP_REVISION_SYNC_FIELD = "monitorGroupMembershipRevision";

    @SaveField
    @SyncToClient
    @Getter
    private int leftDist = 0, rightDist = 0, upDist = 0, downDist = 0;
    @SaveField
    @SyncToClient
    @Getter
    @RerenderOnChanged
    private List<MonitorGroup> monitorGroups = new ObjectArrayList<>();
    @SaveField
    @SyncToClient
    private UUID centralMonitorActionIncarnation = UUID.randomUUID();
    @SaveField
    @SyncToClient
    private long monitorGroupMembershipRevision;

    @Getter
    private final MonitorViews monitorViews = new MonitorViews(this);

    private @Nullable MultiblockState patternFindingState;

    private static @Nullable PatternPredicate MULTI_PREDICATE = null;

    public CentralMonitorMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    public static PatternPredicate getMultiPredicate() {
        if (MULTI_PREDICATE == null) {
            MULTI_PREDICATE = PatternPredicate.abilities(PartAbility.INPUT_ENERGY)
                    .setMinGlobalLimited(1).setMaxGlobalLimited(2).setPreviewCount(1)
                    .or(PatternPredicate.abilities(PartAbility.DATA_ACCESS).setPreviewCount(1)
                            .or(PatternPredicate.machines(GTMachines.BATTERY_BUFFER_4).setPreviewCount(0))
                            .or(PatternPredicate.machines(GTMachines.BATTERY_BUFFER_16).setPreviewCount(0))
                            .setMaxGlobalLimited(4))
                    .or(PatternPredicate.machines(GTMachines.HULL))
                    .or(PatternPredicate.machines(GTMachines.MONITOR))
                    .or(PatternPredicate.machines(GTMachines.ADVANCED_MONITOR))
                    .or(PatternPredicate.blocks(GTBlocks.CASING_ALUMINIUM_FROSTPROOF.get()));
        }
        return MULTI_PREDICATE;
    }

    @Override
    public void invalidateStructure(String structureName) {
        super.invalidateStructure(structureName);
        if (DEFAULT_STRUCTURE.equals(structureName)) {
            this.clearPatternFindingState();
        }
    }

    public @Nullable EnergyContainerList getFormedEnergyContainer() {
        return this.energyContainer;
    }

    public void tick() {
        Level level = getLevel();
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }

        for (MonitorGroup group : monitorGroups) {
            ItemStack stack = group.getItemStackHandler().getStackInSlot(0);
            if (stack.isEmpty() || !(stack.getItem() instanceof IComponentItem componentItem)) {
                continue;
            }

            for (IItemComponent component : componentItem.getComponents()) {
                if (!(component instanceof IMonitorModuleItem module)) {
                    continue;
                }
                module.tick(stack, this, group);
                var packet = new SCPacketMonitorGroupDataChange(stack, group, this);
                for (var player : serverLevel.getChunkSource().chunkMap.getPlayers(new ChunkPos(getBlockPos()),
                        false)) {
                    if (MachineInteractions.allowed(player, this, MachineAction.VIEW) &&
                            MachineInteractions.canViewGroup(player, this, group)) {
                        PacketDistributor.sendToPlayer(player, packet);
                    }
                }
            }
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        monitorGroups.forEach(this::bindMonitorGroupModuleHandler);
        if (getLevel() instanceof ServerLevel) subscribeServerTick(monitorViews::refresh);
    }

    @Override
    public void onUnload() {
        super.onUnload();
        this.clearPatternFindingState();
    }

    protected void clearPatternFindingState() {
        if (this.patternFindingState != null)
            this.patternFindingState.clean();
        this.patternFindingState = null;
    }

    protected MultiblockState getPatternFindingState() {
        if (this.patternFindingState == null) {
            this.patternFindingState = new MultiblockState(getLevel(), getBlockPos(), DEFAULT_STRUCTURE);
            this.patternFindingState.clean();
        }
        return this.patternFindingState;
    }

    public boolean isValidMonitorBlock(Level level, BlockPos pos) {
        if (level.isOutsideBuildHeight(pos)) return false;

        MultiblockState state = getPatternFindingState();
        if (!state.update(pos, getMultiPredicate())) {
            return false;
        }
        state.io = IO.BOTH;

        return Stream.concat(state.predicate.common.stream(), state.predicate.limited.stream())
                .anyMatch(predicate -> predicate.test(state));
    }

    public void updateStructureDimensions() {
        Level level = getLevel();
        if (level == null) return;

        Direction front = getFrontFacing();
        Direction spin = getUpwardsFacing();

        Direction left = RelativeDirection.LEFT.getRelative(front, spin, false);
        Direction right = RelativeDirection.RIGHT.getRelative(front, spin, false);
        Direction up = RelativeDirection.UP.getRelative(front, spin, false);
        Direction down = RelativeDirection.DOWN.getRelative(front, spin, false);
        BlockPos.MutableBlockPos posLeft = getBlockPos().mutable().move(left);
        BlockPos.MutableBlockPos posRight = getBlockPos().mutable().move(right);
        BlockPos.MutableBlockPos posUp = getBlockPos().mutable().move(up);
        BlockPos.MutableBlockPos posDown = getBlockPos().mutable().move(down);
        this.leftDist = 0;
        this.rightDist = 0;
        this.upDist = 0;
        this.downDist = 0;

        while (isValidMonitorBlock(level, posLeft)) {
            posLeft.move(left);
            leftDist++;
        }
        while (isValidMonitorBlock(level, posRight)) {
            posRight.move(right);
            rightDist++;
        }
        while (isValidMonitorBlockRow(level, posUp, leftDist, rightDist, left, right)) {
            posUp.move(up);
            upDist++;
        }
        while (isValidMonitorBlockRow(level, posDown, leftDist, rightDist, left, right)) {
            posDown.move(down);
            downDist++;
        }
    }

    private boolean isValidMonitorBlockRow(Level level, BlockPos pos, int leftDist, int rightDist, Direction left,
                                           Direction right) {
        BlockPos.MutableBlockPos mutable = pos.mutable();
        mutable.move(left, leftDist);
        for (int i = 0; i < leftDist + rightDist; i++) {
            if (!isValidMonitorBlock(level, mutable)) return false;
            mutable.move(right);
        }
        return isValidMonitorBlock(level, mutable);
    }

    @Override
    public MultiBlockPattern getPattern(String structureName) {
        if (!DEFAULT_STRUCTURE.equals(structureName)) {
            return super.getPattern(structureName);
        }
        updateStructureDimensions();
        if (leftDist + rightDist < 1 || upDist + downDist < 1) {
            leftDist = 3;
            rightDist = 0;
            upDist = 1;
            downDist = 1;
        }

        StringBuilder[] pattern = new StringBuilder[upDist + downDist + 1];
        for (int i = 0; i < upDist + downDist + 1; i++) {
            pattern[i] = new StringBuilder(leftDist + rightDist + 1);
            for (int j = 0; j < leftDist + rightDist + 1; j++) {
                if (i == downDist && j == rightDist)
                    pattern[i].append('~'); // controller
                else
                    pattern[i].append('B'); // any valid block
            }
        }

        String[] aisle = new String[upDist + downDist + 1];
        for (int i = 0; i < upDist + downDist + 1; i++) {
            aisle[i] = pattern[i].toString();
        }

        MultiBlockPattern baseline = PatternBuilder.start(getDefinition())
                .aisle("~")
                .build();
        return StructurePatternResolver.rebuildRuntimePattern(
                this.getDefinition(),
                StructurePatternKey.main(this.getDefinition().getId()),
                baseline,
                List.of(PatternNode.Fixed.fromSlices(aisle)));
    }

    public BlockPos toRelative(BlockPos pos) {
        Direction front = getFrontFacing();
        Direction spin = getUpwardsFacing();
        boolean flipped = isFlipped();
        Direction right = RelativeDirection.RIGHT.getRelative(front, spin, flipped);
        Direction up = RelativeDirection.UP.getRelative(front, spin, flipped);

        BlockPos tmp = getBlockPos().mutable().move(right, rightDist).move(up, upDist);

        return new BlockPos(Math.abs(tmp.get(right.getAxis()) - pos.get(right.getAxis())),
                Math.abs(tmp.get(up.getAxis()) - pos.get(up.getAxis())),
                0);
    }

    @Nullable
    public IMonitorComponent getComponent(int row, int col) {
        Level level = getLevel();
        if (level == null) return null;

        Direction front = getFrontFacing();
        Direction spin = getUpwardsFacing();
        boolean flipped = isFlipped();

        Direction left = RelativeDirection.LEFT.getRelative(front, spin, flipped);
        Direction up = RelativeDirection.UP.getRelative(front, spin, flipped);

        col = leftDist + rightDist - col;
        BlockPos pos = getBlockPos().relative(left, leftDist - col).relative(up, upDist - row);

        return GTCapabilityHelper.getMonitorComponent(level, pos, null);
    }

    private boolean isInAnyGroup(IMonitorComponent component) {
        return monitorGroups.stream().anyMatch(group -> group.contains(component.getBlockPos()));
    }

    public UUID getCentralMonitorActionIncarnation() {
        return centralMonitorActionIncarnation;
    }

    public int getCentralMonitorMembershipCapacity() {
        int width = Math.addExact(Math.addExact(leftDist, rightDist), 1);
        int height = Math.addExact(Math.addExact(upDist, downDist), 1);
        return Math.multiplyExact(width, height);
    }

    public long getCentralMonitorMembershipRevision() {
        return monitorGroupMembershipRevision;
    }

    public boolean canCreateCentralMonitorGroup(long expectedRevision, UUID groupIdentity,
                                                Set<BlockPos> positions) {
        if (!isMembershipStructureAvailable() || monitorGroupMembershipRevision != expectedRevision ||
                hasMonitorGroupIdentity(groupIdentity)) {
            return false;
        }
        var components = resolveMembershipComponents();
        for (BlockPos position : positions) {
            IMonitorComponent component = components.get(position);
            if (component == null || !component.isMonitor() || isInAnyGroup(component)) {
                return false;
            }
        }
        return true;
    }

    public boolean createCentralMonitorGroup(long expectedRevision, UUID groupIdentity, Set<BlockPos> positions) {
        if (!canCreateCentralMonitorGroup(expectedRevision, groupIdentity, positions)) {
            return false;
        }
        long nextRevision = Math.incrementExact(monitorGroupMembershipRevision);
        MonitorGroup group = MonitorGroup.createWithIdentity(groupIdentity, nextDefaultMonitorGroupName());
        positions.forEach(group::add);
        monitorGroups.add(group);
        bindMonitorGroupModuleHandler(group);
        completeMonitorGroupMembershipChange(nextRevision);
        return true;
    }

    public boolean canRemoveCentralMonitorGroupMembers(long expectedRevision, UUID groupIdentity,
                                                       Set<BlockPos> positions) {
        if (!isMembershipStructureAvailable() || monitorGroupMembershipRevision != expectedRevision) {
            return false;
        }
        MonitorGroup group = resolveCentralMonitorGroup(groupIdentity);
        if (group == null) {
            return false;
        }
        var components = resolveMembershipComponents();
        for (BlockPos position : positions) {
            IMonitorComponent component = components.get(position);
            if (component == null || !component.isMonitor() || !group.contains(position)) {
                return false;
            }
        }
        return true;
    }

    public boolean removeCentralMonitorGroupMembers(long expectedRevision, UUID groupIdentity,
                                                    Set<BlockPos> positions) {
        if (!canRemoveCentralMonitorGroupMembers(expectedRevision, groupIdentity, positions)) {
            return false;
        }
        MonitorGroup group = resolveCentralMonitorGroup(groupIdentity);
        if (group == null) {
            return false;
        }
        long nextRevision = Math.incrementExact(monitorGroupMembershipRevision);
        boolean removesEntireGroup = positions.size() == group.getMonitorPositions().size();
        if (removesEntireGroup) {
            dropMonitorGroupInventory(group);
            monitorGroups.remove(group);
        } else {
            positions.forEach(group::remove);
        }
        completeMonitorGroupMembershipChange(nextRevision);
        return true;
    }

    public boolean canSetCentralMonitorGroupTarget(UUID groupIdentity, CentralMonitorGroupTargetState expected,
                                                   CentralMonitorGroupTargetState requested) {
        if (!isMembershipStructureAvailable()) {
            return false;
        }
        MonitorGroup group = resolveCentralMonitorGroup(groupIdentity);
        if (group == null || !readMonitorGroupTargetState(group).equals(expected)) {
            return false;
        }
        BlockPos requestedPosition = requested.targetPos();
        if (requestedPosition == null) {
            return true;
        }
        IMonitorComponent component = resolveMembershipComponents().get(requestedPosition);
        if (component == null) {
            return false;
        }
        return true;
    }

    public boolean setCentralMonitorGroupTarget(UUID groupIdentity, CentralMonitorGroupTargetState expected,
                                                CentralMonitorGroupTargetState requested) {
        if (!canSetCentralMonitorGroupTarget(groupIdentity, expected, requested)) {
            return false;
        }
        MonitorGroup group = resolveCentralMonitorGroup(groupIdentity);
        if (group == null) {
            return false;
        }
        group.setTargetAndDataSlot(requested.targetPos(), requested.dataSlot());
        getSyncDataHolder().markClientSyncFieldDirty(MONITOR_GROUPS_SYNC_FIELD);
        return true;
    }

    /**
     * Publishes an in-place monitor group configuration change without treating it as a physical module replacement.
     */
    public void markMonitorGroupDataChanged() {
        getSyncDataHolder().markClientSyncFieldDirty(MONITOR_GROUPS_SYNC_FIELD);
    }

    public void resyncCentralMonitorImageModuleState() {
        markMonitorGroupDataChanged();
    }

    public void resyncCentralMonitorTextModuleState() {
        markMonitorGroupDataChanged();
    }

    /**
     * Resolves the current synchronized image module for a page opened against one physical module-slot occupant.
     */
    public @Nullable ItemStack resolveCentralMonitorImageModuleForOpening(UUID groupIdentity,
                                                                          UUID moduleSlotIncarnation) {
        MonitorGroup group = resolveCentralMonitorGroup(groupIdentity);
        if (group == null || !group.getModuleSlotIncarnation().equals(moduleSlotIncarnation)) {
            return null;
        }
        ItemStack module = group.getItemStackHandler().getStackInSlot(0);
        return ImageModuleBehaviour.isImageModule(module) ? module : null;
    }

    /**
     * Resolves the current synchronized text module for a page opened against one physical module-slot occupant.
     */
    public @Nullable ItemStack resolveCentralMonitorTextModuleForOpening(UUID groupIdentity,
                                                                         UUID moduleSlotIncarnation) {
        MonitorGroup group = resolveCentralMonitorGroup(groupIdentity);
        if (group == null || !group.getModuleSlotIncarnation().equals(moduleSlotIncarnation)) {
            return null;
        }
        ItemStack module = group.getItemStackHandler().getStackInSlot(0);
        return TextModuleBehaviour.isTextModule(module) ? module : null;
    }

    public boolean canSetCentralMonitorTextModuleConfiguration(UUID groupIdentity, UUID moduleSlotIncarnation,
                                                               long expectedConfigurationRevision,
                                                               ItemStack expectedModule,
                                                               TextLineList requestedConfiguration) {
        return resolveTextModuleChangeTarget(
                groupIdentity, moduleSlotIncarnation, expectedConfigurationRevision,
                expectedModule, requestedConfiguration) != null;
    }

    public boolean setCentralMonitorTextModuleConfiguration(UUID groupIdentity, UUID moduleSlotIncarnation,
                                                            long expectedConfigurationRevision,
                                                            ItemStack expectedModule,
                                                            TextLineList requestedConfiguration) {
        MonitorGroup group = resolveTextModuleChangeTarget(
                groupIdentity, moduleSlotIncarnation, expectedConfigurationRevision,
                expectedModule, requestedConfiguration);
        if (group == null) {
            return false;
        }
        group.applyTextConfiguration(requestedConfiguration);
        getSyncDataHolder().markClientSyncFieldDirty(MONITOR_GROUPS_SYNC_FIELD);
        return true;
    }

    private @Nullable MonitorGroup resolveTextModuleChangeTarget(
                                                                 UUID groupIdentity,
                                                                 UUID moduleSlotIncarnation,
                                                                 long expectedConfigurationRevision,
                                                                 ItemStack expectedModule,
                                                                 TextLineList requestedConfiguration) {
        if (!isMembershipStructureAvailable()) {
            return null;
        }
        MonitorGroup group = resolveCentralMonitorGroup(groupIdentity);
        if (group == null || !group.getModuleSlotIncarnation().equals(moduleSlotIncarnation) ||
                group.getTextConfigurationRevision() != expectedConfigurationRevision) {
            return null;
        }
        ItemStack currentModule = group.getItemStackHandler().getStackInSlot(0);
        if (!TextModuleBehaviour.isTextModule(currentModule) ||
                !TextModuleBehaviour.matchesExpectedModule(currentModule, expectedModule)) {
            return null;
        }
        TextLineList currentConfiguration = currentModule.get(GTDataComponents.FORMAT_STRING_LIST.get());
        if (requestedConfiguration.equals(currentConfiguration)) {
            return null;
        }
        if (group.getTextConfigurationRevision() == Long.MAX_VALUE) {
            GTPM.LOGGER.error("Central Monitor text configuration revision is exhausted for group {} at {}",
                    group.getIdentity(), getBlockPos());
            return null;
        }
        return group;
    }

    public boolean canSetCentralMonitorImageModuleUrl(UUID groupIdentity, UUID moduleSlotIncarnation,
                                                      ItemStack expectedModule, @Nullable String expectedUrl,
                                                      String requestedUrl) {
        return resolveImageModuleChangeTarget(
                groupIdentity, moduleSlotIncarnation, expectedModule, expectedUrl, requestedUrl) != null;
    }

    public boolean setCentralMonitorImageModuleUrl(UUID groupIdentity, UUID moduleSlotIncarnation,
                                                   ItemStack expectedModule, @Nullable String expectedUrl,
                                                   String requestedUrl) {
        MonitorGroup group = resolveImageModuleChangeTarget(
                groupIdentity, moduleSlotIncarnation, expectedModule, expectedUrl, requestedUrl);
        if (group == null) {
            return false;
        }
        group.getItemStackHandler().getStackInSlot(0).set(GTDataComponents.IMAGE_MODULE_URL.get(), requestedUrl);
        getSyncDataHolder().markClientSyncFieldDirty(MONITOR_GROUPS_SYNC_FIELD);
        return true;
    }

    private @Nullable MonitorGroup resolveImageModuleChangeTarget(
                                                                  UUID groupIdentity,
                                                                  UUID moduleSlotIncarnation,
                                                                  ItemStack expectedModule,
                                                                  @Nullable String expectedUrl,
                                                                  String requestedUrl) {
        if (!isMembershipStructureAvailable() ||
                sameNullableString(expectedUrl, requestedUrl)) {
            return null;
        }
        MonitorGroup group = resolveCentralMonitorGroup(groupIdentity);
        if (group == null || !group.getModuleSlotIncarnation().equals(moduleSlotIncarnation)) {
            return null;
        }
        ItemStack currentModule = group.getItemStackHandler().getStackInSlot(0);
        if (!ImageModuleBehaviour.isImageModule(currentModule) ||
                !ImageModuleBehaviour.matchesExpectedModule(currentModule, expectedModule)) {
            return null;
        }
        return group;
    }

    private static boolean sameNullableString(@Nullable String first, @Nullable String second) {
        return first == null ? second == null : first.equals(second);
    }

    @RPCMethod
    public void createCentralMonitorGroup(RPCSender sender, UUID holderIncarnation, long expectedRevision,
                                          UUID groupIdentity,
                                          List<BlockPos> positions) {
        if (centralMonitorActionIncarnation.equals(holderIncarnation) &&
                MachineInteractions.canEditGroup(sender, this, positions, null)) {
            createCentralMonitorGroup(expectedRevision, groupIdentity, new ObjectLinkedOpenHashSet<>(positions));
        }
    }

    @RPCMethod
    public void removeCentralMonitorGroupMembers(RPCSender sender, UUID holderIncarnation, long expectedRevision,
                                                 UUID groupIdentity,
                                                 List<BlockPos> positions) {
        if (centralMonitorActionIncarnation.equals(holderIncarnation) &&
                MachineInteractions.canEditGroup(sender, this, positions, resolveCentralMonitorGroup(groupIdentity))) {
            removeCentralMonitorGroupMembers(expectedRevision, groupIdentity, new ObjectLinkedOpenHashSet<>(positions));
        }
    }

    @RPCMethod
    public void setCentralMonitorGroupTarget(RPCSender sender, UUID holderIncarnation, UUID groupIdentity,
                                             Optional<BlockPos> expectedPosition, int expectedSlot,
                                             Optional<BlockPos> requestedPosition, int requestedSlot) {
        if (centralMonitorActionIncarnation.equals(holderIncarnation) &&
                MachineInteractions.canEditModule(sender, this, resolveCentralMonitorGroup(groupIdentity)) &&
                MachineInteractions.canSelectTarget(sender, this, requestedPosition.orElse(null), requestedSlot)) {
            setCentralMonitorGroupTarget(groupIdentity,
                    new CentralMonitorGroupTargetState(expectedPosition.orElse(null), expectedSlot),
                    new CentralMonitorGroupTargetState(requestedPosition.orElse(null), requestedSlot));
        }
    }

    @RPCMethod
    public void clearHiddenMonitorTarget(RPCSender sender, UUID holderIncarnation, UUID groupIdentity, UUID binding) {
        var player = sender.asPlayer();
        var group = resolveCentralMonitorGroup(groupIdentity);
        if (player == null || !centralMonitorActionIncarnation.equals(holderIncarnation) ||
                group == null || !group.matchesHiddenTarget(binding) ||
                !MachineInteractions.allowed(player, this, MachineAction.CONFIGURE) ||
                MachineInteractions.canViewGroup(player, this, group))
            return;
        setCentralMonitorGroupTarget(groupIdentity, readMonitorGroupTargetState(group),
                new CentralMonitorGroupTargetState(null, 0));
    }

    @RPCMethod
    public void setCentralMonitorImageModuleUrl(RPCSender sender, UUID holderIncarnation, UUID groupIdentity,
                                                UUID moduleSlotIncarnation, ItemStack expectedModule,
                                                String requestedUrl) {
        if (!MachineInteractions.canEditModule(sender, this, resolveCentralMonitorGroup(groupIdentity))) return;
        if (!centralMonitorActionIncarnation.equals(holderIncarnation) ||
                !setCentralMonitorImageModuleUrl(groupIdentity, moduleSlotIncarnation, expectedModule,
                        expectedModule.get(GTDataComponents.IMAGE_MODULE_URL.get()), requestedUrl)) {
            resyncCentralMonitorImageModuleState();
        }
    }

    @RPCMethod
    public void setCentralMonitorTextModuleConfiguration(RPCSender sender, UUID holderIncarnation, UUID groupIdentity,
                                                         UUID moduleSlotIncarnation, long expectedConfigurationRevision,
                                                         ItemStack expectedModule, List<String> lines, float scale) {
        if (!MachineInteractions.canEditModule(sender, this, resolveCentralMonitorGroup(groupIdentity))) return;
        if (!centralMonitorActionIncarnation.equals(holderIncarnation) ||
                !setCentralMonitorTextModuleConfiguration(groupIdentity, moduleSlotIncarnation,
                        expectedConfigurationRevision, expectedModule,
                        TextModuleBehaviour.createConfiguration(lines, scale))) {
            resyncCentralMonitorTextModuleState();
        }
    }

    /**
     * Returns whether membership actions may resolve components from the currently formed structure.
     */
    protected boolean isMembershipStructureAvailable() {
        return isFormed();
    }

    /**
     * Resolves the current Central Monitor grid once for one atomic membership validation.
     */
    protected Object2ObjectOpenHashMap<BlockPos, IMonitorComponent> resolveMembershipComponents() {
        var components = new Object2ObjectOpenHashMap<BlockPos, IMonitorComponent>();
        for (int row = 0; row <= downDist + upDist; row++) {
            for (int column = 0; column <= leftDist + rightDist; column++) {
                IMonitorComponent component = getComponent(row, column);
                if (component == null) {
                    continue;
                }
                IMonitorComponent previous = components.put(component.getBlockPos(), component);
                if (previous != null) {
                    throw new IllegalStateException("Central Monitor grid resolved the same position more than once: " +
                            component.getBlockPos());
                }
            }
        }
        return components;
    }

    /**
     * Drops both inventories exactly once before an empty group is removed.
     */
    protected void dropMonitorGroupInventory(MonitorGroup group) {
        Level level = getLevel();
        if (level == null) {
            throw new IllegalStateException("Central Monitor cannot drop group inventory without a level.");
        }
        group.getItemStackHandler().dropInventoryInWorld(level, getBlockPos());
        group.getPlaceholderSlotsHandler().dropInventoryInWorld(level, getBlockPos());
    }

    private boolean hasMonitorGroupIdentity(UUID identity) {
        return monitorGroups.stream().anyMatch(group -> group.getIdentity().equals(identity));
    }

    @Nullable
    MonitorGroup resolveCentralMonitorGroup(UUID identity) {
        MonitorGroup match = null;
        for (MonitorGroup group : monitorGroups) {
            if (!group.getIdentity().equals(identity)) {
                continue;
            }
            if (match != null) {
                return null;
            }
            match = group;
        }
        return match;
    }

    private CentralMonitorGroupTargetState readMonitorGroupTargetState(MonitorGroup group) {
        return new CentralMonitorGroupTargetState(group.getTargetRaw(), group.getDataSlot());
    }

    private String nextDefaultMonitorGroupName() {
        int suffix = 1;
        while (true) {
            String candidate = Component.translatable("gtpm.gui.central_monitor.group_default_name", suffix)
                    .getString();
            if (monitorGroups.stream().noneMatch(group -> group.getName().equals(candidate))) {
                return candidate;
            }
            suffix = Math.incrementExact(suffix);
        }
    }

    private void bindMonitorGroupModuleHandler(MonitorGroup group) {
        if (isRemote()) {
            return;
        }
        group.getItemStackHandler().setOnContentsChanged(() -> {
            group.rotateModuleSlotIncarnation();
            getSyncDataHolder().markClientSyncFieldDirty(MONITOR_GROUPS_SYNC_FIELD);
        });
    }

    private void completeMonitorGroupMembershipChange(long nextRevision) {
        monitorGroupMembershipRevision = nextRevision;
        getSyncDataHolder().markClientSyncFieldDirty(MONITOR_GROUPS_SYNC_FIELD);
        getSyncDataHolder().markClientSyncFieldDirty(MONITOR_GROUP_MEMBERSHIP_REVISION_SYNC_FIELD);
    }

    @Override
    public boolean canCreateUI(Player player, MachineUIHolder holder) {
        return holder instanceof DynamicItemSlotMachineUIHolder && holder.getMachine() == this &&
                holder.getMachineDefinitionId().equals(getDefinition().getId()) && isFormed() &&
                MachineInteractions.allowed(player, this, MachineAction.VIEW);
    }

    @Override
    public UI createUI(Player player, MachineUIHolder holder) {
        CentralMonitorElement page = createCentralMonitorElement(player, holder);
        FancyMachineUIWidget root = new FancyMachineUIWidget(
                page, player.getInventory(), holder, page.getPageWidth(), page.getPageHeight());
        root.addChild(page.sessionElement());
        return UI.of(root);
    }

    CentralMonitorElement createCentralMonitorElement(Player player, MachineUIHolder holder) {
        if (!this.canCreateUI(player, holder)) {
            GTPM.LOGGER.error("Central Monitor at {} rejected an invalid or unformed LDLib2 opening",
                    getBlockPos());
            throw new IllegalArgumentException("Central Monitor UI requires its formed opening machine.");
        }
        updateStructureDimensions();
        return new CentralMonitorElement(this, player, holder);
    }

    @Override
    public void addDisplayText(List<Component> textList) {
        MultiblockDisplayText.builder(textList, isFormed())
                .setWorkingStatus(isWorkingEnabled(), isActive())
                .addWorkingStatusLine();
        getDefinition().getAdditionalDisplay().accept(this, textList);
    }

    @Override
    public IGuiTexture getComponentIcon() {
        return GuiTextures.spirit(GTPM.id("block/multiblock/network_switch/overlay_front_active"));
    }

    @Override
    public @NotNull List<Component> getDebugInfo(Player player, int logLevel,
                                                 PortableScannerBehavior.DisplayMode mode) {
        return List.of(Component.translatable("gtpm.central_monitor.size", leftDist, rightDist, upDist, downDist));
    }

    @Override
    public @NotNull List<Component> getDataInfo(PortableScannerBehavior.DisplayMode mode) {
        return List.of(Component.translatable("gtpm.central_monitor.size", leftDist, rightDist, upDist, downDist));
    }

    @Override
    public void onMachineDestroyed() {
        super.onMachineDestroyed();
        for (MonitorGroup group : monitorGroups) {
            group.getItemStackHandler().dropInventoryInWorld(getLevel(), getBlockPos());;
            group.getPlaceholderSlotsHandler().dropInventoryInWorld(getLevel(), getBlockPos());
        }
    }
}
