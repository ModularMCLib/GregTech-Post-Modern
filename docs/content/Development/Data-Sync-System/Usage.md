---
title: 持有者与 Codec
---


# 持有者与 Codec


## 持有者

| 类型 | 用途 |
| --- | --- |
| `ManagedSyncBlockEntity` | 普通方块实体。世界存档在 `gtpm_sync_data` 下保存二进制字段数据。只有玩家追踪所在区块或打开对应机器菜单时，服务端才采集网络更新。 |
| `ISyncManaged` | 需要主动跟踪字段、同步或执行实例 RPC 的对象。实现 `getSyncDataHolder()`，并通过 `getParentSyncObject()` 接入拥有同步生命周期的宿主。机器、机器 trait 和覆板已有该接入点。 |
| `ISyncAnnotated` | 用字段描述的值对象。通过所在受管字段或自身 Codec 读写。构造器或工厂提供存档缺省值。 |
| `ManagedSavedData` | 跨区块或全局的原版 `SavedData`，受管字段以二进制写入 `gtpm_sync_data`。 |
| `ItemSyncHolder` 与 `SyncItem` | 每个物品栈的字段状态。`ItemSyncHolder.create(stack, registries)` 通过物品的工厂创建实例并读取 `gtpm:item_data` 组件。`saveToStack()` 写回数据，`SyncMenu` 在界面生命周期中驱动双向同步。 |

每个类选用 `ISyncManaged` 或 `ISyncAnnotated` 中的一种。自定义方块实体在服务端 ticker 调用 `serverTick()`。覆盖该方法时调用 `super.serverTick()`，让持有者发送字段变更。已有机器、trait 或覆板子类直接使用[字段注解](Annotations.md)。

在所属游戏线程修改字段。普通赋值由观察期间的字段比较发现。可变库存应复用持有者的内容变化通知，避免逐处手动标脏。经外部引用原地修改且未触发通知的内容，每 20 tick 错峰核对。保存世界和卸载区块前会单独核对仍然干净的区块，独立于玩家追踪状态。

机器掉落物字段由 `@ItemSave` 指定。手持物品的 `ItemSyncHolder` 直接使用 `@SaveField`，例如终端的主机绑定和结构选项。


## 类型与 Codec 注册

`FieldCodecs` 按字段声明类型查找编码器。内置注册覆盖基本类型、枚举、数组、常用 Minecraft 值和 GTPM 注册表引用。受支持的 Java、Kotlin 和 fastutil 集合按声明的类型参数解析元素 Codec，例如 `List<ItemStack>` 和 `Map<ResourceLocation, Integer>`。

| 接口 | 用途 |
| --- | --- |
| `FieldCodecs.register(type, codec)` | 注册独立的值类型，网络通过二进制 `FieldOps` 调用这个 Codec。 |
| `FieldCodecs.register(type, codec, stream)` | 一次注册存档 Codec 和网络 StreamCodec。后者可接受 `RegistryFriendlyByteBuf` 或其父类型。 |
| `FieldCodecs.registerImmutable(type, codec, stream)` | 注册可作为集合元素或键的不可变值。相等性和哈希必须在网络往返后保持稳定。编码器可以使用当前注册表。 |
| `FieldCodecs.registerContextual(type, codec)` | 注册 `ContextualFieldCodec`，按持有者、当前实例和同步方向选择编码方式。 |
| `FieldCodecs.registerContextual(type, factory, network, comparison)` | 一次提供依赖上下文的存档和网络编码器工厂，以及存档比较规则。 |
| `FieldCodecs.registerFactory(type, factory)` | 为需在解码时创建的受管类型提供实例工厂。 |
| `FieldCodecs.createCodec(factory)` | 从工厂创建的对象及其 `@SaveField` 生成 Codec。 |

在字段元数据首次解析前完成注册。依赖当前实例的编码器在所属游戏线程执行。若网络编码无法使用 `FieldOps`，注册原生 `StreamCodec`。RPC 参数须能独立解码，不可依赖目标字段的当前实例。

存档比较规则只接收非空字段值。返回值必须不可变，且相等时两份存档内容必须等价。无法保证时返回 `null`，系统会核对该实体的存档字节。比较过程不能修改持有者或消费网络增量。

## 集合更新

首次观察时，服务端发送完整字段。之后，支持元素比较的集合自动按下表更新。机器代码仍然直接修改集合，无需记录操作日志。检查时仍需读取内容，单次网络更新的大小主要取决于变化的元素。

| 字段 | 更新内容 |
| --- | --- |
| 数组、List | 变化的下标和新值。List 还支持追加与截短。 |
| Map | 删除的键，以及新增或修改的键值对。删除键与写入空值分开表示。 |
| Set | 删除和新增的成员。 |

嵌套集合以外层元素为单位。修改 `Map<K, List<V>>` 中的一个列表会传输该键及完整的新列表。可变容器保留外层实例，未修改的条目保持原引用。数组长度变化、有序集合无法用删除和追加恢复原顺序、变化项过多或没有可靠比较方式时，发送完整字段。独立定义的容器 Codec 保留自己的编码方式。

客户端提交和服务端纠正使用完整字段。双向字段只在能保留独立副本时使用服务端元素增量。客户端先按上次服务端确认的内容应用增量，再更新菜单。增量只能应用到对应持有者，不能当成独立集合、存档或 RPC 参数读取。

??? example "注册可保存的坐标值"

    ```java
    public record ScanTarget(BlockPos position) {
        public static final Codec<ScanTarget> CODEC =
                BlockPos.CODEC.xmap(ScanTarget::new, ScanTarget::position);

        public static void registerFieldCodec() {
            FieldCodecs.register(ScanTarget.class, CODEC);
        }
    }
    ```

    在附属模组初始化时调用 `ScanTarget.registerFieldCodec()`。受管对象可将 `ScanTarget` 用作保存或同步字段。

持久化以 `SyncFieldData.CODEC` 和相应的注册表上下文写入。网络字段按自身 Codec 直接编码。上下文 Codec 提供值的编码方式，调用者选择保存或网络场景。 [FieldCodecs 源码](https://github.com/ModularMCLib/GregTech-Post-Modern/blob/1.21/src/main/java/com/modularmc/gtpm/api/sync_system/FieldCodecs.kt)
