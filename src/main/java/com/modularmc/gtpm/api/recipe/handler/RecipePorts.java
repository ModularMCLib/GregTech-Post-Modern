package com.modularmc.gtpm.api.recipe.handler;

import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.IRecipeCapabilityHolder;
import com.modularmc.gtpm.api.capability.recipe.IRecipeHandler;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.machine.feature.IRecipeLogicMachine;
import com.modularmc.gtpm.api.machine.trait.IRecipeHandlerTrait;
import com.modularmc.gtpm.utils.ISubscription;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.Getter;
import org.jspecify.annotations.NullMarked;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Live ports of one machine. Rebuild and release on the owning level thread. */
@NullMarked
public final class RecipePorts implements IRecipeCapabilityHolder {

    @Getter
    private final Map<IO, List<RecipeHandlerList>> capabilitiesProxy = new EnumMap<>(IO.class);
    @Getter
    private final Map<IO, Map<RecipeCapability<?>, List<IRecipeHandler<?>>>> capabilitiesFlat = new EnumMap<>(IO.class);
    private final ObjectArrayList<ISubscription> subscriptions = new ObjectArrayList<>();

    /** A placement followed by chunk load can announce the same machine twice without an intervening unload. */
    public void reload(IRecipeLogicMachine machine) {
        clear();
        bindTraits(machine);
    }

    public void bindTraits(IRecipeLogicMachine machine) {
        var groups = new EnumMap<IO, ObjectArrayList<IRecipeHandler<?>>>(IO.class);
        for (var trait : machine.self().getAllTraits()) {
            if (trait instanceof IRecipeHandlerTrait<?> handler) {
                groups.computeIfAbsent(handler.getHandlerIO(), io -> new ObjectArrayList<>()).add(handler);
            }
        }
        groups.forEach((io, handlers) -> bind(RecipeHandlerList.of(io, handlers), machine));
    }

    public void bind(RecipeHandlerList handlers, IRecipeLogicMachine machine) {
        addHandlerList(handlers);
        track(handlers.subscribe(machine.getRecipeLogic()::onRecipeHandlerChanged));
    }

    public void track(ISubscription subscription) {
        subscriptions.add(subscription);
    }

    public void clear() {
        subscriptions.forEach(ISubscription::unsubscribe);
        subscriptions.clear();
        capabilitiesProxy.clear();
        capabilitiesFlat.clear();
    }
}
