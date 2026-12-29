package com.modularmc.gtpm.api.multiblock.pattern.model.measurement

import com.modularmc.gtpm.api.multiblock.pattern.layout.PatternAxis.Companion.of
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDefinition
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternDirection
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternOrigin
import com.modularmc.gtpm.api.multiblock.pattern.model.PatternPredicateDefinition
import com.modularmc.gtpm.api.multiblock.pattern.model.expression.PatternIntegerExpression.Add
import com.modularmc.gtpm.api.multiblock.pattern.model.expression.PatternIntegerExpression.Constant
import com.modularmc.gtpm.api.multiblock.pattern.model.expression.PatternIntegerExpression.Parameter
import com.modularmc.gtpm.api.multiblock.pattern.model.expression.PatternSizeConstraint.Comparison.GREATER_OR_EQUAL
import com.modularmc.gtpm.api.multiblock.pattern.model.expression.PatternSizeConstraint.Comparison.LESS_OR_EQUAL

/** Boundary distance along a definition direction, bound to one declared root integer parameter. */
data class PatternMeasurement(val id: String, val parameter: String, val start: PatternOrigin.Offset, val direction: PatternDirection, val minimum: Int, val maximum: Int, val boundary: PatternPredicateDefinition)

internal fun PatternDefinition.oppositeDistance(index: Int): Int? {
	if (sizeConstraints.isEmpty()) return null
	(val direction, val start, val minimum, val maximum) = measurements[index]
	return measurements.indices.singleOrNull {
		val candidate = measurements[it]
		candidate.start == start && candidate.direction != direction && of(candidate.direction) == of(direction) &&
			candidate.minimum == minimum && candidate.maximum == maximum
	}
}

/** Bounds on the sum of two measured distances, excluding the controller itself. */
internal fun PatternDefinition.distanceSum(index: Int, other: Int): IntRange? {
	val a = Parameter(measurements[index].parameter)
	val b = Parameter(measurements[other].parameter)
	val forward = Add(a, b)
	val reverse = Add(b, a)
	var min = 0
	var max = Int.MAX_VALUE
	for ([left, comparison, right] in sizeConstraints) {
		if (right !is Constant || (left != forward && left != reverse)) continue
		when (comparison) {
			GREATER_OR_EQUAL -> min = maxOf(min, right.value)
			LESS_OR_EQUAL -> max = minOf(max, right.value)
			else -> continue
		}
	}
	return if (min == 0 && max == Int.MAX_VALUE) null else min..max
}
