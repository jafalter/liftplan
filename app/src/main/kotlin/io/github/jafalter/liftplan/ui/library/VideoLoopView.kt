package io.github.jafalter.liftplan.ui.library

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.util.Log
import android.view.Surface
import android.view.TextureView
import java.io.IOException

/** Plays a silent video from the app's assets in an endless loop. */
@SuppressLint("ViewConstructor")
class VideoLoopView(context: Context, private val asset: String, private val onError: () -> Unit) :
    TextureView(context),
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
        newPlayer.setOnErrorListener { _, what, extra ->
            fail("error $what, $extra")
            true
        }
        try {
            context.assets.openFd(asset).use {
                newPlayer.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            newPlayer.setSurface(newSurface)
            newPlayer.isLooping = true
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
        Log.e("VideoLoopView", "Cannot play $asset: $reason")
        release()
        onError()
    }
}
