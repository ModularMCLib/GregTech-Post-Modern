---
title: 机器界面风格与配色
---


# 为机器界面注册风格和配色

在 `config/gtpm/gtpm.yaml` 的 `client` 节中用 `uiStyle` 选择风格，再用 `uiPalette` 选择该风格支持的配色。两个选项都填写完整的资源 ID。

```yaml
client:
  uiStyle: gtpm:ore
  uiPalette: gtpm:light
```

GTPM 自带 `gtpm:ore` 风格，以及 `gtpm:light` 和 `gtpm:dark` 两套配色。风格决定控件贴图和按压效果，配色决定表面、强调色与文字的颜色。已有的 `defaultUIColor` 会继续叠加到机器窗口背景上。

客户端先确定风格。找不到风格时使用 `gtpm:ore`。如果生效的风格不支持指定配色，就使用该风格自己的默认配色。回退时会记录警告，保留配置文件中的原值。更改配置后重新打开界面，以便同时刷新创建控件时设置的文字颜色。


## 注册第三方外观

在附属 Mod 的串行注册阶段调用一次下例的 `ExampleUI.register(REGISTRATE)`，传入本模组的 `GTRegistrate` 实例。用 `uiStyle` 注册风格，`defaultPalette` 指定默认配色 ID。用 `uiPalette` 单独注册配色，`forStyle` 指定所属风格。字符串名称使用调用方的模组命名空间。风格 ID 必须全局唯一，配色 ID 在所属风格内唯一。注册顺序不影响绑定，客户端初始化时统一检查目标风格和默认配色是否存在。

下例为 `example:steel` 注册默认配色 `example:sea`，并在 `example:dark` 下复用内置暗色。物品槽使用自定义贴图，其余控件沿用 ORE。将 `example` 换成实际模组 ID，并在 `assets/example/textures/gui/slot.png` 提供一张 18 × 18 的槽位贴图。

```java
import com.modularmc.gtpm.api.gui.style.UIPalette;
import com.modularmc.gtpm.api.gui.style.UIStyle;
import com.modularmc.gtpm.api.registry.registrate.GTRegistrate;

import net.minecraft.resources.ResourceLocation;

public final class ExampleUI {

    private static final ResourceLocation SLOT = ResourceLocation.parse("example:textures/gui/slot.png");

    public static void register(GTRegistrate registrate) {
        var sea = UIPalette.LIGHT.toBuilder()
                .surfaceTint(0xFFB6E7E0).accentTint(0xFF35B7A2)
                .recipeBackground(0xFFB4DCD7).sceneBackground(0xFF8FBEBB)
                .recessTint(0xFF8BCCC5).gearTint(0xFF245B5B)
                .hoverColor(0x7044D5BB).selectionBorder(0xFF187762)
                .build();
        var steel = registrate.uiStyle("steel", new UIStyle() {

            @Override
            public Texture texture(Sprite sprite, UIPalette palette) {
                if (sprite == Sprite.SLOT) return new Texture(SLOT, palette.surfaceTint());
                return UIStyle.super.texture(sprite, palette);
            }
        }).defaultPalette("sea").register();
        registrate.uiPalette("sea", sea).forStyle(steel).register();
        registrate.uiPalette("dark", UIPalette.DARK).forStyle(steel).register();
    }
}
```

如果玩家从 ORE 亮色切换到 `example:steel`，保留的 `gtpm:light` 会回退到 `example:sea`。同样，`example:sea` 只绑定到了 `example:steel`，选回 ORE 时会使用 `gtpm:light`。

如果希望直接给 ORE 增加配色，在创建 `sea` 后单独注册即可。这样会保留 ORE 的默认配色。为可选依赖提供配色时，请先确认对应模组已加载。

```java
registrate.uiPalette("sea", sea).forStyle(ResourceLocation.parse("gtpm:ore")).register();
```

客户端初始化完成后，用 `MachineUIStyles.styleIds()` 查看所有风格。用 `MachineUIStyles.paletteIds()` 查看当前风格的配色，或用 `MachineUIStyles.paletteIds(styleId)` 查询指定风格。未知风格返回空集。

控件同时需要风格和配色时，用 `MachineUIStyles.withStyle((style, palette) -> ...)` 一次取得当前组合。即使配置在控件创建期间重载，回调收到的两个值仍然匹配。


## 贴图与颜色约定

- 用 `toBuilder()` 从任意已有配色复制一份，再按需覆盖各项颜色。表面、强调色、配方背景、场景背景、凹面、齿轮、悬停和选框可以独立设置。未指定的颜色沿用原配色。只改控件颜色会保留原有文字和电压等级颜色。
- `textureRoot` 指向基础贴图目录，例如 `example:textures/gui/steel/sea`。沿用原目录可以只调整颜色。更换目录时按 ORE 亮色目录提供同名贴图。叠色采用 ARGB，白色保留原图颜色。自定义 `tierColors` 时按 ULV 到 MAX 的顺序提供 RGB 值。
- `UIStyle.texture` 在客户端初始化时仅为已绑定的配色求值，每个贴图角色一次。请返回稳定的资源位置和叠色，不要读取世界、玩家或当前界面状态。
- 窗口和侧签共用 `background.png` 的轮廓与亮边。选中侧签和标题沿窗口边缘连成一圈。窗口贴图为 16 × 16，左侧两列分别提供轮廓与亮边。侧签贴图为 24 × 24，提供内侧表面。普通按钮贴图为 16 × 16，九宫格边角宽 5 像素。槽位贴图为 18 × 18，边角宽 1 像素。用 `frameTint` 调节外框与内框亮度，用 `slotBorderTint` 单独调节槽位分隔线。
- 配置栏沿用面板外框。`CONFIGURATOR_BUTTON` 使用 18 × 36 的双帧贴图，上半帧弹起，下半帧按下。16 × 16 的透明图标固定居中。`AUTO_PULL` 从上到下为关闭、开启，`ITEM_MODES` 和 `FLUID_MODES` 依次为关闭、输出、自动输出。
- 覆盖 `buttonOffset` 可调整普通按钮按压时图标的纵向偏移。`fieldBackground` 和 `fieldFocus` 控制输入框的背景与焦点效果。`actionButton`、`switchTrack` 和 `switchThumb` 控制多方块界面的操作按钮、开关轨道和滑块。控件的坐标和点击范围由机器界面负责。


## XML 贴图

内置配方和编辑器生成的机器模板共用一套贴图写法。`legacy-background`、`legacy-overlay`、`legacy-empty-bar` 和 `legacy-filled-bar` 保留原属性名，值可以引用风格角色或配方图层。

```xml
<gtpm-item-slot id="item_in_0" style="width: 18; height: 18;"
                legacy-background="style_texture:slot"
                legacy-overlay="recipe_texture:overlay/hammer_overlay"/>
<gtpm-fluid-slot id="fluid_in_0" style="width: 18; height: 18;"
                 legacy-background="style_texture:fluid_slot"/>
<gtpm-progress-bar id="progress" style="width: 20; height: 20;" fill-direction="UP_TO_DOWN"
                   legacy-empty-bar="recipe_texture:progress_bar/progress_bar_hammer@0,0,1,0.5"
                   legacy-filled-bar="recipe_texture:progress_bar/progress_bar_hammer@0,0.5,1,0.5"/>
<gtpm-toggle-button id="power" style="width: 24; height: 24;"
                    legacy-background="style_texture:configurator_button"
                    legacy-overlay="style_texture:power"/>
```

- `style_texture` 使用 `UIStyle.Sprite` 的小写名称。背景与槽位按角色保留九宫格边距。切换风格或配色时，同一份 XML 会使用当前组合的贴图。
- 在 `gtpm-button` 或 `gtpm-toggle-button` 上指定完整的 `configurator_button` 双帧图，控件会绘制固定外框和居中按钮。普通按钮按住时显示下半帧，开关由绑定的状态决定。XML 只设置外观，开关仍需在机器代码中绑定状态和操作。
- `recipe_texture` 使用相对于 `textures/gui/` 的纹理名。`overlay/hammer_overlay` 会搜索 `gtpm:textures/gui/overlay/hammer_overlay.png`，`progress_bar/progress_bar_hammer` 会搜索对应的进度条贴图。带命名空间的 `addon:overlay/custom_overlay` 会搜索 `addon:textures/gui/overlay/custom_overlay.png`，因此附属 Mod 可以把自己的配方贴图放在自己的资源目录下。风格可以在 `UIStyle.recipeTextures(UIPalette)` 返回的映射中为完整资源 ID 提供替代贴图和叠色。未覆盖的图层保留原图。映射在客户端初始化时按配色建立一次。
- Java 可以使用 `GuiTextures.recipe("overlay/hammer_overlay")` 或 `GuiTextures.recipe("addon:overlay/custom_overlay")` 创建同一类可替换贴图，也可以直接传入 `ResourceLocation`。`RecipeUIXmlTemplate` 和机器 XML 模板生成器会通过 `GuiTextureMetadata.encodeImageTexture` 输出带命名空间的纹理名。
- 在引用末尾追加 `@u,v,宽,高` 可截取贴图，各值按整张图的宽高比例计算。例如 `style_texture:configurator_button@0,0.5,1,0.5` 仅取按下帧。
- XML 贴图值只使用 `style_texture` 和 `recipe_texture` 两个前缀。`recipe_texture` 后面填写相对于 `textures/gui/` 的名称，不带命名空间时默认使用 `gtpm`，也可以写成 `recipe_texture:addon:overlay/custom_overlay` 指定附属 Mod。直接写完整资源路径会被视为非法。


## 控件样式优先级

窗口背景、按钮各状态的贴图和文字、标签的配色以及数字输入框的外观使用 LDLib2 的 `StyleOrigin.USER`。同一属性同时有多个来源时，控件的内联样式（`INLINE`）优先于玩家选择的风格（`USER`），风格优先于样式表（`STYLESHEET`）。

普通标题调用 `GTLabelElement.usePaletteTextColor()` 跟随配色。需要用颜色表示警告等状态时，调用 `setTextColor` 指定状态色。即使之后再次应用配色，显式设置的状态色也会保留。旧机器标签使用的背包灰色 `0x404040` 和 `0xFF404040` 会自动跟随配色。
