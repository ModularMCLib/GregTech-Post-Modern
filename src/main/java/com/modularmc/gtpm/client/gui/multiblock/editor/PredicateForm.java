package com.modularmc.gtpm.client.gui.multiblock.editor;

import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternLayoutCell;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternPredicateDefinition;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;

import java.util.Arrays;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static com.modularmc.gtpm.client.gui.multiblock.editor.RuleForm.tr;

@NullMarked
@TransVariants(keyPrefix = "gtpm.multiblock.editor",
               value = {
                       @Variant(id = "symbol",
                                source = "Symbol · all matching cells",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "符号 · 所有同符号方块")),
                       @Variant(id = "test",
                                source = "Match by",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "匹配方式")),
                       @Variant(id = "block",
                                source = "Block",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "方块")),
                       @Variant(id = "scanned",
                                source = "Original scan",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "扫描时的方块状态")),
                       @Variant(id = "block_tag",
                                source = "Block tag",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "方块标签")),
                       @Variant(id = "part",
                                source = "Part ability",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "部件能力")),
                       @Variant(id = "coil",
                                source = "Heating coil",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "加热线圈")),
                       @Variant(id = "air",
                                source = "Must be air",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "必须空气")),
                       @Variant(id = "any",
                                source = "Any (including air)",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "任意（含空气）")),
                       @Variant(id = "id",
                                source = "Block or tag ID",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "方块或标签 ID")),
                       @Variant(id = "facts",
                                source = "Fact names (comma-separated)",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "事实标签（用逗号分隔）")),
                       @Variant(id = "keep",
                                source = "Keep current rule",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "保留当前规则")),
                       @Variant(id = "empty_id",
                                source = "Enter an ID for this rule.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "请填写该规则所需的 ID。")),
                       @Variant(id = "selected_symbol",
                                source = "Selected symbol",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "选中的符号")),
                       @Variant(id = "apply_to",
                                source = "Apply to",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "作用范围")),
                       @Variant(id = "cell",
                                source = "Template cell · %s, %s, %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "模板此格 · %s, %s, %s")),
                       @Variant(id = "all_cells",
                                source = "All cells marked %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "所有标为 %s 的位置")),
                       @Variant(id = "template_tip",
                                source = "W / H / D relative to the controller. Repeated instances share this cell.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "坐标为相对主机的宽 / 高 / 深。重复段和链式模块中的同一模板格会一起改变。")),
                       @Variant(id = "stale",
                                source = "Select the block again in the updated preview.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "请在更新后的预览中重新选择方块。")),
                       @Variant(id = "batch",
                                source = "%s cells · start from %s",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "批量编辑 %s 格 · 以 %s 为准")),
               })
final class PredicateForm {

    private PredicateForm() {}

    static Supplier<PatternDefinition> show(RuleForm form, PatternDefinition source, PatternDefinition draft,
                                            char selected, ObjectList<PatternLayoutCell> picked,
                                            Consumer<Character> select) {
        var symbols = symbols(draft, true);
        char token = symbols.contains(selected) ? selected : symbols.getFirst();
        var current = DraftPalette.predicate(draft, token);
        var sourceLabel = token == ' ' || token == '#' ? label(draft, token) :
                Component.literal(Character.toString(token));
        boolean group = picked.size() > 1;
        if (group) {
            form.notice(tr("batch", picked.size(), sourceLabel));
        } else {
            var picker = form.select(tr(picked.isEmpty() ? "symbol" : "selected_symbol"), symbols, token,
                    key -> label(draft, key));
            picker.setOnValueChanged(key -> {
                picker.setValue(token, false);
                select.accept(key);
            });
        }
        var scope = picked.size() != 1 ? null : form.choice(tr("apply_to"), ObjectList.of(true, false), true,
                single -> single ?
                        tr("cell", picked.getFirst().width(), picked.getFirst().height(), picked.getFirst().depth()) :
                        tr("all_cells", sourceLabel));
        if (scope != null) scope.getStyle().tooltips(tr("template_tip"));
        var part = PartRule.read(current);
        var modes = ObjectArrayList.of("block", "block_state", "block_tag", "part", "casing_part", "coil", "air",
                "any");
        // Only named scan symbols have an original block state. A reserved void can have several origins.
        if (!group && source.getPredicates().containsKey(token)) modes.add("scanned");
        String type = current.getType().substring(current.getType().indexOf(':') + 1);
        if (part != null && !part.casings().isEmpty()) type = "casing_part";
        if (!modes.contains(type) || type.equals("part") && part == null) {
            type = "keep";
            modes.addFirst(type);
        }
        var mode = form.choice(tr("test"), modes, type, RuleForm::tr);
        var id = form.field(tr("id"), part == null ? argument(current) : String.join(", ", part.casings()));
        form.visibleWhen(() -> needsId(mode.getValue()) || mode.getValue().equals("keep"));
        id.setActive(needsId(type));
        mode.setOnValueChanged(value -> id.setActive(needsId(value)));
        CandidateBlocks.show(form, source, mode, id);
        var facts = form.field(tr("facts"), String.join(", ", current.getFacts()));
        var partFields = PartRule.show(form, mode, id, part);
        var state = new BlockStateFields(form, current, mode, id);
        return () -> {
            var aliases = Arrays.stream(facts.getText().split(",")).map(String::strip).filter(s -> !s.isEmpty())
                    .distinct().collect(ObjectArrayList.toList());
            var value = switch (mode.getValue()) {
                case "scanned" -> DraftPalette.predicate(source, token);
                case "keep" -> current;
                case "part", "casing_part" -> partFields.get();
                case "block_state" -> state.predicate();
                default -> predicate(mode.getValue(), id.getText().strip());
            };
            var edited = value.copy(value.getType(), current.getName(), value.getProperties(), aliases);
            if (!group && edited.equals(current)) return draft;
            return DraftPalette.edit(draft, token, edited,
                    scope != null && !scope.getValue() ? ObjectList.of() : picked);
        };
    }

    private static ObjectArrayList<Character> symbols(PatternDefinition draft, boolean allowAny) {
        var values = new ObjectArrayList<Character>(draft.getPredicates().keySet());
        if (allowAny) values.add(Character.valueOf(' '));
        values.add(Character.valueOf('#'));
        return values;
    }

    static Supplier<Character> symbol(RuleForm form, Component label, PatternDefinition draft, char initial,
                                      boolean allowAny) {
        var values = symbols(draft, allowAny);
        if (initial == 0) values.addFirst(Character.valueOf((char) 0));
        char selected = values.contains(initial) ? initial : values.getFirst();
        var picker = form.choice(label, values, selected, key -> key == 0 ? tr("keep") : label(draft, key));
        return picker::getValue;
    }

    static Component label(PatternDefinition draft, char symbol) {
        var predicate = draft.getPredicates().get(symbol);
        if (predicate == null) return tr(symbol == '#' ? "air" : "any");
        var part = PartRule.read(predicate);
        var value = part == null ? argument(predicate) : part.ability();
        return Component.literal(symbol + "  ·  " + (value.isEmpty() ? predicate.getType() : value));
    }

    private static String argument(PatternPredicateDefinition predicate) {
        if (predicate.getProperties().containsKey("ids"))
            return String.join(", ", CandidateBlocks.read(predicate.getProperties().get("ids")));
        for (var field : ObjectList.of("block", "tag", "abilities")) {
            if (predicate.getProperties().get(field) instanceof String value) return value;
        }
        return "";
    }

    private static boolean needsId(String type) {
        return type.equals("block") || type.equals("block_state") || type.equals("block_tag") ||
                type.equals("casing_part");
    }

    private static PatternPredicateDefinition predicate(String type, String id) {
        if (needsId(type) && id.isEmpty()) throw new IllegalArgumentException(tr("empty_id").getString());
        Object2ObjectMap<String, Object> properties = switch (type) {
            case "block" -> Object2ObjectMaps.singleton("ids", CandidateBlocks.encode(CandidateBlocks.parse(id)));
            case "block_tag" -> Object2ObjectMaps.singleton("tag", id);
            default -> Object2ObjectMaps.emptyMap();
        };
        return new PatternPredicateDefinition("gtpm:" + type, "", properties, ObjectList.of());
    }
}
