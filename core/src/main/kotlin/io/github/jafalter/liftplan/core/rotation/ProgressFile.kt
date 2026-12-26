package io.github.jafalter.liftplan.core.rotation

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** Writes the progress for saving it on the phone. */
fun writeProgress(progress: Progress): String = buildJsonObject {
    put("current", encode(progress.current))
    put("previous", progress.previous?.let(::encode) ?: JsonNull)
}.toString()

/** Reads the text of [writeProgress]. Gives null if it is damaged. */
fun readProgress(text: String): Progress? = try {
    val json = Json.parseToJsonElement(text).jsonObject
    Progress(
        current = decode(json.getValue("current")),
        previous = json.getValue("previous").takeIf { it != JsonNull }?.let(::decode)
    )
} catch (_: SerializationException) {
    null
} catch (_: IllegalArgumentException) {
    null
} catch (_: NoSuchElementException) {
    null
}

private fun encode(state: PlanState): JsonObject = buildJsonObject {
    put("week", state.week)
    put("session", state.session)
    put("deload", state.deload?.name)
}

private fun decode(json: JsonElement): PlanState {
    val fields = json.jsonObject
    val deload = fields.getValue("deload")
    return PlanState(
        week = fields.getValue("week").jsonPrimitive.int,
        session = fields.getValue("session").jsonPrimitive.int,
        deload = if (deload == JsonNull) null else Deload.valueOf(deload.jsonPrimitive.content)
    )
}
