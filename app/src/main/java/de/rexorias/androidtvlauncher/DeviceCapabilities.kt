package de.rexorias.androidtvlauncher

import android.content.Context
import android.media.MediaCodecList
import android.os.Build
import android.app.ActivityManager

/**
 * Conservative runtime capability snapshot. A positive codec query is only a
 * hint; the player can still reject a remote stream, in which case the poster
 * fallback remains authoritative.
 */
data class DeviceCapabilities(
    val sdkInt: Int,
    val memoryClassMb: Int,
    val supportsAvc: Boolean,
    val supportsVp9: Boolean,
    val supportsWebmContainer: Boolean
) {
    companion object {
        fun detect(context: Context): DeviceCapabilities {
            val codecs = runCatching { MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos }.getOrDefault(emptyArray())
            val types = codecs.filter { !it.isEncoder }.flatMap { it.supportedTypes.asList() }.map { it.lowercase() }.toSet()
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            return DeviceCapabilities(
                sdkInt = Build.VERSION.SDK_INT,
                memoryClassMb = am.memoryClass,
                supportsAvc = "video/avc" in types,
                supportsVp9 = "video/x-vnd.on2.vp9" in types,
                supportsWebmContainer = Build.VERSION.SDK_INT >= 21 && ("video/webm" in types || "video/x-matroska" in types || "video/x-vnd.on2.vp9" in types)
            )
        }
    }

    fun allowAnimatedWallpaper(preset: PerformancePreset, source: String?): Boolean {
        val profileAllows = preset == PerformancePreset.MAX ||
            (preset == PerformancePreset.MEDIUM && memoryClassMb >= 128) ||
            (preset == PerformancePreset.CUSTOM && memoryClassMb >= 256)
        if (!profileAllows || source.isNullOrBlank()) return false
        val path = source.substringBefore('?').lowercase()
        return when {
            path.endsWith(".webm") -> supportsVp9
            path.endsWith(".mp4") || path.endsWith(".m4v") -> supportsAvc
            else -> supportsAvc || supportsVp9
        }
    }
}
