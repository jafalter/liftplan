package io.github.jafalter.liftplan.ui.planfile

import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import io.github.jafalter.liftplan.core.plan.PlanParseResult
import io.github.jafalter.liftplan.core.plan.guessFormat
import io.github.jafalter.liftplan.core.plan.parsePlan
import java.io.IOException
import java.io.InputStream

/** The real plan has 20 kB, so anything this big is another kind of file. */
private const val MAX_BYTES = 1_000_000

sealed interface PlanFile {
    /** The file cannot be opened, for example because it was deleted. */
    data object Unreadable : PlanFile

    data object TooBig : PlanFile

    data class Checked(val result: PlanParseResult) : PlanFile
}

/** Reads and checks a file. Do not call it on the main thread. */
fun readPlanFile(resolver: ContentResolver, uri: Uri, knownExercises: Set<String>): PlanFile {
    val bytes = try {
        resolver.openInputStream(uri)?.use { it.readUpTo(MAX_BYTES + 1) } ?: return PlanFile.Unreadable
    } catch (e: IOException) {
        return unreadable(e)
    } catch (e: SecurityException) {
        // The permission for the file ends when Android closes the app in the background.
        return unreadable(e)
    }
    if (bytes.size > MAX_BYTES) return PlanFile.TooBig
    val text = bytes.decodeToString()
    return PlanFile.Checked(parsePlan(text, guessFormat(text), knownExercises))
}

/** Gives false if it did not work. Do not call it on the main thread. */
fun writePlanFile(resolver: ContentResolver, uri: Uri, text: String): Boolean = try {
    // "t" empties a file that is replaced, or else the end of a longer one would stay.
    val stream = resolver.openOutputStream(uri, "wt")
    stream?.use { it.write(text.encodeToByteArray()) }
    stream != null
} catch (e: IOException) {
    Log.w("PlanFile", "Cannot save the file", e)
    false
} catch (e: SecurityException) {
    Log.w("PlanFile", "No permission for the file", e)
    false
}

private fun unreadable(e: Exception): PlanFile {
    Log.w("PlanFile", "Cannot open the file", e)
    return PlanFile.Unreadable
}

private fun InputStream.readUpTo(limit: Int): ByteArray {
    val buffer = ByteArray(limit)
    var size = 0
    while (size < limit) {
        val read = read(buffer, size, limit - size)
        if (read < 0) break
        size += read
    }
    return buffer.copyOf(size)
}
