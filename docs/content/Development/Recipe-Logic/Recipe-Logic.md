---
title: 配方逻辑
---


# 配方定义与机器状态

| 类型 | 职责 |
| --- | --- |
| `GTRecipeDefinition` | 配方加载、同步、研究查询与查看器消费的定义。通过 `GTRecipeSerializer` 进行数据与网络序列化。 |
| `GTRecipe` | 搜索、超频、并行和执行使用的运行时配方。记录执行过程需要的派生数据。 |
| `RecipeLogic` | 机器的配方 trait，管理搜索、修改、进度、消耗、产出和失败原因。 |
| `WorkLogic` | 通用工作状态 trait，管理工作开关、状态、等待原因和 Tick 订阅。`RecipeLogic` 扩展该类。 |

`GTRecipeBuilder.buildDefinition()` 生成定义，`save(RecipeOutput)` 导出定义，`build()` 提供运行时配方。查看器、配方 ID 和研究数据查询使用定义。`GTRecipeDefinition.toRuntime()` 为每个任务创建独立的执行状态，未修改的能力内容按只读约定共享。修改器只替换发生变化的表和列表。

一次性输入、一次性输出、每刻输入和每刻输出都按 `RecipeCapability` 实例查找，表类型为 `Reference2ObjectMap<RecipeCapability<?>, List<Content>>`。内置能力包括物品、流体、EU 和 CWU。EU 用 `long` 记录总量，`tier` 表示配方等级。


## 选择机器运行方式

| 需求 | 注册入口 | 状态归属 |
| --- | --- | --- |
| 常规配方加工 | 配置配方类型和修改器 | 默认的 `RecipeLogic` |
| 定时刷新或周期性消耗 | `workProgram(机器类型, 程序)` | `PeriodicWorkLogic` 维护进度、等待和唤醒 |
| 自定义整套执行逻辑 | `recipeLogic(工厂)` | 工厂为每台机器创建一个新的 `RecipeLogic` 实例 |

常规配方加工默认使用 1 条线程。主机通过 `modifyThreadCount` 或超线程仓提供额外额度，所有线程共用一个 `RecipeLogic`。配置示例见[独立加工线程](../General-Topics/Overclocking-And-Parallel-Logic.md#recipe-threads)。

周期程序可以在多台机器间共享，实例状态留在主机或 trait 上。使用项目的 `@SaveField` 保存状态，通过 `@SyncToClient` 同步显示字段。玩家可修改的双向字段使用 `@SyncBoth`，在服务端处理取值范围和变更通知。

??? example "中央监控按机器等级设置刷新周期"

    ```java
    builder.workProgram(CentralMonitorMachine.class, CentralMonitorProgram.INSTANCE);
    ```

    `CentralMonitorProgram.duration` 返回周期长度，`step` 每个工作刻执行一次。能源不足时返回 `WAIT`，成功扣能后返回 `ADVANCE`。最后一个工作刻刷新模块并返回 `COMPLETE`。需要放弃当前周期时可返回 `INTERRUPT`。设置 `retryTicks` 为 0 时，程序要安排库存或端口变化等唤醒信号。


## 运行流程

1. 单线程机器可以重新匹配上一条配方。需要搜索时，`RecipeSearch` 为整机打开一次配方索引，逐个绑定输入路径。
2. `IRecipeLogicMachine.fullModifyRecipe` 应用机器的运行时修改器，再检查条件与输入输出。`RecipeLogic` 将匹配结果依次交给空闲线程，成功扣料后由 `RecipeJob` 保存进度和出料余量。
3. 每次工作 Tick 检查动态条件和每刻 I/O。成功后增加进度，失败时记录 `ActionResult` 的原因并进入等待。
4. 到达目标进度后交付一次性产物。若出口在运行中被占用，机器保存已抽取、尚未交付的余量。交付完成后再开始下一轮或回到空闲。

通用机器界面和 Jade 从 `IWorkLogicMachine` 读取状态。需要查看当前配方、匹配失败原因和配方处理器时使用 `IRecipeLogicMachine`。 [配方搜索](Recipe-Searching.md) · [配方执行](Recipe-Execution.md)
