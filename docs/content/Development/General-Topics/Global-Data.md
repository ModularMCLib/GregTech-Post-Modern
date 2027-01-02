---
title: 世界与维度存档
---


# 保存世界和维度数据

先确定数据属于整个服务器，还是属于某一个维度。两个维度可以在相同的方块坐标拥有不同的管网。团队目录则需要让玩家跨维度访问同一份记录。

| 作用范围 | 获取存储 | 示例 |
| --- | --- | --- |
| 整个服务器 | `server.getDataStorage()` | 团队目录 `gtpm:team_data`、末影通道 `gtpm:virtual_entry_data`、披风 `gtpm:capes` |
| 当前维度 | `level.getDataStorage()` | 能量网络 `gtpm:energy_net`、流体管网 `gtpm:fluid_pipe_net`、基岩矿脉 `gtpm:bedrock_ore` |

在服务端线程上调用相应存储的 `computeIfAbsent(TYPE)`。同一个类型在同一个存储内复用实例。切换世界后，从新的服务器或维度重新取实例。


## 声明存档类型

`ManagedSavedData` 用 `FieldCodecs.createCodec` 根据 `@SaveField` 创建存档编解码器。工厂不需要维度参数时使用 `savedType`，需要用所属维度初始化对象时使用 `levelType`。选择哪一个工厂取决于构造参数，数据的作用范围由调用方选择的存储决定。

??? example "保存每个维度独立的计数器"

    ```java
    public final class VeinCounter extends ManagedSavedData {

        private static final SavedDataType<VeinCounter> TYPE = savedType(
                Identifier.fromNamespaceAndPath("example", "vein_counter"), VeinCounter::new);

        @SaveField
        private long count;

        public static VeinCounter get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(TYPE);
        }

        public long recordVein() {
            setDirty();
            return ++count;
        }
    }
    ```

修改持久字段时调用 `setDirty()`，让 Minecraft 在保存时写回数据。只给需要持久化的字段添加 `@SaveField`。可从已加载机器重建的空间索引可以留在维度附件中，例如 `GTAttachmentTypes.MULTIBLOCKS`。


## 选择存档 ID

`GTPM.id("world_id")` 生成 `gtpm:world_id`。路径中直接写数据名称。附属模组应使用自己的命名空间，如上例的 `example:vein_counter`。

`ManagedSyncBlockEntity` 的 `gtpm_sync_data` 是方块实体内部的字段键。世界与维度的 `SavedDataType` 使用各自的标识和字段 Codec。两者的保存位置不同。参见[持有者与 Codec](../Data-Sync-System/Usage.md)和 [ManagedSavedData 源码](https://github.com/ModularMCLib/GregTech-Post-Modern/blob/26.1/src/main/java/com/modularmc/gtpm/api/sync_system/managed/ManagedSavedData.kt)。
