package com.modularmc.gtpm.integration.ae2.machine;

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo;
import com.modularmc.gtpm.api.gui.fancy.FancyMachineUIWidget;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.annotations.ServerFieldNormalizer;
import com.modularmc.gtpm.api.sync_system.annotations.SyncBoth;
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient;
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod;
import com.modularmc.gtpm.integration.ae2.gui.fancy.METagConfigurator;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import lombok.Getter;

/** Tag selection is shared by physically buffered and direct network inputs. */
public abstract class METagInputPartMachine extends MEStockingInputPartMachine {

    @Getter
    @SaveField
    @SyncToClient
    private String allowedTag = "";
    @Getter
    @SaveField
    @SyncToClient
    private String excludedTag = "";
    @Getter
    @SaveField
    @SyncBoth
    private int target;

    protected METagInputPartMachine(BlockEntityCreationInfo info, boolean fluid, boolean stocking) {
        super(info, fluid, stocking, 18);
        target = fluid ? 64000 : 64;
    }

    @Override
    protected long targetAmount() {
        return stocking ? 1 : Math.max(1, target);
    }

    @ServerFieldNormalizer(fieldName = "target")
    private int normalizeTarget(int amount) {
        return Math.max(1, amount);
    }

    public void setTarget(int value) {
        target = Math.max(1, value);
    }

    @RPCMethod
    public void configureTag(boolean exclude, String value) {
        if (value.length() > 256) return;
        value = value.trim();
        if (value.startsWith("#")) value = value.substring(1);
        if (!value.isEmpty()) {
            var id = ResourceLocation.tryParse(value);
            if (id == null) return;
            value = id.toString();
        }
        if (exclude) excludedTag = value;
        else allowedTag = value;
        syncDataHolder.markClientSyncFieldDirty(exclude ? "excludedTag" : "allowedTag");
        if (stocking) getSlotList().clearInventory(0);
        refreshStock();
        onFieldWrite(false, true);
    }

    @Override
    protected boolean accepts(AEKey key) {
        return super.accepts(key) && (excludedTag.isEmpty() || !matches(key, excludedTag)) &&
                (allowedTag.isEmpty() || matches(key, allowedTag));
    }

    private static boolean matches(AEKey key, String tag) {
        var id = ResourceLocation.tryParse(tag);
        if (id == null) return false;
        if (key instanceof AEItemKey item)
            return item.getItem().builtInRegistryHolder().is(TagKey.create(Registries.ITEM, id));
        return key instanceof AEFluidKey fluid &&
                fluid.getFluid().builtInRegistryHolder().is(TagKey.create(Registries.FLUID, id));
    }

    @Override
    public UIElement createUIWidget(FancyMachineUIWidget shell) {
        shell.attachCornerConfigurator(this, new METagConfigurator(this));
        return super.createUIWidget(shell);
    }
}
