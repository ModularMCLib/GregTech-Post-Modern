---
title: 动态发光与 Iris 光影
---


# 在客户端提交动态发光几何

`com.modularmc.gtpm.api.client.bloom` 提供三个入口。实体或方块实体渲染器用 `mirror` 复用本体顶点，已有单独发光层的渲染器用 `emit` 写入泛光掩码，独立特效订阅 `CollectBloomEvent`。

只在渲染线程的主世界视图中提交。窗口从世界绘制开始，持续到 `RenderLevelStageEvent.AfterOpaqueFeatures` 阶段的收集事件分发结束。可以缓存不可变的 `EmissionStyle`。每次申请消费者后立即写完所有图元，不要保存入口、事件、消费者或投影对象，也不要自行上传发光缓冲。


## 复用本体顶点

以下片段共用两个规格。将示例中的 `drawBeam` 和 `model` 换成自己的几何绘制方法和模型。

```java
private static final EmissionStyle BEAM = new EmissionStyle(VertexFormat.Mode.QUADS, false);
private static final Identifier EYES =
        Identifier.fromNamespaceAndPath("example", "textures/entity/eyes.png");
private static final EmissionStyle EYE_LAYER = new EmissionStyle(VertexFormat.Mode.QUADS, EYES, false);
```

在渲染器中获取本帧入口。下例只在主视图绘制这两种特效，跳过 Iris 阴影绘制。纯色光束提供位置和颜色，眼睛贴图再提供 UV0。

```java
if (DynamicBloom.projection() == null) return;
var bloom = DynamicBloom.current();
var beam = bloom.mirror(buffers.getBuffer(RenderTypes.lightning()), BEAM);
drawBeam(stack, beam);

var eyes = bloom.mirror(buffers.getBuffer(RenderTypes.eyes(EYES)), EYE_LAYER);
model.renderToBuffer(stack, eyes, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
```

未启用额外发光、光影接管或窗口关闭时，`mirror` 原样返回本体消费者，不创建副本。本体仍按原渲染类型绘制。需在原生光影下可见的光效应选择自发光材质或提供满亮光照，不能只提交掩码。

本体可以使用 `BLOCK`、`NEW_ENTITY` 等格式。掩码仅保留位置、未预乘的顶点颜色及纹理所需的 UV0，不受环境光、覆盖纹理和法线调制。使用方块图集时，将纹理设为 `TextureAtlas.LOCATION_BLOCKS`，提交经精灵映射的图集坐标。


## 单独提交发光层

若模型本体已在场景中绘制，只有眼睛需要光晕，可以单独使用发光贴图。这里的 `emit` 只影响掩码，返回空值时直接省略这次模型绘制。它与上例的眼睛镜像二选一。

```java
var emission = DynamicBloom.current().emit(EYE_LAYER);
if (emission != null) {
    model.renderToBuffer(stack, emission, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
}
```

同规格的相邻四边形、三角形和独立线段会合批，保持透明混合顺序。每条三角带、线带或三角扇单独申请一次消费者，以免首尾相连。线段和线带按单像素绘制，需要宽线时用三角形或四边形构造。


## 在收集事件绘制独立粒子

在客户端将监听器注册到 NeoForge 游戏事件总线。事件也会在关闭泛光和原生模式下分发，便于绘制本体。下例中 `sparks` 由附属 Mod 自己维护，`draw` 以相机相对坐标输出完整的纯色四边形。

```java
@SubscribeEvent
public static void collect(CollectBloomEvent event) {
    var size = event.getProjection();
    var camera = event.getStage().getLevelRenderState().cameraRenderState.pos;
    var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
    var type = RenderTypes.lightning();
    var vertices = event.getBloom().mirror(buffers.getBuffer(type), BEAM);
    for (var spark : sparks) {
        if (size != null && size.radius(spark.x(), spark.y(), spark.z(), spark.radius()) < 1) continue;
        spark.draw(vertices, camera);
    }
    buffers.endBatch(type);
}
```

`ProjectedSize.radius` 接收世界坐标和世界半径，返回像素半径。监听器必须在返回前恢复姿态栈，完成自己的本体绘制。GTPM 随后关闭提交窗口，借用不透明场景深度，只在 `GL_LEQUAL` 通过时写入掩码颜色，不写入深度。异常会终止收集、释放当帧缓冲，并停用泛光至资源重载。


## Iris 策略与材质

客户端配置位于 `client.bloom`。未启用光影包时使用 `sourceMode`。全局关闭或总强度为零时始终停用 GTPM 泛光。

| `irisBloomPolicy` | 开启光影包时的行为 |
| --- | --- |
| `AUTO` | 同时检测到地形高光图采样和泛光后处理时交给光影，其余情况使用叠加模式 |
| `NATIVE_ONLY` | 让光影处理场景中的自发光材质和满亮本体 |
| `OVERLAY` | 只叠加 `EXTRA_EMISSIVE`，不再次提取全屏亮部 |
| `DISABLED` | 关闭 GTPM 泛光，不影响光影包自己的效果 |

自动探测读取当前维度预处理后的地形程序和回退程序，检查对 `specular` 的直接纹理采样，再结合 Bloom 选项和有效的 `composite`、`final` 片段程序判断。结果随管线和维度缓存，光影重载、维度切换或资源重载后重新判定。使用自定义采样函数或不同命名的光影可能无法识别。可查看日志中的 `Iris bloom` 记录并手动切换策略。

叠加模式在 Iris 输出最终世界画面后、原版手持物阶段前合成。`irisOverlayStrength` 默认乘以 0.6，设成 0 可停用叠加。视口、采样数、深度附件或输出目标不兼容时跳过该帧，并对该管线告警一次。

Iris 加载图集时优先读取资源包已有的 `_s.png`。仅对 `gtpm:textures/block/` 下缺少高光图的 `*_bloom.png` 和 `*_bloom_ctm.png` 在内存中派生 LabPBR 高光图，继承动画元数据。透明像素和显式关闭泛光的贴图输出零自发光，其余覆盖率映射至 Alpha 1 至 254。附属 Mod 可以在自己的命名空间直接提供手工高光图。
