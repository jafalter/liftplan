package io.github.jafalter.liftplan.core.rotation

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ProgressFileTest {
    @Test
    fun `reads back what was written`() {
        val progresses = listOf(
            Progress(),
            Progress(PlanState(2, 1, Deload.WEEK), previous = PlanState(2, 0, Deload.COMEBACK))
        )
        for (progress in progresses) {
            assertEquals(progress, readProgress(writeProgress(progress)))
        }
    }

    @Test
    fun `gives null for a damaged file`() {
        val state = """{"week":0,"session":0,"deload":null}"""
        val damaged = listOf(
            "",
            "[]",
            "{}",
            """{"current":$state""",
            """{"current":$state,"previous":3}""",
            """{"current":{"week":"x","session":0,"deload":null},"previous":null}""",
            """{"current":{"week":0,"session":0,"deload":"NAP"},"previous":null}"""
        )
        for (text in damaged) {
            assertNull(readProgress(text), text)
        }
    }
}
