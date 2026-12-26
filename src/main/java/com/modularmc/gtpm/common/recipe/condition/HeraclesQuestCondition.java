package com.modularmc.gtpm.common.recipe.condition;

import com.modularmc.gtpm.api.machine.trait.RecipeLogic;
import com.modularmc.gtpm.api.recipe.GTRecipe;
import com.modularmc.gtpm.api.recipe.RecipeCondition;
import com.modularmc.gtpm.api.recipe.condition.RecipeConditionType;
import com.modularmc.gtpm.common.data.GTRecipeConditions;
import com.modularmc.gtpm.integration.team.TeamQuests;

import net.minecraft.network.chat.Component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import earth.terrarium.heracles.common.handlers.quests.QuestHandler;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.NotNull;

@NoArgsConstructor
public class HeraclesQuestCondition extends RecipeCondition<HeraclesQuestCondition> {

    // spotless:off
    public static final MapCodec<HeraclesQuestCondition> CODEC = RecordCodecBuilder.mapCodec(instance -> RecipeCondition.isReverse(instance).and(
            Codec.STRING.fieldOf("questId").forGetter(val -> val.questId)
    ).apply(instance, HeraclesQuestCondition::new));
    // spotless:on

    private String questId;

    public HeraclesQuestCondition(String questId) {
        this.questId = questId;
    }

    public HeraclesQuestCondition(boolean isReverse, String questId) {
        super(isReverse);
        this.questId = questId;
    }

    @Override
    public RecipeConditionType<HeraclesQuestCondition> getType() {
        return GTRecipeConditions.HERACLES_QUEST;
    }

    @Override
    public Component getTooltips() {
        String questTitle = QuestHandler.get(questId).display().title().toString();

        if (isReverse) {
            return Component.translatable("recipe.condition.quest.not_completed.tooltip", questTitle);
        } else {
            return Component.translatable("recipe.condition.quest.completed.tooltip", questTitle);
        }
    }

    @Override
    public boolean testCondition(@NotNull GTRecipe recipe, @NotNull RecipeLogic recipeLogic) {
        var completed = TeamQuests.heracles(recipeLogic.getMachine(), questId);
        // RecipeCondition.check compares this result with isReverse.
        return completed == null ? isReverse : completed;
    }

    @Override
    public HeraclesQuestCondition createTemplate() {
        return new HeraclesQuestCondition();
    }
}
