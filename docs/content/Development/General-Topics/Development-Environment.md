---
title: 开发运行环境
---


# 开发运行环境

`26.1` 分支面向 Minecraft 26.1.2，使用 NeoForge ModDevGradle 和 Gradle Wrapper 9.9.4。Java 与 Kotlin 的工具链都使用 JDK 25。在 IDEA 中将项目 SDK、Gradle JVM 和游戏运行配置的 JRE 设为 JDK 25。 [构建版本目录](https://github.com/ModularMCLib/GregTech-Post-Modern/blob/26.1/gradle/libs.versions.toml) · [模组依赖版本](https://github.com/ModularMCLib/GregTech-Post-Modern/blob/26.1/gradle/forge.versions.toml)


## 启动游戏

| Gradle 任务 | 入口 |
| --- | --- |
| `runClient`、`runServer` | 使用额外开发依赖的客户端和服务端。 |
| `runCleanClient`、`runCleanServer` | 使用常规开发依赖的客户端和服务端。 |
| `runGameTestServer` | 加载 `test` 源集，在 `run/gametest/server` 通过 `--tests gtpm:*` 选择 GTPM 的 GameTest。 |
| `runGameTestClient` | UI 或交互验证用的测试客户端，游戏目录为 `run/gametest/client`。 |
| `runData` | 通过 `clientData()` 启动数据生成，输出到 `src/generated/resources/`。 |

普通启动使用 GTPM 的常规源集。GameTest 入口加载包含测试配方、结构夹具与 NeoForge Test Framework 的测试源集。

仓库的 `gradle.properties` 已设置 `recipeViewer = jei`。26.1.2 的 LDLib2 缺少 EMI 集成，主源集暂时排除了 EMI 适配代码。开发时使用 JEI 即可。

??? example "使用 Gradle Wrapper 指定 JEI"

    ```powershell
    .\gradlew.bat runCleanClient -PrecipeViewer=jei
    ```


## 接口注入和源码包

[ModDevGradle 配置](https://github.com/ModularMCLib/GregTech-Post-Modern/blob/26.1/gradle/scripts/moddevgradle.gradle) 中的 `interfaceInjectionData` 通过 `from(file)` 加载 [interfaces.json](https://github.com/ModularMCLib/GregTech-Post-Modern/blob/26.1/gradle/injected_interfaces/interfaces.json)，并用 `publish file` 声明发布同一份文件。开发环境中的 `MappedRegistry` 和 `VertexConsumer` 分别获得 `IMappedRegistryAccess` 和 `VertexConsumerExt` 接口。

运行 `sourcesJar` 会打包主源集中的原始 Java 和 Kotlin 文件，保留 Lombok 注解。
