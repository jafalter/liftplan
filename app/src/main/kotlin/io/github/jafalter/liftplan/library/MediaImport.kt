package io.github.jafalter.liftplan.library

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Log
import io.github.jafalter.liftplan.core.library.OwnMedia
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID

private const val TAG = "MediaImport"
private const val MAX_BYTES = 200_000_000L
private const val MAX_IMAGE_PIXELS = 1600

sealed interface MediaImport {
    data class Done(val media: OwnMedia) : MediaImport

    data object TooBig : MediaImport

    /** Not an image or video, or it cannot be read. */
    data object Unusable : MediaImport
}

/** Copies an image or video into [folder], so that it stays when the original is deleted. Not for the main thread. */
fun importMedia(resolver: ContentResolver, uri: Uri, folder: File): MediaImport {
    val mimeType = resolver.getType(uri).orEmpty()
    val type = when {
        mimeType.startsWith("image/") -> OwnMedia.Type.IMAGE
        mimeType.startsWith("video/") -> OwnMedia.Type.VIDEO
        else -> return MediaImport.Unusable
    }
    val copy = File(folder, UUID.randomUUID().toString())
    val result = try {
        folder.mkdirs()
        val isComplete = resolver.openInputStream(uri)?.use { copyTo(copy, it) }
        when {
            isComplete == null -> MediaImport.Unusable
            !isComplete -> MediaImport.TooBig
            type == OwnMedia.Type.IMAGE && loadImage(copy) == null -> MediaImport.Unusable
            else -> MediaImport.Done(OwnMedia(type, copy.name))
        }
    } catch (e: IOException) {
        Log.w(TAG, "Cannot copy the file", e)
        MediaImport.Unusable
    } catch (e: SecurityException) {
        Log.w(TAG, "No permission for the file", e)
        MediaImport.Unusable
    }
    if (result !is MediaImport.Done) copy.delete()
    return result
}

/** Gives null if it is not an image. Turns photos upright and scales down big ones. Not for the main thread. */
fun loadImage(file: File): Bitmap? = try {
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
        val pixels = maxOf(info.size.width, info.size.height)
        decoder.setTargetSampleSize(maxOf(1, pixels / MAX_IMAGE_PIXELS))
    }
} catch (e: IOException) {
    Log.w(TAG, "Cannot show ${file.name}", e)
    null
}

/** Gives false if there is more than [MAX_BYTES]. */
private fun copyTo(target: File, input: InputStream): Boolean {
    target.outputStream().use { output ->
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var size = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) return true
            size += read
            if (size > MAX_BYTES) return false
            output.write(buffer, 0, read)
        }
    }
}
