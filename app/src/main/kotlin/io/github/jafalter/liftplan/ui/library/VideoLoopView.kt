package io.github.jafalter.liftplan.ui.library

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.util.Log
import android.view.Surface
import android.view.TextureView
import java.io.IOException

/**
 * Plays a video in an endless loop and without sound.
 *
 * @param setSource gives the player its file.
 * @param onSize gets the width divided by the height, once it is known.
 */
@SuppressLint("ViewConstructor")
class VideoLoopView(
    context: Context,
    private val setSource: (MediaPlayer) -> Unit,
    private val onSize: (Float) -> Unit,
    private val onError: () -> Unit
) : TextureView(context),
    TextureView.SurfaceTextureListener {

    var playing = false
        set(value) {
            field = value
            applyPlaying()
        }

    private var player: MediaPlayer? = null
    private var surface: Surface? = null
    private var isPrepared = false

    init {
        surfaceTextureListener = this
    }

    fun release() {
        isPrepared = false
        player?.release()
        player = null
        surface?.release()
        surface = null
    }

    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
        release()
        val newSurface = Surface(texture).also { surface = it }
        val newPlayer = MediaPlayer().also { player = it }
        newPlayer.setOnPreparedListener {
            isPrepared = true
            // Shows the first picture, also when paused.
            it.seekTo(0)
            applyPlaying()
        }
        newPlayer.setOnVideoSizeChangedListener { _, width, height ->
            if (width > 0 && height > 0) onSize(width.toFloat() / height)
        }
        newPlayer.setOnErrorListener { _, what, extra ->
            fail("error $what, $extra")
            true
        }
        try {
            setSource(newPlayer)
            newPlayer.setSurface(newSurface)
            newPlayer.isLooping = true
            newPlayer.setVolume(0f, 0f)
            newPlayer.prepareAsync()
        } catch (e: IOException) {
            fail(e.toString())
        }
    }

    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
        release()
        return true
    }

    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = Unit

    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit

    private fun applyPlaying() {
        val player = player?.takeIf { isPrepared } ?: return
        if (playing) {
            player.start()
        } else if (player.isPlaying) {
            player.pause()
        }
    }

    private fun fail(reason: String) {
        Log.e("VideoLoopView", "Cannot play the video: $reason")
        release()
        onError()
    }
}
