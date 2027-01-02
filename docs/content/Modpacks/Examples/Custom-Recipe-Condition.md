---
title: 自定义配方条件
---


# 为配方添加最低高度条件

如果只需要限制主机所在的高度范围，可以直接使用[内置条件 `gtpm:pos_y`](../Recipes/Recipe-Conditions.md)。下面用单个下限演示附属模组如何声明自己的条件、注册编解码器并在数据包中引用。


## 定义条件

将以下两个片段放在附属模组的同一个注册类中。示例使用模组 ID `example`，`REGISTRATE` 是该模组的 `GTRegistrate` 实例。

??? example "检查主机所在方块的 Y 坐标"

    ```java
    public static final class MinimumHeight extends RecipeCondition<MinimumHeight> {

        public static final MapCodec<MinimumHeight> CODEC = RecordCodecBuilder.mapCodec(instance ->
                RecipeCondition.isReverse(instance)
                        .and(Codec.INT.fieldOf("height").forGetter(value -> value.height))
                        .apply(instance, MinimumHeight::new));

        private final int height;

        public MinimumHeight(boolean reverse, int height) {
            super(reverse);
            this.height = height;
        }

        @Override
        public RecipeConditionType<MinimumHeight> getType() {
            return MINIMUM_HEIGHT;
        }

        @Override
        public Component getTooltips() {
            return Component.literal((isReverse ? "Y < " : "Y ≥ ") + height);
        }

        @Override
        protected boolean testCondition(GTRecipe recipe, RecipeLogic logic) {
            return logic.getBlockPos().getY() >= height;
        }

        @Override
        public MinimumHeight createTemplate() {
            return new MinimumHeight(false, 0);
        }
    }
    ```

`testCondition` 只检查原始条件。`RecipeCondition.check` 根据 `reverse` 决定是否反转结果。主机位置在运行期间固定，沿用默认的 `perTick() == false` 即可。


## 注册与使用

??? example "登记 example:minimum_height"

    ```java
    public static final RecipeConditionType<MinimumHeight> MINIMUM_HEIGHT = REGISTRATE
            .recipeCondition("minimum_height")
            .factory(() -> new MinimumHeight(false, 0))
            .codec(MinimumHeight.CODEC)
            .register();
    ```

在配方加载前完成注册。工厂创建默认实例，`MapCodec` 负责读取和写入条件参数。使用 Java 配方构建器时，在 `save` 前调用 `builder.addCondition(new MinimumHeight(false, 70))`。

??? example "在机器配方 JSON 中要求 Y 不低于 70"

    ```json
    {
      "recipeConditions": [
        { "type": "example:minimum_height", "height": 70 }
      ]
    }
    ```

主机位于 Y=69 时条件不成立，位于 Y=70 时成立。在同一条目加入 `"reverse": true` 后，只有 Y 低于 70 的主机才符合条件。

[内置高度条件](https://github.com/ModularMCLib/GregTech-Post-Modern/blob/26.1/src/main/java/com/modularmc/gtpm/common/recipe/condition/PositionYCondition.java) · [条件注册示例](https://github.com/ModularMCLib/GregTech-Post-Modern/blob/26.1/src/main/java/com/modularmc/gtpm/common/data/GTRecipeConditions.java)
