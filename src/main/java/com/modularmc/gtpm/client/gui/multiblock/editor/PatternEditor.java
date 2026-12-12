package com.modularmc.gtpm.client.gui.multiblock.editor;

import com.modularmc.gtpm.api.gui.UITemplate;
import com.modularmc.gtpm.api.gui.element.GTButtonElement;
import com.modularmc.gtpm.api.gui.element.GTLabelElement;
import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternLayoutCell;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition;
import com.modularmc.gtpm.client.gui.ClientMultiblockPreviewElement;
import com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout;
import com.modularmc.gtpm.client.gui.multiblock.MultiblockOptions;
import com.modularmc.gtpm.client.gui.multiblock.selection.PreviewMenu;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.math.Size;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;
import java.util.function.Supplier;

import static com.modularmc.gtpm.client.gui.multiblock.MultiblockLayout.*;
import static com.modularmc.gtpm.client.gui.multiblock.MultiblockWidgets.*;
import static com.modularmc.gtpm.client.gui.multiblock.editor.RuleForm.tr;

/** Edits only the local source. Every history transition must produce a valid preview before it takes effect. */
@NullMarked
@TransVariants(keyPrefix = "gtpm.multiblock.editor",
               value = {
                       @Variant(id = "predicate",
                                source = "Predicates",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "谓词")),
                       @Variant(id = "edit",
                                source = "Edit rules",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "编辑规则")),
                       @Variant(id = "undo",
                                source = "Undo",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "撤销")),
                       @Variant(id = "redo",
                                source = "Redo",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "重做")),
                       @Variant(id = "back",
                                source = "Back to export",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "返回导出")),
                       @Variant(id = "apply",
                                source = "Apply",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "应用")),
                       @Variant(id = "discard",
                                source = "Discard input",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "放弃输入")),
                       @Variant(id = "dirty",
                                source = "Apply or discard the current input first.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "请先应用或放弃当前输入。")),
                       @Variant(id = "applied",
                                source = "Updated the preview.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "已更新预览。")),
                       @Variant(id = "pick",
                                source = "Select blocks and right-click to edit.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "左键选择方块，右键编辑。")),
                       @Variant(id = "locked",
                                source = "The controller is the fixed origin.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "主机是结构原点，不能替换。")),
                       @Variant(id = "confirm_scan",
                                source = "Discard edits and rescan?",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "放弃编辑并重新扫描？")),
                       @Variant(id = "require_air",
                                source = "Require air here",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "所选设为必须空气")),
                       @Variant(id = "allow_any",
                                source = "Allow anything here",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "所选改为任意")),
               })
public final class PatternEditor extends UIElement {

    private final PatternDefinition source;
    private final Consumer<PatternDefinition> validate;
    private final Runnable close;
    private final ClientMultiblockPreviewElement preview;
    private final Supplier<ObjectList<PatternLayoutCell>> selection;
    private final ObjectArrayList<PatternDefinition> undo = new ObjectArrayList<>();
    private final ObjectArrayList<PatternDefinition> redo = new ObjectArrayList<>();
    private final MultiblockOptions options = new MultiblockOptions();
    private final GTButtonElement previous = action(0, 0, 36, tr("undo"), () -> move(undo, redo));
    private final GTButtonElement next = action(0, 0, 36, tr("redo"), () -> move(redo, undo));
    private final GTButtonElement back = action(0, 0, 60, tr("back"), this::back);
    private final GTButtonElement apply = action(0, 0, 60, tr("apply"), this::apply);
    private final GTLabelElement status = label(0, 0, 160, tr("pick")).setFontSize(8);
    private static final ObjectList<String> SECTIONS = ObjectList.of("predicate", "repeat", "measure", "count", "size",
            "branch", "module");
    private final ObjectList<GTButtonElement> tabs = new ObjectArrayList<>();
    private String section = "predicate";
    private int rule = -1;
    private PatternDefinition draft;
    private @Nullable Supplier<PatternDefinition> pending;
    private @Nullable RuleForm form;
    private MultiblockLayout layout = MultiblockLayout.fit(Size.of(WIDTH, HEIGHT), false);
    private char symbol;
    private ObjectList<PatternLayoutCell> picked = ObjectList.of();
    private boolean dirty;
    private boolean includesController;

    public PatternEditor(PatternDefinition source, PatternDefinition initial, ClientMultiblockPreviewElement preview,
                         Supplier<ObjectList<PatternLayoutCell>> selection, Consumer<PatternDefinition> validate,
                         Runnable close) {
        this.source = source;
        this.preview = preview;
        this.selection = selection;
        draft = initial;
        if (modified()) undo.push(source);
        this.validate = validate;
        this.close = close;
        setAllowHitTest(false);
        apply.textStyle(style -> style.textColor(SUCCESS));
        addChildren(options, previous, next, status, back, apply);
        for (var page : SECTIONS) {
            var tab = action(0, GAP, 50, tr(page), () -> showSection(page));
            addChild(tab);
            tabs.add(tab);
        }
    }

    public PatternDefinition definition() {
        return draft;
    }

    public boolean modified() {
        return draft != source;
    }

    public void resize(MultiblockLayout layout) {
        this.layout = layout;
        int footer = layout.height();
        UITemplate.setBounds(this, 0, 0, layout.width(), footer + STEP);
        int span = layout.width() - GAP;
        for (int i = 0; i < tabs.size(); i++) {
            int start = i * span / tabs.size();
            int end = (i + 1) * span / tabs.size();
            UITemplate.setBounds(tabs.get(i), GAP + start, GAP, end - start - GAP, ROW);
        }
        UITemplate.setBounds(previous, GAP, footer, 36, ROW);
        UITemplate.setBounds(next, GAP + 40, footer, 36, ROW);
        UITemplate.setBounds(status, 86, footer + 3, layout.previewWidth() - 84, 10);
        int half = (layout.sidebar() - GAP) / 2;
        UITemplate.setBounds(back, layout.sideX(), footer, half, ROW);
        UITemplate.setBounds(apply, layout.sideX() + half + GAP, footer, layout.sidebar() - GAP - half, ROW);
        if (form == null) refresh();
        else form.arrange();
    }

    public void actions(PreviewMenu menu, Runnable reveal) {
        if (dirty) {
            menu.item(tr("apply"), this::apply);
            menu.item(tr("discard"), this::back);
            return;
        }
        var cell = preview.primaryCell();
        if (cell != null) {
            if (preview.hasSelectedVoid(true)) menu.item(tr("require_air"), () -> changeVoids(true, reveal));
            if (preview.hasSelectedVoid(false)) menu.item(tr("allow_any"), () -> changeVoids(false, reveal));
            menu.item(PreviewMenu.text("edit"), () -> {
                reveal.run();
                showSection("predicate");
            });
        }
        menu.more(tr("edit"), rules -> {
            for (var page : SECTIONS) rules.item(tr(page), () -> {
                reveal.run();
                showSection(page);
            });
        });
        if (!undo.isEmpty()) menu.item(tr("undo"), () -> afterAction(move(undo, redo), reveal));
        if (!redo.isEmpty()) menu.item(tr("redo"), () -> afterAction(move(redo, undo), reveal));
    }

    private void changeVoids(boolean requireAir, Runnable reveal) {
        afterAction(apply(() -> {
            var cells = selection.get();
            if (cells.isEmpty()) throw new IllegalArgumentException(tr("stale").getString());
            return DraftPalette.edit(draft, cells.getFirst().token().charAt(0),
                    requireAir ? DraftPalette.AIR : DraftPalette.ANY, cells);
        }), reveal);
    }

    private void afterAction(boolean success, Runnable reveal) {
        if (isDisplayed()) return;
        if (success) close.run();
        else {
            var problem = status.getValue();
            reveal.run();
            message(problem, DANGER);
        }
    }

    private void showSection(String page) {
        if (page.equals("predicate")) pick(selection.get());
        else open(page, -1);
    }

    public void followSelection() {
        if (!dirty && section.equals("predicate")) pick(selection.get());
    }

    public void pick(ObjectList<PatternLayoutCell> cells) {
        if (dirty) {
            message(tr("dirty"), DANGER);
            return;
        }
        bind(cells);
        open("predicate", -1);
    }

    private void bind(ObjectList<PatternLayoutCell> cells) {
        var editable = new ObjectArrayList<PatternLayoutCell>(cells.size());
        for (var cell : cells) {
            char token = cell.token().charAt(0);
            if (token != '~' && token != '@') editable.add(cell);
        }
        includesController = cells.size() != editable.size();
        picked = editable;
        if (!picked.isEmpty()) symbol = picked.getFirst().token().charAt(0);
    }

    private void selectSymbol(char token) {
        if (dirty) {
            message(tr("dirty"), DANGER);
            return;
        }
        symbol = token;
        if (preview.primaryCell() != null) preview.clearSelection();
        else pick(ObjectList.of());
    }

    private void open(String page, int index) {
        if (dirty) {
            message(tr("dirty"), DANGER);
            return;
        }
        section = page;
        if (!section.equals("predicate")) bind(ObjectList.of());
        rule = index;
        options.verticalScroller.setNormalizedValue(0);
        refresh();
    }

    private void refresh() {
        dirty = false;
        preview.setSelectionLocked(false);
        back.setText(tr("back"));
        previous.setActive(!undo.isEmpty());
        next.setActive(!redo.isEmpty());
        options.begin(layout.sidebar(), false);
        for (int i = 0; i < tabs.size(); i++) tab(tabs.get(i), SECTIONS.get(i).equals(section));
        form = new RuleForm(options, this::changed, index -> open(section, index), this::removeRule, () -> layout);
        pending = switch (section) {
            case "predicate" -> {
                if (includesController && picked.isEmpty()) {
                    form.notice(tr("locked"));
                    yield null;
                }
                yield PredicateForm.show(form, source, draft, symbol, picked, this::selectSymbol);
            }
            case "repeat" -> RepeatForm.show(form, draft, rule);
            case "measure" -> MeasurementForm.show(form, draft, rule);
            case "count" -> CountForm.show(form, draft, rule);
            case "size" -> SizeForm.show(form, draft, rule);
            case "branch" -> ChoiceForm.show(form, draft, rule);
            case "module" -> ModuleForm.show(form, source, draft, rule);
            default -> throw new IllegalStateException(section);
        };
        form.arrange();
        apply.setActive(pending != null);
        message(tr(includesController && !picked.isEmpty() ? "locked" : "pick"), INK);
    }

    private void changed() {
        if (dirty) return;
        dirty = true;
        if (section.equals("predicate")) preview.setSelectionLocked(true);
        previous.setActive(false);
        next.setActive(false);
        back.setText(tr("discard"));
        message(tr("dirty"), ACCENT);
    }

    private void back() {
        if (dirty) refresh();
        else close.run();
    }

    private void apply() {
        if (pending != null) apply(pending);
    }

    private void removeRule(Supplier<PatternDefinition> removal) {
        if (dirty) {
            message(tr("dirty"), DANGER);
            return;
        }
        apply(removal);
    }

    private boolean apply(Supplier<PatternDefinition> update) {
        try {
            var value = update.get();
            if (!value.equals(draft)) {
                CountForm.validate(value);
                SizeExpression.validate(value);
                validate.accept(value);
                if (undo.size() == 16) undo.removeFirst();
                undo.push(draft);
                redo.clear();
                draft = value;
                if (!picked.isEmpty()) bind(selection.get());
                if (update != pending) rule = -1;
            }
        } catch (RuntimeException failure) {
            error(failure);
            return false;
        }
        if (isDisplayed()) {
            refresh();
            message(tr("applied"), SUCCESS);
        } else form = null;
        return true;
    }

    private boolean move(ObjectArrayList<PatternDefinition> from, ObjectArrayList<PatternDefinition> to) {
        if (dirty || from.isEmpty()) return false;
        try {
            validate.accept(from.top());
        } catch (RuntimeException failure) {
            error(failure);
            return false;
        }
        to.push(draft);
        draft = from.pop();
        if (section.equals("predicate")) bind(selection.get());
        rule = -1;
        if (isDisplayed()) refresh();
        else form = null;
        return true;
    }

    private void error(RuntimeException failure) {
        message(Component.literal(failure.getMessage() == null ? failure.toString() : failure.getMessage()), DANGER);
    }

    private void message(Component text, int color) {
        status.setValue(text).setTextColor(color);
        status.getStyle().tooltips(text);
    }
}
