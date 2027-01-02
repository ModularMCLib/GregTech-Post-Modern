package com.modularmc.gtpm.api.recipe.handler;

import com.modularmc.gtpm.api.capability.recipe.FluidRecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.IRecipeCapabilityHolder;
import com.modularmc.gtpm.api.capability.recipe.IRecipeHandler;
import com.modularmc.gtpm.api.capability.recipe.ItemRecipeCapability;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;
import com.modularmc.gtpm.api.machine.feature.IRecipeLogicMachine;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.GTRecipeType;
import com.modularmc.gtpm.api.recipe.content.Content;
import com.modularmc.gtpm.api.recipe.ingredient.IntCircuitIngredient;
import com.modularmc.gtpm.api.sync_system.annotations.SaveField;
import com.modularmc.gtpm.api.sync_system.managed.ISyncAnnotated;

import com.modularmc.mmclutils.utils.MathUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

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

    // Search constraints belong to this attempt, never to the saved identity of a running job.
    private @Nullable GTRecipeType recipeType;
    private @Nullable Identifier lockedRecipe;

    public InputRoute() {}

    /** Type overrides are local to this entry and may never grant an unsupported machine mode. */
    public GTRecipeType typeOr(GTRecipeType fallback) {
        return recipeType == null ? fallback : recipeType;
    }

    /** Rejects incompatible candidates before calculating modifiers or probing an inventory. */
    public boolean permits(GTRecipe recipe) {
        return (recipeType == null || recipeType == recipe.recipeType) &&
                (lockedRecipe == null || lockedRecipe.equals(recipe.id));
    }

    private static boolean supports(IRecipeLogicMachine machine, GTRecipeType type) {
        if (machine.getRecipeType() == type) return true;
        for (var allowed : machine.getRecipeTypes()) if (allowed == type) return true;
        return false;
    }

    private InputRoute(int color) {
        this.color = color;
    }

    private static @Nullable InputRoute isolatedInput(IRecipeCapabilityHolder holder, RecipeHandlerList port) {
        var type = port.recipeType();
        if (type != null && holder instanceof IRecipeLogicMachine machine && !supports(machine, type)) return null;
        var route = new InputRoute(port.getColor());
        route.recipeType = type;
        return route;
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
                if (!pattern.available() || !pattern.enabled()) continue;
                boolean occupied = pattern.occupied();
                if (!occupied && (pattern.slot() != 0 || !pattern.hasSharedInputs())) continue;
                var route = isolatedInput(holder, port);
                if (route == null) continue;
                route.lockedRecipe = pattern.lockedRecipe();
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
                var route = isolatedInput(holder, port);
                if (route == null) continue;
                if (result == null) result = new ObjectArrayList<>();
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

    /** Resolve live handlers once for a transfer or for all trials of one parallel calculation. */
    public Targets targets(IRecipeCapabilityHolder holder, RecipeCapability<?> capability) {
        if (holder instanceof OrderedRecipeInput machine) {
            var ordered = machine.orderedInputs(this, capability);
            if (ordered != null) return new Targets(capability, ordered, true);
        }
        return new Targets(capability, handlers(holder, capability), false);
    }

    /**
     * Borrowed stacks for a dynamic recipe. One search may reuse these lists on successive routes.
     * A recipe factory must not mutate the stacks or keep the lists after returning.
     */
    public static final class Materials {

        private final IRecipeCapabilityHolder holder;
        private final ObjectArrayList<ItemStack> items = new ObjectArrayList<>();
        private final ObjectArrayList<FluidInput> fluids = new ObjectArrayList<>();
        private InputRoute route = UNDYED;
        private boolean itemsRead;
        private boolean fluidsRead;

        public Materials(IRecipeCapabilityHolder holder) {
            this.holder = holder;
        }

        public void select(InputRoute route) {
            this.route = route;
            itemsRead = fluidsRead = false;
        }

        public ObjectList<ItemStack> items() {
            if (!itemsRead) {
                items.clear();
                for (var handler : route.handlers(holder, ItemRecipeCapability.CAP)) {
                    for (var entry : handler.getContents()) {
                        if (entry instanceof ItemStack stack && !stack.isEmpty()) items.add(stack);
                    }
                }
                itemsRead = true;
            }
            return items;
        }

        public record FluidInput(FluidResource resource, long amount) {}

        public ObjectList<FluidInput> fluids() {
            if (!fluidsRead) {
                fluids.clear();
                for (var handler : route.handlers(holder, FluidRecipeCapability.CAP)) {
                    if (handler instanceof ResourceHandler<?> storage) {
                        for (int i = 0; i < storage.size(); i++) {
                            if (storage.getResource(i) instanceof FluidResource fluid && !fluid.isEmpty()) {
                                fluids.add(new FluidInput(fluid, storage.getAmountAsLong(i)));
                            }
                        }
                    } else {
                        for (var entry : handler.getContents()) {
                            if (entry instanceof FluidStack stack && !stack.isEmpty()) {
                                fluids.add(new FluidInput(FluidResource.of(stack), stack.getAmount()));
                            }
                        }
                    }
                }
                fluidsRead = true;
            }
            return fluids;
        }
    }

    /** The scratch list is local to a single check or transfer on the owning level thread. */
    public static final class Targets {

        private final RecipeCapability<?> capability;
        private final List<IRecipeHandler<?>> handlers;
        @Getter
        private final boolean ordered;
        private final ObjectArrayList<Object> requests;

        private Targets(RecipeCapability<?> capability, List<IRecipeHandler<?>> handlers, boolean ordered) {
            this.capability = capability;
            this.handlers = handlers;
            this.ordered = ordered;
            this.requests = new ObjectArrayList<>(ordered ? 0 : 1);
        }

        /** Preview reserves the complete demand. Execution receives only the ingredients that actually rolled. */
        public boolean transfer(GTRecipe recipe, List<Content> entries, boolean simulate) {
            return transfer(recipe, entries, simulate, 1);
        }

        private boolean transfer(GTRecipe recipe, List<Content> entries, boolean simulate, long parallel) {
            requests.clear();
            ObjectArrayList<Content> bulk = null;
            ObjectArrayList<Content> catalysts = null;
            for (int i = 0; i < entries.size(); i++) {
                var entry = entries.get(i).resolve(simulate);
                if (entry == null) continue;
                if (simulate && (parallel > 1 || entry.isChanced()) && entry.chance != 0 &&
                        !(entry.content instanceof SizedIngredient item &&
                                item.ingredient().getCustomIngredient() instanceof IntCircuitIngredient)) {
                    long copies = entry.isChanced() ?
                            MathUtils.saturatedMultiplyNonNegative(recipe.getTotalRuns(), parallel) : parallel;
                    entry = entry.repeated(capability, copies);
                }
                if (simulate && !ordered && entry.chance == 0 && entry.tierChanceBoost == 0 &&
                        (catalysts != null || hasCatalystSlots())) {
                    if (catalysts == null) catalysts = new ObjectArrayList<>();
                    catalysts.add(entry);
                    continue;
                }
                if (ordered) {
                    int index = entry.portIndex < 0 ? i : entry.portIndex;
                    if (index >= handlers.size()) return false;
                    var handler = handlers.get(index);
                    var left = entry.units == 1 ?
                            handler.handleRecipe(IO.IN, recipe, List.of(entry.content), simulate) :
                            extract(handler, recipe, List.of(entry), simulate);
                    if (!left.isEmpty()) return false;
                } else if (bulk == null && entry.units == 1) {
                    requests.add(entry.content);
                } else {
                    // Keep the sized fast path until the first wide demand. Earlier entries must still
                    // compete with it in the same simulation, including non-consumable catalysts.
                    if (bulk == null) {
                        bulk = new ObjectArrayList<>(entries.size());
                        for (var request : requests) bulk.add(new Content(request, 1, 1, 0));
                    }
                    bulk.add(entry);
                }
            }
            if (ordered) return true;
            if (catalysts != null) {
                List<Content> remaining = catalysts;
                for (var handler : handlers) {
                    if (handler instanceof BulkRecipeInput port && port.catalystsOnly()) {
                        remaining = port.extractBulk(remaining, true);
                        if (remaining.isEmpty()) break;
                    }
                }
                if (!remaining.isEmpty()) {
                    if (bulk == null) {
                        bulk = new ObjectArrayList<>(requests.size() + remaining.size());
                        for (var request : requests) bulk.add(new Content(request, 1, 1, 0));
                    }
                    bulk.addAll(remaining);
                }
            }
            if (bulk != null) {
                List<Content> left = bulk;
                for (var handler : handlers) {
                    if (handler instanceof BulkRecipeInput port && port.catalystsOnly()) continue;
                    left = extract(handler, recipe, left, simulate);
                    if (left.isEmpty()) return true;
                }
                return false;
            }
            List<?> left = requests;
            for (var handler : handlers) {
                if (left.isEmpty()) break;
                if (handler instanceof BulkRecipeInput port && port.catalystsOnly()) continue;
                left = handler.handleRecipe(IO.IN, recipe, left, simulate);
            }
            return left.isEmpty();
        }

        private boolean hasCatalystSlots() {
            for (var handler : handlers) {
                if (handler instanceof BulkRecipeInput port && port.catalystsOnly()) return true;
            }
            return false;
        }

        /** One fixed demand has no competing ingredients. The simulated remainder gives the exact run count. */
        private long singleLimit(Content entry, long amount, long limit) {
            long requested = amount * limit;
            List<Content> left = List.of(entry.withAmount(requested));
            for (var handler : handlers) {
                if (!(handler instanceof BulkRecipeInput input)) return -1;
                if (input.catalystsOnly()) continue;
                left = input.extractBulk(left, true);
                if (left.isEmpty()) return limit;
            }
            return (requested - left.getFirst().amount()) / amount;
        }

        private static List<Content> extract(IRecipeHandler<?> handler, GTRecipe recipe, List<Content> demands,
                                             boolean simulate) {
            return handler instanceof BulkRecipeInput input ? input.extractBulk(demands, simulate) :
                    handler.handleSized(IO.IN, recipe, demands, simulate);
        }
    }

    /** Power and other public capabilities bypass isolation individually, never on behalf of a material. */
    private List<IRecipeHandler<?>> handlers(IRecipeCapabilityHolder holder, RecipeCapability<?> capability) {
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
    public static long limit(IRecipeCapabilityHolder holder, GTRecipe recipe, RecipeCapability<?> capability,
                             long limit, boolean tick) {
        var entries = (tick ? recipe.tickInputs : recipe.inputs).get(capability);
        if (entries == null || entries.isEmpty()) return limit;
        var route = recipe.getInputRoute();
        if (route == null) {
            long best = 0;
            for (var candidate : candidates(holder)) {
                if (!candidate.permits(recipe)) continue;
                best = Math.max(best, limit(holder, recipe.copyFor(candidate), capability, limit, tick));
                if (best == limit) break;
            }
            return best;
        }
        var targets = route.targets(holder, capability);
        if (targets.handlers.isEmpty()) return 0;
        long runs = recipe.getTotalRuns();
        if (runs < 1) return 0;
        for (var entry : entries) {
            if (entry.chance == 0 || entry.content instanceof SizedIngredient item &&
                    item.ingredient().getCustomIngredient() instanceof IntCircuitIngredient)
                continue;
            var range = entry.range();
            long amount = range == null ? entry.amount() :
                    MathUtils.saturatedMultiplyNonNegative(range.maxInclusive(), entry.units);
            if (amount > 0) {
                long max = Long.MAX_VALUE / amount;
                long copies = entry.isChanced() ? runs : 1;
                limit = Math.min(limit, max / copies);
                if (entries.size() == 1 && !targets.ordered && limit > 1) {
                    long available = targets.singleLimit(entry, amount * copies, limit);
                    if (available >= 0) return available;
                }
            }
        }
        long low = 0;
        long trial = limit;
        while (low < limit) {
            if (targets.transfer(recipe, entries, true, trial)) low = trial;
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
