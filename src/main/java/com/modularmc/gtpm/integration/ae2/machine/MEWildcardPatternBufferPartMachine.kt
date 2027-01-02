package com.modularmc.gtpm.integration.ae2.machine

import com.modularmc.gtpm.api.blockentity.BlockEntityCreationInfo
import com.modularmc.gtpm.api.capability.recipe.ItemRecipeCapability
import com.modularmc.gtpm.api.data.chemical.ChemicalHelper
import com.modularmc.gtpm.api.data.chemical.material.Material
import com.modularmc.gtpm.api.data.chemical.material.stack.MaterialEntry
import com.modularmc.gtpm.api.recipe.GTRecipeDefinition
import com.modularmc.gtpm.api.recipe.GTRecipeType
import com.modularmc.gtpm.api.recipe.content.Content
import com.modularmc.gtpm.api.sync_system.TrackedObjectSet
import com.modularmc.gtpm.api.sync_system.annotations.SaveField
import com.modularmc.gtpm.api.sync_system.annotations.SyncToClient
import com.modularmc.gtpm.api.sync_system.rpc.RPCMethod

import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.RecipeInput
import net.minecraft.world.item.crafting.display.SlotDisplayContext
import net.neoforged.neoforge.common.crafting.SizedIngredient
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient
import net.neoforged.neoforge.transfer.fluid.FluidUtil
import net.neoforged.neoforge.transfer.item.ItemUtil

import appeng.api.crafting.IPatternDetails
import appeng.api.crafting.PatternDetailsHelper
import appeng.api.stacks.AEFluidKey
import appeng.api.stacks.AEItemKey
import appeng.api.stacks.AEKey
import appeng.api.stacks.GenericStack
import appeng.api.stacks.KeyCounter
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import it.unimi.dsi.fastutil.objects.ObjectList
import it.unimi.dsi.fastutil.objects.ObjectSet

/** 用实际配方验证样板材料替换，只发布验证通过的样板。*/
class MEWildcardPatternBufferPartMachine(info: BlockEntityCreationInfo) : MEPatternBufferPartMachine(info, 1, false) {
	private val expansions = Object2ObjectLinkedOpenHashMap<IPatternDetails, Identifier>()

	@SaveField
	@SyncToClient
	private val excluded: ObjectSet<String> = TrackedObjectSet()

	@SaveField
	private var activeRecipe = ""

	@SyncToClient
	var materials: Array<ItemStack> = emptyArray()
		private set
	private var dirty = true

	init {
		getCircuitInventory().addChangedListener(::queuePatternSync)
		slotCircuits[0].addChangedListener(::queuePatternSync)
		slotItems[0].addChangedListener(::queuePatternSync)
		slotFluids[0].addChangedListener(::queuePatternSync)
		shareInventory.addChangedListener(::queuePatternSync)
		shareTank.addChangedListener(::queuePatternSync)
	}

	protected override fun queuePatternSync() {
		dirty = true
		super.queuePatternSync()
	}

	override fun getAvailablePatterns(): ObjectList<IPatternDetails> {
		if (dirty) rebuild()
		return ObjectArrayList<IPatternDetails>(expansions.keys)
	}

	private fun rebuild() {
		dirty = false
		expansions.clear()
		val outputs = ObjectArrayList<ItemStack>()
		val template = super.getAvailablePatterns().firstOrNull()
		val primary = template?.primaryOutput?.what() as? AEItemKey
		val level = level
		if (template != null && primary != null && level is ServerLevel) {
			val reference: MaterialEntry = ChemicalHelper.getMaterialEntry(primary.getItem())
			if (!reference.isEmpty()) {
				val selected = super.slotMode(0, this)
				val context = SlotDisplayContext.fromLevel(level)
				for (type in availableModes()) {
					if (selected != null && type !== selected) continue
					for (holder in level.recipeAccess().recipeMap().byType<RecipeInput, GTRecipeDefinition>(type)) {
						val recipe = holder.value()
						val products = recipe.outputs.get(ItemRecipeCapability.CAP)
						if (products == null || products.isEmpty()) continue
						val product = (products.first().content as SizedIngredient).ingredient().display().resolveForFirstStack(context)
						if (product.isEmpty) continue
						val target = ChemicalHelper.getMaterialEntry(product.item)
						if (target.isEmpty() || target.tagPrefix !== reference.tagPrefix) continue
						val inputs = ObjectArrayList<GenericStack>()
						for (input in template.getInputs()) {
							val choices = input.getPossibleInputs()
							if (choices.size == 0) break
							val stack: GenericStack = choices[0]
							val key: AEKey? = replace(stack.what(), reference.material, target.material)
							if (key == null || input.getMultiplier() < 1 || stack.amount() > Long.MAX_VALUE / input.getMultiplier()) break
							inputs.add(GenericStack(key, stack.amount() * input.getMultiplier()))
						}
						if (inputs.size != template.getInputs().size || !matches(recipe, inputs)) continue
						val result = ObjectArrayList<GenericStack>()
						for (output in template.getOutputs()) {
							val key: AEKey? = replace(output.what(), reference.material, target.material)
							if (key == null) break
							result.add(GenericStack(key, output.amount()))
						}
						if (result.size != template.getOutputs().size || !matchesOutputs(recipe, result)) continue
						val expanded = PatternDetailsHelper.decodePattern(
							PatternDetailsHelper.encodeProcessingPattern(inputs, result),
							getLevel(),
						)
						if (expanded == null || expansions.containsKey(expanded)) continue
						outputs.add(product.copyWithCount(1))
						if (!isExcluded(product)) expansions.put(expanded, holder.id().identifier())
					}
					if (!outputs.isEmpty()) break
				}
			}
		}
		materials = outputs.toTypedArray()
	}

	private fun matches(recipe: GTRecipeDefinition, inputs: List<GenericStack>): Boolean {
		val rest = ObjectArrayList<GenericStack>(inputs)
		for (list in recipe.inputs.values) {
			for (entry in list) {
				if (entry.chance == 0) {
					if (!hasCatalyst(entry)) return false
				} else if (!consume(rest, entry)) {
					return false
				}
			}
		}
		return rest.isEmpty()
	}

	private fun hasCatalyst(entry: Content): Boolean {
		val content = entry.content
		if (content is SizedIngredient) {
			for (handler in ObjectList.of(
				getCircuitInventory(),
				slotCircuits[0],
				slotItems[0],
				shareInventory,
			)) {
				for (i in 0..<handler.size()) {
					val stack = ItemUtil.getStack(handler, i)
					if (stack.getCount() >= entry.amount() && content.ingredient().test(stack)) return true
				}
			}
		} else if (content is SizedFluidIngredient) {
			for (handler in ObjectList.of(slotFluids[0], shareTank)) {
				for (tank in handler.getStorages()) {
					if (tank.getAmountAsLong(0) >= entry.amount() && content.ingredient()
							.test(FluidUtil.getStack(tank, 0))
					) {
						return true
					}
				}
			}
		}
		return false
	}

	fun isExcluded(stack: ItemStack): Boolean = excluded
		.contains(ChemicalHelper.getMaterialEntry(stack.getItem()).material.getResourceLocation().toString())

	@RPCMethod
	fun toggleMaterial(index: Int, expected: ItemStack) {
		if (index < 0 || index >= materials.size || !ItemStack.isSameItemSameComponents(
				materials[index],
				expected,
			)
		) {
			return
		}
		val name = ChemicalHelper.getMaterialEntry(expected.getItem()).material.getResourceLocation().toString()
		if (!excluded.remove(name)) excluded.add(name)
		queuePatternSync()
	}

	override fun routeRecipe(index: Int, entry: MEPatternPartMachine): Identifier? = if (activeRecipe.isEmpty()) null else Identifier.tryParse(activeRecipe)

	override fun slotMode(index: Int, entry: MEPatternPartMachine): GTRecipeType? {
		val selected = entry.selectedMode()
		if (selected != null) return selected
		val active = routeRecipe(index, entry)
		return if (active == null) super.slotMode(index, entry) else lookupType(active)
	}

	override fun pushPattern(patternDetails: IPatternDetails, inputHolder: Array<KeyCounter>): Boolean {
		if (!isFormed() || !mainNode.isActive() || !checkInput(inputHolder)) return false
		if (dirty) rebuild()
		val id = expansions[patternDetails] ?: return false
		val slot = internalInventory[0]
		if ((!slot.isItemEmpty || !slot.isFluidEmpty) && id.toString() != activeRecipe) return false
		activeRecipe = id.toString()
		slot.pushPattern(patternDetails, inputHolder)
		return true
	}

	companion object {
		private fun replace(key: AEKey, source: Material, target: Material): AEKey? {
			if (key is AEItemKey) {
				val entry = ChemicalHelper.getMaterialEntry(key.getItem())
				if (!entry.isEmpty() && entry.material === source) {
					val stack = ChemicalHelper.get(entry.tagPrefix, target)
					return if (stack.isEmpty()) null else AEItemKey.of(stack)
				}
			}
			return key
		}

		private fun matchesOutputs(recipe: GTRecipeDefinition, outputs: List<GenericStack>): Boolean {
			val rest = ObjectArrayList<GenericStack>(outputs)
			for (list in recipe.outputs.values) {
				for (entry in list) if (entry.chance != entry.maxChance || !consume(rest, entry)) return false
			}
			return rest.isEmpty()
		}

		private fun consume(stacks: MutableList<GenericStack>, entry: Content): Boolean {
			for (i in stacks.indices) {
				val stack = stacks.get(i)
				if (stack.amount() < entry.amount()) continue
				val key = stack.what()
				val matches = when (val content = entry.content) {
					is SizedIngredient -> key is AEItemKey && content.ingredient().test(key.toStack())
					is SizedFluidIngredient -> key is AEFluidKey && content.ingredient().test(key.toStack(1))
					else -> false
				}
				if (matches) {
					if (stack.amount() == entry.amount()) {
						stacks.removeAt(i)
					} else {
						stacks.set(i, GenericStack(stack.what(), stack.amount() - entry.amount()))
					}
					return true
				}
			}
			return false
		}
	}
}
