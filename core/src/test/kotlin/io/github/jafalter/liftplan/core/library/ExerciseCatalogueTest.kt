package io.github.jafalter.liftplan.core.library

import io.github.jafalter.liftplan.core.plan.PlanFormat
import io.github.jafalter.liftplan.core.plan.PlanParseResult
import io.github.jafalter.liftplan.core.plan.parsePlan
import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Checks the catalogue that is bundled with the app. */
class ExerciseCatalogueTest {
    private val folder = File(System.getProperty("liftplan.root"), "app/src/main/assets/exercises")
    private val catalogue = ExerciseCatalogue.parse(File(folder, "catalogue.json").readText())

    @Test
    fun `every media file exists and is used once`() {
        val listed = catalogue.exercises.flatMap { it.media?.files.orEmpty() }
        val existing = folder.list().orEmpty().toList() - "catalogue.json"
        assertEquals(existing.sorted(), listed.sorted())
        assertTrue(existing.all { File(folder, it).length() > 0 })
        for (exercise in catalogue.exercises) {
            val expected = if (exercise.media?.type == Media.Type.VIDEO) 1 else 2
            assertEquals(expected, exercise.media?.files.orEmpty().size, exercise.id)
        }
    }

    @Test
    fun `every media file is credited`() {
        val licences = File(System.getProperty("liftplan.root"), "MEDIA_LICENSES.md").readText()
        for (exercise in catalogue.exercises) {
            val media = checkNotNull(exercise.media)
            assertTrue(media.author.isNotBlank() && media.changes.isNotBlank(), exercise.id)
            assertTrue(media.source.startsWith("https://"), exercise.id)
            for (file in media.files) {
                assertTrue("| `$file` | ${media.author} | [link](${media.source}) |" in licences, file)
            }
        }
    }

    @Test
    fun `every exercise has a name, muscles, equipment and a valid id`() {
        val idFormat = Regex("[a-z0-9]+(-[a-z0-9]+)*")
        for (exercise in catalogue.exercises) {
            assertTrue(exercise.name.isNotBlank(), exercise.id)
            assertTrue(exercise.muscles.isNotEmpty() && exercise.equipment.isNotEmpty(), exercise.id)
            assertTrue((exercise.aliases + exercise.id).all(idFormat::matches), exercise.id)
        }
        val names = catalogue.exercises.map { it.name.lowercase() }
        assertEquals(emptySet<String>(), names.groupingBy { it }.eachCount().filterValues { it > 1 }.keys)
    }

    @Test
    fun `the main lifts of the real plan have a video`() {
        val lifts = listOf(
            "barbell-bench-press",
            "barbell-squat",
            "barbell-deadlift",
            "barbell-overhead-press",
            "barbell-row",
            "barbell-hip-thrust",
            "romanian-deadlift",
            "barbell-curl",
            "lying-triceps-extension",
            "weighted-dip"
        )
        for (lift in lifts) {
            assertEquals(Media.Type.VIDEO, catalogue.find(lift)?.media?.type, lift)
        }
    }

    @Test
    fun `the real plan only warns about exercises without media`() {
        val text = checkNotNull(javaClass.getResource("/sustain.yaml")).readText()
        val result = parsePlan(text, PlanFormat.YAML, catalogue.ids) as PlanParseResult.Success
        val unknown = result.warnings.map { it.message.substringAfter('"').substringBefore('"') }.toSet()
        assertEquals(
            setOf(
                "alternating-dumbbell-bench-press",
                "box-jump",
                "dumbbell-goblet-squat",
                "dumbbell-hang-clean-and-press",
                "dumbbell-high-pull",
                "dumbbell-jump-squat",
                "dumbbell-renegade-row",
                "kettlebell-speed-press",
                "kettlebell-swing",
                "plyo-inverted-row",
                "plyo-kettlebell-gorilla-row",
                "plyo-push-up",
                "pulsing-triceps-plyo-push-up",
                "push-up-progression",
                "single-arm-high-pulley-row",
                "single-arm-squat-row",
                "split-squat-jump"
            ),
            unknown
        )
    }

    @Test
    fun `starter tips belong to an exercise`() {
        val tips = parseTips(File(folder.parentFile, "tips.json").readText())
        assertTrue(tips.isNotEmpty())
        for ((id, texts) in tips) {
            assertEquals(id, catalogue.find(id)?.id)
            assertTrue(texts.size in 2..5 && texts.none { it.isBlank() }, id)
        }
    }

    @Test
    fun `finds exercises by id and alias`() {
        assertEquals("dip", catalogue.find("dip")?.id)
        assertEquals("dip", catalogue.find("weighted-dip")?.id)
        assertNull(catalogue.find("nonsense"))
    }

    @Test
    fun `searches by words, muscle and equipment`() {
        fun ids(query: String = "", muscle: Muscle? = null, equipment: Equipment? = null) =
            catalogue.search(query, muscle, equipment).map { it.id }

        assertEquals(catalogue.exercises.size, ids().size)
        assertTrue("barbell-incline-bench-press" in ids("PRESS incline"))
        assertEquals(ids("pull up"), ids("Pull-up"))
        assertEquals(listOf("dumbbell-plie-squat"), ids("plie"))
        assertTrue("dip" in ids("weighted dip"))
        val calves = catalogue.search(muscle = Muscle.CALVES, equipment = Equipment.BARBELL)
        assertTrue(calves.isNotEmpty())
        assertTrue(calves.all { Muscle.CALVES in it.muscles && Equipment.BARBELL in it.equipment })
        assertEquals(emptyList<String>(), ids("squat", Muscle.BICEPS, Equipment.CABLE))
    }

    @Test
    fun `rejects an id that is used twice`() {
        val dip = checkNotNull(catalogue.find("dip"))
        assertThrows(IllegalArgumentException::class.java) {
            ExerciseCatalogue(listOf(dip, dip.copy(id = "weighted-dip", aliases = emptyList())))
        }
    }
}
