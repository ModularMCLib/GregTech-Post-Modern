---
title: 自定义配方类型
---


# 自定义配方类型

使用附属模组自己的 `GTRegistrate` 声明配方类型。调用 `register()` 时会登记默认配方分类、配方类型和序列化器。`setMaxIOSize` 依次指定物品输入、物品输出、流体输入和流体输出槽位上限。

??? example "注册有一个物品输入和输出的类型"

    ```java
    static final GTRecipeType POLISHING = REGISTRATE.recipeType("polishing")
            .group(GTRecipeTypes.ELECTRIC)
            .setMaxIOSize(1, 1, 0, 0)
            .register();
    ```

上例中的 `REGISTRATE` 属于模组 `example`。在机器构建器上用 `recipeType(POLISHING)` 绑定类型。数据包用 `"type": "example:polishing"`，Java 配方生成使用 `POLISHING.recipeBuilder(id)`。若要展示和处理原版熔炼配方，可在注册前调用 `.proxyRecipe(RecipeType.SMELTING)`。 [添加机器配方](../Recipes/Adding-and-Removing-Recipes.md) · [配方界面](LDLib-UI-Editor.md)
