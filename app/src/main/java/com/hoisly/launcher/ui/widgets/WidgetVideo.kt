package com.hoisly.launcher.ui.widgets

import android.content.Context
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import java.io.File

/**
 * The looping, muted video of a photo widget, cropped to fill the card. It only plays while the home screen is in
 * front, and the player is freed as soon as the card leaves the screen.
 */
@Composable
internal fun WidgetVideo(file: File, stamp: Long?) {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val visible = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    key(file.path, stamp) {
        AndroidView(
            factory = { LoopingVideoView(it, file) },
            modifier = Modifier.fillMaxSize(),
            update = { it.setPlaying(visible) },
            onRelease = { it.releasePlayer() },
        )
    }
}

private class LoopingVideoView(context: Context, private val file: File) : TextureView(context), TextureView.SurfaceTextureListener {
    private var player: MediaPlayer? = null
    private var surface: Surface? = null
    private var prepared = false
    private var playing = false

    init {
        isOpaque = false
        surfaceTextureListener = this
    }

    fun setPlaying(value: Boolean) {
        playing = value
        apply()
    }

    private fun apply() {
        val current = player ?: return
        if (!prepared) return
        runCatching { if (playing) current.start() else if (current.isPlaying) current.pause() }
    }

    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
        releasePlayer()
        val target = Surface(texture)
        surface = target
        val created = MediaPlayer()
        player = created
        runCatching {
            created.setDataSource(file.path)
            created.setSurface(target)
            created.setVolume(0f, 0f)
            created.isLooping = true
            created.setOnVideoSizeChangedListener { _, _, _ -> crop() }
            created.setOnPreparedListener {
                prepared = true
                crop()
                apply()
            }
            created.prepareAsync()
        }.onFailure { releasePlayer() }
    }

    /** Centre crop: scale the video up until it covers the card, keeping its proportions. */
    private fun crop() {
        val current = player ?: return
        val videoWidth = current.videoWidth.toFloat()
        val videoHeight = current.videoHeight.toFloat()
        if (videoWidth <= 0f || videoHeight <= 0f || width == 0 || height == 0) return
        val scale = maxOf(width / videoWidth, height / videoHeight)
        setTransform(Matrix().apply {
            setScale(videoWidth * scale / width, videoHeight * scale / height, width / 2f, height / 2f)
        })
    }

    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = crop()

    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
        releasePlayer()
        return true
    }

    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit

    fun releasePlayer() {
        prepared = false
        player?.release()
        player = null
        surface?.release()
        surface = null
    }
}
