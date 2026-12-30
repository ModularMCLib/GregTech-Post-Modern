package com.modularmc.gtpm.common.recipe.condition;

import com.modularmc.gtpm.GTPM;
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
import dev.ftb.mods.ftbquests.api.FTBQuestsAPI;
import dev.ftb.mods.ftbquests.quest.QuestObject;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@NoArgsConstructor
public class FTBQuestCondition extends RecipeCondition<FTBQuestCondition> {

    // spotless:off
    public static final MapCodec<FTBQuestCondition> CODEC = RecordCodecBuilder.mapCodec(instance -> RecipeCondition.isReverse(instance).and(
            Codec.LONG.fieldOf("questId").forGetter(val -> val.parsedQuestId)
    ).apply(instance, FTBQuestCondition::new));
    // spotless:on

    private long parsedQuestId;

    public FTBQuestCondition(long questId) {
        this.parsedQuestId = questId;
    };

    public FTBQuestCondition(boolean isReverse, long questId) {
        super(isReverse);
        this.parsedQuestId = questId;
    }

    private @Nullable QuestObject getQuest() {
        var file = FTBQuestsAPI.api().getQuestFile(GTPM.isClientThread());
        return file == null ? null : file.get(parsedQuestId);
    }

    @Override
    public RecipeConditionType<FTBQuestCondition> getType() {
        return GTRecipeConditions.FTB_QUEST;
    }

    @Override
    public Component getTooltips() {
        var quest = getQuest();
        Component questTitle = quest != null ? quest.getTitle() : Component.literal(Long.toHexString(parsedQuestId));

        if (isReverse) {
            return Component.translatable("recipe.condition.quest.not_completed.tooltip", questTitle);
        } else {
            return Component.translatable("recipe.condition.quest.completed.tooltip", questTitle);
        }
    }

    @Override
    public boolean testCondition(@NotNull GTRecipe recipe, @NotNull RecipeLogic recipeLogic) {
        var completed = TeamQuests.ftb(recipeLogic.getMachine(), parsedQuestId);
        // RecipeCondition.check compares this result with isReverse.
        return completed == null ? isReverse : completed;
    }

    @Override
    public FTBQuestCondition createTemplate() {
        return new FTBQuestCondition();
    }
}
