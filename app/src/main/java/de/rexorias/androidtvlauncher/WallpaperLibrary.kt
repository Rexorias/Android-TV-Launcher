package de.rexorias.androidtvlauncher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

data class WallpaperSource(val id: String, val name: String, val description: String)

data class Wallpaper(
    val title: String,
    val thumbnailUrl: String,
    val imageUrl: String,
    val artist: String,
    val license: String,
    val licenseUrl: String,
    val sourceName: String,
    val videoUrl: String? = null,
    val category: String = ""
)

class WallpaperLibrary(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = context.getSharedPreferences("launcher_wallpaper", Context.MODE_PRIVATE)
    private val executor = Executors.newFixedThreadPool(3)

    fun selectedUrl(): String? = preferences.getString(KEY_SELECTED_URL, null)
    fun selectedVideoUrl(): String? = preferences.getString(KEY_SELECTED_VIDEO_URL, null)

    fun select(wallpaper: Wallpaper) {
        preferences.edit()
            .putString(KEY_SELECTED_URL, wallpaper.imageUrl)
            .putString(KEY_SELECTED_TITLE, wallpaper.title)
            .putString(KEY_SELECTED_ARTIST, wallpaper.artist)
            .putString(KEY_SELECTED_LICENSE, wallpaper.license)
            .putString(KEY_SELECTED_LICENSE_URL, wallpaper.licenseUrl)
            .putString(KEY_SELECTED_VIDEO_URL, wallpaper.videoUrl)
            .apply()
    }

    fun selectedAttribution(): String {
        val title = preferences.getString(KEY_SELECTED_TITLE, null) ?: return ""
        val artist = preferences.getString(KEY_SELECTED_ARTIST, "Urheber unbekannt")
        val license = preferences.getString(KEY_SELECTED_LICENSE, "Lizenzangabe fehlt")
        return "$title · $artist · $license"
    }

    fun availableSources(): List<WallpaperSource> = listOf(
        WallpaperSource("commons", "Wikimedia Commons", "Freie Fotos, Landschaften und Kunst aus Commons"),
        WallpaperSource("museum_open", "Museum Open Access", "Kuratierte gemeinfreie Kunstwerke aus offenen Museumssammlungen"),
        WallpaperSource("animated_cc0", "Animierte Hintergründe", "25 WebM-Loops in Natur, Weltraum, Abstrakt, Anime-Szenerie und Gaming")
    )

    fun loadCatalog(sourceId: String, onResult: (Result<List<Wallpaper>>) -> Unit) {
        executor.execute {
            try {
                val wallpapers = when (sourceId) {
                    "commons" -> loadCommonsCatalog()
                    "museum_open" -> loadMuseumCatalog()
                    "animated_cc0" -> loadAnimatedCatalog()
                    else -> throw IllegalArgumentException("Unbekannte Bildquelle")
                }
                onResult(Result.success(wallpapers))
            } catch (error: Exception) {
                onResult(Result.failure(error))
            }
        }
    }

    private fun loadCommonsCatalog(): List<Wallpaper> {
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
                    val title = page.optString("title", "Bild").removePrefix("File:")
                    val artist = metadata?.optJSONObject("Artist")?.optString("value")
                        ?.let(::stripHtml)?.take(180).orEmpty().ifBlank { "Urheberangabe auf Commons" }
                    val license = metadata?.optJSONObject("LicenseShortName")?.optString("value")
                        .orEmpty().ifBlank { "Lizenz auf Commons" }
                    val licenseUrl = metadata?.optJSONObject("LicenseUrl")?.optString("value").orEmpty()
                    val imageUrl = info.optString("thumburl").ifBlank { info.optString("url") }
                    val originalUrl = info.optString("url")
                    if (imageUrl.isNotBlank() && originalUrl.isNotBlank()) {
                        wallpapers += Wallpaper(title, imageUrl, originalUrl, artist, license, licenseUrl, "Wikimedia Commons")
                    }
                }
                return wallpapers
    }

    /**
     * Curated first-party catalog from notgamermx/wallpaper.
     * Its catalog.json and LICENSE mark the original media as CC0-1.0.
     */
    private fun loadAnimatedCatalog(): List<Wallpaper> {
        val base = "https://raw.githubusercontent.com/notgamermx/wallpaper/main/"
        val entries = org.json.JSONArray(readUrl(base + "catalog.json"))
        val wallpapers = mutableListOf<Wallpaper>()
        for (index in 0 until entries.length()) {
            val entry = entries.getJSONObject(index)
            val slug = entry.optString("slug")
            val video = entry.optString("video")
            val preview = entry.optString("preview")
            if (slug.isBlank() || video.isBlank() || preview.isBlank()) continue
            val category = entry.optString("category", "ambient")
            wallpapers += Wallpaper(
                title = entry.optString("name", slug),
                thumbnailUrl = base + preview,
                imageUrl = base + entry.optString("image", preview),
                artist = "notgamermx",
                license = entry.optString("license", "CC0-1.0"),
                licenseUrl = "https://github.com/notgamermx/wallpaper/blob/main/LICENSE",
                sourceName = "Community Live Wallpapers",
                videoUrl = base + video,
                category = category
            )
        }
        return wallpapers
    }

    private fun loadMuseumCatalog(): List<Wallpaper> {
        val url = "https://raw.githubusercontent.com/KunalGehlot/rattan-launcher/main/tools/art/picks.json"
        val entries = org.json.JSONArray(readUrl(url))
        val wallpapers = mutableListOf<Wallpaper>()
        for (index in 0 until entries.length()) {
            val entry = entries.getJSONObject(index)
            val image = entry.optString("image")
            if (image.isBlank()) continue
            val museum = entry.optString("museum", "Open Access Museum")
            val page = entry.optString("page")
            wallpapers += Wallpaper(
                title = entry.optString("title", "Kunstwerk"),
                thumbnailUrl = image,
                imageUrl = image,
                artist = entry.optString("artist", "Unbekannter Künstler") + " · " + museum,
                license = entry.optString("licence", "Lizenz beim Museum prüfen"),
                licenseUrl = page,
                sourceName = "Museum Open Access"
            )
        }
        return wallpapers
    }

    /**
     * Downloads an approved catalog loop into app-private storage.
     * Files are capped at 15 MiB and atomically renamed after a complete transfer.
     */
    fun loadAnimation(url: String, onResult: (Uri?) -> Unit) {
        executor.execute {
            var result: Uri? = null
            try {
                require(url.startsWith("https://raw.githubusercontent.com/notgamermx/wallpaper/")) {
                    "Nicht freigegebene Animationsquelle"
                }
                val name = Uri.parse(url).lastPathSegment ?: throw IllegalArgumentException("Ungültiger Dateiname")
                require(name.matches(Regex("[a-z0-9-]+\\.webm"))) { "Ungültiges Animationsformat" }
                val directory = File(contextFilesDir(), "wallpapers").apply { mkdirs() }
                val target = File(directory, name)
                if (!target.exists()) {
                    val connection = openConnection(url)
                    try {
                        val length = connection.contentLengthLong
                        require(length in 1..MAX_ANIMATION_BYTES) { "Animation ist zu groß oder leer" }
                        val temporary = File(directory, "$name.part")
                        connection.inputStream.use { input ->
                            FileOutputStream(temporary).use { output ->
                                val buffer = ByteArray(16 * 1024)
                                var total = 0L
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    total += count
                                    require(total <= MAX_ANIMATION_BYTES) { "Animation überschreitet 15 MiB" }
                                    output.write(buffer, 0, count)
                                }
                            }
                        }
                        require(temporary.length() > 0L) { "Leere Animationsdatei" }
                        if (!temporary.renameTo(target)) {
                            temporary.delete()
                            throw IllegalStateException("Animation konnte nicht gespeichert werden")
                        }
                    } finally {
                        connection.disconnect()
                    }
                }
                result = Uri.fromFile(target)
            } catch (_: Exception) {
                result = null
            }
            onResult(result)
        }
    }

    private fun contextFilesDir(): File = appContext.filesDir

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
        private const val MAX_ANIMATION_BYTES = 15L * 1024L * 1024L
        private const val KEY_SELECTED_URL = "selected_url"
        private const val KEY_SELECTED_TITLE = "selected_title"
        private const val KEY_SELECTED_ARTIST = "selected_artist"
        private const val KEY_SELECTED_LICENSE = "selected_license"
        private const val KEY_SELECTED_LICENSE_URL = "selected_license_url"
        private const val KEY_SELECTED_VIDEO_URL = "selected_video_url"
    }
}
