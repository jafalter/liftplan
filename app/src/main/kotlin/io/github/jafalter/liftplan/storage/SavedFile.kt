package io.github.jafalter.liftplan.storage

import android.util.Log
import java.io.File
import java.io.FileNotFoundException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * A text file in the private storage of the app.
 *
 * @param read gives null if the text is damaged. Such a file is kept with the ending `.damaged`, so that it is not
 * overwritten.
 */
class SavedFile<T : Any>(private val file: File, private val read: (String) -> T?, private val write: (T) -> String) {
    /** Gives null if nothing is saved. */
    fun load(): T? {
        val text = try {
            file.readText()
        } catch (_: FileNotFoundException) {
            return null
        }
        val content = read(text)
        if (content == null) {
            Log.e("SavedFile", "${file.name} is damaged")
            file.renameTo(File(file.path + ".damaged"))
        }
        return content
    }

    /** Replaces the file in one step, so that a crash or an empty battery cannot leave half a file. */
    fun save(content: T) {
        val newFile = File(file.path + ".new")
        newFile.outputStream().use {
            it.write(write(content).encodeToByteArray())
            it.fd.sync()
        }
        Files.move(newFile.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }
}
