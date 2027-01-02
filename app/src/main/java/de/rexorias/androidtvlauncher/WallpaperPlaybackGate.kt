package de.rexorias.androidtvlauncher

/**
 * Lifecycle gate for animated wallpaper renderers.
 *
 * A renderer must register pause/resume callbacks here rather than managing
 * playback independently. Playback is allowed only while the launcher is
 * started, the wallpaper view is visible, and the selected profile permits it.
 */
class WallpaperPlaybackGate(
    private val pausePlayback: () -> Unit,
    private val resumePlayback: () -> Unit
) {
    private var launcherStarted = false
    private var wallpaperVisible = true
    private var animationAllowed = false
    private var playing = false

    fun onLauncherStarted() {
        launcherStarted = true
        reconcile()
    }

    fun onLauncherStopped() {
        launcherStarted = false
        reconcile()
    }

    fun setWallpaperVisible(visible: Boolean) {
        wallpaperVisible = visible
        reconcile()
    }

    fun setAnimationAllowed(allowed: Boolean) {
        animationAllowed = allowed
        reconcile()
    }

    fun release() {
        launcherStarted = false
        wallpaperVisible = false
        animationAllowed = false
        reconcile()
    }

    private fun reconcile() {
        val shouldPlay = launcherStarted && wallpaperVisible && animationAllowed
        if (shouldPlay && !playing) {
            playing = true
            resumePlayback()
        } else if (!shouldPlay && playing) {
            playing = false
            pausePlayback()
        }
    }
}
