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
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import lombok.Getter;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

/** Live ports of one machine. Rebuild and release on the owning level thread. */
@NullMarked
public final class RecipePorts implements IRecipeCapabilityHolder {

    @Getter
    private final Enum2ObjectMap<IO, List<RecipeHandlerList>> capabilitiesProxy = new Enum2ObjectMap<>(IO.class);
    @Getter
    private final Enum2ObjectMap<IO, Map<RecipeCapability<?>, List<IRecipeHandler<?>>>> capabilitiesFlat = new Enum2ObjectMap<>(
            IO.class);
    private final ObjectArrayList<ISubscription> subscriptions = new ObjectArrayList<>();
    private @Nullable ReferenceOpenHashSet<IRecipeHandler<?>> patternHandlers;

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
        capabilitiesProxy.computeIfAbsent(IO.IN, io -> new ObjectArrayList<>()).add(handlers);
        var flat = capabilitiesFlat.computeIfAbsent(IO.IN, io -> new Reference2ObjectOpenHashMap<>());
        if (patternHandlers == null) patternHandlers = new ReferenceOpenHashSet<>();
        for (var entry : handlers.getHandlerMap().entrySet()) {
            var inputs = flat.computeIfAbsent(entry.getKey(), cap -> new ObjectArrayList<>());
            for (var handler : entry.getValue()) {
                if (!patternHandlers.add(handler)) continue;
                inputs.add(handler);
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
        capabilitiesProxy.clear();
        capabilitiesFlat.clear();
        if (patternHandlers != null) patternHandlers.clear();
    }
}
