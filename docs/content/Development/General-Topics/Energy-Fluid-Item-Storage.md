---
title: 物品、流体和能量存储
---


# 为机器添加存储和资源传输

机器内部需要参与配方匹配的库存、储罐和能量容器可以直接使用以下类型。容器通知监听器后，机器可以在输入或输出变化时重新检查配方。

| 资源 | 参与配方的机器容器 | 独立存储 |
| --- | --- | --- |
| 物品 | `NotifiableItemStackHandler` | `CustomItemStackHandler` |
| 流体 | `NotifiableFluidTank` | `CustomFluidTank` |
| EU | `NotifiableEnergyContainer` | 通过机器的能量接口访问 |

物品和流体容器的配方方向决定机器从哪里取料、向哪里交付产物。`capabilityIO` 单独控制管道等外部调用方的访问方向。构造机器时创建容器，在需要保存的字段上标注 `@SaveField`。同一个容器只通过一条路径保存，避免同时注册为持久化 trait 和持久字段。


## 数量与资源类型

NeoForge 的 `ResourceHandler<ItemResource>` 和 `ResourceHandler<FluidResource>` 分别处理物品与流体。资源描述种类和组件，数量单独传入。读取库存量和容量时使用 `getAmountAsLong(index)` 和 `getCapacityAsLong(index, resource)`。流体容量以 mB 计。

标准处理器的单次 `insert` 和 `extract` 接收 `int`。GTPM 的 [BulkResourceHandler](https://github.com/ModularMCLib/GregTech-Post-Modern/blob/26.1/src/main/java/com/modularmc/gtpm/api/transfer/BulkResourceHandler.java) 另有接收和返回 `long` 的重载。批量操作保留完整的 `long` 总量，调用标准处理器时按单次接口允许的数量分批。


## 在事务内搬运

普通搬运可以使用 `GTTransferUtils.transferItemsFiltered` 和 `transferFluidsFiltered`。传入来源、目标、过滤器和 `long` 上限，返回实际转移量。

??? example "从一个储罐向另一个储罐转移至多 16 桶水"

    ```java
    long moved = GTTransferUtils.transferFluidsFiltered(
            source, destination, stack -> stack.is(Fluids.WATER), 16_000L);
    ```

需要把多项操作绑定成一次提交时，将同一个 `TransactionContext` 传给参与操作的处理器。在拥有该存储的游戏线程上打开事务。仅当来源扣除量与目标接收量符合要求时提交。未提交就关闭事务会撤销本次修改，因此模拟操作不应提交。

??? example "一次性移动指定数量的物品"

    ```java
    public static boolean moveExactly(BulkResourceHandler<ItemResource> source, int from,
                                      BulkResourceHandler<ItemResource> target, int to,
                                      ItemResource item, long amount) {
        try (var transaction = Transaction.openRoot()) {
            if (source.extract(from, item, amount, transaction) != amount) return false;
            if (target.insert(to, item, amount, transaction) != amount) return false;
            transaction.commit();
            return true;
        }
    }
    ```

    调用方传入有效槽位、非空资源和正数数量。已在事务内的调用方应沿用外层事务，或用 `Transaction.open(parent)` 创建子事务。

[传输工具源码](https://github.com/ModularMCLib/GregTech-Post-Modern/blob/26.1/src/main/java/com/modularmc/gtpm/utils/GTTransferUtils.java) · [字段保存和同步](../Data-Sync-System/Usage.md)
