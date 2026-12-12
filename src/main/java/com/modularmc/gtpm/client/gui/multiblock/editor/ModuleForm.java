package com.modularmc.gtpm.client.gui.multiblock.editor;

import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternModuleDescriptor.Kind;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDirection;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternNode.Fixed;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternOrigin.Offset;
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftModules.Attachment;
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftModules.Length;
import com.modularmc.gtpm.client.gui.multiblock.editor.DraftModules.Mount;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;

import java.util.Locale;
import java.util.function.Supplier;

import static com.modularmc.gtpm.client.gui.multiblock.editor.RuleForm.*;

@NullMarked
@TransVariants(keyPrefix = "gtpm.multiblock.editor",
               value = {
                       @Variant(id = "module",
                                source = "Modules",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "模块")),
                       @Variant(id = "kind",
                                source = "Attachment",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "连接方式")),
                       @Variant(id = "one",
                                source = "Required",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "必选")),
                       @Variant(id = "optional",
                                source = "Optional",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "可选")),
                       @Variant(id = "chain",
                                source = "Chain",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "链式")),
                       @Variant(id = "ordered_choice",
                                source = "Ordered choice",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "顺序选择")),
                       @Variant(id = "face",
                                source = "Host face",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "主结构连接面")),
                       @Variant(id = "port",
                                source = "Port offset · W / H / D",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "端口偏移 · 宽 / 高 / 深")),
                       @Variant(id = "port_tip",
                                source = "Relative to the first cell of the selected face. The port follows the face when resized.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "以所选面第一格为原点。尺寸变化时，端口跟随该面移动。")),
                       @Variant(id = "unit",
                                source = "Module template",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "模块模板")),
                       @Variant(id = "alternate",
                                source = "Alternative template",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "备选模板")),
                       @Variant(id = "surface",
                                source = "Scanned face · %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "扫描面 · %s")),
                       @Variant(id = "template",
                                source = "Current module",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "当前模块")),
                       @Variant(id = "section_template",
                                source = "Section %s · %s × %s × %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "区段 %s · %s × %s × %s")),
                       @Variant(id = "length",
                                source = "Min / max chain length",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "最短 / 最长链")),
                       @Variant(id = "search",
                                source = "Chain matching",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "链匹配方式")),
                       @Variant(id = "backtrack",
                                source = "Allow backtracking",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "允许回溯")),
                       @Variant(id = "greedy",
                                source = "Longest first, no backtracking",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "优先最长，不回溯")),
                       @Variant(id = "overlap",
                                source = "Module overlap at %s, %s, %s.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "模块在 %s, %s, %s 处与其他方块重叠。")),
                       @Variant(id = "no_template",
                                source = "Scan at least one block besides the controller.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "请在主机之外至少扫描一个方块。")),
               })
final class ModuleForm {

    private ModuleForm() {}

    private record Template(Component title, Supplier<PatternNode> build) {}

    static Supplier<PatternDefinition> show(RuleForm form, PatternDefinition source, PatternDefinition draft,
                                            int index) {
        var modules = DraftModules.entries(draft);
        int selected = index < modules.size() ? index : -1;
        form.target(modules.stream().map(item -> item.mount().id()).collect(ObjectArrayList.toList()), selected);
        var current = selected < 0 ? null : modules.get(selected);
        var id = form.field(tr("name"), current == null ? "module_" + (modules.size() + 1) : current.mount().id());
        id.setActive(current == null);
        var kind = form.choice(tr("kind"), ObjectList.of(Kind.values()),
                current == null ? Kind.OPTIONAL : current.kind(),
                value -> tr(value.name().toLowerCase(Locale.ROOT)));
        var face = form.direction(tr("face"), current == null ? PatternDirection.UP : current.mount().face());
        face.getStyle().tooltips(tr("port_tip"));
        var port = form.offset(tr("port"), current == null ? new Offset(0, 0, 0) : current.mount().offset());
        var templates = templates(source, draft);
        if (templates.isEmpty()) {
            form.panel().caption(tr("no_template"));
            return () -> { throw new IllegalArgumentException(tr("no_template").getString()); };
        }
        if (current != null) templates.addFirst(new Template(tr("template"), current::body));
        var unit = form.choice(tr("unit"), templates, templates.getFirst(), Template::title);
        var variants = new ObjectArrayList<>(templates);
        if (current != null && current.alternate() != null)
            variants.addFirst(new Template(tr("alternate"), current::alternate));
        var other = form.choice(tr("alternate"), variants,
                variants.size() > 1 && current == null ? variants.get(1) : variants.getFirst(), Template::title);
        var length = current == null || current.length() == null ? new Length(1, 3, true) : current.length();
        var range = form.bounds(tr("length"), length.minimum(), length.maximum());
        var search = form.choice(tr("search"), ObjectList.of(true, false), length.backtrack(),
                enabled -> tr(enabled ? "backtrack" : "greedy"));
        Runnable update = () -> {
            boolean chain = kind.getValue() == Kind.CHAIN;
            range.lower().setActive(chain);
            range.upper().setActive(chain);
            search.setActive(chain);
            other.setActive(kind.getValue() == Kind.ORDERED_CHOICE);
        };
        kind.setOnValueChanged(value -> update.run());
        update.run();
        if (current != null) form.removeRule(() -> DraftModules.change(draft, selected, null));
        return () -> {
            var mount = new Mount(identifier(id), face.getValue(), port.get());
            var type = kind.getValue();
            int[] bounds = range.read(0, 128);
            var chain = type == Kind.CHAIN ? new Length(bounds[0], bounds[1], search.getValue()) : null;
            var alternate = type == Kind.ORDERED_CHOICE ? other.getValue().build().get() : null;
            var module = new Attachment(mount, type, unit.getValue().build().get(), chain, alternate);
            return DraftModules.change(draft, selected, module);
        };
    }

    private static ObjectList<Template> templates(PatternDefinition source, PatternDefinition draft) {
        var values = new ObjectArrayList<Template>();
        for (var symbol : draft.getPredicates().keySet()) {
            if (symbol != '#') values.add(new Template(PredicateForm.label(draft, symbol),
                    () -> Fixed.fromSlices(new String[] { symbol.toString() })));
        }
        for (var face : PatternDirection.values()) {
            var layer = DraftGeometry.face((Fixed) source.getBody(), face);
            if (portable(layer)) {
                var label = tr(face == PatternDirection.BACK ? "back_dir" : face.name().toLowerCase(Locale.ROOT));
                values.add(new Template(tr("surface", label), () -> new Fixed(layer.getLayers())));
            }
        }
        int i = 0;
        for (var node : DraftGeometry.nodes(draft)) {
            if (node instanceof Fixed fixed) {
                i++;
                if (portable(fixed)) values.add(new Template(tr("section_template", i, fixed.width(), fixed.height(),
                        fixed.depth()), () -> new Fixed(fixed.getLayers())));
            }
        }
        return values;
    }

    private static boolean portable(Fixed section) {
        for (var layer : section.getLayers()) {
            for (var row : layer) if (row.indexOf('~') >= 0 || row.indexOf('@') >= 0) return false;
        }
        return true;
    }
}
