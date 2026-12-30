package de.rexorias.androidtvlauncher

enum class PerformancePreset { MINI, MEDIUM, MAX, CUSTOM }
enum class GlassStyle { CLEAR, FROSTED, CRYSTAL }

data class LauncherEffects(
    val glassOpacity: Int,
    val blurEnabled: Boolean,
    val appTransitions: Boolean,
    val controlCenterAnimation: Boolean,
    val shadows: Boolean,
    val animatedWallpaper: Boolean
) {
    init { require(glassOpacity in 0..100) }

    companion object {
        fun forPreset(preset: PerformancePreset): LauncherEffects = when (preset) {
            PerformancePreset.MINI -> LauncherEffects(0, false, false, false, false, false)
            PerformancePreset.MEDIUM -> LauncherEffects(35, false, true, true, false, false)
            PerformancePreset.MAX -> LauncherEffects(70, true, true, true, true, true)
            PerformancePreset.CUSTOM -> LauncherEffects(35, false, true, true, false, false)
        }
    }
}

data class CustomProfile(
    val glassOpacity: Int = 35,
    val appTransitions: Boolean = true,
    val controlCenterAnimation: Boolean = true,
    val animatedWallpaper: Boolean = false,
    val shadows: Boolean = false,
    val glassStyle: GlassStyle = GlassStyle.FROSTED
) {
    fun effects() = LauncherEffects(glassOpacity, false, appTransitions, controlCenterAnimation, shadows, animatedWallpaper)
}
