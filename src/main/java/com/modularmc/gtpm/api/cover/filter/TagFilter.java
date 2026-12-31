package com.modularmc.gtpm.api.cover.filter;

import com.modularmc.gtpm.api.gui.GuiTextures;
import com.modularmc.gtpm.api.gui.element.GTTextFieldElement;
import com.modularmc.gtpm.api.tooltip.TipSpec;
import com.modularmc.gtpm.utils.TagExprFilter.TagExprParser;

import com.modularmc.mmclutils.utils.TagUtils.TagExprParser.MatchExpr;
import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import net.minecraft.network.chat.Component;

import lombok.Getter;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;
import java.util.regex.Pattern;

import static com.modularmc.gtpm.api.gui.UITemplate.setBounds;

@TransPrefix(valuePrefix = "cover.tag_filter")
@VariantEnUS(id = "matches", value = "Item matches")
@VariantZhCN(id = "matches", value = "物品匹配")
@VariantEnUS(id = "matches_not", value = "Item does not match")
@VariantZhCN(id = "matches_not", value = "物品不匹配")
@VariantEnUS(id = "test_slot.info", value = "Insert a item to test if it matches the filter expression")
@VariantZhCN(id = "test_slot.info", value = "放入一件物品以测试是否匹配过滤表达式")
@VariantEnUS(id = "title", value = "Tag Filter")
@VariantZhCN(id = "title", value = "标签过滤")
@VariantEnUS(id = "info.0", value = "§bAccepts complex expressions")
@VariantZhCN(id = "info.0", value = "§b接受复杂表达式")
@VariantEnUS(id = "info.1", value = "§6a & b§r = AND")
@VariantZhCN(id = "info.1", value = "§6a & b§r = 且（AND）")
@VariantEnUS(id = "info.10", value = "§bExample: §6*dusts/gold | (c:circuits & !*lv)")
@VariantZhCN(id = "info.10", value = "§b使用范例：§6*dusts/gold | (c:circuits & !*lv)")
@VariantEnUS(id = "info.11", value = "This matches all gold dusts or all circuits except LV ones")
@VariantZhCN(id = "info.11", value = "这将匹配所有种类的金粉或LV以外的电路")
@VariantEnUS(id = "info.2", value = "§6a | b§r = OR")
@VariantZhCN(id = "info.2", value = "§6a | b§r = 或（OR）")
@VariantEnUS(id = "info.3", value = "§6a ^ b§r = XOR")
@VariantZhCN(id = "info.3", value = "§6a ^ b§r = 异或（XOR）")
@VariantEnUS(id = "info.4", value = "§6!a§r = NOT")
@VariantZhCN(id = "info.4", value = "§6!a§r = 非（NOT）")
@VariantEnUS(id = "info.5", value = "§6(a)§r for grouping")
@VariantZhCN(id = "info.5", value = "§6(a)§r 改变优先级")
@VariantEnUS(id = "info.6", value = "§6*§r for wildcard")
@VariantZhCN(id = "info.6", value = "§6*§r 为通配符")
@VariantEnUS(id = "info.7", value = "§6$§r for untagged")
@VariantZhCN(id = "info.7", value = "§6$§r 为没有标签的物品/流体等")
@VariantEnUS(id = "info.8", value = "§bTags come in the form 'namespace:tag/subtype'.")
@VariantZhCN(id = "info.8", value = "§b标签的格式为'命名空间:标签/子类型'。")
@VariantEnUS(id = "info.9", value = "The 'c:' namespace is assumed if one isn't provided.")
@VariantZhCN(id = "info.9", value = "如果没有提供命名空间，则为'c:'。")
public abstract class TagFilter<T, S extends Filter<T, S>> implements Filter<T, S> {

    private static final int MAX_FILTER_LENGTH = 64;
    private static final Pattern DOUBLE_WILDCARD = Pattern.compile("\\*{2,}");
    private static final Pattern DOUBLE_AND = Pattern.compile("&{2,}");
    private static final Pattern DOUBLE_OR = Pattern.compile("\\|{2,}");
    private static final Pattern DOUBLE_NOT = Pattern.compile("!{2,}");
    private static final Pattern DOUBLE_XOR = Pattern.compile("\\^{2,}");
    private static final Pattern DOUBLE_SPACE = Pattern.compile(" {2,}");

    @Getter
    protected String tagFilterExpression = "";

    protected Consumer<S> itemWriter = filter -> {};
    protected Consumer<S> onUpdated = filter -> itemWriter.accept(filter);

    @Nullable
    protected MatchExpr matchExpr = null;

    protected TagFilter() {}

    @Override
    public boolean isBlank() {
        return tagFilterExpression.isBlank();
    }

    public void setFilterExpr(String filterExpr) {
        this.tagFilterExpression = filterExpr;
        matchExpr = new TagExprParser().parse(tagFilterExpression);
        // noinspection unchecked
        onUpdated.accept((S) this);
    }

    @Override
    public UIElement openConfigurator(int x, int y) {
        UIElement group = new UIElement();
        setBounds(group, x, y, 18 * 3 + 25, 18 * 3);
        group.addChild(createInfoIcon());
        group.addChild(createTextField());
        return group;
    }

    private UIElement createInfoIcon() {
        UIElement icon = new UIElement();
        icon.style(style -> style
                .backgroundTexture(GuiTextures.INFO_ICON)
                .tooltips(TipSpec.resourceLines("cover.tag_filter.info", false).toArray(Component[]::new)));
        setBounds(icon, 0, 0, 20, 20);
        return icon;
    }

    private GTTextFieldElement createTextField() {
        GTTextFieldElement textField = new GTTextFieldElement(0, 29, 18 * 3 + 25, 12);
        textField.setAnyString();
        textField.setText(tagFilterExpression, false);
        textField.setTextResponder(input -> updateFilterExpr(textField, input));
        return textField;
    }

    private void updateFilterExpr(GTTextFieldElement textField, String input) {
        String normalized = normalizeInput(input);
        if (!normalized.equals(input)) {
            textField.setText(normalized, false);
        }
        setFilterExpr(normalized);
    }

    /** Normalizes and applies an expression submitted by the editor. */
    public void applyExpressionEdit(String input) {
        setFilterExpr(normalizeInput(input));
    }

    private static String normalizeInput(String input) {
        if (input.length() > MAX_FILTER_LENGTH) {
            input = input.substring(0, MAX_FILTER_LENGTH);
        }
        // remove all operators that are double
        input = DOUBLE_WILDCARD.matcher(input).replaceAll("*");
        input = DOUBLE_AND.matcher(input).replaceAll("&");
        input = DOUBLE_OR.matcher(input).replaceAll("|");
        input = DOUBLE_NOT.matcher(input).replaceAll("!");
        input = DOUBLE_XOR.matcher(input).replaceAll("^");
        input = DOUBLE_SPACE.matcher(input).replaceAll(" ");
        // move ( and ) so it doesn't create invalid expressions f.e. xxx (& yyy) => xxx & (yyy)
        // append or prepend ( and ) if the amount is not equal
        StringBuilder builder = new StringBuilder();
        int unclosed = 0;
        char last = ' ';
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c == ' ') {
                if (last != '(')
                    builder.append(" ");
                continue;
            }
            if (c == '(')
                unclosed++;
            else if (c == ')') {
                unclosed--;
                if (last == '&' || last == '|' || last == '^') {
                    int l = builder.lastIndexOf(" " + last);
                    int l2 = builder.lastIndexOf(String.valueOf(last));
                    int insertionIndex = l >= 0 && l == l2 - 1 ? l : l2;
                    builder.insert(insertionIndex, ")");
                    continue;
                }
                if (!builder.isEmpty() && builder.charAt(builder.length() - 1) == ' ') {
                    builder.deleteCharAt(builder.length() - 1);
                }
            } else if ((c == '&' || c == '|' || c == '^') && last == '(') {
                builder.deleteCharAt(builder.lastIndexOf("("));
                builder.append(c).append(" (");
                continue;
            }

            builder.append(c);
            last = c;
        }
        if (unclosed > 0) {
            builder.append(")".repeat(unclosed));
        } else if (unclosed < 0) {
            unclosed = -unclosed;
            for (int i = 0; i < unclosed; i++) {
                builder.insert(0, "(");
            }
        }
        input = builder.toString();
        return input.replaceAll(" {2,}", " ");
    }

    @Override
    public void setOnUpdated(Consumer<S> onUpdated) {
        this.onUpdated = filter -> {
            this.itemWriter.accept(filter);
            onUpdated.accept(filter);
        };
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        TagFilter<?, ?> tagFilter = (TagFilter<?, ?>) o;
        return tagFilterExpression.equals(tagFilter.tagFilterExpression);
    }

    @Override
    public int hashCode() {
        return tagFilterExpression.hashCode();
    }
}
