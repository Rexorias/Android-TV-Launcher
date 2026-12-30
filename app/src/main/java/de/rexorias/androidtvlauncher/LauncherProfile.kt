package de.rexorias.androidtvlauncher

/**
 * Lightweight visual/performance presets. Custom values are stored separately
 * so changing a preset never destroys a user's custom configuration.
 */
enum class PerformancePreset {
    MINI, MEDIUM, MAX, CUSTOM
}

data class LauncherEffects(
    val glassOpacity: Int,
    val blurEnabled: Boolean,
    val appTransitions: Boolean,
    val controlCenterAnimation: Boolean,
    val shadows: Boolean
) {
    init {
        require(glassOpacity in 0..100)
    }

    companion object {
        fun forPreset(preset: PerformancePreset): LauncherEffects = when (preset) {
            PerformancePreset.MINI -> LauncherEffects(0, false, false, false, false)
            PerformancePreset.MEDIUM -> LauncherEffects(35, false, true, true, false)
            PerformancePreset.MAX -> LauncherEffects(70, true, true, true, true)
            PerformancePreset.CUSTOM -> LauncherEffects(35, false, true, true, false)
        }
    }
}
