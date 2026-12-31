package com.modularmc.gtpm.api.multiblock.error;

import com.modularmc.gtpm.api.multiblock.MultiblockState;
import com.modularmc.gtpm.api.multiblock.structurepredicate.PatternPredicate;
import com.modularmc.gtpm.api.multiblock.structurepredicate.PredicateRule;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@TransKey("gtpm.multiblock.pattern.error")
@EnUS("Expected components (%s) at (%s).")
@ZhCN("在%2$s处需要%1$s。")
@TransPrefix(valuePrefix = "gtpm.multiblock.pattern")
@VariantEnUS(id = "clear_amount_1", value = "§6Must have a clear 1x1x1 space in front§r")
@VariantZhCN(id = "clear_amount_1", value = "§6前方必须有1x1x1大小的空间§r")
@VariantEnUS(id = "clear_amount_3", value = "§6Must have a clear 3x3x1 space in front§r")
@VariantZhCN(id = "clear_amount_3", value = "§6前方必须有3x3x1大小的空间§r")
@VariantEnUS(id = "error.ambiguous_choice", value = "§cMultiple structure variants match simultaneously§r")
@VariantZhCN(id = "error.ambiguous_choice", value = "§c多个结构变体同时匹配§r")
@VariantEnUS(id = "error.batteries", value = "§cAll batteries must be the same§r")
@VariantZhCN(id = "error.batteries", value = "§c必须使用同种电池§r")
@VariantEnUS(id = "error.coils", value = "§cAll heating coils must be the same§r")
@VariantZhCN(id = "error.coils", value = "§c必须使用同种线圈方块§r")
@VariantEnUS(id = "error.filters", value = "§cAll filters must be the same§r")
@VariantZhCN(id = "error.filters", value = "§c必须使用同种过滤器§r")
@VariantEnUS(id = "error.limited.0", value = "§cMaximum: %d§r")
@VariantZhCN(id = "error.limited.0", value = "§c最多：%d个§r")
@VariantEnUS(id = "error.limited.1", value = "§cMinimum: %d§r")
@VariantZhCN(id = "error.limited.1", value = "§c最少：%d个§r")
@VariantEnUS(id = "error.limited.2", value = "§cMaximum: %d per layer§r")
@VariantZhCN(id = "error.limited.2", value = "§c最多：每层%d个§r")
@VariantEnUS(id = "error.limited.3", value = "§cMinimum: %d per layer§r")
@VariantZhCN(id = "error.limited.3", value = "§c最少：每层%d个§r")
@VariantEnUS(id = "error.limited_exact", value = "§cExactly: %d§r")
@VariantZhCN(id = "error.limited_exact", value = "§c精确：%d§r")
@VariantEnUS(id = "error.limited_within", value = "§cBetween %d and %d§r")
@VariantZhCN(id = "error.limited_within", value = "§c最少%d个，最多%d个§r")
@VariantEnUS(id = "location_end", value = "§cVery End§r")
@VariantZhCN(id = "location_end", value = "§c最末端§r")
@VariantEnUS(id = "replaceable_air", value = "Replaceable by Air")
@VariantZhCN(id = "replaceable_air", value = "可为空气")
@VariantEnUS(id = "single", value = "§6Only this block can be used§r")
@VariantZhCN(id = "single", value = "§6仅可使用该种方块§r")
public class PatternError {

    @Setter
    protected MultiblockState worldState;

    public Level getWorld() {
        return worldState.getWorld();
    }

    public BlockPos getPos() {
        return worldState.getPos();
    }

    public List<List<ItemStack>> getCandidates() {
        PatternPredicate predicate = worldState.predicate;
        List<List<ItemStack>> candidates = new ArrayList<>();
        for (PredicateRule common : predicate.common) {
            candidates.add(common.getCandidates());
        }
        for (PredicateRule limited : predicate.limited) {
            candidates.add(limited.getCandidates());
        }
        return candidates;
    }

    public Component getErrorInfo() {
        List<List<ItemStack>> candidates = getCandidates();
        StringBuilder builder = new StringBuilder();
        for (List<ItemStack> candidate : candidates) {
            if (!candidate.isEmpty()) {
                builder.append(candidate.get(0).getDisplayName());
                builder.append(", ");
            }
        }
        builder.append("...");
        return Component.translatable("gtpm.multiblock.pattern.error", builder.toString(),
                worldState.getPos().toShortString());
    }
}
