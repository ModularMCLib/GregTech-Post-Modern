package com.modularmc.gtpm.integration.xei.multiblock

import com.modularmc.gtpm.api.machine.MultiblockMachineDefinition
import com.modularmc.gtpm.api.machine.multiblock.MultiblockControllerMachine
import com.modularmc.gtpm.api.multiblock.autobuild.MaterialKey
import com.modularmc.gtpm.api.multiblock.autobuild.batch.BatchRequest
import com.modularmc.gtpm.api.multiblock.autobuild.batch.BuildScope
import com.modularmc.gtpm.api.multiblock.autobuild.batch.StructureRequest
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner
import com.modularmc.gtpm.api.multiblock.preview.PatternGenerationGuard
import com.modularmc.gtpm.api.multiblock.preview.StructurePreview
import com.modularmc.gtpm.data.pattern.StructurePatternRegistry.generation
import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.Trans
import com.modularmc.registrate.localization.annotation.Translation
import it.unimi.dsi.fastutil.objects.*
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.ItemStack
import kotlin.concurrent.Volatile

/**
 * Shared recipe data. Live configuration and solved previews belong to the client thread; candidate indexing
 * may run on a recipe viewer's loading worker and never creates a UI or enumerates structure variants.
 */
@Trans(
    key = "gtpm.multiblock.title",
    source = "Multiblock Pattern",
    translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "多方块结构")]
)
class MultiblockInfo(val definition: MultiblockMachineDefinition) {
    private val requests = Object2ObjectLinkedOpenHashMap<String, StructureRequest>()
    private val selectedNames = ObjectLinkedOpenHashSet<String>()
    private var preview: PatternGenerationGuard.Resolution<StructurePreview>? = null

    @Volatile
    private var inputs: PatternGenerationGuard.Resolution<ObjectList<MaterialKey>>? = null
    private var generation = -1L
    var isResuming = false
    private var casingsOnly = true
    var isNoHatchMode: Boolean
        get() {
            initialize()
            return casingsOnly
        }
        set(value) {
            initialize()
            casingsOnly = value
            preview = null
        }

    val structures: Object2ObjectMap<String, StructureRequest>
        get() {
            initialize()
            return requests
        }
    val included: ObjectSet<String>
        get() {
            initialize()
            return selectedNames
        }

    fun reset() {
        generation = -1
        preview = null
    }

    fun setStructure(structure: StructureRequest) {
        initialize()
        val tiers = Object2ObjectLinkedOpenHashMap<String, ResourceLocation>()
        for ((group, values) in BatchPlanner().activeTierChoiceOptions(definition, structure)) {
            tiers[group] = structure.tierChoices[group]?.takeIf { it in values } ?: values.first()
        }
        // A structural grade applies to all included structures using that grade group.
        for ((name, old) in requests) {
            if (name == structure.structureName || name !in selectedNames) continue
            var updated = old
            for ((group, id) in tiers) {
                if (group in old.tierChoices && old.tierChoices[group] != id) updated = updated.withTierChoice(group, id)
            }
            if (updated !== old) requests[name] = updated
        }
        requests[structure.structureName] = StructureRequest(
            structure.structureName, structure.repetitions, tiers, structure.flipMode, structure.mode, structure.choices
        )
        preview = null
    }

    fun setIncluded(name: String, selected: Boolean) {
        initialize()
        if (selected) {
            selectedNames.add(name)
            selectedNames.addAll(definition.getRequiredStructures(name))
        } else {
            selectedNames.remove(name)
        }
        preview = null
    }

    private fun initialize() {
        val current = generation()
        if (generation == current) return
        requests.clear()
        selectedNames.clear()
        val planner = BatchPlanner()
        for (name in definition.structureOrder) requests[name] = planner.defaultStructureOptions(definition, name)
        selectedNames.add(MultiblockControllerMachine.DEFAULT_STRUCTURE)
        selectedNames.addAll(definition.getRequiredStructures(MultiblockControllerMachine.DEFAULT_STRUCTURE))
        generation = current
        casingsOnly = true
        preview = null
    }

    fun resolvePreview(): PatternGenerationGuard.Resolution<StructurePreview> {
        preview?.takeIf { it.generation == generation() }?.let { return it }
        val resolved = PatternGenerationGuard.resolve(::generation) { attempt ->
            if (attempt > 0) generation = -1
            initialize()
            val batch = ObjectArrayList<StructureRequest>(selectedNames.size)
            for (name in definition.structureOrder) if (name in selectedNames) batch.add(requests.getValue(name))
            val plan = BatchPlanner().resolveCanonical(
                definition, BatchRequest(ObjectImmutableList(batch), BuildScope.FILL, isNoHatchMode, ObjectList.of())
            )
            val result = StructurePreview.canonical(definition.id, plan)
            val materials = ObjectArrayList(result.materials)
            materials.addFirst(StructurePreview.Material(ObjectList.of(definition.asStack()), 1, 0, 0, false, ObjectList.of()))
            StructurePreview(
                result.definitionId, result.fingerprint, result.availabilityKnown, result.structures, result.cells, ObjectImmutableList(materials)
            )
        }
        generation = resolved.generation
        preview = resolved
        return resolved
    }

    val materials: ObjectList<StructurePreview.Material>
        get() = resolvePreview().value.materials

    val potentialInputs: ObjectList<MaterialKey>
        /** All possible item keys for the native coarse index; exact usage is resolved only when queried.  */
        get() {
            val cached = inputs
            if (cached != null && cached.generation == generation()) return cached.value
            val resolved = PatternGenerationGuard.resolve<ObjectList<MaterialKey>>(::generation) {
                val keys = ObjectLinkedOpenHashSet<MaterialKey>()
                keys.add(MaterialKey.of(definition.asStack()))
                for (structure in definition.structureOrder) {
                    for (predicate in definition.getPattern(structure).getAllPredicates()) {
                        for (candidate in predicate.getPreviewCandidates(definition)) {
                            val stack = candidate.blockInfo.itemStackForm
                            if (!stack.isEmpty) keys.add(MaterialKey.of(stack))
                        }
                    }
                }
                ObjectImmutableList(keys)
            }
            inputs = resolved
            return resolved.value
        }

    val outputs: ObjectList<ItemStack>
        get() = definition.structureOrder.stream().map { name ->
            val stack = definition.asStack()
            if (name != MultiblockControllerMachine.DEFAULT_STRUCTURE) {
                stack.set(DataComponents.CUSTOM_NAME, stack.hoverName.copy().append(" - ").append(Component.translatable(name)))
            }
            stack
        }.collect(ObjectImmutableList.toList())
}
