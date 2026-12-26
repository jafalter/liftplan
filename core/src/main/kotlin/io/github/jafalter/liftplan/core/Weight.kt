package io.github.jafalter.liftplan.core

import kotlin.math.roundToInt

/** Rounds [weightKg] to the nearest multiple of [incrementKg]. */
fun roundToIncrement(weightKg: Double, incrementKg: Double = 2.5): Double {
    require(incrementKg > 0) { "incrementKg must be positive, was $incrementKg" }
    return (weightKg / incrementKg).roundToInt() * incrementKg
}
