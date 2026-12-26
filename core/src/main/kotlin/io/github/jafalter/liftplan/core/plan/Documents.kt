package io.github.jafalter.liftplan.core.plan

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.snakeyaml.engine.v2.api.Dump
import org.snakeyaml.engine.v2.api.DumpSettings
import org.snakeyaml.engine.v2.api.Load
import org.snakeyaml.engine.v2.api.LoadSettings
import org.snakeyaml.engine.v2.common.FlowStyle
import org.snakeyaml.engine.v2.exceptions.MarkedYamlEngineException
import org.snakeyaml.engine.v2.exceptions.YamlEngineException
import org.snakeyaml.engine.v2.nodes.Node
import org.snakeyaml.engine.v2.nodes.Tag
import org.snakeyaml.engine.v2.representer.StandardRepresenter

// Both formats are read into, and written from, plain maps, lists, strings, numbers and booleans.

internal class PlanSyntaxException(override val message: String) : Exception(message)

private val json = Json { prettyPrint = true }

internal fun readJson(text: String): Any? = try {
    json.parseToJsonElement(text).toPlain()
} catch (e: SerializationException) {
    throw PlanSyntaxException("Not valid JSON: ${e.message?.lineSequence()?.first()}")
}

private fun JsonElement.toPlain(): Any? = when (this) {
    is JsonObject -> mapValues { it.value.toPlain() }

    is JsonArray -> map { it.toPlain() }

    is JsonNull -> null

    is JsonPrimitive -> when {
        isString -> content

        content == "true" -> true

        content == "false" -> false

        else -> content.toIntOrNull() ?: content.toDoubleOrNull()
            ?: throw PlanSyntaxException("Not valid JSON: unexpected value $content")
    }
}

internal fun writeJson(document: Any?): String = json.encodeToString(JsonElement.serializer(), toJson(document)) + "\n"

private fun toJson(value: Any?): JsonElement = when (value) {
    null -> JsonNull
    is Map<*, *> -> JsonObject(value.entries.associate { it.key.toString() to toJson(it.value) })
    is List<*> -> JsonArray(value.map(::toJson))
    is Boolean -> JsonPrimitive(value)
    is Number -> JsonPrimitive(value)
    else -> JsonPrimitive(value.toString())
}

internal fun readYaml(text: String): Any? = try {
    Load(LoadSettings.builder().build()).loadFromString(text)
} catch (e: MarkedYamlEngineException) {
    val position = e.problemMark.map { " (line ${it.line + 1}, column ${it.column + 1})" }.orElse("")
    throw PlanSyntaxException("Not valid YAML: ${e.problem}$position")
} catch (e: YamlEngineException) {
    throw PlanSyntaxException("Not valid YAML: ${e.message}")
}

internal fun writeYaml(document: Any?): String {
    val settings = DumpSettings.builder()
        .setDefaultFlowStyle(FlowStyle.BLOCK)
        .setIndicatorIndent(2)
        .setIndentWithIndicator(true)
        .setIndent(2)
        .setWidth(Int.MAX_VALUE)
        .build()
    return Dump(settings, PlanRepresenter(settings)).dumpToString(document)
}

/** Keeps short parts on one line, like `- {count: 4, reps: 5}` and `steps: [15, 10, 5]`. */
private class PlanRepresenter(settings: DumpSettings) : StandardRepresenter(settings) {
    override fun representMapping(tag: Tag, mapping: Map<*, *>, flowStyle: FlowStyle): Node {
        val isShort = SHORT_PARTS.any { it in mapping }
        return super.representMapping(tag, mapping, if (isShort) FlowStyle.FLOW else flowStyle)
    }

    override fun representSequence(tag: Tag, sequence: Iterable<*>, flowStyle: FlowStyle): Node {
        val isShort = sequence.all { it is Number }
        return super.representSequence(tag, sequence, if (isShort) FlowStyle.FLOW else flowStyle)
    }

    private companion object {
        /** Fields that only sets, intervals and the settings of a group have. */
        val SHORT_PARTS = listOf(Keys.COUNT, Keys.TOTAL_REPS, Keys.ROUNDS)
    }
}
