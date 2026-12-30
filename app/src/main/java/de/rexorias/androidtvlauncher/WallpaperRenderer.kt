package de.rexorias.androidtvlauncher

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.VideoView

/**
 * Wallpaper surface with a static poster fallback and lifecycle-gated video loop.
 * Video playback is opt-in and never starts until both the profile and Activity
 * lifecycle permit it.
 */
class WallpaperRenderer(context: Context) : FrameLayout(context) {
    private val poster = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        contentDescription = "Wallpaper"
    }
    private val video = VideoView(context).apply {
        visibility = View.GONE
        setOnPreparedListener { player ->
            player.isLooping = true
            reconcilePlayback()
        }
        setOnErrorListener { _, _, _ ->
            showStaticFallback()
            true
        }
        setOnCompletionListener { it.start() }
    }

    private var animationUri: Uri? = null
    private var animationAllowed = false
    private var surfaceVisible = true
    private var launcherStarted = false
    private var prepared = false
    private var released = false

    private val playbackGate = WallpaperPlaybackGate(
        pausePlayback = { if (video.isPlaying) video.pause() },
        resumePlayback = {
            val uri = animationUri
            if (uri != null && !released) {
                if (!prepared) {
                    video.setVideoURI(uri)
                    prepared = true
                } else if (!video.isPlaying) {
                    poster.visibility = View.GONE
                    video.start()
                }
            }
        }
    )

    init {
        addView(poster, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(video, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        video.setOnPreparedListener { player ->
            player.isLooping = true
            video.visibility = View.VISIBLE
            if (animationAllowed && surfaceVisible && launcherStarted && !released) {
                poster.visibility = View.GONE
                video.start()
            }
            reconcilePlayback()
        }
    }

    fun setPoster(bitmap: Bitmap?) {
        poster.setImageBitmap(bitmap)
    }

    fun setAnimatedSource(uri: Uri?) {
        stopAndClearVideo()
        animationUri = uri
        prepared = false
        released = false
        video.visibility = if (uri == null) View.GONE else View.VISIBLE
        if (uri == null) poster.visibility = View.VISIBLE
        reconcilePlayback()
    }

    fun setAnimationAllowed(allowed: Boolean) {
        animationAllowed = allowed
        playbackGate.setAnimationAllowed(allowed && animationUri != null)
    }

    fun setWallpaperSurfaceVisible(visible: Boolean) {
        surfaceVisible = visible
        playbackGate.setWallpaperVisible(visible)
    }

    fun onLauncherStarted() {
        launcherStarted = true
        playbackGate.onLauncherStarted()
    }

    fun onLauncherStopped() {
        launcherStarted = false
        playbackGate.onLauncherStopped()
    }

    fun release() {
        released = true
        playbackGate.release()
        stopAndClearVideo()
    }

    private fun reconcilePlayback() {
        playbackGate.setWallpaperVisible(surfaceVisible && visibility == View.VISIBLE)
        playbackGate.setAnimationAllowed(animationAllowed && animationUri != null && !released)
    }

    private fun showStaticFallback() {
        animationAllowed = false
        playbackGate.setAnimationAllowed(false)
        video.stopPlayback()
        video.visibility = View.GONE
        poster.visibility = View.VISIBLE
        animationUri = null
        prepared = false
    }

    private fun stopAndClearVideo() {
        try {
            video.stopPlayback()
        } catch (_: Exception) {
            // Player may not have been prepared yet.
        }
        video.visibility = View.GONE
        prepared = false
    }

    override fun onDetachedFromWindow() {
        setWallpaperSurfaceVisible(false)
        super.onDetachedFromWindow()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        setWallpaperSurfaceVisible(true)
    }
}
