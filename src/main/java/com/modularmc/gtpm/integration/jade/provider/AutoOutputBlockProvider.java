package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.common.machine.trait.AutoOutputTrait;

import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import org.apache.commons.lang3.StringUtils;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.JadeUI;

@TransPrefix(valuePrefix = "gtpm.top")
@VariantEnUS(id = "allow_output_input", value = "Allow Input")
@VariantZhCN(id = "allow_output_input", value = "允许输入")
@VariantEnUS(id = "auto_output", value = "Auto Output")
@VariantZhCN(id = "auto_output", value = "自动输出")
@VariantEnUS(id = "fluid_auto_output", value = "Fluid Output: %s")
@VariantZhCN(id = "fluid_auto_output", value = "流体输出：%s")
@VariantEnUS(id = "item_auto_output", value = "Item Output: %s")
@VariantZhCN(id = "item_auto_output", value = "物品输出：%s")
public class AutoOutputBlockProvider extends MachineTraitProvider.WithServerData<AutoOutputTrait, CompoundTag> {

    public AutoOutputBlockProvider() {
        super(new ServerData());
    }

    public static final class ServerData extends MachineTraitProvider.Data<AutoOutputTrait, CompoundTag> {

        public ServerData() {
            super(GTPM.id("auto_output_info"), AutoOutputTrait.TYPE, CompoundTag.class);
        }

        @Override
        protected CompoundTag write(AutoOutputTrait trait) {
            var data = new CompoundTag();
            if (trait.supportsAutoOutputItems()) {
                var direction = trait.getItemOutputDirection();
                if (direction != null) {
                    data.put("autoOutputItem",
                            writeData(new CompoundTag(), direction, trait.getLevel(), trait.getBlockPos(),
                                    trait.allowsItemInputFromOutputSide(), trait.isAutoOutputItems()));
                }
            }
            if (trait.supportsAutoOutputFluids()) {
                var direction = trait.getFluidOutputDirection();
                if (direction != null) {
                    data.put("autoOutputFluid",
                            writeData(new CompoundTag(), direction, trait.getLevel(), trait.getBlockPos(),
                                    trait.allowsFluidInputFromOutputSide(), trait.isAutoOutputFluids()));
                }
            }
            return data;
        }

        private CompoundTag writeData(CompoundTag compoundTag, Direction direction, Level lvl, BlockPos pos,
                                      boolean allowInput, boolean auto) {
            compoundTag.putString("direction", direction.getName());
            var key = BuiltInRegistries.BLOCK.getKey(lvl.getBlockState(pos).getBlock());
            compoundTag.putString("block", key.toString());
            compoundTag.putBoolean("allowInput", allowInput);
            compoundTag.putBoolean("auto", auto);
            return compoundTag;
        }
    }

    @Override
    protected void addTooltip(CompoundTag data, ITooltip tooltip, Player player, BlockAccessor block,
                              BlockEntity blockEntity, IPluginConfig config) {
        if (data.get("autoOutputItem") instanceof CompoundTag tag) {
            addAutoOutputInfo(tooltip, block, tag, "gtpm.top.item_auto_output");
        }

        if (data.get("autoOutputFluid") instanceof CompoundTag tag) {
            addAutoOutputInfo(tooltip, block, tag, "gtpm.top.fluid_auto_output");
        }
    }

    private void addAutoOutputInfo(ITooltip iTooltip, BlockAccessor blockAccessor, CompoundTag compoundTag,
                                   String text) {
        var direction = Direction.byName(compoundTag.getStringOr("direction", ""));
        boolean allowInput = compoundTag.getBooleanOr("allowInput", false);
        boolean auto = compoundTag.getBooleanOr("auto", false);
        if (direction != null) {
            iTooltip.add(Component.translatable(text, StringUtils.capitalize(direction.getName())));
            if (blockAccessor.showDetails()) {
                var block = BuiltInRegistries.BLOCK.getValue(Identifier.parse(compoundTag.getStringOr("block", ""))).asItem()
                        .getDefaultInstance();
                if (!block.isEmpty()) {
                    iTooltip.append(JadeUI.smallItem(block));
                }
            }

            if (allowInput || auto) {
                var component = Component.literal(" (");
                if (auto) {
                    component.append(Component.translatable("gtpm.top.auto_output"));
                }

                if (allowInput && auto) {
                    component.append("/");
                }

                if (allowInput) {
                    component.append(Component.translatable("gtpm.top.allow_output_input"));
                }
                component.append(")");
                iTooltip.append(component);
            }
        }
    }
}
