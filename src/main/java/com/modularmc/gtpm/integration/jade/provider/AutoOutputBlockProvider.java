package com.modularmc.gtpm.integration.jade.provider;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.common.machine.trait.AutoOutputTrait;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import org.apache.commons.lang3.StringUtils;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.IElementHelper;

@TransVariants(keyPrefix = "gtpm.top",
               value = {
                       @Variant(id = "allow_output_input",
                                source = "Allow Input",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "允许输入")),
                       @Variant(id = "auto_output",
                                source = "Auto Output",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "自动输出")),
                       @Variant(id = "fluid_auto_output",
                                source = "Fluid Output: %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "流体输出：%s")),
                       @Variant(id = "item_auto_output",
                                source = "Item Output: %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "物品输出：%s")),
               })
public class AutoOutputBlockProvider extends MachineTraitProvider.WithServerData<AutoOutputTrait, CompoundTag> {

    public AutoOutputBlockProvider() {
        super(GTPM.id("auto_output_info"), AutoOutputTrait.TYPE, CompoundTag.class);
    }

    @Override
    protected void addTooltip(CompoundTag data, ITooltip tooltip, Player player, BlockAccessor block,
                              BlockEntity blockEntity, IPluginConfig config) {
        if (data.contains("autoOutputItem", Tag.TAG_COMPOUND)) {
            var tag = data.getCompound("autoOutputItem");
            addAutoOutputInfo(tooltip, block, tag, "gtpm.top.item_auto_output");
        }

        if (data.contains("autoOutputFluid", Tag.TAG_COMPOUND)) {
            var tag = data.getCompound("autoOutputFluid");
            addAutoOutputInfo(tooltip, block, tag, "gtpm.top.fluid_auto_output");
        }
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

    private void addAutoOutputInfo(ITooltip iTooltip, BlockAccessor blockAccessor, CompoundTag compoundTag,
                                   String text) {
        var direction = Direction.byName(compoundTag.getString("direction"));
        boolean allowInput = compoundTag.getBoolean("allowInput");
        boolean auto = compoundTag.getBoolean("auto");
        if (direction != null) {
            iTooltip.add(Component.translatable(text, StringUtils.capitalize(direction.getName())));
            if (blockAccessor.showDetails()) {
                var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(compoundTag.getString("block"))).asItem()
                        .getDefaultInstance();
                if (!block.isEmpty()) {
                    iTooltip.append(IElementHelper.get().smallItem(block));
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
