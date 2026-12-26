package io.github.jafalter.liftplan.ui.library

import android.content.Context
import android.graphics.BitmapFactory
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import io.github.jafalter.liftplan.R
import io.github.jafalter.liftplan.core.library.Exercise
import io.github.jafalter.liftplan.core.library.Media
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val VIDEO_ASPECT_RATIO = 16f / 9
private const val DRAWING_STEP_MILLIS = 1000L

/** Plays the demonstration in a loop. A tap pauses it. Starts paused if animations are switched off on the phone. */
@Composable
fun ExerciseMedia(exercise: Exercise, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var playing by rememberSaveable(exercise.id) { mutableStateOf(!animationsAreOff(context)) }
    val description = stringResource(R.string.exercise_demonstration, exercise.name)
    val action = stringResource(if (playing) R.string.exercise_pause else R.string.exercise_play)
    val files = exercise.media.files.map { "exercises/$it" }

    Box(
        modifier = modifier
            .aspectRatio(VIDEO_ASPECT_RATIO)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClickLabel = action) { playing = !playing }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        when (exercise.media.type) {
            Media.Type.VIDEO -> Video(files.single(), playing)
            Media.Type.DRAWING -> Drawing(files, playing)
        }
        if (!playing) {
            Icon(
                painter = painterResource(R.drawable.ic_play),
                contentDescription = null,
                modifier = Modifier.size(56.dp).background(Color.Black.copy(alpha = 0.6f), CircleShape).padding(8.dp),
                tint = Color.White
            )
        }
    }
}

@Composable
private fun Video(asset: String, playing: Boolean) {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    var failed by remember(asset) { mutableStateOf(false) }
    if (failed) {
        Text(stringResource(R.string.exercise_media_error))
    } else {
        AndroidView(
            factory = { context -> VideoLoopView(context, asset, onError = { failed = true }) },
            modifier = Modifier.fillMaxSize(),
            onRelease = VideoLoopView::release,
            update = { it.playing = playing && lifecycle.isAtLeast(Lifecycle.State.STARTED) }
        )
    }
}

/** Switches between the start and the end position, or shows both next to each other while paused. */
@Composable
private fun Drawing(assets: List<String>, playing: Boolean) {
    val context = LocalContext.current
    val images by produceState(emptyList<ImageBitmap>(), assets) {
        value = withContext(Dispatchers.IO) { assets.mapNotNull { loadImage(context, it) } }
    }
    var position by remember { mutableIntStateOf(0) }
    LaunchedEffect(playing) {
        while (playing) {
            delay(DRAWING_STEP_MILLIS)
            position++
        }
    }
    // The drawings are black lines, so they need a white background in the dark theme too.
    Row(Modifier.fillMaxSize().background(Color.White).padding(8.dp)) {
        val visible = if (playing && images.isNotEmpty()) listOf(images[position % images.size]) else images
        for (image in visible) {
            Image(image, contentDescription = null, modifier = Modifier.weight(1f).fillMaxHeight())
        }
    }
}

private fun loadImage(context: Context, asset: String): ImageBitmap? =
    context.assets.open(asset).use(BitmapFactory::decodeStream)?.asImageBitmap()

private fun animationsAreOff(context: Context) =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
