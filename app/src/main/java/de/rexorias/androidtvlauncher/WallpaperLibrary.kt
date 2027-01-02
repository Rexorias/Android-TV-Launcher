package de.rexorias.androidtvlauncher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.File
import java.security.MessageDigest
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
    val category: String = "",
    val width: Int = 0,
    val height: Int = 0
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
        WallpaperSource("nasa", "NASA Bildarchiv", "James-Webb-, Hubble-, Erde- und Weltraummotive in hoher Auflösung"),
        WallpaperSource("commons", "Wikimedia Commons", "Freie Fotos und ausgewählte Motive aus Commons"),
        WallpaperSource("commons_aquarium", "Aquarium & Unterwasser", "Aquarium- und Unterwasserfotografie mit Einzelbild-Lizenzangaben"),
        WallpaperSource("commons_landscape", "Natur & Landschaft", "Qualitätsgeprüfte Landschaftsfotografie mit Einzelbild-Lizenzangaben"),
        WallpaperSource("commons_city", "Städte & Skylines", "Stadtansichten und Skylines mit Einzelbild-Lizenzangaben"),
        WallpaperSource("museum_open", "Museum Open Access", "Kuratierte gemeinfreie Kunstwerke aus offenen Museumssammlungen"),
        WallpaperSource("animated_cc0", "Ambient Studio · CC0", "Animierte 1080p-Loops aus Natur, Weltraum, Abstrakt, Anime und Gaming")
    )

    fun loadCatalog(sourceId: String, onResult: (Result<List<Wallpaper>>) -> Unit) {
        executor.execute {
            try {
                val wallpapers = when (sourceId) {
                    "nasa" -> loadNasaCatalog()
                    "commons" -> loadCommonsCatalog()
                    "commons_aquarium" -> loadCommonsCategoryCatalog(
                        "Category:Underwater photographs of aquaria", "Aquarium & Unterwasser"
                    )
                    "commons_landscape" -> loadCommonsCategoryCatalog(
                        "Category:Quality images of landscapes", "Natur & Landschaft"
                    )
                    "commons_city" -> loadCommonsCategoryCatalog(
                        "Category:Cityscapes", "Städte & Skylines"
                    )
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


    /**
     * NASA Image and Video Library search. Thumbnails come from the search
     * response; the selected original is resolved from the asset manifest.
     * Each result keeps the NASA-provided photographer / center metadata.
     */
    private fun loadNasaCatalog(): List<Wallpaper> {
        val searches = listOf(
            "nebula" to "Deep Space",
            "James Webb galaxy" to "James Webb",
            "Earth from space" to "Erde",
            "moon surface" to "Mond",
            "Mars" to "Mars"
        )
        val results = linkedMapOf<String, Wallpaper>()
        for ((query, category) in searches) {
            val searchUrl = Uri.parse("https://images-api.nasa.gov/search").buildUpon()
                .appendQueryParameter("q", query)
                .appendQueryParameter("media_type", "image")
                .appendQueryParameter("page_size", "8")
                .build().toString()
            val root = JSONObject(readUrl(searchUrl))
            val items = root.optJSONObject("collection")?.optJSONArray("items") ?: continue
            for (index in 0 until items.length()) {
                val item = items.optJSONObject(index) ?: continue
                val data = item.optJSONArray("data")?.optJSONObject(0) ?: continue
                val nasaId = data.optString("nasa_id").trim()
                if (nasaId.isBlank() || results.containsKey(nasaId)) continue
                val links = item.optJSONArray("links") ?: continue
                var preview = ""
                for (linkIndex in 0 until links.length()) {
                    val link = links.optJSONObject(linkIndex) ?: continue
                    if (link.optString("rel") == "preview") {
                        preview = link.optString("href")
                        break
                    }
                }
                if (preview.isBlank()) continue
                val manifestUrl = "https://images-api.nasa.gov/asset/$nasaId"
                val manifest = runCatching { JSONObject(readUrl(manifestUrl)) }.getOrNull()
                val files = manifest?.optJSONObject("collection")?.optJSONArray("items")
                val imageCandidates = mutableListOf<String>()
                if (files != null) {
                    for (fileIndex in 0 until files.length()) {
                        val href = files.optJSONObject(fileIndex)?.optString("href").orEmpty()
                        val lower = href.lowercase()
                        if (lower.substringBefore("?").endsWith(".jpg") ||
                            lower.substringBefore("?").endsWith(".jpeg") ||
                            lower.substringBefore("?").endsWith(".png") ||
                            lower.substringBefore("?").endsWith(".webp")) {
                            imageCandidates += href
                        }
                    }
                }
                // NASA asset manifests can use different file names and formats.
                // Prefer the original, then a large rendition, then the first
                // supported image actually returned by the manifest. Never
                // fabricate an asset URL from the NASA ID.
                val original = imageCandidates.firstOrNull { it.substringBefore("?").lowercase().contains("~orig.") }
                    ?: imageCandidates.firstOrNull { it.substringBefore("?").lowercase().contains("~large.") }
                    ?: imageCandidates.firstOrNull()
                    ?: continue
                val photographer = data.optString("photographer").ifBlank {
                    data.optString("center").ifBlank { "NASA" }
                }
                val title = data.optString("title").ifBlank { nasaId }
                results[nasaId] = Wallpaper(
                    title = title,
                    thumbnailUrl = preview,
                    imageUrl = original,
                    artist = photographer,
                    license = "NASA Media Usage Guidelines · Bildnachweis beachten",
                    licenseUrl = "https://www.nasa.gov/nasa-brand-center/images-and-media/",
                    sourceName = "NASA Image and Video Library",
                    category = category
                )
            }
        }
        if (results.isEmpty()) throw IllegalStateException("NASA hat momentan keine passenden Bilder geliefert.")
        return results.values.toList()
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
                category = category,
                width = entry.optInt("width", 0),
                height = entry.optInt("height", 0)
            )
        }
        return wallpapers
    }

    /**
     * Category-backed Commons galleries for real photographic subjects.
     * Each file keeps its own author and license metadata; no blanket license
     * is inferred for the category as a whole.
     */
    private fun loadCommonsCategoryCatalog(categoryTitle: String, displayCategory: String): List<Wallpaper> {
        val query = Uri.parse("https://commons.wikimedia.org/w/api.php").buildUpon()
            .appendQueryParameter("action", "query")
            .appendQueryParameter("generator", "categorymembers")
            .appendQueryParameter("gcmtitle", categoryTitle)
            .appendQueryParameter("gcmtype", "file")
            .appendQueryParameter("gcmlimit", "50")
            .appendQueryParameter("prop", "imageinfo")
            .appendQueryParameter("iiprop", "url|extmetadata|size|mime")
            .appendQueryParameter("iiurlwidth", "960")
            .appendQueryParameter("format", "json")
            .build().toString()
        val json = JSONObject(readUrl(query))
        val pages = json.optJSONObject("query")?.optJSONObject("pages")
            ?: return emptyList()
        val wallpapers = mutableListOf<Wallpaper>()
        val keys = pages.keys()
        while (keys.hasNext()) {
            val page = pages.getJSONObject(keys.next())
            val info = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
            val mime = info.optString("mime").lowercase()
            if (mime !in setOf("image/jpeg", "image/png", "image/webp")) continue
            val metadata = info.optJSONObject("extmetadata")
            val title = page.optString("title", "Bild").removePrefix("File:")
            val artist = metadata?.optJSONObject("Artist")?.optString("value")
                ?.let(::stripHtml)?.take(180).orEmpty().ifBlank { "Urheberangabe auf Commons" }
            val license = metadata?.optJSONObject("LicenseShortName")?.optString("value").orEmpty()
            val licenseUrl = metadata?.optJSONObject("LicenseUrl")?.optString("value").orEmpty()
            val preview = info.optString("thumburl").ifBlank { info.optString("url") }
            val original = info.optString("url")
            if (preview.isBlank() || original.isBlank() || license.isBlank()) continue
            wallpapers += Wallpaper(
                title = title,
                thumbnailUrl = preview,
                imageUrl = original,
                artist = artist,
                license = license,
                licenseUrl = licenseUrl,
                sourceName = "Wikimedia Commons",
                category = displayCategory,
                width = info.optInt("width", 0),
                height = info.optInt("height", 0)
            )
        }
        if (wallpapers.isEmpty()) throw IllegalStateException("In dieser Commons-Kategorie wurden keine passend lizenzierten Bilder gefunden.")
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
            val thumbnail = image.replace("/full/3000,/0/default.jpg", "/full/640,/0/default.jpg")
            val fullImage = image.replace("/full/3000,/0/default.jpg", "/full/1600,/0/default.jpg")
            wallpapers += Wallpaper(
                title = entry.optString("title", "Kunstwerk"),
                thumbnailUrl = thumbnail,
                imageUrl = fullImage,
                artist = entry.optString("artist", "Unbekannter Künstler") + " · " + museum,
                license = entry.optString("licence", "Lizenz beim Museum prüfen"),
                licenseUrl = page,
                sourceName = "Museum Open Access"
            )
        }
        return wallpapers
    }

    fun loadBitmap(url: String, maxWidth: Int = 3840, onResult: (Bitmap?) -> Unit) {
        executor.execute {
            val bitmap = try {
                val cachedFile = wallpaperCacheFile(url)
                if (!cachedFile.isFile || cachedFile.length() == 0L) {
                    downloadToCache(url, cachedFile)
                }
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(cachedFile.absolutePath, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    cachedFile.delete()
                    null
                } else {
                    var sampleSize = 1
                    while (bounds.outWidth / sampleSize > maxWidth) sampleSize *= 2
                    val options = BitmapFactory.Options().apply {
                        inSampleSize = sampleSize
                        inPreferredConfig = Bitmap.Config.RGB_565
                    }
                    BitmapFactory.decodeFile(cachedFile.absolutePath, options)
                }
            } catch (_: Exception) {
                null
            }
            onResult(bitmap)
        }
    }

    private fun wallpaperCacheFile(url: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(url.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val directory = File(appContext.cacheDir, "wallpaper-images")
        if (!directory.exists()) directory.mkdirs()
        return File(directory, "$digest.image")
    }

    private fun downloadToCache(url: String, destination: File) {
        val temporary = File(destination.parentFile, destination.name + ".part")
        val connection = openConnection(url)
        try {
            val status = connection.responseCode
            if (status !in 200..299) throw IllegalStateException("Wallpaper-Server antwortet mit HTTP $status")
            connection.inputStream.use { input ->
                temporary.outputStream().buffered().use { output -> input.copyTo(output) }
            }
            if (!temporary.renameTo(destination)) {
                temporary.copyTo(destination, overwrite = true)
                temporary.delete()
            }
            trimWallpaperCache(destination.parentFile)
        } finally {
            connection.disconnect()
            if (temporary.exists()) temporary.delete()
        }
    }

    private fun trimWallpaperCache(directory: File?) {
        val files = directory?.listFiles()?.filter { it.isFile && !it.name.endsWith(".part") }
            ?.sortedBy { it.lastModified() } ?: return
        var totalBytes = files.sumOf { it.length() }
        for (file in files) {
            if (totalBytes <= MAX_WALLPAPER_CACHE_BYTES) break
            val length = file.length()
            if (file.delete()) totalBytes -= length
        }
    }

    private fun openConnection(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12000
            readTimeout = 18000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "RexoriasAndroidTVLauncher/0.7 (wallpaper gallery)")
        }

    private fun readUrl(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 12000
        connection.readTimeout = 18000
        connection.setRequestProperty("User-Agent", "RexoriasAndroidTVLauncher/0.7 (wallpaper gallery)")
        return try {
            val status = connection.responseCode
            if (status !in 200..299) throw IllegalStateException("Bildquelle antwortet mit HTTP $status")
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun stripHtml(value: String): String =
        value.replace(Regex("<[^>]*>"), " ").replace("&nbsp;", " ")
            .replace("&amp;", "&").replace(Regex("\\s+"), " ").trim()

    companion object {
        const val DEFAULT_WALLPAPER_URL = "https://assets.science.nasa.gov/content/dam/science/cds/svs/a030000/a031100/a031186/eta-carina-cliffs_00468.png"
        private const val KEY_SELECTED_URL = "selected_url"
        private const val KEY_SELECTED_TITLE = "selected_title"
        private const val KEY_SELECTED_ARTIST = "selected_artist"
        private const val KEY_SELECTED_LICENSE = "selected_license"
        private const val KEY_SELECTED_LICENSE_URL = "selected_license_url"
        private const val KEY_SELECTED_VIDEO_URL = "selected_video_url"
        private const val MAX_WALLPAPER_CACHE_BYTES = 96L * 1024L * 1024L
    }
}
