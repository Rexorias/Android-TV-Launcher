package de.rexorias.androidtvlauncher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

data class Wallpaper(
    val title: String,
    val thumbnailUrl: String,
    val imageUrl: String,
    val artist: String,
    val license: String,
    val licenseUrl: String
)

class WallpaperLibrary(context: Context) {
    private val preferences = context.getSharedPreferences("launcher_wallpaper", Context.MODE_PRIVATE)
    private val executor = Executors.newFixedThreadPool(3)

    fun selectedUrl(): String? = preferences.getString(KEY_SELECTED_URL, null)

    fun select(wallpaper: Wallpaper) {
        preferences.edit()
            .putString(KEY_SELECTED_URL, wallpaper.imageUrl)
            .putString(KEY_SELECTED_TITLE, wallpaper.title)
            .putString(KEY_SELECTED_ARTIST, wallpaper.artist)
            .putString(KEY_SELECTED_LICENSE, wallpaper.license)
            .putString(KEY_SELECTED_LICENSE_URL, wallpaper.licenseUrl)
            .apply()
    }

    fun selectedAttribution(): String {
        val title = preferences.getString(KEY_SELECTED_TITLE, null) ?: return ""
        val artist = preferences.getString(KEY_SELECTED_ARTIST, "Urheber unbekannt")
        val license = preferences.getString(KEY_SELECTED_LICENSE, "Lizenzangabe fehlt")
        return "$title · $artist · $license"
    }

    fun loadCatalog(onResult: (Result<List<Wallpaper>>) -> Unit) {
        executor.execute {
            try {
                val query = Uri.parse("https://commons.wikimedia.org/w/api.php").buildUpon()
                    .appendQueryParameter("action", "query")
                    .appendQueryParameter("generator", "categorymembers")
                    .appendQueryParameter("gcmtitle", "Category:Featured pictures")
                    .appendQueryParameter("gcmtype", "file")
                    .appendQueryParameter("gcmlimit", "30")
                    .appendQueryParameter("prop", "imageinfo")
                    .appendQueryParameter("iiprop", "url|extmetadata")
                    .appendQueryParameter("iiurlwidth", "640")
                    .appendQueryParameter("format", "json")
                    .build().toString()
                val json = JSONObject(readUrl(query))
                val pages = json.optJSONObject("query")?.optJSONObject("pages")
                    ?: throw IllegalStateException("Die Bildbibliothek hat keine Bilder geliefert.")
                val wallpapers = mutableListOf<Wallpaper>()
                val keys = pages.keys()
                while (keys.hasNext()) {
                    val page = pages.getJSONObject(keys.next())
                    val info = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
                    val metadata = info.optJSONObject("extmetadata")
                    val title = page.optString("title", "Bild")
                        .removePrefix("File:")
                    val artist = metadata?.optJSONObject("Artist")?.optString("value")
                        ?.let(::stripHtml)?.take(180).orEmpty().ifBlank { "Urheberangabe auf Commons" }
                    val license = metadata?.optJSONObject("LicenseShortName")?.optString("value")
                        .orEmpty().ifBlank { "Lizenz auf Commons" }
                    val licenseUrl = metadata?.optJSONObject("LicenseUrl")?.optString("value").orEmpty()
                    val imageUrl = info.optString("thumburl").ifBlank { info.optString("url") }
                    val originalUrl = info.optString("url")
                    if (imageUrl.isNotBlank() && originalUrl.isNotBlank()) {
                        wallpapers += Wallpaper(title, imageUrl, originalUrl, artist, license, licenseUrl)
                    }
                }
                onResult(Result.success(wallpapers))
            } catch (error: Exception) {
                onResult(Result.failure(error))
            }
        }
    }

    fun loadBitmap(url: String, maxWidth: Int = 1920, onResult: (Bitmap?) -> Unit) {
        executor.execute {
            val bitmap = try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                openConnection(url).inputStream.use { BitmapFactory.decodeStream(it, null, bounds) }
                var sampleSize = 1
                while (bounds.outWidth / sampleSize > maxWidth) sampleSize *= 2
                val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                openConnection(url).inputStream.use { BitmapFactory.decodeStream(it, null, options) }
            } catch (_: Exception) {
                null
            }
            onResult(bitmap)
        }
    }

    private fun openConnection(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12000
            readTimeout = 18000
            instanceFollowRedirects = true
        }

    private fun readUrl(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 12000
        connection.readTimeout = 18000
        connection.setRequestProperty("User-Agent", "RexoriasAndroidTVLauncher/0.1 (wallpaper gallery)")
        return try {
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun stripHtml(value: String): String =
        value.replace(Regex("<[^>]*>"), " ").replace("&nbsp;", " ")
            .replace("&amp;", "&").replace(Regex("\\s+"), " ").trim()

    companion object {
        private const val KEY_SELECTED_URL = "selected_url"
        private const val KEY_SELECTED_TITLE = "selected_title"
        private const val KEY_SELECTED_ARTIST = "selected_artist"
        private const val KEY_SELECTED_LICENSE = "selected_license"
        private const val KEY_SELECTED_LICENSE_URL = "selected_license_url"
    }
}
