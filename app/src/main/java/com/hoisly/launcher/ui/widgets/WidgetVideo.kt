package com.hoisly.launcher.ui.widgets

import android.content.Context
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File

/**
 * The looping, muted video of a photo widget, cropped to fill the card.
 *
 * Many video widgets must stay smooth, so:
 *  - a video only has a player while its card is really ON SCREEN (a card on another home page, behind a folder or while
 *    the home screen is not in front has none: its decoder is freed and the poster photo underneath shows),
 *  - at most [VideoSlots.MAX] videos decode at the same time (phones only have a few hardware decoders; more of them
 *    made every video stutter). The others show their poster until a slot is free.
 */
@Composable
internal fun WidgetVideo(file: File, stamp: Long?) {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val resumed = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    var onScreen by remember { mutableStateOf(false) }
    key(file.path, stamp) {
        AndroidView(
            factory = { LoopingVideoView(it, file) },
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { c ->
                    val b = c.boundsInWindow()
                    val root = c.findRootCoordinates().size
                    onScreen = c.isAttached && b.width > 8f && b.height > 8f &&
                        b.right > 0f && b.left < root.width && b.bottom > 0f && b.top < root.height
                },
            update = { it.setPlaying(resumed && onScreen) },
            onRelease = { it.releasePlayer() },
        )
    }
}

/** Hands out the few decoder slots. Main thread only. */
private object VideoSlots {
    const val MAX = 2
    private val holders = LinkedHashSet<Any>()
    private val waiting = LinkedHashSet<LoopingVideoView>()
    private val main = Handler(Looper.getMainLooper())

    fun acquire(who: LoopingVideoView): Boolean {
        if (who in holders) return true
        if (holders.size < MAX) {
            waiting.remove(who)
            holders.add(who)
            return true
        }
        waiting.add(who)
        return false
    }

    fun release(who: LoopingVideoView) {
        waiting.remove(who)
        if (holders.remove(who)) {
            val next = waiting.firstOrNull() ?: return
            main.post { next.retry() }
        }
    }
}

private class LoopingVideoView(context: Context, private val file: File) : TextureView(context), TextureView.SurfaceTextureListener {
    private var player: MediaPlayer? = null
    private var surface: Surface? = null
    private var texture: SurfaceTexture? = null
    private var prepared = false
    private var wantPlay = false

    init {
        isOpaque = false
        surfaceTextureListener = this
    }

    fun setPlaying(value: Boolean) {
        if (wantPlay == value) return
        wantPlay = value
        sync()
    }

    fun retry() = sync()

    /** Player exists exactly while the card is on screen, the surface is there and a decoder slot is free. */
    private fun sync() {
        if (!wantPlay || texture == null) {
            releasePlayer()
            return
        }
        if (player == null) {
            if (!VideoSlots.acquire(this)) return
            startPlayer()
        } else if (prepared) {
            runCatching { player?.start() }
        }
    }

    private fun startPlayer() {
        val tex = texture ?: return
        val target = Surface(tex)
        surface = target
        val created = MediaPlayer()
        player = created
        runCatching {
            created.setDataSource(file.path)
            created.setSurface(target)
            created.setVolume(0f, 0f)
            created.isLooping = true
            created.setOnVideoSizeChangedListener { _, _, _ -> crop() }
            created.setOnErrorListener { _, _, _ -> releasePlayer(); true }
            created.setOnPreparedListener {
                prepared = true
                crop()
                if (wantPlay) runCatching { it.start() }
            }
            created.prepareAsync()
        }.onFailure { releasePlayer() }
    }

    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
        this.texture = texture
        sync()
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
        this.texture = null
        releasePlayer()
        return true
    }

    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit

    fun releasePlayer() {
        prepared = false
        val p = player
        player = null
        runCatching { p?.setOnPreparedListener(null); p?.setOnErrorListener(null); p?.release() }
        surface?.release()
        surface = null
        VideoSlots.release(this)
    }
}
