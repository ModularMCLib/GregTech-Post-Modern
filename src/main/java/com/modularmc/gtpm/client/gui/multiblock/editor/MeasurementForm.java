package com.modularmc.gtpm.client.gui.multiblock.editor;

import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDirection;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternOrigin.Offset;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternParameter;
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternPredicateDefinition;
import com.modularmc.gtpm.api.multiblock.pattern.model.measurement.PatternMeasurement;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.TransVariants;
import com.modularmc.registrate.localization.annotation.Translation;
import com.modularmc.registrate.localization.annotation.Variant;

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.function.Supplier;

import static com.modularmc.gtpm.client.gui.multiblock.editor.RuleForm.*;

@NullMarked
@TransVariants(keyPrefix = "gtpm.multiblock.editor",
               value = {
                       @Variant(id = "measure",
                                source = "Measure",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "测量")),
                       @Variant(id = "parameter",
                                source = "Parameter",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "参数名")),
                       @Variant(id = "start",
                                source = "Start · W / H / D from controller",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN,
                                                            text = "起点 · 相对主机的宽 / 高 / 深")),
                       @Variant(id = "distance",
                                source = "Min / max distance",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "最短 / 最长距离")),
                       @Variant(id = "until",
                                source = "Stop at first match",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "遇到此谓词时停止")),
                       @Variant(id = "measure_help",
                                source = "Use this parameter in a repeat or a size constraint.",
                                translations = @Translation(locale = MinecraftLocale.ZH_CN, text = "此参数可用于重复次数和尺寸约束。")),
               })
final class MeasurementForm {

    private MeasurementForm() {}

    static Supplier<PatternDefinition> show(RuleForm form, PatternDefinition draft, int index) {
        var measurements = draft.getMeasurements();
        var ids = measurements.stream().map(PatternMeasurement::getParameter).collect(ObjectArrayList.toList());
        int selected = index < measurements.size() ? index : -1;
        form.target(ids, selected);
        var current = selected < 0 ? null : measurements.get(selected);
        var name = form.field(tr("parameter"),
                current == null ? "distance_" + (ids.size() + 1) : current.getParameter());
        name.setActive(current == null);
        name.getStyle().tooltips(tr("measure_help"));
        var direction = form.direction(tr("dir"), current == null ? PatternDirection.UP : current.getDirection());
        var start = form.offset(tr("start"), current == null ? new Offset(0, 0, 0) : current.getStart());
        var range = form.bounds(tr("distance"), current == null ? 1 : current.getMinimum(),
                current == null ? 4 : current.getMaximum());
        char initial = current == null ? 'A' : 0;
        if (current != null) {
            for (var entry : draft.getPredicates().char2ObjectEntrySet()) {
                if (current.getBoundary().equals(entry.getValue())) {
                    initial = entry.getCharKey();
                    break;
                }
            }
        }
        var boundary = PredicateForm.symbol(form, tr("until"), draft, initial, true);
        if (current != null) form.removeRule(() -> change(draft, selected, null));
        return () -> {
            String id = identifier(name);
            if (current == null && draft.getParameters().containsKey(id))
                throw new IllegalArgumentException(tr("duplicate", id).getString());
            int[] limits = range.read(0, 128);
            char key = boundary.get();
            var predicate = key == 0 ? current.getBoundary() : draft.getPredicates().get(key);
            if (predicate == null)
                predicate = new PatternPredicateDefinition("gtpm:air", "", Object2ObjectMaps.emptyMap(),
                        ObjectList.of());
            return change(draft, selected, new PatternMeasurement(id, id, start.get(), direction.getValue(),
                    limits[0], limits[1], predicate));
        };
    }

    static PatternDefinition change(PatternDefinition draft, int index, @Nullable PatternMeasurement value) {
        var parameters = new Object2ObjectLinkedOpenHashMap<>(draft.getParameters());
        var measurements = new ObjectArrayList<>(draft.getMeasurements());
        if (value == null) {
            parameters.remove(measurements.remove(index).getParameter());
        } else {
            parameters.put(value.getParameter(),
                    new PatternParameter.IntegerRange(value.getMinimum(), value.getMaximum()));
            if (index < 0) measurements.add(value);
            else measurements.set(index, value);
        }
        return draft.copy(draft.getKey(), draft.getAxes(), draft.getOrientation(), draft.getOrigin(), parameters,
                draft.getFragments(), draft.getPredicates(), draft.getBody(), draft.getConstraints(), measurements,
                draft.getSizeConstraints());
    }
}
