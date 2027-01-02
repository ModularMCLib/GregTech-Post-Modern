---
title: 优化
---


# 优化技巧

GregTech Post Modern 的优化目标是让昂贵逻辑只在真正需要时运行，并让数据变更能精确通知相关系统。开发新 machine、trait 或 capability 时，应优先检查是否可以复用现有的订阅、缓存和 notifiable 容器，而不是每 tick 轮询全部状态。

## Tick 订阅

server side 逻辑应尽量通过 `ITickSubscription` 或 `ConditionalSubscriptionHandler` 管理。只有在机器存在待处理工作时才订阅 tick；当输入、输出空间、相邻方块或启用状态不再满足条件时，应及时取消订阅。

需要周期性执行但不要求每 tick 执行的逻辑，应在订阅回调内部使用机器的 offset timer 降低频率。不要为了等待外部状态变化而保持永久订阅，优先在相关状态变更监听器、邻居更新或容器变更回调中重新评估订阅条件。

## 数据同步和保存

客户端正在观察的字段会参与变更检测。可变库存和集合优先使用容器通知或跟踪集合。通过外部引用修改内容且需要立即同步时，调用 `markClientSyncFieldDirty`。只有影响模型的字段才使用 `@RerenderOnChanged`。

普通 BlockEntity 使用 `ManagedSyncBlockEntity` 管理保存和同步。只有真正需要 `SavedData` 作为后端的全局或跨区块持久数据才使用 `ManagedSavedData`。

## Recipe 处理

用于 recipe I/O 的 item、fluid、energy 容器优先使用 notifiable 实现，例如 `NotifiableItemStackHandler`、`NotifiableFluidTank` 和 `NotifiableEnergyContainer`。这些容器会在内部内容变化时通知监听器，避免 recipe 逻辑依赖持续轮询。

recipe 搜索、匹配和执行阶段应通过 `ActionResult` 返回失败原因，让 `RecipeLogic` 能记录并展示具体问题。不要用静默失败替代可诊断的失败结果。

## 全局缓存

区分客户端与服务端缓存。长期保存的数据应归属于相应的服务器或维度，临时索引可随持有者重新建立。详见[世界与维度存档](Global-Data.md)。
