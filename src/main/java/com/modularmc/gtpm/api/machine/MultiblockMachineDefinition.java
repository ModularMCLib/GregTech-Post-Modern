package com.modularmc.gtpm.api.machine;

import com.modularmc.gtpm.api.machine.feature.multiblock.IMultiPart;
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine;
import com.modularmc.gtpm.api.multiblock.pattern.match.MultiBlockPattern;
import com.modularmc.gtpm.api.recipe.modifier.BuiltInParallel;
import com.modularmc.gtpm.data.pattern.StructurePatternRegistry;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.apache.commons.lang3.function.TriFunction;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

@NullMarked
public class MultiblockMachineDefinition extends MachineDefinition {

    @Getter
    @Setter
    private boolean generator;
    @Getter
    @Setter
    private @Nullable BuiltInParallel<?> builtInParallel;
    // Freeze registration order before the reload workers start. Only an individual pattern can change later.
    private final Object2ObjectArrayMap<String, PatternFactory> patternFactories = new Object2ObjectArrayMap<>(1);
    @Getter
    private final Set<String> structureNames = Collections.unmodifiableSet(patternFactories.keySet());
    @Getter
    private List<String> structureOrder = List.of();
    private Object2ObjectMap<String, List<String>> structureDependencies = Object2ObjectMaps.emptyMap();
    /**
     * Set this to false only if your multiblock is set up such that it could have a wall-shared controller.
     */
    @Getter
    @Setter
    private boolean allowFlip;
    @Getter
    @Setter
    private boolean renderXEIPreview;
    @Setter
    @Getter
    @Nullable
    private Supplier<ItemStack[]> recoveryItems;
    @Setter
    @Getter
    private Function<MultiblockControllerMachine, Comparator<IMultiPart>> partSorter;
    @Getter
    @Setter
    private TriFunction<MultiblockControllerMachine, IMultiPart, Direction, BlockState> partAppearance;
    @Getter
    @Setter
    private BiConsumer<MultiblockControllerMachine, List<Component>> additionalDisplay;

    public MultiblockMachineDefinition(ResourceLocation id) {
        super(id);
    }

    public void setPatternFactory(String structureName,
                                  Function<MultiblockMachineDefinition, MultiBlockPattern> patternFactory) {
        if (patternFactories.put(structureName, new PatternFactory(patternFactory)) == null) {
            structureOrder = buildStructureOrder();
        }
        StructurePatternRegistry.registerJavaDefinition(this, structureName);
    }

    @RequiredArgsConstructor
    private static final class PatternFactory {

        private final Function<MultiblockMachineDefinition, MultiBlockPattern> factory;
        private final AtomicReference<@Nullable MultiBlockPattern> published = new AtomicReference<>();
    }

    public MultiBlockPattern getPattern(String structureName) {
        var published = requirePatternFactory(structureName).published;
        var cached = published.get();
        if (cached != null) return cached;
        var resolved = StructurePatternRegistry.resolvePattern(this, structureName);
        // An asynchronous reload that finished while we were resolving must win over this first read.
        var existing = published.compareAndExchange(null, resolved);
        return existing == null ? resolved : existing;
    }

    public void reloadPattern(String structureName) {
        var published = requirePatternFactory(structureName).published;
        published.set(StructurePatternRegistry.resolvePattern(this, structureName));
    }

    public MultiBlockPattern createJavaPattern(String structureName) {
        return requirePatternFactory(structureName).factory.apply(this);
    }

    /** Batch building and demolition use the main structure first, then registration order. */
    private List<String> buildStructureOrder() {
        var order = new String[patternFactories.size()];
        String main = MultiblockControllerMachine.DEFAULT_STRUCTURE;
        int index = 0;
        if (patternFactories.containsKey(main)) order[index++] = main;
        for (String name : patternFactories.keySet()) {
            if (!main.equals(name)) order[index++] = name;
        }
        return ObjectImmutableList.of(order);
    }

    /**
     * Installs and validates direct structure dependencies after all patterns have been registered.
     */
    public void setStructureDependencies(Object2ObjectMap<String, List<String>> dependencies) {
        for (String structureName : dependencies.keySet()) {
            if (!patternFactories.containsKey(structureName)) {
                throw new IllegalArgumentException("Unknown structure dependency owner '" + structureName +
                        "' in " + getId());
            }
        }
        var validated = new Object2ObjectArrayMap<String, List<String>>(patternFactories.size());
        for (String structureName : getStructureOrder()) {
            List<String> required = List.copyOf(dependencies.getOrDefault(structureName, List.of()));
            if (new ObjectOpenHashSet<>(required).size() != required.size()) {
                throw new IllegalArgumentException("Duplicate required structure for '" + structureName + "' in " +
                        getId());
            }
            for (String dependency : required) {
                if (!patternFactories.containsKey(dependency)) {
                    throw new IllegalArgumentException("Unknown required structure '" + dependency + "' for '" +
                            structureName + "' in " + getId());
                }
                if (structureName.equals(dependency)) {
                    throw new IllegalArgumentException("Structure '" + structureName + "' cannot require itself in " +
                            getId());
                }
            }
            validated.put(structureName, required);
        }
        validateDependencyGraph(validated);
        structureDependencies = validated;
    }

    /**
     * Returns direct dependencies in their declaration order.
     */
    public List<String> getStructureDependencies(String structureName) {
        requirePatternFactory(structureName);
        return structureDependencies.getOrDefault(structureName, List.of());
    }

    /**
     * Returns the transitive dependency closure in machine definition order.
     */
    public List<String> getRequiredStructures(String structureName) {
        requirePatternFactory(structureName);
        var required = new ObjectOpenHashSet<String>(patternFactories.size());
        collectDependencies(structureName, required);
        return getStructureOrder().stream().filter(required::contains).toList();
    }

    private PatternFactory requirePatternFactory(String structureName) {
        var factory = this.patternFactories.get(structureName);
        if (factory == null) {
            throw new IllegalArgumentException("Unknown multiblock structure '" + structureName + "' for " + getId());
        }
        return factory;
    }

    private void collectDependencies(String structureName, Set<String> required) {
        for (String dependency : structureDependencies.getOrDefault(structureName, List.of())) {
            if (required.add(dependency)) {
                collectDependencies(dependency, required);
            }
        }
    }

    private void validateDependencyGraph(Object2ObjectMap<String, List<String>> dependencies) {
        var visiting = new ObjectOpenHashSet<String>(dependencies.size());
        var visited = new ObjectOpenHashSet<String>(dependencies.size());
        for (String structureName : getStructureOrder()) {
            validateDependencyNode(structureName, dependencies, visiting, visited);
        }
    }

    private void validateDependencyNode(String structureName, Object2ObjectMap<String, List<String>> dependencies,
                                        Set<String> visiting, Set<String> visited) {
        if (visited.contains(structureName)) return;
        if (!visiting.add(structureName)) {
            throw new IllegalArgumentException("Cyclic structure dependency at '" + structureName + "' in " +
                    getId());
        }
        for (String dependency : dependencies.getOrDefault(structureName, List.of())) {
            validateDependencyNode(dependency, dependencies, visiting, visited);
        }
        visiting.remove(structureName);
        visited.add(structureName);
    }
}
