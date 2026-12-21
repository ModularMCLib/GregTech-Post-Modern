---
title: 超频与并行
---


# 超频与并行

机器在 `IRecipeLogicMachine.fullModifyRecipe` 中为运行时配方应用修改器。`GTRecipe` 的 `tier` 表示配方等级，`getInputEUt()` 和 `getOutputEUt()` 返回每刻总用电量和发电量。


## 电力超频

超频参数由机器的 `getOverclock()` 提供。每个机型共用一份不可变配置，配方运行时只读取本次可用的电压和物料。超频档数仍受机器等级、配方等级、玩家选定电压以及其他线程已占用的功率限制。

| `OverclockingLogic` 预设 | 每档功耗 | 每档速度 | 允许亚刻时每档增加的倍率 |
| --- | ---: | ---: | ---: |
| `LOSSY` 有损 | ×4 | ×2 | ×2 |
| `PERFECT` 无损 | ×4 | ×4 | ×4 |
| `HIGH_LOSS` 超损 | ×8 | ×2 | ×2 |

默认在 1 Tick 停止。普通电力单方块 `SimpleTieredMachine` 和 `ProcessingMultiblockMachine` 系列使用 `LOSSY_SUBTICK`。大型化学反应釜使用 `PERFECT_SUBTICK`。装配线和工业熔炉保留 1 Tick 下限。电力高炉按温差决定有多少档无损超频。

??? example "让一个机型使用超损超频，并允许亚刻并行"

    ```java
    public static final MachineFactory FACTORY = new MachineFactory(
            MyReactor::new, OverclockingLogic.HIGH_LOSS.withSubtick());

    @Override
    public OverclockingLogic getOverclock() {
        return FACTORY.overclock();
    }
    ```

    注册这个多方块时传入 `MyReactor.FACTORY`。构造方法和超频参数都放在机型类里，注册时直接生成提示。子类沿用相同规则时可以写 `MyReactor.FACTORY.withConstructor(MyOtherReactor::new)`。

    也可以使用 `new OverclockingLogic(8, 3, false)` 让每档耗电变成 8 倍、速度变成 3 倍，在 1 Tick 停止。两个倍率使用正整数。配置放在机型的静态常量中。

发电配方以 `getOutputEUt()` 读取每刻产出。大型燃烧引擎的燃料显示使用当前运行配方中的实际输入。尚未运行但已经找到候选时，才按机器可用发电电压预估并行消耗。


## 并行与批处理

默认的 `GTRecipeModifiers.PROCESSING` 先应用普通并行，再按机器自身的规则超频。`BATCH_PROCESSING` 在这两步之后应用已有的批处理逻辑。`CLEAN_BATCH_PROCESSING` 在加工前额外检查环境。

例如，普通并行设为 8，配方已经达到 1 Tick，机器还能进行两档有损超频。物料和功率充足时，`parallels` 为 8，`subtickParallels` 为 4，未开启批处理时共加工 32 份。控制面板仍显示 8。若物料只够加工 24 份，亚刻并行退到上一整档，实际加工 16 份并按该档扣电。亚刻倍率不会写回并行控制仓或主机设置。

`GTRecipe.getTotalRuns()` 合计普通并行、亚刻并行和批处理倍率。物料随对应的修改器缩放一次。自定义修改器应同时更新实际用量与倍率。


## 控制仓档位

普通并行控制仓限制每条任务的并行数，从 IV 的 4 并行开始，每升一档上限变为原来的 4 倍。超线程仓决定机器同时推进的任务数，从 UV 的 4 条线程开始，每升一档线程数翻倍。

| 电压 | 普通并行控制仓上限 | 超线程仓线程上限 |
| --- | ---: | ---: |
| IV | 4 | — |
| LuV | 16 | — |
| ZPM | 64 | — |
| UV | 256 | 4 |
| UHV | 1,024 | 8 |
| UEV | 4,096 | 16 |
| UIV | 16,384 | 32 |
| UXV | 65,536 | 64 |
| OpV | 262,144 | 128 |
| MAX | 1,048,576 | 256 |

并行控制仓和超线程仓都在页面中央设置数量，默认取当前档位上限，最小值是 1。可以直接输入数值，也可以使用左右按钮。单击调整 1，按住 `Shift` 调整 8，按住 `Ctrl` 调整 64，同时按住两个键调整 512。

无限并行控制仓 `gtpm:infinite_parallel_hatch` 使用 MAX 外壳，提供 `PartAbility.PARALLEL_HATCH`，上限为 `9,007,199,254,740,991`。输入数量、输出容量和功率仍会限制每次实际启动的并行数。并行上限、线程数和实际运行倍率使用 `long`，可通过 `GTRecipe.getTotalRuns()` 读取并行、子刻并行与批处理的总倍率。


## 机器自带并行

加工机器在 `IRecipeLogicMachine` 中提供 `getMaxParallels()` 和 `getMaxThreads()`。电力和蒸汽单方块共用 `SingleBlock` 的默认值 1。多方块从控制仓读取设置，无仓时同样返回 1。机型可以覆写任一方法，按等级或结构计算自己的上限。

蒸汽碾磨机、蒸汽熔炼炉和工业熔炉在构造时通过 `attachPersistentTrait("parallel", new ParallelSetting())` 启用右下角设置。默认跟随硬件上限，手动设置从下一次启动生效。硬件降级会限制实际并行，恢复等级后仍沿用玩家的请求。发电机、大型燃烧引擎和大型涡轮按燃料与目标功率决定并行，不显示该设置。

机器自身的等级在注册时通过 `.tier(tier)` 指定。实现 `ITieredMachine` 后，`getTier()` 默认读取机器定义，只有按压力等特殊规则定级的机型需要覆写。电力多方块可以通过 `getVoltageTier()` 读取供电等级。没有固定等级时，`getTier()` 跟随供电等级，显式注册的 ULV 仍为 0。

采矿多方块继承 `MiningMultiblockMachine`。`getMiningTier()` 按总输入功率计算，最多比机型等级提高一档，`isMiningBoosted()` 表示当前是否升档。钻机的矿脉枯竭概率仍按 `getTier()` 计算。

多方块主机通过 `getTier(StructureTier.COIL)` 读取主结构线圈，通过 `getTier(StructureTier.FILTER)` 读取过滤器。传入结构名可读取子结构，例如 `getTier("heater", StructureTier.COIL)`。没有匹配值时返回该类型的默认值。仅在安装模块后才生效的加成应使用 `findTier("heater", StructureTier.COIL)`，模块缺失或卸载时返回 `null`。服务端在结构成型回调中就能读取本次匹配结果。

??? example "工业熔炉按线圈等级决定每条线程的并行上限"

    ```java
    public static final MachineFactory FACTORY = new MachineFactory(
            MultiSmelterMachine::new, OverclockingLogic.LOSSY, StructureTier.COIL.smelting.tips());

    @Override
    public long getMaxParallels() {
        return StructureTier.COIL.smelting.value(this);
    }
    ```

在 `CoilTier` 中，`effect(名称, 算法)` 绑定线圈数据，`.tips(...)` 声明主机提示，`.itemTips(...)` 使用同一算法的结果生成线圈物品提示。调用 `.register()` 后保存返回的 `TierEffect`。主机用 `value(this)` 直接读取效果，已经拿到线圈时可用 `valueOf(coil)`。物品按注册顺序显示各项效果，主机只显示自己选择的规则。

例如 `StructureTier.COIL.smelting` 定义每级 32 并行。热解炉和裂化机分别使用 `GTRecipeModifiers.PYROLYSIS` 和 `GTRecipeModifiers.CRACKING`，修改器附带对应的线圈提示。

??? example "按附加结构的线圈等级增加线程"

    在机型注册时声明一次效果，将 `HEATER_THREADS.tips()` 传给主机工厂。指定 `.structure("heater")` 后，附加结构缺失或卸载时贡献为 0。

    ```java
    private static final TierEffect<ICoilType> HEATER_THREADS = StructureTier.COIL
            .effect("heater.threads", ICoilType::getLevel)
            .structure("heater")
            .tips((tips, text) -> tips.line(TipRole.BONUS, text.line(lang -> lang
                    .source("Each heater coil level adds one thread.")
                    .translation(MinecraftLocale.ZH_CN, "加热模块的线圈每级增加 1 条线程。"))))
            .register();

    @Override
    public long getMaxThreads() {
        return HEATER_THREADS.addTo(super.getMaxThreads(), this);
    }
    ```

多方块的物品提示直接显示加工规则。结构允许的并行控制仓、超线程仓和激光输入、输出由候选位置决定，只有附属结构提供的能力会单独标明所需结构。按住 Shift 只补充主结构的尺寸。

`getConfiguredParallelLimit()` 返回本次可请求的上限。物料、输出空间和功率进一步限制可运行的份数。需要特殊耗时或耗能公式时覆写 `parallelModifier(recipe, parallels)`。工业熔炉以线圈的完整处理能力计算耗时，调低设置不会改变线圈性能。


## 独立加工线程 {#recipe-threads}

!!! warning inline end "现有机型默认单线程，结构尚未开放超线程仓"

每条线程有自己的配方、进度、输入路径和待交付产物。服务器在同一个世界 Tick 内依次推进任务。线程数和单条配方并行数独立设置，整机共用库存与功率预算。例如，整机设置为 16 并行且安装了 UV 超线程仓，库存和功率充足时四条线程都能各运行 16 并行。若第一条线程用去 32 EU/t，整机预算为 48 EU/t，第二条线程只能使用余下的 16 EU/t。

每台配方机器从 1 条线程开始。普通机器只持有第一份任务状态。线程额度增加时，整机先找可执行的配方，匹配成功后才分配额外任务。额度变化不会改变机器特性或 RPC 编号。

??? example "允许新多方块安装超线程仓"

    在允许安装舱室的位置加入 `PatternPredicate.hyperthreadHatch()` 作为可选匹配项。如果使用 JSON 结构，可将下面的对象放进该位置的候选列表。

    ```json
    { "abilities": "hyperthread_hatch", "maxCount": 1 }
    ```

主机可覆写 `getMaxThreads()` 返回最终线程总数。`super.getMaxThreads()` 返回超线程仓的当前设置，无仓时为 1。用这个值可以保留仓室贡献、限制上限或计算主机自带的线程数。主结构和子结构成型、失效，或仓室设置变化时会重新计算。由机器自行更新的等级或模式发生变化时，调用 `getRecipeLogic().refreshThreads()` 唤醒空闲主机。计算发生在服务端，稳定运行期间不会每刻读取结构。

??? example "按附加结构的段数与等级增加线程"

    假设机型声明了名为 `processing` 的子结构，匹配时每个重复段记录一次 `section`，并在 `tier` 中写入等级。下面的公式让每段增加与等级相同的线程数。仓室提供 4 条、子结构有 3 段且等级为 2 时，总数为 10。

    ```java
    private static final TierEffect<MultiblockControllerMachine> EXTRA_THREADS = TierEffect.whenFormed(
            "processing", facts -> (long) facts.count("section") * facts.getInt("tier"),
            REGISTRATE.tips("processing_threads", (tips, text) -> tips.line(TipRole.BONUS,
                    text.line(lang -> lang.source("Each processing section adds one thread per tier.")
                            .translation(MinecraftLocale.ZH_CN, "加工结构每段每级增加 1 条线程。")))));

    @Override
    public long getMaxThreads() {
        return EXTRA_THREADS.addTo(super.getMaxThreads(), this);
    }
    ```

    将 `EXTRA_THREADS.tips()` 传给机型的 `MachineFactory`。子结构未成型时贡献为 0，`addTo` 保留仓室提供的额度，合计最多为 `Long.MAX_VALUE`。同样的规则可以在 `getMaxParallels()` 中使用。若机型直接决定总上限，可用 `value(this)` 读取结果，确保最终上限至少为 1。

`RecipeLogic.threadCount()` 返回可开工的总额度，`allocatedThreads()` 返回实际持有的任务槽数。遍历时使用后者作为 `thread(index)` 的上界，索引从 0 开始。线程上限调低后，尚未完成的任务继续占用额度，超出的槽位在交付完成后回收。

多方块未安装超线程仓时可覆写 `allowsDuplicatesWithoutHatch()` 允许重复配方。安装仓室时使用左下角的「允许重复配方」开关。默认关闭，同一类型和 ID 的配方只能占用一条线程。开启后，其他线程可以同时运行该配方。关闭重复不会中断已扣料的任务。

主机材料列表按线程编号逐段排列。Jade 会把产物种类和组件一致、总时长相同、组内进度相差最多 1 Tick 的线程合成一条进度条，并显示 `#1 #3` 等编号。连续五条及以上的编号会缩写成 `#1–#8` 这样的范围。数量和产物排列顺序不影响合条。产物栏汇总所有线程的数量，概率产物按期望值显示。

[配方执行](../Recipe-Logic/Recipe-Execution.md) · [自定义修改器](../../Modpacks/Recipes/Custom-Recipe-Modifiers.md)
