package io.github.jafalter.liftplan.core.library

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class OwnLibraryTest {
    @Test
    fun `reads back what was written`() {
        val library = OwnLibrary(
            tips = mapOf("dip" to listOf("Say \"hi\"", "Zwei\nZeilen: ä"), "push-up" to emptyList()),
            media = mapOf(
                "dip" to OwnMedia(OwnMedia.Type.IMAGE, "a.jpg"),
                "clamshell" to OwnMedia(OwnMedia.Type.VIDEO, "b")
            ),
            exercises = listOf(
                Exercise(
                    id = "clamshell",
                    name = "Clamshell",
                    aliases = emptyList(),
                    muscles = listOf(Muscle.GLUTES, Muscle.LOWER_BACK),
                    equipment = listOf(Equipment.BAND, Equipment.SMITH_MACHINE)
                )
            )
        )
        assertEquals(library, readOwnLibrary(writeOwnLibrary(library)))
        assertEquals(OwnLibrary(), readOwnLibrary(writeOwnLibrary(OwnLibrary())))
    }

    @Test
    fun `gives null for a damaged file`() {
        val damaged = listOf(
            "",
            "[]",
            "{}",
            """{"tips":{"dip":"no list"},"media":{},"exercises":[]}""",
            """{"tips":{},"media":{"dip":{"type":"song","file":"a"}},"exercises":[]}""",
            """{"tips":{},"media":{},"exercises":[{"id":"a"}]}"""
        )
        for (text in damaged) {
            assertNull(readOwnLibrary(text), text)
        }
    }

    @Test
    fun `makes an id from the name`() {
        assertEquals("plie-squat", exerciseIdFor(" Plié  squat! ", emptySet()))
        assertEquals("gross-90-90", exerciseIdFor("Groß 90/90", emptySet()))
        assertEquals("exercise", exerciseIdFor("深蹲", emptySet()))
        assertEquals("dip-3", exerciseIdFor("Dip", setOf("dip", "dip-2")))
    }
}
