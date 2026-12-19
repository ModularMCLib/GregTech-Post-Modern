---
title: 配方搜索与索引
---


# 配方搜索与索引


## 服务端索引

配方资源加载结束后，GTPM 收集 `RecipeManager` 中的配方定义，处理配方类型的派生输出，并把该类型使用的原版或其他类型的配方转为代理配方。`RecipeAdditionHandler` 按类型开启暂存，调用 `StagingRecipeDB` 对输入建立索引，再更新机器搜索所用的 `RecipeDB`。

暂存器把普通输入和参与索引的每刻输入转换为 `AbstractMapIngredient`。它统计索引成分出现的频率，将优先级较高的成分排在前面，借助共享分支保存输入组合。`GTRecipeDefinition` 分开生成普通和每刻输入的索引成分。索引的叶节点持有机器搜索使用的运行时配方。

??? example "普通输入与启动匹配"

    粉碎机的物品输入提供物品成分索引，`RecipeDB` 由此得到候选。机器继续用 `RecipeHelper` 计算输入数量、输出空间和每刻能耗，并用配方条件决定是否能够启动。


## 从机器输入查询

`IRecipeCapabilityHolder` 暴露按方向和能力组织的 `RecipeHandlerList`。`RecipeDB` 收集这些处理器的输入并调用能力对应的索引转换器。物品与流体可提供具体值、标签或其他索引表示。同一输入的不同表示组成一组候选。

`RecipeDB.RecipeIterator` 逐个访问符合索引路径的叶节点。`GTRecipeType.findMatchingRecipe` 为候选绑定一条 `InputRoute`，再将独立的运行配方交给调用方判断。拒绝候选时保持库存不变，接受后立即停止搜索。调用方可以在接受时启动加工。工具掉落和矿机后处理可以使用只接收机器参数的重载直接匹配物料。 [配方执行](Recipe-Execution.md)


## 独立线程的搜索时机

单槽 `RecipeLogic` 可在交付后重新匹配上一轮配方。`ThreadedRecipeLogic` 每次启动都查询当前输入，线程完成或中断后释放运行中的配方。服务端的配方索引仍由所有机器共享。

调度器按轮转顺序挑选空闲线程。每次成功开工后，下一条线程会看到扣料后的库存和剩余功率。空闲线程共用这些条件和重复配方规则，所以一次完整查询未找到合适的候选时，这轮搜索即可结束。库存、可用功率或线程设置发生变化后，机器可以再次搜索。


## 根据实际物料生成配方

当已注册的配方都无法启动时，通过 `addCustomRecipeLogic` 注册的逻辑会依次收到当前输入路径的 `InputRoute.Materials`。`items()` 和 `fluids()` 按需列出可用物料。两者都已考虑样板槽、代理、染色和独立模式。

`createCustomRecipe` 在当前世界的主线程上执行。只读物料，返回新建的 `GTRecipe`，或返回 `null` 继续搜索。不要跨调用保存列表，也不要在搜索时扣料。装罐机的 `CannerLogic` 在单件容器副本上试装流体，实际消耗由配方执行流程负责。


## JEI 与 EMI 的展示索引

客户端处理 `RecipesUpdatedEvent` 时，用完整配方列表重建各类型的展示数据。代理配方根据来源生成展示定义。自定义逻辑通过 `buildRepresentativeRecipes` 的接收器提交演示定义，并在定义上指定分类。

分类和研究索引构建完成后一起发布给 JEI 和 EMI。每轮重载也提交空类型，删除配方和切换服务器时不会保留旧条目。

查看器从展示定义读取物品、流体、能耗和条件。多方块结构是单独的预览类别，所需材料按预览选项求解。 [配方展示刷新](https://github.com/ModularMCLib/GregTech-Post-Modern/blob/1.21/src/main/java/com/modularmc/gtpm/integration/xei/RecipeDisplayReload.java)
