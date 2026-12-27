package io.github.jafalter.liftplan.core.library

import java.text.Normalizer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

enum class Muscle {
    CHEST,
    BACK,
    LOWER_BACK,
    TRAPS,
    SHOULDERS,
    BICEPS,
    TRICEPS,
    FOREARMS,
    CORE,
    GLUTES,
    QUADS,
    HAMSTRINGS,
    ADDUCTORS,
    ABDUCTORS,
    CALVES
}

enum class Equipment { BARBELL, EZ_BAR, DUMBBELL, CABLE, MACHINE, SMITH_MACHINE, BODYWEIGHT, BAND, OTHER }

/**
 * @property aliases other ids for the same exercise, for example `weighted-dip` for `dip`.
 * @property muscles the main muscle first.
 * @property media null for an exercise that does not come with the app.
 */
data class Exercise(
    val id: String,
    val name: String,
    val aliases: List<String>,
    val muscles: List<Muscle>,
    val equipment: List<Equipment>,
    val media: Media? = null
)

/** Media files with the credit that their licence, CC BY-SA 4.0, asks for. */
data class Media(val type: Type, val files: List<String>, val source: String, val author: String, val changes: String) {
    /** A [VIDEO] is one looping file. A [DRAWING] is two pictures, the start and the end of the movement. */
    enum class Type { VIDEO, DRAWING }
}

/** Finds exercises by id and by search. */
class ExerciseCatalogue(val exercises: List<Exercise>) {
    private val byId = buildMap {
        for (exercise in exercises) {
            for (id in exercise.aliases + exercise.id) {
                require(put(id, exercise) == null) { "The id $id is used twice" }
            }
        }
    }

    /** All ids and aliases, for checking an imported plan. */
    val ids: Set<String> get() = byId.keys

    fun find(id: String): Exercise? = byId[id]

    /** Finds exercises whose name or an id contains every word of [query]. Null matches any muscle or equipment. */
    fun search(query: String = "", muscle: Muscle? = null, equipment: Equipment? = null): List<Exercise> {
        val words = simplify(query).split(" ").filter { it.isNotEmpty() }
        return exercises.filter { exercise ->
            (muscle == null || muscle in exercise.muscles) &&
                (equipment == null || equipment in exercise.equipment) &&
                words.all { it in simplify("${exercise.name} ${exercise.id} ${exercise.aliases.joinToString(" ")}") }
        }
    }

    companion object {
        /** Reads the `catalogue.json` written by `tools/media/build_media.py`. */
        fun parse(json: String): ExerciseCatalogue = ExerciseCatalogue(
            Json.parseToJsonElement(json).jsonObject.list("exercises") {
                parseExercise(it.jsonObject)
            }
        )
    }
}

internal fun parseExercise(json: JsonObject): Exercise {
    val media = json["media"]?.jsonObject
    return Exercise(
        id = json.text("id"),
        name = json.text("name"),
        aliases = json.list("aliases") { it.jsonPrimitive.content },
        muscles = json.list("muscles") { Muscle.valueOf(enumName(it.jsonPrimitive.content)) },
        equipment = json.list("equipment") { Equipment.valueOf(enumName(it.jsonPrimitive.content)) },
        media = media?.let {
            Media(
                type = Media.Type.valueOf(enumName(it.text("type"))),
                files = it.list("files") { file -> file.jsonPrimitive.content },
                source = it.text("source"),
                author = it.text("author"),
                changes = it.text("changes")
            )
        }
    )
}

internal fun JsonObject.text(key: String) = getValue(key).jsonPrimitive.content

private fun <T> JsonObject.list(key: String, item: (JsonElement) -> T) = getValue(key).jsonArray.map(item)

internal fun enumName(text: String) = text.uppercase().replace('-', '_')

internal val ACCENTS = Regex("\\p{Mn}+")

/** Makes "Pull-up" and "pull up", or "plié" and "plie", the same. */
private fun simplify(text: String) =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(ACCENTS, "").lowercase().replace('-', ' ')

/** Reads the starter tips: a list of short texts per exercise id. */
fun parseTips(json: String): Map<String, List<String>> = parseTips(Json.parseToJsonElement(json).jsonObject)

internal fun parseTips(json: JsonObject): Map<String, List<String>> =
    json.mapValues { (_, tips) -> tips.jsonArray.map { it.jsonPrimitive.content } }
