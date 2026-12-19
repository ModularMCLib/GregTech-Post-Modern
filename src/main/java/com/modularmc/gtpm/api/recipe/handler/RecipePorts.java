package com.modularmc.gtpm.api.recipe.handler;

import com.modularmc.gtpm.api.capability.recipe.EURecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.IRecipeCapabilityHolder;
import com.modularmc.gtpm.api.capability.recipe.IRecipeHandler;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.machine.feature.IRecipeLogicMachine;
import com.modularmc.gtpm.api.machine.trait.IRecipeHandlerTrait;
import com.modularmc.gtpm.utils.ISubscription;

import com.modularmc.mmclutils.api.collection.map.enums.Enum2ObjectMap;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** Live ports of one machine. Rebuild and release on the owning level thread. */
@NullMarked
public final class RecipePorts implements IRecipeCapabilityHolder {

    /** Keep single-direction ports before BOTH even when parts are discovered in the opposite order. */
    private static final class Ordered<T> {

        private final ObjectArrayList<T> values = new ObjectArrayList<>(1);
        private int direct;

        private void add(T value, boolean both) {
            if (both) values.add(value);
            else values.add(direct++, value);
        }
    }

    private static final class Index {

        private final Ordered<RecipeHandlerList> groups = new Ordered<>();
        private final Reference2ObjectArrayMap<RecipeCapability<?>, Ordered<IRecipeHandler<?>>> flat = new Reference2ObjectArrayMap<>();

        private Ordered<IRecipeHandler<?>> handlers(RecipeCapability<?> cap) {
            return flat.computeIfAbsent(cap, key -> new Ordered<>());
        }

        private void add(RecipeHandlerList group, boolean both) {
            groups.add(group, both);
            for (var cap : group.getCapabilities()) {
                var target = handlers(cap);
                for (var handler : group.getCapability(cap)) target.add(handler, both);
            }
        }
    }

    private final Enum2ObjectMap<IO, Index> indices = new Enum2ObjectMap<>(IO.class);
    private final ObjectArrayList<ISubscription> subscriptions = new ObjectArrayList<>();
    private @Nullable ReferenceOpenHashSet<IRecipeHandler<?>> patternHandlers;

    @Override
    public RecipePorts getRecipePorts() {
        return this;
    }

    @Override
    public boolean hasCapabilityProxies() {
        return !indices.isEmpty();
    }

    @Override
    public List<RecipeHandlerList> getCapabilitiesForIO(IO io) {
        var index = indices.get(io);
        return index == null ? List.of() : index.groups.values;
    }

    @Override
    public List<IRecipeHandler<?>> getCapabilitiesFlat(IO io, RecipeCapability<?> cap) {
        var index = indices.get(io);
        var handlers = index == null ? null : index.flat.get(cap);
        return handlers == null ? List.of() : handlers.values;
    }

    private Index index(IO io) {
        return indices.computeIfAbsent(io, key -> new Index());
    }

    @Override
    public void addHandlerList(RecipeHandlerList group) {
        var io = group.getHandlerIO();
        if (io == IO.NONE) return;
        index(io).add(group, false);
        if (io == IO.BOTH) {
            index(IO.IN).add(group, true);
            index(IO.OUT).add(group, true);
        }
    }

    /** A placement followed by chunk load can announce the same machine twice without an intervening unload. */
    public void reload(IRecipeLogicMachine machine) {
        clear();
        bindTraits(machine);
    }

    public void bindTraits(IRecipeLogicMachine machine) {
        var groups = new Enum2ObjectMap<IO, ObjectArrayList<IRecipeHandler<?>>>(IO.class);
        for (var trait : machine.self().getAllTraits()) {
            if (trait instanceof IRecipeHandlerTrait<?> handler) {
                groups.computeIfAbsent(handler.getHandlerIO(), io -> new ObjectArrayList<>()).add(handler);
            }
        }
        groups.forEach((io, handlers) -> bind(RecipeHandlerList.of(io, handlers), machine));
    }

    public void bind(RecipeHandlerList handlers, IRecipeLogicMachine machine) {
        if (!(handlers instanceof PatternInput)) {
            addHandlerList(handlers);
            var logic = machine.getRecipeLogic();
            for (var capability : handlers.getCapabilities()) {
                Runnable wake = capability == EURecipeCapability.CAP ? logic::onRecipePowerChanged :
                        logic::onRecipeHandlerChanged;
                track(handlers.subscribe(wake, capability));
            }
            return;
        }

        // Keep each colored entry, but index and listen to a shared or proxied inventory only once.
        var input = index(IO.IN);
        input.groups.add(handlers, false);
        if (patternHandlers == null) patternHandlers = new ReferenceOpenHashSet<>();
        for (var cap : handlers.getCapabilities()) {
            var inputs = input.handlers(cap);
            for (var handler : handlers.getCapability(cap)) {
                if (!patternHandlers.add(handler)) continue;
                inputs.add(handler, false);
                if (handler instanceof IRecipeHandlerTrait<?> trait) {
                    track(trait.addChangedListener(machine.getRecipeLogic()::onRecipeHandlerChanged));
                }
            }
        }
    }

    public void track(ISubscription subscription) {
        subscriptions.add(subscription);
    }

    public void clear() {
        subscriptions.forEach(ISubscription::unsubscribe);
        subscriptions.clear();
        indices.clear();
        if (patternHandlers != null) patternHandlers.clear();
    }
}
