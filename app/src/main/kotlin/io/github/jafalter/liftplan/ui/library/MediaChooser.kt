package io.github.jafalter.liftplan.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import io.github.jafalter.liftplan.R
import io.github.jafalter.liftplan.library.Library
import io.github.jafalter.liftplan.library.MediaImport
import io.github.jafalter.liftplan.library.importMedia
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** @property problem a text that says why the last file could not be used. */
class MediaChooser(val isCopying: Boolean, @param:StringRes val problem: Int?, val open: () -> Unit)

/** Lets you choose an image or video from the phone, and uses it for the exercise [id]. Needs no permission. */
@Composable
fun rememberMediaChooser(id: String, library: Library): MediaChooser {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    var isCopying by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<Int?>(null) }

    val launcher = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) {
            isCopying = true
            problem = null
            scope.launch {
                // Leaving the screen must not stop it halfway.
                val result = withContext(NonCancellable) {
                    withContext(Dispatchers.IO) { importMedia(resolver, uri, library.mediaFolder) }.also {
                        if (it is MediaImport.Done) library.setOwnMedia(id, it.media)
                    }
                }
                isCopying = false
                problem = when (result) {
                    is MediaImport.Done -> null
                    MediaImport.TooBig -> R.string.exercise_media_too_big
                    MediaImport.Unusable -> R.string.exercise_media_unusable
                }
            }
        }
    }
    return MediaChooser(isCopying, problem) {
        launcher.launch(PickVisualMediaRequest(PickVisualMedia.ImageAndVideo))
    }
}
