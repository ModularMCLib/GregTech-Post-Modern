package com.modularmc.gtpm.api.registry.registrate;

import com.modularmc.gtpm.GTPM;
import com.modularmc.gtpm.api.tooltip.ItemTooltipRegistry;
import com.modularmc.gtpm.api.tooltip.TipSpec;

import com.modularmc.registrate.builders.ItemBuilder;
import com.modularmc.registrate.builders.base.BuilderCallback;
import com.modularmc.registrate.providers.DataGenContext;
import com.modularmc.registrate.providers.generators.RegistrateItemModelGenerator;
import com.modularmc.registrate.util.nullness.NonNullBiConsumer;
import com.modularmc.registrate.util.nullness.NonNullFunction;
import com.modularmc.registrate.util.nullness.NonNullSupplier;

import net.minecraft.world.item.Item;

import org.jspecify.annotations.NullMarked;

@NullMarked
public final class GTItemBuilder<T extends Item, P> extends ItemBuilder<T, P> {

    public GTItemBuilder(GTRegistrate owner, P parent, String name, BuilderCallback callback,
                         NonNullFunction<Item.Properties, T> factory) {
        super(owner, parent, name, callback, factory);
        defaultModel();
        defaultLang();
    }

    @Override
    public GTItemBuilder<T, P> model(
                                     NonNullSupplier<NonNullBiConsumer<DataGenContext<Item, T>, RegistrateItemModelGenerator>> model) {
        if (GTPM.isDataGen() && GTPM.isClientSide()) super.model(model);
        return this;
    }

    /** Attaches the tooltip after the item is registered. Multiple declarations retain their order. */
    public GTItemBuilder<T, P> tips(TipSpec spec) {
        onRegister(item -> ItemTooltipRegistry.register(item, spec));
        return this;
    }
}
