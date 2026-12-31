package com.modularmc.gtpm.api.recipe;

import com.modularmc.gtpm.api.capability.recipe.IO;
import com.modularmc.gtpm.api.capability.recipe.RecipeCapability;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.network.chat.Component;

import org.jetbrains.annotations.Nullable;

/**
 * @param isSuccess is action success
 * @param reason    if fail, fail reason
 */
@TransKey("gtpm.recipe_logic.no_contents")
@EnUS("Recipe has no Contents")
@ZhCN("配方无内容")
@TransPrefix(valuePrefix = "gtpm.recipe_logic")
@VariantEnUS(id = "no_capabilities", value = "Machine has no Capabilities")
@VariantZhCN(id = "no_capabilities", value = "机器无功能")
public record ActionResult(boolean isSuccess, @Nullable Component reason, @Nullable RecipeCapability<?> capability,
                           @Nullable IO io) {

    public final static ActionResult SUCCESS = new ActionResult(true, null, null, null);
    public final static ActionResult FAIL_NO_REASON = new ActionResult(false, null, null, null);
    public final static ActionResult PASS_NO_CONTENTS = new ActionResult(true,
            Component.translatable("gtpm.recipe_logic.no_contents"), null, null);
    public final static ActionResult FAIL_NO_CAPABILITIES = new ActionResult(false,
            Component.translatable("gtpm.recipe_logic.no_capabilities"), null, null);

    public static ActionResult fail(@Nullable Component component, @Nullable RecipeCapability<?> capability, IO io) {
        return new ActionResult(false, component, capability, io);
    }

    public Component reason() {
        if (reason == null) return Component.empty();
        return reason;
    }
}
