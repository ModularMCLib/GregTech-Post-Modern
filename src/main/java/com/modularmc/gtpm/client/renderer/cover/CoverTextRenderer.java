package com.modularmc.gtpm.client.renderer.cover;

import com.modularmc.gtpm.api.machine.MetaMachine;
import com.modularmc.gtpm.client.model.ModelSubmission;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import lombok.RequiredArgsConstructor;

import java.util.List;
import java.util.function.Supplier;

@RequiredArgsConstructor
public class CoverTextRenderer implements IDynamicCoverRenderer {

    private static final float TEXT_SCALE = 1 / 144f;
    private final Supplier<List<? extends Component>> text;

    @Override
    public ModelSubmission extract(MetaMachine machine, Direction face, float partialTick) {
        var font = Minecraft.getInstance().font;
        var lines = new ObjectArrayList<Line>();
        int y = 0;
        for (var component : text.get()) {
            if (y >= 90) break;
            var split = font.split(component, 90);
            if (split.isEmpty()) y += font.lineHeight;
            for (var line : split) {
                if (y >= 90) break;
                lines.add(new Line(line, y));
                y += font.lineHeight;
            }
        }
        var snapshot = List.copyOf(lines);
        return (poses, collector, light, overlay) -> {
            poses.translate(3 / 16f, 3 / 16f, 0);
            poses.scale(TEXT_SCALE, TEXT_SCALE, TEXT_SCALE);
            for (var line : snapshot) {
                collector.submitText(poses, 0, line.y, line.text, false, Font.DisplayMode.NORMAL,
                        LightCoordsUtil.FULL_BRIGHT, 0xFF72E500, 0, 0);
            }
        };
    }

    private record Line(FormattedCharSequence text, int y) {}
}
