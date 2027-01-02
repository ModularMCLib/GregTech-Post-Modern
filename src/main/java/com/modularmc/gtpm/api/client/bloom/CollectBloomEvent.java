package com.modularmc.gtpm.api.client.bloom;

import com.modularmc.gtpm.client.renderer.lod.ProjectedSize;

import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * 渲染线程在主视图 AfterOpaqueFeatures 末尾、绑定发光目标前，通过 NeoForge 游戏事件总线同步分发。
 * 这是独立特效本帧最后的提交机会。关闭泛光时仍分发，允许绘制普通本体。
 * 监听器须在返回前完成顶点提交并恢复姿态栈，不得保留事件或消费者。监听器异常会中止本次收集。
 */
@Getter
@NullMarked
@RequiredArgsConstructor
public final class CollectBloomEvent extends Event {

    /** 当前阶段的相机、姿态栈、视锥和时间。 */
    private final RenderLevelStageEvent.AfterOpaqueFeatures stage;
    /** 当前帧的发光入口，关闭时为 {@link DynamicBloom#INACTIVE}。 */
    private final DynamicBloom bloom;
    /** 与方块实体共用的投影尺寸。未安装世界绘制入口时为空。 */
    private final @Nullable ProjectedSize projection;
}
