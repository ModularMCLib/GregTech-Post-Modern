package com.modularmc.gtpm.api.recipe.chance.logic;

import org.jspecify.annotations.NullMarked;

/** One branch of a mutually exclusive draw, shared by items and fluids on the same side and phase. */
@NullMarked
public record ExclusiveGroup(int id, int chance) {}
