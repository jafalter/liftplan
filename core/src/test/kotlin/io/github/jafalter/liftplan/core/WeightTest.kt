package io.github.jafalter.liftplan.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class WeightTest {
    @Test
    fun `rounds to the nearest increment`() {
        assertEquals(82.5, roundToIncrement(82.0))
        assertEquals(80.0, roundToIncrement(81.0))
        assertEquals(81.0, roundToIncrement(81.2, incrementKg = 1.0))
    }

    @Test
    fun `rejects an increment that is not positive`() {
        assertThrows(IllegalArgumentException::class.java) { roundToIncrement(80.0, incrementKg = 0.0) }
    }
}
