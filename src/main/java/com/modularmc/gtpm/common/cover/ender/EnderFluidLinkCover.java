package com.modularmc.gtpm.common.cover.ender;

import com.modularmc.gtpm.api.blockentity.ConfigCopyHelper;
import com.modularmc.gtpm.api.capability.GTCapabilityHelper;
import com.modularmc.gtpm.api.capability.ICoverable;
import com.modularmc.gtpm.api.cover.CoverDefinition;
import com.modularmc.gtpm.api.cover.filter.FilterHandler;
import com.modularmc.gtpm.api.cover.filter.FilterHandlers;
import com.modularmc.gtpm.api.cover.filter.FluidFilter;
import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTFluidSlotElement;
import com.modularmc.gtpm.api.misc.virtualregistry.EntryTypes;
import com.modularmc.gtpm.api.misc.virtualregistry.VirtualEntry;
import com.modularmc.gtpm.api.misc.virtualregistry.entries.VirtualTank;
import com.modularmc.gtpm.api.sync_system.SyncFieldData;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.utils.GTTransferUtils;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;
import com.modularmc.registrate.localization.annotation.ZhCN;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

import lombok.Getter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import javax.annotation.ParametersAreNonnullByDefault;

@TransKey("cover.ender_fluid_link.title")
@EnUS("Ender Fluid Link")
@ZhCN("末影流体连接")
@ParametersAreNonnullByDefault
@TransPrefix(valuePrefix = "cover.ender_fluid_link")
@VariantEnUS(id = "incomplete_hex.0", value = "Inputted color is incomplete!")
@VariantZhCN(id = "incomplete_hex.0", value = "输入的颜色不正确！")
@VariantEnUS(id = "incomplete_hex.1", value = "It will be applied once complete (all 8 hex digits)")
@VariantZhCN(id = "incomplete_hex.1", value = "输入正确的八位十六进制颜色码方可应用")
@VariantEnUS(id = "incomplete_hex.2", value = "Closing the gui will lose edits!")
@VariantZhCN(id = "incomplete_hex.2", value = "此时关闭界面将导致丢失编辑内容！")
@VariantEnUS(id = "iomode.disabled", value = "I/O Disabled")
@VariantZhCN(id = "iomode.disabled", value = "已禁用I/O")
@VariantEnUS(id = "iomode.enabled", value = "I/O Enabled")
@VariantZhCN(id = "iomode.enabled", value = "已启用I/O")
public class EnderFluidLinkCover extends AbstractEnderLinkCover<VirtualTank> {

    public static final int TRANSFER_RATE = 8000; // mB/t

    @SaveField
    protected VirtualTank visualTank = new VirtualTank();

    @Getter
    @SaveField
    @SyncToClient
    protected final FilterHandler<FluidStack, FluidFilter> filterHandler;
    protected long mBLeftToTransferLastSecond;

    public EnderFluidLinkCover(CoverDefinition definition, ICoverable coverHolder, Direction attachedSide) {
        super(definition, coverHolder, attachedSide);
        this.mBLeftToTransferLastSecond = TRANSFER_RATE * 20;
        filterHandler = FilterHandlers.fluid(this);
    }

    @Override
    protected VirtualTank getEntry() {
        return visualTank;
    }

    @Override
    protected void setEntry(VirtualEntry entry) {
        visualTank = (VirtualTank) entry;
    }

    @Override
    public boolean canAttach() {
        return GTCapabilityHelper.getFluidHandler(coverHolder.getLevel(), coverHolder.getBlockPos(), attachedSide) != null;
    }

    @Override
    protected EntryTypes<VirtualTank> getEntryType() {
        return EntryTypes.ENDER_FLUID;
    }

    @Override
    protected String identifier() {
        return "EFLink#";
    }

    @Override
    protected void transfer() {
        long timer = coverHolder.getOffsetTimer();
        if (mBLeftToTransferLastSecond > 0) {
            long platformTransferredFluid = doTransferFluids(mBLeftToTransferLastSecond);
            this.mBLeftToTransferLastSecond -= platformTransferredFluid;
        }

        if (timer % 20 == 0) {
            this.mBLeftToTransferLastSecond = TRANSFER_RATE * 20;
        }
    }

    protected @Nullable ResourceHandler<FluidResource> getOwnFluidHandler() {
        return coverHolder.getFluidHandlerCap(attachedSide, false);
    }

    private long doTransferFluids(long platformTransferLimit) {
        var ownFluidHandler = getOwnFluidHandler();

        if (ownFluidHandler != null) {
            return switch (io) {
                case IN -> GTTransferUtils.transferFluidsFiltered(ownFluidHandler, visualTank.getFluidTank(),
                        filterHandler.getFilter(), platformTransferLimit);
                case OUT -> GTTransferUtils.transferFluidsFiltered(visualTank.getFluidTank(), ownFluidHandler,
                        filterHandler.getFilter(), platformTransferLimit);
                default -> 0;
            };

        }
        return 0;
    }

    @Override
    public SyncFieldData copyConfig(HolderLookup.Provider registries) {
        return ConfigCopyHelper.withFields(super.copyConfig(registries), fields -> fields
                .put(SyncFieldData.key("filter"), ItemStack.OPTIONAL_CODEC, filterHandler.getFilterItem(), registries));
    }

    @Override
    public void pasteConfig(ServerPlayer player, HolderLookup.Provider registries, SyncFieldData config) {
        if (!canPasteConfig(player, config)) return;
        super.pasteConfig(player, registries, config);
        filterHandler
                .setFilterItem(ConfigCopyHelper.getItem(registries, config, "filter"));
    }

    @Override
    public @NotNull List<ItemStack> getAdditionalDrops() {
        var list = super.getAdditionalDrops();
        if (!filterHandler.getFilterItem().isEmpty()) {
            list.add(filterHandler.getFilterItem());
        }
        return list;
    }

    //////////////////////////////////////
    // ************ GUI ************ //
    //////////////////////////////////////

    @Override
    protected UIElement addVirtualEntryElement(VirtualEntry entry, int x, int y, int width, int height,
                                               boolean canClick) {
        var initial = (VirtualTank) entry;
        GTFluidSlotElement tank = new GTFluidSlotElement() {

            private VirtualTank displayed = initial;

            @Override
            public void screenTick() {
                if (canClick && displayed != getEntry()) {
                    displayed = getEntry();
                    setFluidTank(displayed.getFluidTank(), 0);
                }
                super.screenTick();
            }
        };
        tank.setFluidTank(initial.getFluidTank(), 0)
                .setAllowClickFilled(false)
                .setAllowClickDrained(false)
                .setBackgroundTexture(GuiTextures.FLUID_SLOT);
        return UITemplate.setBounds(tank, x + (width - SLOT_SIZE) / 2, y + (height - SLOT_SIZE) / 2,
                SLOT_SIZE, SLOT_SIZE);
    }

    @NotNull
    @Override
    protected String getUITitle() {
        return "cover.ender_fluid_link.title";
    }
}
