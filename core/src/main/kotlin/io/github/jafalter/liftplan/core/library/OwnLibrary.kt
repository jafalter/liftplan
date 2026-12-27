package io.github.jafalter.liftplan.core.library

import java.text.Normalizer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * What you changed in the library. It lies on top of what comes with the app, so removing an entry brings back the
 * original.
 *
 * @property tips by exercise id. An empty list means that you deleted all tips.
 * @property media by exercise id.
 * @property exercises never have [Exercise.media] or aliases.
 */
data class OwnLibrary(
    val tips: Map<String, List<String>> = emptyMap(),
    val media: Map<String, OwnMedia> = emptyMap(),
    val exercises: List<Exercise> = emptyList()
)

/** @property file name of the copy that the app keeps. */
data class OwnMedia(val type: Type, val file: String) {
    enum class Type { IMAGE, VIDEO }
}

/** Writes the library for saving it on the phone. */
fun writeOwnLibrary(library: OwnLibrary): String = buildJsonObject {
    put("tips", JsonObject(library.tips.mapValues { (_, tips) -> textArray(tips) }))
    put(
        "media",
        JsonObject(
            library.media.mapValues { (_, media) ->
                buildJsonObject {
                    put("type", jsonName(media.type))
                    put("file", media.file)
                }
            }
        )
    )
    put(
        "exercises",
        JsonArray(
            library.exercises.map { exercise ->
                buildJsonObject {
                    put("id", exercise.id)
                    put("name", exercise.name)
                    put("aliases", textArray(exercise.aliases))
                    put("muscles", textArray(exercise.muscles.map(::jsonName)))
                    put("equipment", textArray(exercise.equipment.map(::jsonName)))
                }
            }
        )
    )
}.toString()

/** Reads the text of [writeOwnLibrary]. Gives null if it is damaged. */
fun readOwnLibrary(text: String): OwnLibrary? = try {
    val json = Json.parseToJsonElement(text).jsonObject
    OwnLibrary(
        tips = parseTips(json.getValue("tips").jsonObject),
        media = json.getValue("media").jsonObject.mapValues { (_, media) ->
            OwnMedia(
                type = OwnMedia.Type.valueOf(enumName(media.jsonObject.text("type"))),
                file = media.jsonObject.text("file")
            )
        },
        exercises = json.getValue("exercises").jsonArray.map { parseExercise(it.jsonObject) }
    )
} catch (_: SerializationException) {
    null
} catch (_: IllegalArgumentException) {
    null
} catch (_: NoSuchElementException) {
    null
}

private val NOT_IN_ID = Regex("[^a-z0-9]+")

/** Makes an id for plan files, for example `plie-squat` for "Plié squat". Adds a number if it is [taken]. */
fun exerciseIdFor(name: String, taken: Set<String>): String {
    val id = idFrom(name).ifEmpty { "exercise" }
    return if (id !in taken) id else generateSequence(2) { it + 1 }.map { "$id-$it" }.first { it !in taken }
}

/** Only lowercase letters, digits and hyphens. Empty if [name] has no letters that can be used. */
internal fun idFrom(name: String): String {
    val plain = Normalizer.normalize(name.replace("ß", "ss"), Normalizer.Form.NFD).replace(ACCENTS, "").lowercase()
    return plain.replace(NOT_IN_ID, "-").trim('-')
}

private fun textArray(texts: List<String>) = JsonArray(texts.map(::JsonPrimitive))

internal fun jsonName(value: Enum<*>): String = value.name.lowercase().replace('_', '-')
