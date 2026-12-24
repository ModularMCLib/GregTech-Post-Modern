---
title: 机器界面风格与配色
---


# 为机器界面注册风格和配色

在 `config/gtpm/gtpm.yaml` 的 `client` 节中分别选择风格和配色。两个选项均使用完整的资源 ID。

```yaml
client:
  uiStyle: gtpm:ore
  uiPalette: gtpm:light
```

GTPM 自带 `gtpm:ore` 风格，以及 `gtpm:light` 和 `gtpm:dark` 两套配色。风格决定控件贴图和按压效果，配色决定表面、强调色与文字的颜色。已有的 `defaultUIColor` 会继续叠加到机器窗口背景上。

找不到某个 ID 时，客户端会记录警告，单独回退到默认风格或默认配色，保留另一项选择和配置文件中的原值。更改配置后重新打开界面，以便同时刷新创建控件时设置的文字颜色。


## 注册第三方外观

在客户端的模组事件总线上监听 `MachineUIStyles.RegisterEvent`。风格和配色可独立注册，无需给每个组合分配 ID。每类注册中的 ID 必须唯一。事件分发结束后，注册入口关闭。

下例为物品槽指定一张贴图，其余控件沿用 ORE。将 `example` 换成实际模组 ID，并在 `assets/example/textures/gui/slot.png` 提供一张 18 × 18 的槽位贴图。

```java
import com.modularmc.gtpm.api.gui.style.MachineUIStyles;
import com.modularmc.gtpm.api.gui.style.UIPalette;
import com.modularmc.gtpm.api.gui.style.UIStyle;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = "example", value = Dist.CLIENT)
public final class ExampleUI {

    private static final ResourceLocation SLOT = ResourceLocation.parse("example:textures/gui/slot.png");

    @SubscribeEvent
    public static void register(MachineUIStyles.RegisterEvent event) {
        event.registerStyle(ResourceLocation.parse("example:steel"), new UIStyle() {

            @Override
            public Texture texture(Sprite sprite, UIPalette palette) {
                if (sprite == Sprite.SLOT) return new Texture(SLOT, palette.surfaceTint());
                return UIStyle.super.texture(sprite, palette);
            }
        });

        event.registerPalette(ResourceLocation.parse("example:sea"),
                new UIPalette(false, 0xFFB6E7E0, 0xFF35B7A2, 0xFF173B38));
    }
}
```

玩家可以把 `example:sea` 和 `gtpm:ore` 搭配，也可以在 `example:steel` 上继续使用 `gtpm:dark`。客户端初始化完成后，用 `MachineUIStyles.styleIds()` 和 `MachineUIStyles.paletteIds()` 查看可选 ID。


## 贴图与颜色约定

- `UIPalette` 的第一个参数选择深色或亮色基础贴图和文字对比度。后三个参数依次是表面叠色、选中强调色、正文颜色，均采用 ARGB。白色叠色保留原图颜色。
- `UIStyle.texture` 在客户端初始化时为每个组合和贴图角色求值一次。请返回稳定的资源位置和叠色，不要读取世界、玩家或当前界面状态。
- 窗口、按钮和槽位使用九宫格拉伸。替换贴图需要保留原图尺寸、边角宽度和多状态图标的分帧顺序。按钮贴图为 16 × 16，边角宽 5 像素。槽位贴图为 18 × 18，边角宽 1 像素。
- 覆盖 `buttonOffset` 可调整按压时图标的纵向偏移。覆盖 `fieldBackground` 和 `fieldFocus` 可替换数字输入框的背景与焦点效果。控件的坐标和点击范围由机器界面负责。
