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
        // Never expose an empty black hero while the first-run wallpaper loads
        // or when the network is unavailable.
        background = android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
            intArrayOf(0xFF18283B.toInt(), 0xFF263B52.toInt(), 0xFF101722.toInt())
        )
    }
    private val video = VideoView(context).apply {
        visibility = View.GONE
        setOnErrorListener { _, _, _ ->
            showStaticFallback()
            true
        }
        setOnCompletionListener {
            if (animationAllowed && surfaceVisible && launcherStarted && !released) it.start()
        }
    }

    private var animationUri: Uri? = null
    private var animationAllowed = false
    private var surfaceVisible = true
    private var launcherStarted = false
    private var prepareRequested = false
    private var prepared = false
    private var released = false

    private val playbackGate = WallpaperPlaybackGate(
        pausePlayback = { if (video.isPlaying) video.pause() },
        resumePlayback = {
            val uri = animationUri
            if (uri != null && !released) {
                if (!prepareRequested) {
                    prepareRequested = true
                    video.setVideoURI(uri)
                } else if (prepared && !video.isPlaying) {
                    video.visibility = View.VISIBLE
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
            // Ambient wallpapers must never start TV audio unexpectedly.
            player.setVolume(0f, 0f)
            prepared = true
            if (animationAllowed && surfaceVisible && launcherStarted && !released) {
                video.visibility = View.VISIBLE
                poster.visibility = View.GONE
                video.start()
            } else {
                video.visibility = View.GONE
                poster.visibility = View.VISIBLE
            }
        }
    }

    fun setPoster(bitmap: Bitmap?) {
        poster.setImageBitmap(bitmap)
    }

    fun setAnimatedSource(uri: Uri?) {
        playbackGate.setAnimationAllowed(false)
        stopAndClearVideo()
        animationUri = uri
        prepared = false
        released = false
        prepareRequested = false
        video.visibility = View.GONE
        poster.visibility = View.VISIBLE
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
        prepareRequested = false
        prepared = false
    }

    private fun stopAndClearVideo() {
        try {
            video.stopPlayback()
        } catch (_: Exception) {
            // Player may not have been prepared yet.
        }
        video.visibility = View.GONE
        prepareRequested = false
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
