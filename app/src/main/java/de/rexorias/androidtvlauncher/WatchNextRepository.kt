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
        val rows = mutableListOf<WatchNextItem>()
        rows += loadWatchNextPrograms()
        rows += loadPreviewFeeds()
        return rows
            .distinctBy { Triple(it.sourcePackage, it.title, it.posterArtUri) }
            .sortedByDescending { it.engagementTime }
    }

    private fun loadWatchNextPrograms(): List<WatchNextItem> {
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
                        intentUri = cursor.stringOrNull(intentCol),
                        posterArtUri = cursor.stringOrNull(posterCol),
                        engagementTime = cursor.longOrZero(engagementCol),
                        playbackPosition = cursor.longOrZero(positionCol),
                        duration = cursor.longOrZero(durationCol)
                    )
                }
            }
            rows
        } catch (e: SecurityException) {
            Log.w(TAG, "READ_TV_LISTINGS permission unavailable for Watch Next", e)
            emptyList()
        } catch (e: Exception) {
            Log.w(TAG, "Could not read Watch Next rows", e)
            emptyList()
        }
    }

    /**
     * Reads app-published Android TV preview channels (for example YouTube's
     * subscriptions feed) and their programs. Apps that do not publish a feed
     * simply contribute no rows; no synthetic provider tabs are created.
     */
    private fun loadPreviewFeeds(): List<WatchNextItem> {
        return try {
            val channels = linkedMapOf<Long, Pair<String, String>>()
            val channelProjection = arrayOf(
                CHANNEL_ID,
                CHANNEL_PACKAGE,
                CHANNEL_DISPLAY_NAME
            )
            context.contentResolver.query(
                CHANNELS_URI,
                channelProjection,
                null,
                null,
                null
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(CHANNEL_ID)
                val packageCol = cursor.getColumnIndexOrThrow(CHANNEL_PACKAGE)
                val nameCol = cursor.getColumnIndexOrThrow(CHANNEL_DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val pkg = cursor.getString(packageCol).orEmpty()
                    val name = cursor.getString(nameCol)?.trim().orEmpty()
                    if (pkg.isNotBlank() && name.isNotBlank()) channels[id] = pkg to name
                }
            }
            if (channels.isEmpty()) return emptyList()

            val projection = arrayOf(
                TvContract.PreviewPrograms._ID,
                TvContract.PreviewPrograms.COLUMN_CHANNEL_ID,
                TvContract.PreviewPrograms.COLUMN_TITLE,
                TvContract.PreviewPrograms.COLUMN_INTENT_URI,
                TvContract.PreviewPrograms.COLUMN_POSTER_ART_URI,
                TvContract.PreviewPrograms.COLUMN_WEIGHT
            )
            val result = mutableListOf<WatchNextItem>()
            context.contentResolver.query(
                TvContract.PreviewPrograms.CONTENT_URI,
                projection,
                null,
                null,
                "${TvContract.PreviewPrograms.COLUMN_WEIGHT} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(TvContract.PreviewPrograms._ID)
                val channelCol = cursor.getColumnIndexOrThrow(TvContract.PreviewPrograms.COLUMN_CHANNEL_ID)
                val titleCol = cursor.getColumnIndexOrThrow(TvContract.PreviewPrograms.COLUMN_TITLE)
                val intentCol = cursor.getColumnIndexOrThrow(TvContract.PreviewPrograms.COLUMN_INTENT_URI)
                val posterCol = cursor.getColumnIndexOrThrow(TvContract.PreviewPrograms.COLUMN_POSTER_ART_URI)
                val weightCol = cursor.getColumnIndexOrThrow(TvContract.PreviewPrograms.COLUMN_WEIGHT)
                while (cursor.moveToNext()) {
                    val channel = channels[cursor.getLong(channelCol)] ?: continue
                    val (pkg, channelName) = channel
                    val title = cursor.getString(titleCol)?.trim().orEmpty()
                    if (title.isBlank()) continue
                    result += WatchNextItem(
                        id = cursor.getLong(idCol),
                        title = title,
                        sourcePackage = pkg,
                        sourceName = "${appName(pkg)} · $channelName",
                        intentUri = cursor.stringOrNull(intentCol),
                        posterArtUri = cursor.stringOrNull(posterCol),
                        engagementTime = cursor.longOrZero(weightCol).toLong(),
                        playbackPosition = 0L,
                        duration = 0L
                    )
                }
            }
            result
        } catch (e: SecurityException) {
            Log.w(TAG, "READ_TV_LISTINGS permission unavailable for preview feeds", e)
            emptyList()
        } catch (e: Exception) {
            Log.w(TAG, "Could not read Android TV preview feeds", e)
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

    private fun android.database.Cursor.stringOrNull(index: Int): String? =
        if (isNull(index)) null else getString(index)

    private fun android.database.Cursor.longOrZero(index: Int): Long =
        if (isNull(index)) 0L else getLong(index)

    private companion object {
        const val TAG = "WatchNextRepository"
        val CHANNELS_URI = android.net.Uri.parse("content://android.media.tv/preview_channels")
        const val CHANNEL_ID = "_id"
        const val CHANNEL_PACKAGE = "package_name"
        const val CHANNEL_DISPLAY_NAME = "display_name"
    }
}
