package com.modularmc.gtpm.api.recipe.handler;

import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.IRecipeCapabilityHolder;
import com.modularmc.gtpm.api.capability.recipe.IRecipeHandler;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.ingredient.IntCircuitIngredient;
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderFluidIngredient;
import com.modularmc.gtpm.api.recipe.ingredient.IntProviderIngredient;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.managed.ISyncAnnotated;

import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import it.unimi.dsi.fastutil.ints.IntArraySet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import lombok.Getter;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * A recipe binds one input path before any multipliers are calculated. Only stable identities are saved.
 * The live ports are resolved again on each transfer so a stale proxy cannot switch buffers mid-recipe.
 */
@NullMarked
public final class InputRoute implements ISyncAnnotated {

    private static final InputRoute UNDYED = new InputRoute();
    private static final ObjectList<InputRoute> PUBLIC = ObjectLists.singleton(UNDYED);

    @SaveField
    @Getter
    private int color = -1;
    @SaveField
    private @Nullable BlockPos entry;
    @SaveField
    private @Nullable BlockPos source;
    @SaveField
    private int slot = -1;
    @SaveField
    private long revision;

    public InputRoute() {}

    private InputRoute(int color) {
        this.color = color;
    }

    /** Enumerates real slots first, then independent ordinary buses and color groups in attachment order. */
    public static ObjectList<InputRoute> candidates(IRecipeCapabilityHolder holder) {
        var ports = holder.getCapabilitiesForIO(IO.IN);
        ObjectArrayList<InputRoute> result = null;
        IntArraySet colors = null;
        boolean undyed = false;
        ObjectArrayList<InputRoute> shared = null;
        for (int i = 0; i < ports.size(); i++) {
            var port = ports.get(i);
            if (!port.hasLocalInputs()) continue;
            int color = port.getColor();
            if (port instanceof PatternInput pattern) {
                if (!pattern.available()) continue;
                boolean occupied = pattern.occupied();
                if (!occupied && (pattern.slot() != 0 || !pattern.hasSharedInputs())) continue;
                var route = new InputRoute(color);
                route.entry = pattern.entry();
                route.source = pattern.source();
                route.slot = pattern.slot();
                route.revision = pattern.revision();
                if (occupied) {
                    if (result == null) result = new ObjectArrayList<>();
                    result.add(route);
                } else {
                    if (shared == null) shared = new ObjectArrayList<>();
                    shared.add(route);
                }
            } else if (port.isDistinct()) {
                if (result == null) result = new ObjectArrayList<>();
                var route = new InputRoute(color);
                route.entry = port.getPosition();
                route.slot = route.entry == null ? i : 0;
                result.add(route);
            } else if (color == -1) {
                undyed = true;
            } else {
                if (colors == null) colors = new IntArraySet();
                colors.add(color);
            }
        }
        if (shared != null) {
            if (result == null) result = shared;
            else result.addAll(shared);
        }
        if (colors != null) {
            if (result == null) result = new ObjectArrayList<>(colors.size() + 1);
            for (var it = colors.iterator(); it.hasNext();) result.add(new InputRoute(it.nextInt()));
        }
        if (result == null) return PUBLIC;
        if (undyed) result.add(UNDYED);
        return result;
    }

    private boolean matches(RecipeHandlerList port, int index) {
        if (port.getColor() != color) return false;
        if (port instanceof PatternInput pattern) {
            return source != null && slot == pattern.slot() && source.equals(pattern.source()) &&
                    pattern.entry().equals(entry) && revision == pattern.revision() && pattern.available();
        }
        return source == null && port.isDistinct() && Objects.equals(entry, port.getPosition()) &&
                (entry != null || index == slot);
    }

    /** A distinct ordinary bus remains isolated. Only a dyed pattern may borrow ordinary inputs. */
    private boolean allowsOrdinary() {
        return slot < 0 || source != null && color != -1;
    }

    /** Used by ordered machine inputs, which retain their physical bus order. */
    public boolean includes(RecipeHandlerList port, int index) {
        if (port.isDistinct()) return slot >= 0 && matches(port, index);
        return allowsOrdinary() && (port.getColor() == color || port.getColor() == -1);
    }

    /** Power and other public capabilities bypass isolation individually, never on behalf of a material. */
    public List<IRecipeHandler<?>> handlers(IRecipeCapabilityHolder holder, RecipeCapability<?> capability) {
        if (capability.shouldBypassDistinct()) return holder.getCapabilitiesFlat(IO.IN, capability);
        var ports = holder.getCapabilitiesForIO(IO.IN);
        if (ports.size() == 1) {
            var only = ports.getFirst();
            if (slot >= 0 ? matches(only, 0) : includes(only, 0)) return only.getCapability(capability);
            return List.of();
        }

        var selected = new ObjectArrayList<IRecipeHandler<?>>(2);
        if (slot >= 0) {
            boolean found = false;
            for (int i = 0; i < ports.size(); i++) {
                var port = ports.get(i);
                if (!matches(port, i)) continue;
                selected.addAll(port.getCapability(capability));
                found = true;
                break;
            }
            if (!found || !allowsOrdinary()) return selected;
        }
        addOrdinary(ports, capability, color, selected);
        if (color != -1) addOrdinary(ports, capability, -1, selected);
        return selected;
    }

    /** Uses the actual input handlers, keeping competing ingredients and catalysts in one simulation. */
    public static int limit(IRecipeCapabilityHolder holder, GTRecipe recipe, RecipeCapability<?> capability,
                            int limit, boolean tick) {
        var entries = (tick ? recipe.tickInputs : recipe.inputs).get(capability);
        if (entries == null || entries.isEmpty()) return limit;
        var route = recipe.getInputRoute();
        if (route == null) {
            int best = 0;
            for (var candidate : candidates(holder)) {
                best = Math.max(best, limit(holder, recipe.copyFor(candidate), capability, limit, tick));
                if (best == limit) break;
            }
            return best;
        }
        var handlers = route.handlers(holder, capability);
        if (handlers.isEmpty()) return 0;
        long runs = recipe.getTotalRuns();
        if (runs < 1) return 0;
        for (var entry : entries) {
            if (entry.units != 1) return 0;
            if (entry.chance == 0) continue;
            int amount;
            if (entry.content instanceof SizedIngredient item) {
                var custom = item.ingredient().getCustomIngredient();
                if (custom instanceof IntCircuitIngredient) continue;
                amount = custom instanceof IntProviderIngredient provider ? provider.getCountProvider().getMaxValue() :
                        item.count();
            } else {
                var fluid = (SizedFluidIngredient) entry.content;
                amount = fluid.ingredient() instanceof IntProviderFluidIngredient provider ?
                        provider.getCountProvider().getMaxValue() : fluid.amount();
            }
            if (amount > 0) {
                int max = Integer.MAX_VALUE / amount;
                limit = Math.min(limit, entry.isChanced() ? (int) (max / runs) : max);
            }
        }
        var inputs = new ObjectArrayList<>(entries.size());
        int low = 0;
        int trial = limit;
        while (low < limit) {
            inputs.clear();
            for (var entry : entries) {
                boolean fixed = entry.chance == 0 || entry.content instanceof SizedIngredient item &&
                        item.ingredient().getCustomIngredient() instanceof IntCircuitIngredient;
                long copies = entry.isChanced() ? runs * trial : trial;
                inputs.add(fixed ? entry.content : entry.repeated(capability, copies).content);
            }
            List<?> left = inputs;
            for (var handler : handlers) {
                left = handler.handleRecipe(IO.IN, recipe, left, true);
                if (left.isEmpty()) break;
            }
            if (left.isEmpty()) low = trial;
            else limit = trial - 1;
            trial = limit - (limit - low) / 2;
        }
        return low;
    }

    private static void addOrdinary(List<RecipeHandlerList> ports, RecipeCapability<?> capability, int color,
                                    ObjectList<IRecipeHandler<?>> selected) {
        for (var port : ports) {
            if (port.isDistinct() || port.getColor() != color) continue;
            selected.addAll(port.getCapability(capability));
        }
    }
}
