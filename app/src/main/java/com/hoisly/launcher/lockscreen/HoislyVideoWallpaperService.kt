package com.hoisly.launcher.lockscreen

import android.media.MediaPlayer
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * Live wallpaper that plays the video picked under Lock Screen > "Pasang wallpaper". Silent, looping, centre-cropped.
 * It plays only while the wallpaper is visible, so it costs nothing while an app covers it.
 */
class HoislyVideoWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = VideoEngine()

    private inner class VideoEngine : Engine() {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        private var player: MediaPlayer? = null
        private var holder: SurfaceHolder? = null
        private var shown = false

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            // A new video was picked while this wallpaper is already active: reload it.
            scope.launch {
                VideoWallpaperStore.version(VideoWallpaperStore.Slot.HOME).drop(1).collect { restart() }
            }
        }

        override fun onSurfaceCreated(h: SurfaceHolder) { holder = h; restart() }
        override fun onSurfaceDestroyed(h: SurfaceHolder) { stop(); holder = null }

        override fun onVisibilityChanged(visible: Boolean) {
            shown = visible
            runCatching {
                val p = player ?: return
                if (visible && !p.isPlaying) p.start() else if (!visible && p.isPlaying) p.pause()
            }
        }

        private fun restart() {
            stop()
            val h = holder ?: return
            val file = VideoWallpaperStore.file(applicationContext, VideoWallpaperStore.Slot.HOME)
            if (!file.exists()) return
            player = runCatching {
                MediaPlayer().apply {
                    setDataSource(file.absolutePath)
                    setSurface(h.surface)
                    setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)
                    isLooping = true
                    setVolume(0f, 0f)
                    setOnPreparedListener { mp -> if (shown || isVisible) mp.start() }
                    setOnErrorListener { _, _, _ -> true }
                    prepareAsync()
                }
            }.getOrNull()
        }

        private fun stop() {
            runCatching { player?.release() }
            player = null
        }

        override fun onDestroy() {
            stop()
            scope.cancel()
            super.onDestroy()
        }
    }
}
