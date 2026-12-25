package com.modularmc.gtpm.api.gui.widget

import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI
import com.lowdragmc.lowdraglib2.gui.ui.UI
import com.lowdragmc.lowdraglib2.gui.ui.UIElement
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEventListener
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext
import com.lowdragmc.lowdraglib2.math.Size
import com.modularmc.gtpm.GTPM
import com.modularmc.gtpm.api.gui.GuiTextures
import com.modularmc.gtpm.api.gui.UITemplate
import com.modularmc.gtpm.api.gui.element.GTButtonElement
import com.modularmc.gtpm.api.gui.element.GTLabelElement
import com.modularmc.gtpm.api.machine.MultiblockMachineDefinition
import com.modularmc.gtpm.api.multiblock.autobuild.batch.StructureOperation
import com.modularmc.gtpm.api.multiblock.autobuild.batch.StructureRequest
import com.modularmc.gtpm.api.multiblock.autobuild.plan.BatchPlanner
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternAxis
import com.modularmc.gtpm.api.multiblock.preview.PreviewVisibility
import com.modularmc.gtpm.api.multiblock.preview.StructurePreview
import com.modularmc.gtpm.api.multiblock.structurepredicate.PatternPredicate
import com.modularmc.gtpm.api.multiblock.structurepredicate.PredicateRule
import com.modularmc.gtpm.client.gui.ClientMultiblockPreviewElement
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout.Companion.fit
import com.modularmc.gtpm.client.gui.multiblock.MultiblockOptions
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.action
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.button
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.displayName
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.label
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.parameterButton
import com.modularmc.gtpm.client.gui.multiblock.selection.PreviewMenu
import com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.text
import com.modularmc.gtpm.data.pattern.StructurePatternRegistry.generation
import com.modularmc.gtpm.integration.xei.multiblock.MultiblockInfo
import com.modularmc.registrate.localization.MinecraftLocale
import com.modularmc.registrate.localization.annotation.TransVariants
import com.modularmc.registrate.localization.annotation.Translation
import com.modularmc.registrate.localization.annotation.Variant
import com.mojang.blaze3d.systems.RenderSystem
import dev.vfyjxf.taffy.style.TaffyPosition
import it.unimi.dsi.fastutil.ints.IntArrayList
import it.unimi.dsi.fastutil.objects.*
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import net.neoforged.api.distmarker.Dist
import net.neoforged.api.distmarker.OnlyIn
import java.util.function.ObjIntConsumer
import java.util.function.UnaryOperator
import java.util.stream.Stream

/** A recipe-viewer page owns its local choices, controls and client scene.  */
@OnlyIn(Dist.CLIENT)
@TransVariants(
    keyPrefix = "gtpm.multiblock.configuration",
    value = [Variant(
        id = "parameters",
        source = "Options",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "参数")]
    ), Variant(
        id = "collapse",
        source = "Close",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "收起")]
    ), Variant(
        id = "flip_name",
        source = "Flip",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "翻转")]
    ), Variant(
        id = "measure.left",
        source = "Left radius",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "左侧距离")]
    ), Variant(
        id = "measure.right",
        source = "Right radius",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "右侧距离")]
    ), Variant(
        id = "measure.front",
        source = "Front radius",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "前侧距离")]
    ), Variant(
        id = "measure.back",
        source = "Back radius",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "后侧距离")]
    ), Variant(
        id = "measure.up",
        source = "Ceiling height",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "上方距离")]
    ), Variant(
        id = "measure.down",
        source = "Floor depth",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "下方距离")]
    ), Variant(
        id = "axis.depth",
        source = "Depth",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "深度")]
    ), Variant(
        id = "axis.height",
        source = "Height",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "高度")]
    ), Variant(
        id = "axis.width",
        source = "Width",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "宽度")]
    ), Variant(
        id = "casings",
        source = "No hatches",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "无舱室")]
    ), Variant(
        id = "casings_hint",
        source = "Skips hatches. Install required hatches by hand or turn this off before building.",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "跳过舱室。请手动补齐所需舱室，或关闭此选项再搭建。")]
    ), Variant(
        id = "compact",
        source = "Back",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "返回")]
    ), Variant(
        id = "dimension",
        source = "%s: %s",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "%s：%s")]
    ), Variant(
        id = "edit",
        source = "Choose blocks",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "选择方块")]
    ), Variant(
        id = "fullscreen",
        source = "Expand",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "全屏")]
    ), Variant(
        id = "hatch_tier",
        source = "Hatch tier",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "舱室等级")]
    ), Variant(
        id = "hidden",
        source = "Project",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "投影")]
    ), Variant(
        id = "me",
        source = "ME",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "ME")]
    ), Variant(
        id = "mode.build",
        source = "Build",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "搭建")]
    ), Variant(
        id = "mode.demolish",
        source = "Demolish",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "拆除")]
    ), Variant(
        id = "off",
        source = "OFF",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "关")]
    ), Variant(
        id = "on",
        source = "ON",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "开")]
    ), Variant(
        id = "repeat_axis",
        source = "Repeat along %s",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "重复方向：%s")]
    ), Variant(
        id = "repeat_range",
        source = "Range: %s–%s",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "范围：%s–%s")]
    ), Variant(
        id = "replace",
        source = "Replace",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "替换")]
    ), Variant(
        id = "required",
        source = "Required",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "必需")]
    ), Variant(
        id = "select",
        source = "Tiers and dimensions",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "等级与尺寸")]
    ), Variant(
        id = "selected",
        source = "Included",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "已选")]
    ), Variant(
        id = "title",
        source = "Structure",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "结构配置")]
    ), Variant(
        id = "toggle",
        source = "%s: %s",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "%s：%s")]
    ), Variant(
        id = "unselected",
        source = "Excluded",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "未选")]
    ), Variant(
        id = "variant",
        source = "Variant",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "样式")]
    ), Variant(
        id = "variant_index",
        source = "Variant %s / %s",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "样式 %s / %s")]
    ), Variant(
        id = "visible",
        source = "Hide",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "隐藏")]
    ), Variant(
        id = "world_preview",
        source = "Show or hide this structure at the bound controller",
        translations = [Translation(locale = MinecraftLocale.ZH_CN, text = "在绑定主机的对应位置显示或隐藏此结构")]
    )]
)
class PatternPreviewWidget private constructor(private val info: MultiblockInfo, private val expanded: Boolean) :
    UIElement() {
    private val definition: MultiblockMachineDefinition
    private val main = UIElement()
    private val preview: ClientMultiblockPreviewElement
    private val blocks: BlockChoiceList
    private val options = MultiblockOptions()
    private var optionsOpen = false
    private val pendingStructures: Object2ObjectMap<String, StructureRequest> =
        Object2ObjectLinkedOpenHashMap<String, StructureRequest>()
    private val title: GTLabelElement
    private val edit: GTButtonElement
    private val parameters = action(0, 0, 44, text("parameters"), Runnable { this.toggleOptions() })
    private val fullscreen: GTButtonElement
    private var selectedStructure = 0
    private var layout = MultiblockLayout.COMPACT
    private var observedGeneration: Long
    private var dimensionTicks = 0
    private var refreshOptions = false

    init {
        definition = info.definition
        UITemplate.setBounds<PatternPreviewWidget>(this, 0, 0, WIDTH, HEIGHT)
        getLayout().positionType(TaffyPosition.RELATIVE)
        setOverflowVisible(true)
        main.getStyle().backgroundTexture(GuiTextures.BACKGROUND)
        main.setOverflowVisible(false)
        addChild(main)
        val initial = info.resolvePreview()
        observedGeneration = initial.generation
        title = label(6, 6, 246, definition.getBlock().getName())
        main.addChild(title)
        preview = ClientMultiblockPreviewElement(180, 176, PreviewVisibility(initial.value), false)
        main.addChild(preview)
        edit = button(0, 0, 60, text("edit"))
        blocks = BlockChoiceList(preview, edit) { group, id ->
            changeStructure { it.withTierChoice(group, id) }
        }
        preview.setActions { menu ->
            preview.primaryCell()?.let { cell -> menu.item(PreviewMenu.text("inspect")) { showCandidates(cell) } }
            if (!edit.isActive) return@setActions
            blocks.actions(menu)
            menu.more(text("title"), ::settings)
        }
        options.setDisplay(false)
        main.addChild(options)
        fullscreen = button(0, 0, 40, text(if (expanded) "compact" else "fullscreen"))
        fullscreen.getStyle().tooltips(text(if (expanded) "compact" else "fullscreen"))
        fullscreen.setOnClick(UIEventListener { event: UIEvent ->
            if (expanded) Minecraft.getInstance().screen?.onClose()
            else openFullscreen()
            event.stopPropagation()
        })
        main.addChildren(edit, parameters, fullscreen)
        parameters.getStyle().zIndex(1)
        title.getStyle().zIndex(1)
        options.getStyle().zIndex(1)
        edit.getStyle().zIndex(1)
        fullscreen.getStyle().zIndex(1)
        rebuildOptions()
    }

    /** Starts a new recipe page with default choices, including when LDLib reuses its cached UI.  */
    fun reset() {
        if (info.isResuming) return
        info.reset()
        pendingStructures.clear()
        dimensionTicks = 0
        refreshOptions = false
        selectedStructure = 0
        optionsOpen = false
        options.setDisplay(false)
        options.verticalScroller.setNormalizedValue(0f)
        val resolved = info.resolvePreview()
        observedGeneration = resolved.generation
        preview.reset(resolved.value)
        layout.placePreview(preview, false, 0)
        rebuildOptions()
        edit.setActive(true)
    }

    private fun resize(screen: Size): Size {
        layout = fit(screen, expanded)
        layout.placePage(main, preview, optionsOpen, 0)
        rebuildOptions()
        return Size.of(layout.width, layout.height)
    }

    private fun structureName(): String {
        return definition.getStructureOrder().get(selectedStructure)
    }

    private fun showCandidates(selected: StructurePreview.Cell) {
        preview.clearCandidates()
        val seen = ReferenceOpenHashSet<PatternPredicate>()
        for (contribution in selected.contributions) {
            val request: StructureRequest = info.structures.getValue(contribution.structureName)
            val layout = definition.getPattern(contribution.structureName)
                .expandLayout(request.repetitions.toIntArray(), request.choices)
            val key = contribution.cellKey
            for (cell in layout.cells) {
                if (cell.unit != key.unitIndex || cell.repetition != key.repetition || cell.inner != key.innerSlice || cell.row != key.row || cell.column != key.column) continue
                val predicate = cell.predicate
                if (!seen.add(predicate)) break
                Stream.concat<PredicateRule>(predicate.common.stream(), predicate.limited.stream())
                    .forEach { rule: PredicateRule ->
                        for (choice in rule.getPreviewChoices(definition)) {
                            val items = choice.candidates.stream()
                                .map<ItemStack> { it.itemStackForm }
                                .filter { !it.isEmpty }
                                .collect(ObjectImmutableList.toList<ItemStack>())
                            val tips = ObjectArrayList<Component>(choice.getTooltips(predicate))
                            tips.addAll(rule.getToolTips(null))
                            preview.addCandidates(items, tips)
                        }
                    }
                break
            }
        }
    }

    private fun toggleOptions() {
        optionsOpen = !optionsOpen
        options.setDisplay(optionsOpen)
        parameterButton(parameters, optionsOpen)
        layout.placePreview(preview, optionsOpen, 0)
    }

    private fun settings(menu: PreviewMenu) {
        menu.item(text(if (optionsOpen) "collapse" else "parameters"), Runnable { this.toggleOptions() })
        menu.toggle(text("casings"), info.isNoHatchMode, Runnable { this.toggleCasings() })
        if (definition.isAllowFlip()) menu.toggle(text("flip_name"), structure().flipMode, Runnable { this.flip() })
        if (definition.getStructureOrder().size > 1) {
            var index = 0
            for (name in definition.getStructureOrder()) {
                val delta = index++ - selectedStructure
                menu.item(displayName(name), null, delta == 0, Runnable {
                    switchStructure(delta)
                    if (!optionsOpen) toggleOptions()
                })
            }
        }
    }

    private fun structure(): StructureRequest {
        val name = structureName()
        return pendingStructures[name] ?: info.structures.getValue(name)
    }

    private fun toggleCasings() {
        applyChange(Runnable { info.isNoHatchMode = !info.isNoHatchMode })
    }

    private fun flip() {
        changeStructure(UnaryOperator { value: StructureRequest -> value.withFlipMode(!value.flipMode) })
    }

    private fun rebuildOptions() {
        options.begin(layout.sidebar)
        val name = structureName()
        val structure = structure()
        val order = definition.getStructureOrder()
        if (order.size > 1) {
            options.step(
                displayName(name),
                Runnable { switchStructure(-1) },
                Runnable { switchStructure(1) },
                true,
                true
            )
            val selected = info.included.contains(name)
            val required = info.included.stream()
                .anyMatch { included: String ->
                    info.structures.getValue(included).mode == StructureOperation.BUILD &&
                            definition.getRequiredStructures(included).contains(name)
                }
            val locked = required || selected && info.included.size == 1
            options.row(
                text(if (locked) "required" else if (selected) "selected" else "unselected"),
                Runnable { applyChange(Runnable { info.setIncluded(name, !selected) }) }).setActive(!locked)
        }
        options.casings(info.isNoHatchMode, Runnable { this.toggleCasings() })
        if (definition.isAllowFlip()) {
            options.toggle(text("flip_name"), structure.flipMode, Runnable { this.flip() })
        }
        val pattern = definition.getPattern(name)
        options.parameters(
            pattern,
            structure.repetitions.toIntArray(),
            structure.choices,
            Reference2IntMaps.emptyMap<PatternAxis>(),
            ObjIntConsumer { dimension: MultiblockOptions.Dimension, value: Int ->
                val current = pendingStructures[name] ?: info.structures.getValue(name)
                val resized = pattern.resizeLayout(
                    current.repetitions.toIntArray(), current.choices,
                    dimension.index, value
                )
                pendingStructures.put(
                    name, BatchPlanner.normalizeChoices(
                        pattern,
                        current.withRepetitions(IntArrayList(resized))
                    )
                )
            },
            { key, value -> changeStructure { it.withChoice(key, value) } },
            { dimensionTicks = 5 })
        val choices = BatchPlanner().activeTierChoiceOptions(definition, info.structures.getValue(name))
        options.finish(layout.sideX(), layout.top(), layout.contentHeight())
        blocks.configure(choices, structure.tierChoices)
        layout.placeHeader(title, edit, parameters, fullscreen, true, optionsOpen, !choices.isEmpty())
    }

    private fun switchStructure(delta: Int) {
        selectedStructure = Math.floorMod(selectedStructure + delta, definition.getStructureOrder().size)
        options.verticalScroller.setNormalizedValue(0f)
        rebuildOptions()
    }

    private fun openFullscreen() {
        val client = Minecraft.getInstance()
        val parent = client.screen
        val root = PatternPreviewWidget(info, true)
        root.selectedStructure = selectedStructure
        root.optionsOpen = optionsOpen
        root.options.setDisplay(optionsOpen)
        root.preview.copyNavigationFrom(preview)
        root.pendingStructures.putAll(pendingStructures)
        root.dimensionTicks = dimensionTicks
        pendingStructures.clear()
        dimensionTicks = 0
        root.rebuildOptions()
        client.setScreen(object : ModularUIScreen(
            ModularUI.of(
                UI.of(
                    root,
                    root::resize)
            ), definition.getBlock().getName()
        ) {
            override fun onClose() {
                selectedStructure = root.selectedStructure
                optionsOpen = root.optionsOpen
                options.setDisplay(optionsOpen)
                preview.copyNavigationFrom(root.preview)
                pendingStructures.putAll(root.pendingStructures)
                dimensionTicks = root.dimensionTicks
                root.pendingStructures.clear()
                root.dimensionTicks = 0
                if (dimensionTicks == 0) publishPreview()
                else rebuildOptions()
                info.isResuming = true
                try {
                    client.setScreen(parent)
                } finally {
                    info.isResuming = false
                }
            }
        })
    }

    private fun changeStructure(update: UnaryOperator<StructureRequest>) {
        if (dimensionTicks > 0) {
            val name = structureName()
            pendingStructures.put(
                name,
                BatchPlanner.normalizeChoices(
                    definition.getPattern(name),
                    update.apply(pendingStructures[name] ?: info.structures.getValue(name))
                )
            )
            dimensionTicks = 5
            rebuildOptions()
            return
        }
        applyChange(Runnable {
            info.setStructure(
                BatchPlanner.normalizeChoices(
                    definition.getPattern(structureName()),
                    update.apply(info.structures.getValue(structureName()))
                )
            )
        })
    }

    private fun applyChange(update: Runnable) {
        try {
            update.run()
            if (dimensionTicks == 0) publishPreview()
            else {
                dimensionTicks = 5
                rebuildOptions()
            }
        } catch (exception: RuntimeException) {
            showFailure(exception)
        }
    }

    private fun publishPreview() {
        val resolved = info.resolvePreview()
        observedGeneration = resolved.generation
        preview.setPreview(resolved.value)
        if (options.editing()) refreshOptions = true
        else rebuildOptions()
        edit.setActive(true)
    }

    private fun showFailure(exception: RuntimeException) {
        observedGeneration = generation()
        GTPM.LOGGER.error("Failed to resolve multiblock preview for {}", definition.getId(), exception)
        preview.setPreview(
            StructurePreview(
                definition.getId(),
                "reload-" + observedGeneration,
                false,
                ObjectList.of<StructurePreview.Structure>(),
                ObjectList.of<StructurePreview.Cell>(),
                ObjectList.of<StructurePreview.Material>()
            )
        )
        edit.setActive(false)
        options.interactive(false)
    }

    override fun screenTick() {
        super.screenTick()
        if (dimensionTicks > 0 && !options.hasError() && --dimensionTicks == 0) {
            applyChange(Runnable {
                pendingStructures.values.forEach(info::setStructure)
                pendingStructures.clear()
            })
        }
        if (refreshOptions && !options.editing()) {
            refreshOptions = false
            rebuildOptions()
        }
        if (generation() != observedGeneration) {
            pendingStructures.clear()
            dimensionTicks = 0
            try {
                publishPreview()
            } catch (exception: RuntimeException) {
                showFailure(exception)
            }
        }
    }

    override fun drawBackgroundAdditional(context: GUIContext) {
        RenderSystem.enableBlend()
        super.drawBackgroundAdditional(context)
    }

    companion object {
        const val WIDTH: Int = MultiblockLayout.WIDTH
        const val HEIGHT: Int = MultiblockLayout.HEIGHT

        @JvmStatic
        fun createModularUI(info: MultiblockInfo): ModularUI {
            val root = PatternPreviewWidget(info, false)
            return ModularUI.of(UI.of(root, root::resize))
        }
    }
}
