package de.rexorias.androidtvlauncher

import android.content.Context
import android.content.Intent
import android.media.tv.TvContract
import android.os.Build
import android.util.Log

data class WatchNextItem(
    val id: Long,
    val title: String,
    val sourcePackage: String,
    val sourceName: String,
    val intentUri: String?,
    val posterArtUri: String?,
    val engagementTime: Long,
    val playbackPosition: Long,
    val duration: Long
)

class WatchNextRepository(private val context: Context) {
    fun load(): List<WatchNextItem> {
        if (Build.VERSION.SDK_INT < 26) return emptyList()
        val projection = arrayOf(
            TvContract.WatchNextPrograms._ID,
            TvContract.WatchNextPrograms.COLUMN_TITLE,
            TvContract.WatchNextPrograms.COLUMN_PACKAGE_NAME,
            TvContract.WatchNextPrograms.COLUMN_INTENT_URI,
            TvContract.WatchNextPrograms.COLUMN_POSTER_ART_URI,
            TvContract.WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS,
            TvContract.WatchNextPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS,
            TvContract.WatchNextPrograms.COLUMN_DURATION_MILLIS
        )
        return try {
            val rows = mutableListOf<WatchNextItem>()
            context.contentResolver.query(
                TvContract.WatchNextPrograms.CONTENT_URI, projection, null, null, null
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(TvContract.WatchNextPrograms._ID)
                val titleCol = cursor.getColumnIndexOrThrow(TvContract.WatchNextPrograms.COLUMN_TITLE)
                val packageCol = cursor.getColumnIndexOrThrow(TvContract.WatchNextPrograms.COLUMN_PACKAGE_NAME)
                val intentCol = cursor.getColumnIndexOrThrow(TvContract.WatchNextPrograms.COLUMN_INTENT_URI)
                val posterCol = cursor.getColumnIndexOrThrow(TvContract.WatchNextPrograms.COLUMN_POSTER_ART_URI)
                val engagementCol = cursor.getColumnIndexOrThrow(TvContract.WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS)
                val positionCol = cursor.getColumnIndexOrThrow(TvContract.WatchNextPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS)
                val durationCol = cursor.getColumnIndexOrThrow(TvContract.WatchNextPrograms.COLUMN_DURATION_MILLIS)
                while (cursor.moveToNext()) {
                    val title = cursor.getString(titleCol)?.trim().orEmpty()
                    val pkg = cursor.getString(packageCol).orEmpty()
                    if (title.isBlank() || pkg.isBlank()) continue
                    rows += WatchNextItem(
                        id = cursor.getLong(idCol),
                        title = title,
                        sourcePackage = pkg,
                        sourceName = appName(pkg),
                        intentUri = if (cursor.isNull(intentCol)) null else cursor.getString(intentCol),
                        posterArtUri = if (cursor.isNull(posterCol)) null else cursor.getString(posterCol),
                        engagementTime = if (cursor.isNull(engagementCol)) 0L else cursor.getLong(engagementCol),
                        playbackPosition = if (cursor.isNull(positionCol)) 0L else cursor.getLong(positionCol),
                        duration = if (cursor.isNull(durationCol)) 0L else cursor.getLong(durationCol)
                    )
                }
            }
            rows.sortedByDescending { it.engagementTime }
        } catch (e: SecurityException) {
            Log.w(TAG, "READ_TV_LISTINGS permission unavailable", e)
            emptyList()
        } catch (e: Exception) {
            Log.w(TAG, "Could not read Watch Next rows", e)
            emptyList()
        }
    }

    fun open(item: WatchNextItem) {
        try {
            val parsed = item.intentUri?.let { Intent.parseUri(it, 0).apply {
                selector = null
                setPackage(item.sourcePackage)
            } }
            val safeIntent = parsed?.takeIf {
                val componentPackage = it.component?.packageName
                componentPackage == null || componentPackage == item.sourcePackage
            } ?: context.packageManager.getLaunchIntentForPackage(item.sourcePackage)
            safeIntent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)?.let(context::startActivity)
        } catch (e: Exception) {
            Log.w(TAG, "Could not open Watch Next item", e)
            context.packageManager.getLaunchIntentForPackage(item.sourcePackage)?.let {
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(it) }
            }
        }
    }

    private fun appName(packageName: String): String = try {
        context.packageManager.getApplicationLabel(
            context.packageManager.getApplicationInfo(packageName, 0)
        ).toString()
    } catch (_: Exception) {
        packageName
    }

    private companion object { const val TAG = "WatchNextRepository" }
}
