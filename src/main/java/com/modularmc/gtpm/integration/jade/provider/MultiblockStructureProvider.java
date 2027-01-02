package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.multiblock.MultiblockState;
import com.modularmc.gtpm.api.multiblock.error.StructureIssue;

import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import java.util.List;

/** Reads confirmed diagnostics only; looking at a controller never starts a structure scan. */
@TransPrefix(valuePrefix = "gtpm")
@VariantEnUS(id = "structure.issue.at_least", value = "At least %s, found %s")
@VariantZhCN(id = "structure.issue.at_least", value = "至少 %s 个，当前 %s 个")
@VariantEnUS(id = "structure.issue.at_most", value = "At most %s")
@VariantZhCN(id = "structure.issue.at_most", value = "至多 %s 个")
@VariantEnUS(id = "structure.issue.coils", value = "Heating coils")
@VariantZhCN(id = "structure.issue.coils", value = "线圈")
@VariantEnUS(id = "structure.issue.expected", value = "Expected: %s")
@VariantZhCN(id = "structure.issue.expected", value = "需要：%s")
@VariantEnUS(id = "structure.issue.filters", value = "Filters")
@VariantZhCN(id = "structure.issue.filters", value = "过滤器")
@VariantEnUS(id = "structure.issue.forbidden", value = "Forbidden block inside")
@VariantZhCN(id = "structure.issue.forbidden", value = "存在不允许的方块")
@VariantEnUS(id = "structure.issue.found", value = "Found: %s")
@VariantZhCN(id = "structure.issue.found", value = "实际：%s")
@VariantEnUS(id = "structure.issue.matching", value = "matching blocks")
@VariantZhCN(id = "structure.issue.matching", value = "匹配方块")
@VariantEnUS(id = "structure.issue.mismatch", value = "Wrong block")
@VariantZhCN(id = "structure.issue.mismatch", value = "方块不符")
@VariantEnUS(id = "structure.issue.mixed", value = "Mixed %s")
@VariantZhCN(id = "structure.issue.mixed", value = "%s不一致")
@VariantEnUS(id = "structure.issue.more", value = "%s (%s kinds)")
@VariantZhCN(id = "structure.issue.more", value = "%s 等 %s 种")
@VariantEnUS(id = "structure.issue.orientation", value = "Block facing does not match the structure")
@VariantZhCN(id = "structure.issue.orientation", value = "方块朝向不符合结构要求")
@VariantEnUS(id = "structure.issue.position", value = "(%s, %s, %s)")
@VariantZhCN(id = "structure.issue.position", value = "(%s, %s, %s)")
@VariantEnUS(id = "structure.issue.shared", value = "Part used by another multiblock")
@VariantZhCN(id = "structure.issue.shared", value = "部件已被其他多方块占用")
@VariantEnUS(id = "structure.issue.size", value = "Invalid size")
@VariantZhCN(id = "structure.issue.size", value = "尺寸不符")
@VariantEnUS(id = "structure.issue.size.combination", value = "Size combination not allowed")
@VariantZhCN(id = "structure.issue.size.combination", value = "尺寸组合不满足要求")
@VariantEnUS(id = "structure.issue.size.range", value = "%s: %s~%s allowed, measured %s")
@VariantZhCN(id = "structure.issue.size.range", value = "%s：允许 %s~%s，实测 %s")
@VariantEnUS(id = "structure.issue.size.unmeasured", value = "%s: no boundary within %s blocks")
@VariantZhCN(id = "structure.issue.size.unmeasured", value = "%s：%s 格内未找到边界")
@VariantEnUS(id = "structure.issue.too_few", value = "Not enough %s")
@VariantZhCN(id = "structure.issue.too_few", value = "%s数量不足")
@VariantEnUS(id = "structure.issue.too_few_layer", value = "Not enough %s in a layer")
@VariantZhCN(id = "structure.issue.too_few_layer", value = "%s单层数量不足")
@VariantEnUS(id = "structure.issue.too_many", value = "Too many %s")
@VariantZhCN(id = "structure.issue.too_many", value = "%s数量过多")
@VariantEnUS(id = "structure.issue.too_many_layer", value = "Too many %s in a layer")
@VariantZhCN(id = "structure.issue.too_many_layer", value = "%s单层数量过多")
@VariantEnUS(id = "structure.issue.unloaded", value = "Chunk not loaded")
@VariantZhCN(id = "structure.issue.unloaded", value = "区块未加载")
@VariantEnUS(id = "structure.issue.variants", value = "%s (%s variants)")
@VariantZhCN(id = "structure.issue.variants", value = "%s 等 %s 种")
@VariantEnUS(id = "structure.issue.condition", value = "Requirement not met")
@VariantZhCN(id = "structure.issue.condition", value = "条件不满足")
@VariantEnUS(id = "structure.issue.unchecked", value = "Waiting for structure check")
@VariantZhCN(id = "structure.issue.unchecked", value = "等待结构检查")
@VariantEnUS(id = "top.invalid_structure", value = "Structure Incomplete")
@VariantZhCN(id = "top.invalid_structure", value = "结构不完整")
@VariantEnUS(id = "top.valid_structure", value = "Structure Formed")
@VariantZhCN(id = "top.valid_structure", value = "结构已成型")
public class MultiblockStructureProvider extends MachineInfoProvider<CompoundTag> {

    public MultiblockStructureProvider() {
        super(new ServerData(), CompoundTag.class);
    }

    public static final class ServerData extends MachineInfoProvider.Data<MultiblockControllerMachine, CompoundTag> {

        public ServerData() {
            super(GTPM.id("multiblock_structure"), MultiblockControllerMachine.class);
        }

        @Override
        protected CompoundTag write(MultiblockControllerMachine machine) {
            CompoundTag data = new CompoundTag();
            var structures = machine.getDefinition().getStructureOrder();
            for (String name : structures) {
                String key = name + "/";
                boolean formed = machine.isStructureFormed(name);
                data.putBoolean(key + "formed", formed);
                if (formed) continue;
                data.store(key + "issue", ComponentSerialization.CODEC.listOf(),
                        machine.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE),
                        issueLines(machine.getMultiblockState(name)));
            }
            data.store("structures", Codec.STRING.listOf(), structures);
            return data;
        }

        private static ObjectList<Component> issueLines(MultiblockState state) {
            if (state.error == MultiblockState.UNINIT_ERROR)
                return ObjectLists.singleton(Component.translatable("gtpm.structure.issue.unchecked"));
            var result = state.getMatchResult();
            if (result != null && !result.getDiagnostics().isEmpty()) {
                var issue = result.getDiagnostics().getFirst().getIssue();
                if (issue != null) return issue.getLines();
            }
            if (state.error instanceof StructureIssue issue) return issue.getLines();
            Component message = state.error == null ? Component.translatable("gtpm.structure.issue.condition") :
                    state.error.getErrorInfo();
            return ObjectLists.singleton(message);
        }
    }

    @Override
    protected void addTooltip(CompoundTag data, ITooltip tooltip, Player player, BlockAccessor accessor,
                              BlockEntity blockEntity, IPluginConfig config) {
        var structures = data.read("structures", Codec.STRING.listOf()).orElse(List.of());
        for (String name : structures) {
            String key = name + "/";
            boolean formed = data.getBooleanOr(key + "formed", false);
            Component status = Component
                    .translatable(formed ? "gtpm.top.valid_structure" : "gtpm.top.invalid_structure")
                    .withStyle(formed ? ChatFormatting.GREEN : ChatFormatting.RED);
            tooltip.add(structures.size() == 1 ? status : Component.literal(name + ": ").append(status));
            if (formed) continue;
            var lines = data.read(key + "issue", ComponentSerialization.CODEC.listOf(),
                    accessor.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE));
            for (Component line : lines.orElse(List.of())) {
                tooltip.add(Component.empty().withStyle(ChatFormatting.GRAY).append(line));
            }
        }
    }
}
