package de.rexorias.androidtvlauncher

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Bundle
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.provider.Settings.Secure
import android.content.ComponentName
import android.net.Uri
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.security.MessageDigest
import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

class MainActivity : Activity() {
    private val catalog by lazy { AppCatalog(this) }
    private val watchNext by lazy { WatchNextRepository(this) }
    private val wallpaperLibrary by lazy { WallpaperLibrary(this) }
    private var wallpaperHero: WallpaperRenderer? = null
    private lateinit var continueSection: LinearLayout
    private lateinit var controlPanel: LinearLayout
    private lateinit var controlScroll: ScrollView
    private lateinit var controlScrim: View
    private val permissionRequest = 4102
    private var controlCenterOpen = false
    private var controlCenterReturnFocus: View? = null
    private val profilePrefs by lazy { getSharedPreferences("launcher_profile", MODE_PRIVATE) }
    private var currentPreset: PerformancePreset = PerformancePreset.MINI
    private val animationPickerRequest = 4201
    private val sleepTimer by lazy { SleepTimer(this) }
    private val sonyPrefs by lazy { getSharedPreferences("sony_bravia_control", MODE_PRIVATE) }
    private var phoneImportServer: PhoneImportServer? = null
    private var activeMediaController: MediaController? = null
    private var mediaSessionStatus: TextView? = null
    private var mediaSessionTitle: TextView? = null
    private var mediaPreviousButton: TextView? = null
    private var mediaToggleButton: TextView? = null
    private var mediaNextButton: TextView? = null
    private val timerHandler = Handler(Looper.getMainLooper())
    private var sleepStatus: TextView? = null
    private var sleepQuickIndex = -1
    private var sleepQuickDetail: TextView? = null
    private val timerTicker = object : Runnable {
        override fun run() {
            renderSleepTimerStatus()
            if (sleepTimer.isRunning()) timerHandler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sleepQuickIndex = profilePrefs.getInt("sleep_quick_index", -1).coerceIn(-1, 5)
        window.decorView.setBackgroundColor(0xFF10151D.toInt())
        currentPreset = runCatching { PerformancePreset.valueOf(profilePrefs.getString("preset", "MEDIUM") ?: "MEDIUM") }.getOrDefault(PerformancePreset.MINI)
        renderHome()
        requestWatchNextPermissionIfNeeded()
    }

    override fun onStart() {
        super.onStart()
        wallpaperHero?.onLauncherStarted()
    }

    override fun onStop() {
        wallpaperHero?.onLauncherStopped()
        super.onStop()
    }

    override fun onDestroy() {
        phoneImportServer?.stop()
        wallpaperHero?.release()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        if (::continueSection.isInitialized && hasWatchNextPermission()) renderContinueWatching()
        if (mediaSessionStatus != null) refreshActiveMediaSession()
    }

    override fun onBackPressed() {
        if (controlCenterOpen) closeControlCenter() else super.onBackPressed()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && (event.keyCode == KeyEvent.KEYCODE_MENU || event.keyCode == KeyEvent.KEYCODE_SETTINGS)) {
            if (controlCenterOpen) closeControlCenter() else openControlCenter()
            return true
        }
        // Let SeekBar consume left/right itself. Intercepting these keys here
        // prevents Android TV's focused slider from changing its value.
        if (controlCenterOpen && currentFocus is SeekBar &&
            (event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT || event.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT)
        ) {
            return super.dispatchKeyEvent(event)
        }
        if (controlCenterOpen && event.action == KeyEvent.ACTION_DOWN) {
            val direction = when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT -> View.FOCUS_LEFT
                KeyEvent.KEYCODE_DPAD_RIGHT -> View.FOCUS_RIGHT
                KeyEvent.KEYCODE_DPAD_UP -> View.FOCUS_UP
                KeyEvent.KEYCODE_DPAD_DOWN -> View.FOCUS_DOWN
                else -> -1
            }
            if (direction != -1) {
                val next = currentFocus?.focusSearch(direction)
                if (next == null || !isInsideControlCenter(next)) {
                    if (direction == View.FOCUS_DOWN && controlScroll.canScrollVertically(1)) {
                        controlScroll.smoothScrollBy(0, dp(150))
                    } else if (direction == View.FOCUS_UP && controlScroll.canScrollVertically(-1)) {
                        controlScroll.smoothScrollBy(0, -dp(150))
                    }
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun isInsideControlCenter(view: View): Boolean {
        var current: android.view.ViewParent? = view.parent
        while (current is View) {
            if (current === controlScroll) return true
            current = current.parent
        }
        return false
    }

    private fun renderHome() {
        val root = FrameLayout(this).apply {
            setBackgroundColor(0xFF10151D.toInt())
            clipChildren = false
            clipToPadding = false
        }
        // Keep the selected wallpaper as a true edge-to-edge screen backdrop.
        // App rows, top controls and Continue Watching render above this layer.
        wallpaperHero = WallpaperRenderer(this).apply {
            contentDescription = "Ausgewähltes Hintergrundbild"
        }
        root.addView(wallpaperHero, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))
        root.addView(View(this).apply {
            isClickable = false
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0x22101824, 0x33101824, 0xB8101722.toInt(), 0xF2101722.toInt())
            )
        }, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), 0, dp(24), dp(24))
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            isFocusable = true
            clipChildren = false
            clipToPadding = false
        }
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(dp(24), 0, dp(24), 0)
            background = null
            elevation = 0f
        }
        val clock = android.widget.TextClock(this).apply {
            format24Hour = "HH:mm"
            format12Hour = "h:mm a"
            textSize = 23f
            setTextColor(0xFFF4F7FA.toInt())
            gravity = Gravity.CENTER
            contentDescription = "Aktuelle Uhrzeit"
            setPadding(dp(8), 0, dp(14), 0)
        }
        topBar.addView(clock, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, dp(48)
        ))
        val controlButton = TextView(this).apply {
            text = "☷"
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(0xFFF4F7FA.toInt())
            background = controlSurfaceBackground(false)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            isFocusable = true
            isFocusableInTouchMode = true
            isClickable = true
            contentDescription = "Kontrollzentrum öffnen"
            setOnFocusChangeListener { view, focused -> applyGlassFocus(view, focused) }
            setOnClickListener { openControlCenter() }
        }
        topBar.addView(controlButton, LinearLayout.LayoutParams(dp(48), dp(48)))
        val hero = FrameLayout(this).apply {
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            clipChildren = false
            clipToPadding = false
        }
        hero.addView(topBar, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, dp(58), Gravity.TOP
        ))
        content.addView(hero, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(380)
        ).apply {
            // Wallpaper is full-bleed; app rows keep their normal side padding.
            marginStart = -dp(24)
            marginEnd = -dp(24)
            topMargin = dp(8)
            bottomMargin = dp(8)
        })

        val hiddenPackages = profilePrefs.getStringSet("hidden_apps", emptySet()).orEmpty()
        val savedOrder = profilePrefs.getString("app_order", "").orEmpty().split("|").filter { it.isNotBlank() }
        val appOrder = savedOrder.withIndex().associate { it.value to it.index }
        val visibleApps = catalog.loadApps().filterNot { it.packageName in hiddenPackages }
            .sortedWith(compareBy<LauncherApp> { appOrder[it.packageName] ?: Int.MAX_VALUE }.thenBy { it.title.lowercase() })
        // Keep the compact five-column presentation from the approved Beta 0.5
        // layout. Four columns remain available as the only alternate density.
        val appColumns = profilePrefs.getInt("app_columns", 5).coerceIn(4, 5)
        val appRows = visibleApps.chunked(appColumns)
        val tileGap = dp(10)
        val tileHeight = dp(96)
        val iconSize = dp(74)
        appRows.forEach { rowApps ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                weightSum = appColumns.toFloat()
                setPadding(0, dp(7), 0, dp(7))
                clipChildren = false
                clipToPadding = false
            }
            rowApps.forEachIndexed { appIndex, app ->
                val tile = FrameLayout(this).apply {
                    tag = "launcher_app_tile"
                    background = appTileBackground()
                    isFocusable = true
                    isClickable = true
                    contentDescription = app.title
                    clipChildren = false
                    clipToPadding = false
                    setOnClickListener {
                        if (!catalog.launch(app)) Toast.makeText(
                            this@MainActivity, "App konnte nicht gestartet werden", Toast.LENGTH_SHORT
                        ).show()
                    }
                    setOnFocusChangeListener { view, focused -> animateAppFocus(view, focused) }
                    setOnLongClickListener {
                        showAppOptions(app, visibleApps)
                        true
                    }
                }
                tile.addView(ImageView(this).apply {
                    // Android TV banners take precedence; regular app icons remain
                    // the compact fallback for apps without banner artwork.
                    setImageDrawable(app.banner ?: app.icon)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    contentDescription = app.title
                    isFocusable = false
                    if (app.banner == null) setPadding(0, 0, 0, 0)
                    else setPadding(dp(6), dp(6), dp(6), dp(6))
                }, FrameLayout.LayoutParams(
                    if (app.banner == null) iconSize else FrameLayout.LayoutParams.MATCH_PARENT,
                    if (app.banner == null) iconSize else FrameLayout.LayoutParams.MATCH_PARENT,
                    Gravity.CENTER
                ))
                row.addView(tile, LinearLayout.LayoutParams(0, tileHeight, 1f).apply {
                    if (appIndex < rowApps.lastIndex) marginEnd = tileGap
                })
            }
            repeat(appColumns - rowApps.size) {
                row.addView(View(this), LinearLayout.LayoutParams(0, dp(1), 1f).apply {
                    if (it < appColumns - rowApps.size - 1) marginEnd = tileGap
                })
            }
            content.addView(row, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, tileHeight + dp(14)
            ))
        }
        continueSection = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        content.addView(continueSection)
        root.addView(ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipChildren = false
            clipToPadding = false
            addView(content)
        })

        controlScrim = View(this).apply {
            setBackgroundColor(0x99000000.toInt())
            visibility = View.GONE
            setOnClickListener { closeControlCenter() }
        }
        root.addView(controlScrim, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))

        controlPanel = buildControlCenter()
        controlScroll = ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            visibility = View.GONE
            descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
            addView(controlPanel, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        root.addView(controlScroll, FrameLayout.LayoutParams(dp(380), FrameLayout.LayoutParams.MATCH_PARENT, Gravity.END).apply {
            topMargin = dp(24)
            bottomMargin = dp(24)
            marginEnd = dp(24)
        })

        setContentView(root)
        loadSelectedWallpaper()
        applyWallpaperProfile()
        renderContinueWatching()
        controlButton.requestFocus()
    }


    private fun loadSelectedWallpaper() {
        val personalPath = profilePrefs.getString("personal_wallpaper_path", null)
        val personalBitmap = personalPath?.takeIf { it.isNotBlank() }?.let {
            decodePersonalWallpaper(File(it))
        }
        val videoUrl = profilePrefs.getString("local_video_uri", null)
            ?: if (personalBitmap == null) wallpaperLibrary.selectedVideoUrl() else null
        wallpaperHero?.setAnimatedSource(videoUrl?.let(android.net.Uri::parse))
        applyWallpaperProfile()

        if (personalBitmap != null) {
            wallpaperHero?.setPoster(personalBitmap)
            return
        }

        // A curated NASA 4K image is the first-run default. A user selection
        // always takes precedence; the default is never written over it.
        val url = wallpaperLibrary.selectedUrl() ?: WallpaperLibrary.DEFAULT_WALLPAPER_URL
        wallpaperLibrary.loadBitmap(url, maxWidth = 3840) { bitmap ->
            runOnUiThread {
                if (bitmap != null) wallpaperHero?.setPoster(bitmap)
            }
        }
    }

    /**
     * Decode a personal photo near the TV's display resolution. The imported
     * source file stays untouched on disk; sampling only affects this display
     * bitmap and avoids allocating hundreds of MB for large phone originals.
     */
    private fun decodePersonalWallpaper(file: File): Bitmap? {
        if (!file.isFile || file.length() <= 0L) return null
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val maxWidth = resources.displayMetrics.widthPixels.coerceAtLeast(1920).coerceAtMost(3840)
        val maxHeight = resources.displayMetrics.heightPixels.coerceAtLeast(1080).coerceAtMost(2160)
        var sample = 1
        while (bounds.outWidth / sample > maxWidth || bounds.outHeight / sample > maxHeight) {
            sample *= 2
        }
        val options = android.graphics.BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = runCatching {
            android.graphics.BitmapFactory.decodeFile(file.absolutePath, options)
        }.getOrNull() ?: return null
        val orientation = runCatching {
            androidx.exifinterface.media.ExifInterface(file.absolutePath)
        }.getOrNull() ?: return decoded
        val rotation = orientation.rotationDegrees
        val flipped = orientation.isFlipped
        if (rotation == 0 && !flipped) return decoded
        val matrix = android.graphics.Matrix().apply {
            if (flipped) postScale(-1f, 1f)
            if (rotation != 0) postRotate(rotation.toFloat())
        }
        return runCatching {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                .also { if (it !== decoded) decoded.recycle() }
        }.getOrElse { decoded }
    }

    private fun chooseWallpaperSource() {
        val sources = wallpaperLibrary.availableSources()
        val staticSources = sources.filter { it.id != "animated_cc0" }
        val ambientSource = sources.firstOrNull { it.id == "animated_cc0" }
        val sections = arrayOf(
            "Statische Hintergründe  ·  Fotos und Kunst",
            "Ambient Studio  ·  Bewegte Welten",
            "Eigenes Foto vom Handy importieren"
        )
        AlertDialog.Builder(this)
            .setTitle("Hintergrundwelt")
            .setItems(sections) { _, selected ->
                when (selected) {
                    0 -> AlertDialog.Builder(this)
                        .setTitle("Statische Hintergründe")
                        .setItems(staticSources.map { it.name + "  ·  " + it.description }.toTypedArray()) { _, index ->
                            val source = staticSources[index]
                            showWallpaperLibrary(source.id, source.name)
                        }
                        .setNegativeButton("Zurück", null)
                        .show()
                    1 -> ambientSource?.let { showWallpaperLibrary(it.id, "Ambient Studio") }
                        ?: Toast.makeText(this, "Ambient Studio ist momentan nicht verfügbar", Toast.LENGTH_LONG).show()
                    2 -> startPhonePhotoImport()
                }
            }
            .setNegativeButton("Schließen", null)
            .show()
    }


    private fun startPhonePhotoImport() {
        val server = PhoneImportServer(this) { file ->
            runOnUiThread {
                profilePrefs.edit().putString("personal_wallpaper_path", file.absolutePath).remove("local_video_uri").apply()
                val bitmap = decodePersonalWallpaper(file)
                if (bitmap != null) wallpaperHero?.setPoster(bitmap)
                wallpaperHero?.setAnimatedSource(null)
                applyWallpaperProfile()
                Toast.makeText(this, "Eigenes Foto als Hintergrund übernommen", Toast.LENGTH_LONG).show()
            }
        }
        try {
            val session = server.start()
            phoneImportServer = server
            val qr = QRCodeWriter().encode(session.url, BarcodeFormat.QR_CODE, 720, 720)
            val bitmap = Bitmap.createBitmap(720, 720, Bitmap.Config.RGB_565)
            for (y in 0 until 720) for (x in 0 until 720) bitmap.setPixel(x, y, if (qr[x, y]) 0xFF10151D.toInt() else 0xFFFFFFFF.toInt())
            val content = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(18), dp(12), dp(18), dp(12))
            }
            content.addView(ImageView(this).apply { setImageBitmap(bitmap); contentDescription = "QR-Code zum Fotoimport" },
                LinearLayout.LayoutParams(dp(260), dp(260)))
            content.addView(TextView(this).apply {
                text = "1. Handy mit demselben WLAN verbinden.\n2. QR-Code mit der Kamera scannen.\n3. Foto auswählen und das Original übertragen.\n\nDie Verbindung ist nur für diesen Import aktiv."
                textSize = 15f
                setTextColor(0xFFE8EDF3.toInt())
                setPadding(0, dp(12), 0, dp(8))
            })
            val dialog = AlertDialog.Builder(this)
                .setTitle("Foto vom Handy importieren")
                .setView(content)
                .setNegativeButton("Abbrechen") { _, _ -> server.stop(); phoneImportServer = null }
                .create()
            dialog.setOnDismissListener { server.stop(); if (phoneImportServer === server) phoneImportServer = null }
            dialog.show()
        } catch (error: Exception) {
            server.stop()
            Toast.makeText(this, "Fotoimport konnte nicht gestartet werden: ${error.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun wallpaperCategoryLabel(category: String): String = when (category.lowercase()) {
        "nature" -> "Natur"
        "space" -> "Weltraum"
        "abstract" -> "Abstrakt"
        "anime" -> "Anime-inspirierte Szenerien"
        "gaming" -> "Gaming-Welten"
        "earth" -> "Erde"
        "deep space" -> "Tiefer Weltraum"
        "james webb" -> "James-Webb-Aufnahmen"
        "moon" -> "Mond"
        "mars" -> "Mars"
        else -> category.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }

    private fun showWallpaperLibrary(sourceId: String, sourceName: String) {
        val progress = TextView(this).apply {
            text = "Bildbibliothek wird geladen …"
            textSize = 16f
            setTextColor(0xFFE8EDF3.toInt())
            setPadding(dp(22), dp(22), dp(22), dp(22))
        }
        val galleryContent = ScrollView(this).apply {
            addView(progress)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Hintergrundbilder · " + sourceName)
            .setView(galleryContent)
            .setNegativeButton("Schließen", null)
            .create()
        dialog.show()
        wallpaperLibrary.loadCatalog(sourceId) { result ->
            runOnUiThread {
                if (!dialog.isShowing) return@runOnUiThread
                result.onSuccess { wallpapers ->
                    if (wallpapers.isEmpty()) {
                        progress.text = "Aktuell wurden keine Bilder gefunden."
                        return@onSuccess
                    }
                    val list = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(12), dp(8), dp(12), dp(8))
                    }
                    wallpapers.groupBy { it.category.ifBlank { "Weitere" } }.toSortedMap().forEach { (category, entries) ->
                        list.addView(TextView(this).apply {
                            text = wallpaperCategoryLabel(category)
                            textSize = 16f
                            setTextColor(0xFFE8EDF3.toInt())
                            setPadding(dp(8), dp(12), dp(8), dp(8))
                        })
                        entries.forEach { wallpaper ->
                        val item = LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            setPadding(dp(8), dp(8), dp(8), dp(8))
                            background = focusTileBackground()
                            isFocusable = true
                            isFocusableInTouchMode = true
                            isClickable = true
                            setOnFocusChangeListener { view, focused -> applyGlassFocus(view, focused) }
                        }
                        val preview = ImageView(this).apply {
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            contentDescription = wallpaper.title
                        }
                        item.addView(preview, LinearLayout.LayoutParams(dp(150), dp(92)).apply {
                            marginEnd = dp(12)
                        })
                        val details = LinearLayout(this).apply {
                            orientation = LinearLayout.VERTICAL
                            gravity = Gravity.CENTER_VERTICAL
                        }
                        details.addView(TextView(this).apply {
                            text = wallpaper.title
                            textSize = 14f
                            maxLines = 2
                            setTextColor(0xFFF4F7FA.toInt())
                        })
                        details.addView(TextView(this).apply {
                            val resolution = if (wallpaper.width > 0 && wallpaper.height > 0) {
                                "${wallpaper.width} × ${wallpaper.height} · "
                            } else ""
                            val motion = if (wallpaper.videoUrl != null) " · Animiert" else ""
                            text = "$resolution${wallpaper.artist}\n${wallpaper.license}$motion"
                            textSize = 11f
                            maxLines = 3
                            setTextColor(0xFFB7C4D0.toInt())
                            setPadding(0, dp(5), 0, 0)
                        })
                        item.addView(details, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                        item.setOnClickListener {
                            progress.text = "Hintergrund wird übernommen …"
                            progress.text = "Bild wird geladen …"
                            item.isEnabled = false
                            wallpaperLibrary.loadBitmap(wallpaper.imageUrl, maxWidth = 3840) { bitmap ->
                                runOnUiThread {
                                    if (!dialog.isShowing) return@runOnUiThread
                                    if (bitmap == null) {
                                        progress.text = "Das Bild konnte nicht geladen werden. Bitte ein anderes Motiv versuchen."
                                        item.isEnabled = true
                                    } else {
                                        wallpaperLibrary.select(wallpaper)
                                        profilePrefs.edit().remove("personal_wallpaper_path").remove("local_video_uri").apply()
                                        wallpaperHero?.setPoster(bitmap)
                                        wallpaperHero?.setAnimatedSource(wallpaper.videoUrl?.let(android.net.Uri::parse))
                                        applyWallpaperProfile()
                                        dialog.dismiss()
                                        Toast.makeText(this, "Hintergrundbild übernommen", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        }
                        list.addView(item, LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT, dp(112)
                        ).apply { bottomMargin = dp(8) })
                        wallpaperLibrary.loadBitmap(wallpaper.thumbnailUrl, maxWidth = 360) { bitmap ->
                            runOnUiThread { if (bitmap != null) preview.setImageBitmap(bitmap) }
                        }
                        }
                    }
                    galleryContent.removeAllViews()
                    galleryContent.isVerticalScrollBarEnabled = true
                    galleryContent.addView(list)
                    list.getChildAt(1)?.requestFocus()
                }.onFailure { error ->
                    progress.text = "Die Bildbibliothek konnte nicht geladen werden. Bitte Netzwerkverbindung prüfen.\n\n${error.localizedMessage ?: "Unbekannter Fehler"}"
                }
            }
        }
    }

    private fun addWallpaperPerformanceSection(panel: LinearLayout) {
        panel.addView(TextView(this).apply { text = "Wallpaper & Leistung"; textSize = 19f; setTextColor(0xFFF4F7FA.toInt()); setPadding(0, dp(14), 0, dp(8)) })
        val status = TextView(this).apply { textSize = 12f; setTextColor(0xFFB7C4D0.toInt()) }
        fun refresh() {
            val c = deviceCapabilities
            status.text = "Aktives Profil: ${currentPreset.name} · RAM-Klasse ${c.memoryClassMb} MB · AVC ${if (c.supportsAvc) "ja" else "nein"} · VP9 ${if (c.supportsVp9) "ja" else "nein"}"
        }
        refresh()
        panel.addView(status)
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(PerformancePreset.MINI to "Mini", PerformancePreset.MEDIUM to "Medium", PerformancePreset.MAX to "Max", PerformancePreset.CUSTOM to "Custom").forEach { (preset, label) ->
            val button = TextView(this).apply {
                text = label; gravity = Gravity.CENTER; setTextColor(0xFFF4F7FA.toInt()); background = focusTileBackground(); isFocusable = true
                setOnFocusChangeListener { view, focused -> applyGlassFocus(view, focused) }
                setOnClickListener {
                    currentPreset = preset
                    profilePrefs.edit().putString("preset", preset.name).apply()
                    applyWallpaperProfile(); refresh()
                    Toast.makeText(this@MainActivity, "Profil $label aktiviert", Toast.LENGTH_SHORT).show()
                }
            }
            row.addView(button, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(5) })
        }
        panel.addView(row)
        panel.addView(TextView(this).apply { text = "Custom-Einstellungen"; textSize = 15f; setTextColor(0xFFE8EDF3.toInt()); setPadding(0, dp(12), 0, dp(6)) })
        val opacityLabel = TextView(this).apply { setTextColor(0xFFB7C4D0.toInt()); textSize = 12f }
        val opacity = android.widget.SeekBar(this).apply {
            max = 100
            isFocusable = true
            isFocusableInTouchMode = true
            progress = customProfile().glassOpacity
            setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: android.widget.SeekBar?, value: Int, fromUser: Boolean) {
                    opacityLabel.text = "Glas-Deckkraft: $value Prozent"
                    if (fromUser) {
                        profilePrefs.edit()
                            .putInt("custom_glass_opacity", value)
                            .putString("preset", PerformancePreset.CUSTOM.name)
                            .apply()
                        currentPreset = PerformancePreset.CUSTOM
                        refreshGlassSurfaces()
                    }
                }
                override fun onStartTrackingTouch(seekBar: android.widget.SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: android.widget.SeekBar?) { applyWallpaperProfile() }
            })
        }
        opacityLabel.text = "Glas-Deckkraft: ${opacity.progress} Prozent"
        panel.addView(opacityLabel); panel.addView(opacity, LinearLayout.LayoutParams(-1, dp(38)))
        fun addCustomToggle(label: String, key: String, default: Boolean, after: (() -> Unit)? = null) {
            val toggle = android.widget.Switch(this).apply {
                text = label
                setTextColor(0xFFE8EDF3.toInt())
                isChecked = profilePrefs.getBoolean(key, default)
                setOnCheckedChangeListener { _, checked ->
                    profilePrefs.edit().putBoolean(key, checked).putString("preset", PerformancePreset.CUSTOM.name).apply()
                    currentPreset = PerformancePreset.CUSTOM
                    applyWallpaperProfile()
                    after?.invoke()
                }
            }
            panel.addView(toggle, LinearLayout.LayoutParams(-1, dp(44)))
        }
        addCustomToggle("App-Fokusanimationen", "custom_app_transitions", true)
        addCustomToggle("Kontrollzentrum-Animation", "custom_control_animation", true)
        addCustomToggle("Schatten", "custom_shadows", false)
        addCustomToggle("Animierter Hintergrund", "custom_animated_wallpaper", false)
        val glassStyleButton = TextView(this).apply {
            text = "Glasstil: ${customProfile().glassStyle.name} · Stil wechseln"
            gravity = Gravity.CENTER
            setTextColor(0xFFF4F7FA.toInt())
            background = focusTileBackground()
            isFocusable = true
            setOnFocusChangeListener { view, focused -> applyGlassFocus(view, focused) }
            setOnClickListener {
                val next = when (customProfile().glassStyle) {
                    GlassStyle.CLEAR -> GlassStyle.FROSTED
                    GlassStyle.FROSTED -> GlassStyle.CRYSTAL
                    GlassStyle.CRYSTAL -> GlassStyle.CLEAR
                }
                profilePrefs.edit().putString("custom_glass_style", next.name).putString("preset", PerformancePreset.CUSTOM.name).apply()
                currentPreset = PerformancePreset.CUSTOM
                refreshGlassSurfaces()
                text = "Glasstil: ${next.name} · Stil wechseln"
            }
        }
        panel.addView(glassStyleButton, LinearLayout.LayoutParams(-1, dp(44)).apply { topMargin = dp(5) })
    }

    private val deviceCapabilities by lazy { DeviceCapabilities.detect(this) }

    private fun customProfile(): CustomProfile = CustomProfile(
        glassOpacity = profilePrefs.getInt("custom_glass_opacity", 35).coerceIn(0, 100),
        appTransitions = profilePrefs.getBoolean("custom_app_transitions", true),
        controlCenterAnimation = profilePrefs.getBoolean("custom_control_animation", true),
        animatedWallpaper = profilePrefs.getBoolean("custom_animated_wallpaper", false),
        shadows = profilePrefs.getBoolean("custom_shadows", false),
        glassStyle = runCatching { GlassStyle.valueOf(profilePrefs.getString("custom_glass_style", "FROSTED") ?: "FROSTED") }.getOrDefault(GlassStyle.FROSTED)
    )

    private fun applyWallpaperProfile() {
        val source = profilePrefs.getString("local_video_uri", null) ?: wallpaperLibrary.selectedVideoUrl()
        val allowed = when (currentPreset) {
            PerformancePreset.MINI -> false
            PerformancePreset.MEDIUM -> deviceCapabilities.allowAnimatedWallpaper(PerformancePreset.MEDIUM, source)
            PerformancePreset.MAX -> deviceCapabilities.allowAnimatedWallpaper(PerformancePreset.MAX, source)
            PerformancePreset.CUSTOM -> customProfile().animatedWallpaper && deviceCapabilities.allowAnimatedWallpaper(PerformancePreset.CUSTOM, source)
        }
        wallpaperHero?.setAnimationAllowed(allowed)
    }

    private fun openAnimationPicker() {
        if (currentPreset == PerformancePreset.MINI) { Toast.makeText(this, "Bitte zuerst das Leistungsprofil Medium, Max oder Custom wählen", Toast.LENGTH_LONG).show(); return }
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "video/*"; putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("video/mp4", "video/webm")); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) }
        try { startActivityForResult(intent, animationPickerRequest) } catch (_: Exception) { Toast.makeText(this, "Dateiauswahl ist nicht verfügbar", Toast.LENGTH_LONG).show() }
    }

    @Deprecated("Legacy result callback for Android TV document picker compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == animationPickerRequest && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
            profilePrefs.edit().putString("local_video_uri", uri.toString()).remove("personal_wallpaper_path").apply()
            wallpaperHero?.setAnimatedSource(uri)
            applyWallpaperProfile()
            Toast.makeText(this, "Animierter Hintergrund ausgewählt", Toast.LENGTH_SHORT).show()
        }
    }
    private fun buildControlCenter(): LinearLayout {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(22), dp(22), dp(22))
            background = controlPanelBackground()
            elevation = dp(20).toFloat()
            isFocusable = true
            descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
        }
        addControlTileGrid(panel)
        panel.addView(TextView(this).apply {
            text = "LAUNCHER"
            textSize = 11f
            letterSpacing = 0.14f
            setTextColor(0xFF91A6BA.toInt())
            setPadding(0, dp(20), 0, dp(8))
        })
        addHiddenAppsSection(panel)
        addAppGridSection(panel)
        addSleepTimerSection(panel)
        addSonySleepTimerSection(panel)
        addActiveMediaSection(panel)
        addWallpaperPerformanceSection(panel)
        addControlAction(panel, "Alle Einstellungen", "Systemeinstellungen des Fernsehers öffnen", Settings.ACTION_SETTINGS)
        panel.addView(TextView(this).apply {
            text = "Systemaktionen hängen von den Funktionen des Fernsehers ab."
            textSize = 11f
            setTextColor(0xFF8294A7.toInt())
            setPadding(0, dp(16), 0, 0)
        })
        val close = TextView(this).apply {
            text = "Schließen"
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(0xFFEAF1F8.toInt())
            background = controlSurfaceBackground(true)
            isFocusable = true
            isClickable = true
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setOnFocusChangeListener { view, focused -> applyGlassFocus(view, focused) }
            setOnClickListener { closeControlCenter() }
        }
        panel.addView(close, LinearLayout.LayoutParams(-1, dp(42)).apply { topMargin = dp(18) })
        return panel
    }

    private fun addControlTileGrid(panel: LinearLayout) {
        panel.addView(TextView(this).apply {
            text = "SCHNELLZUGRIFF"
            textSize = 10.5f
            letterSpacing = 0.15f
            setTextColor(0xFF91A6BA.toInt())
            setPadding(0, 0, 0, dp(9))
        })

        val quickActions = listOf(
            Triple("⌁", "WLAN", Settings.ACTION_WIFI_SETTINGS),
            Triple("◉", "Bluetooth", Settings.ACTION_BLUETOOTH_SETTINGS),
            Triple("▣", "Bild", Settings.ACTION_DISPLAY_SETTINGS),
            Triple("▧", "Hintergrund", "launcher.wallpaper"),
            Triple("♫", "Audio", "launcher.audio_output")
        )
        val quickGrid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        quickActions.chunked(2).forEach { actions ->
            val quickRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            actions.forEach { action ->
                val tile = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(5), dp(7), dp(5), dp(6))
                    background = controlSurfaceBackground(false)
                    isFocusable = true
                    isClickable = true
                    contentDescription = when (action.second) {
                        "WLAN" -> "WLAN und Netzwerk"
                        "Bluetooth" -> "Bluetooth-Geräte verbinden"
                        "Bild" -> "Bild- und Anzeigeeinstellungen"
                        "Ton" -> "Sony Quick Settings mit Audioausgabe öffnen"
                        else -> "Hintergrundbilder und Ambient Studio"
                    }
                    setOnClickListener { openSystemSettings(action.third) }
                    setOnFocusChangeListener { view, focused -> applyGlassFocus(view, focused) }
                    addView(TextView(this@MainActivity).apply {
                        text = action.first
                        textSize = 20f
                        gravity = Gravity.CENTER
                        setTextColor(0xFFEAF3FC.toInt())
                    }, LinearLayout.LayoutParams(-1, dp(27)))
                    addView(TextView(this@MainActivity).apply {
                        text = action.second
                        textSize = 10.5f
                        gravity = Gravity.CENTER
                        setTextColor(0xFFB8C7D6.toInt())
                        maxLines = 1
                    }, LinearLayout.LayoutParams(-1, dp(20)))
                }
                quickRow.addView(tile, LinearLayout.LayoutParams(0, dp(58), 1f).apply {
                    if (quickRow.childCount > 0) marginStart = dp(7)
                })
            }
            quickGrid.addView(quickRow, LinearLayout.LayoutParams(-1, dp(62)).apply {
                if (quickGrid.childCount > 0) topMargin = dp(7)
            })
        }
        val quickRows = (quickActions.size + 1) / 2
        panel.addView(quickGrid, LinearLayout.LayoutParams(-1, dp(quickRows * 62 + (quickRows - 1) * 7)))

        panel.addView(TextView(this).apply {
            text = "EINSTELLUNGEN"
            textSize = 10.5f
            letterSpacing = 0.15f
            setTextColor(0xFF91A6BA.toInt())
            setPadding(0, dp(18), 0, dp(8))
        })

        val settings = listOf(
            Triple("Anzeige", "Bildschirm- und Anzeigeeinstellungen", Settings.ACTION_DISPLAY_SETTINGS),
            Triple("Hintergrundbild", "Hintergründe und Ambient Studio", "launcher.wallpaper"),
        )
        settings.forEach { entry ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), 0, dp(12), 0)
                background = controlSurfaceBackground(false)
                isFocusable = true
                isClickable = true
                contentDescription = entry.first + ". " + entry.second
                setOnFocusChangeListener { view, focused -> applyGlassFocus(view, focused) }
                setOnClickListener {
                    when (entry.third) {
                        "launcher.wallpaper" -> chooseWallpaperSource()
                        "launcher.sleep_cycle" -> cycleSleepTimer()
                        else -> openSystemSettings(entry.third)
                    }
                }
                addView(LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_VERTICAL
                    addView(TextView(this@MainActivity).apply {
                        text = entry.first
                        textSize = 13.5f
                        setTextColor(0xFFF1F5FA.toInt())
                        maxLines = 1
                    })
                    addView(TextView(this@MainActivity).apply {
                        text = if (entry.third == "launcher.sleep_cycle") {
                            sleepQuickDetail = this
                            if (sleepTimer.isRunning()) "Timer läuft" else entry.second
                        } else entry.second
                        textSize = 10.5f
                        setTextColor(0xFF91A4B8.toInt())
                        setPadding(0, dp(3), 0, 0)
                        maxLines = 1
                    })
                }, LinearLayout.LayoutParams(0, -2, 1f))
                addView(TextView(this@MainActivity).apply {
                    text = "›"
                    textSize = 23f
                    gravity = Gravity.CENTER
                    setTextColor(0xFF91A6BA.toInt())
                }, LinearLayout.LayoutParams(dp(20), -1))
            }
            panel.addView(row, LinearLayout.LayoutParams(-1, dp(52)).apply {
                bottomMargin = dp(6)
            })
        }
    }

    private fun cycleSleepTimer() {
        val presets = listOf(15, 30, 45, 60, 90, 120)
        sleepQuickIndex += 1
        if (sleepQuickIndex >= presets.size) {
            sleepTimer.cancel()
            sleepQuickIndex = -1
            profilePrefs.edit().putInt("sleep_quick_index", sleepQuickIndex).apply()
            timerHandler.removeCallbacks(timerTicker)
            renderSleepTimerStatus()
            sleepQuickDetail?.text = "15 Minuten starten"
            Toast.makeText(this, "Sleep-Timer ausgeschaltet", Toast.LENGTH_SHORT).show()
            return
        }
        val minutes = presets[sleepQuickIndex]
        profilePrefs.edit().putInt("sleep_quick_index", sleepQuickIndex).apply()
        if (sleepTimer.start(minutes)) {
            timerHandler.removeCallbacks(timerTicker)
            renderSleepTimerStatus()
            timerHandler.post(timerTicker)
            sleepQuickDetail?.text = "Aktiv · $minutes Minuten"
            Toast.makeText(this, "Sleep-Timer: $minutes Minuten", Toast.LENGTH_SHORT).show()
        } else {
            sleepQuickIndex = -1
            profilePrefs.edit().putInt("sleep_quick_index", sleepQuickIndex).apply()
            Toast.makeText(this, "Sleep-Timer konnte nicht gestartet werden", Toast.LENGTH_SHORT).show()
        }
    }

    private fun addAppGridSection(panel: LinearLayout) {
        panel.addView(TextView(this).apply {
            text = "App-Anordnung"
            textSize = 19f
            setTextColor(0xFFF4F7FA.toInt())
            setPadding(0, dp(14), 0, dp(8))
        })

        val columnsButton = TextView(this).apply {
            textSize = 14f
            gravity = Gravity.CENTER_VERTICAL
            setTextColor(0xFFF4F7FA.toInt())
            background = focusTileBackground()
            setPadding(dp(14), 0, dp(14), 0)
            isFocusable = true
            isClickable = true
            setOnFocusChangeListener { view, focused -> applyGlassFocus(view, focused) }
        }
        val dropdown = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(12), dp(10), dp(12), dp(12))
            background = focusTileBackground()
        }
        val valueLabel = TextView(this).apply {
            textSize = 14f
            setTextColor(0xFFF4F7FA.toInt())
        }
        val slider = SeekBar(this).apply {
            max = 1 // approved layouts: four or five columns
            progress = profilePrefs.getInt("app_columns", 5).coerceIn(4, 5) - 4
            isFocusable = true
            contentDescription = "Apps pro Reihe"
        }
        fun refreshColumns(value: Int) {
            val safeValue = value.coerceIn(4, 5)
            columnsButton.text = "Apps pro Reihe: $safeValue   ▾"
            valueLabel.text = "$safeValue Apps pro Reihe"
        }
        refreshColumns(slider.progress + 4)
        slider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val columns = progress + 4
                refreshColumns(columns)
                if (fromUser) {
                    profilePrefs.edit().putInt("app_columns", columns).putInt("app_page", 0).apply()
                }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                // Rebuild only after the user releases the slider. The new
                // home view replaces the entire control center hierarchy.
                controlCenterOpen = false
                controlCenterReturnFocus = null
                renderHome()
            }
        })
        dropdown.addView(valueLabel, LinearLayout.LayoutParams(-1, dp(30)))
        dropdown.addView(slider, LinearLayout.LayoutParams(-1, dp(48)))
        columnsButton.setOnClickListener {
            val show = dropdown.visibility != View.VISIBLE
            dropdown.visibility = if (show) View.VISIBLE else View.GONE
            columnsButton.text = "Apps pro Reihe: ${profilePrefs.getInt("app_columns", 5).coerceIn(4, 5)}   ${if (show) "▴" else "▾"}"
            if (show) slider.requestFocus()
        }
        panel.addView(columnsButton, LinearLayout.LayoutParams(-1, dp(48)).apply { bottomMargin = dp(6) })
        panel.addView(dropdown, LinearLayout.LayoutParams(-1, dp(94)).apply { bottomMargin = dp(6) })
        panel.addView(TextView(this).apply {
            text = "Die Kacheln passen ihre Größe automatisch an. Alle Reihen nutzen dieselbe Breite; die Anzahl der Reihen ergibt sich aus deinen installierten Apps."
            textSize = 11f
            setTextColor(0xFF91A4B8.toInt())
            setPadding(0, dp(2), 0, dp(6))
        })
    }

    private fun addSleepTimerSection(panel: LinearLayout) {
        panel.addView(TextView(this).apply {
            text = "Sleep-Timer"
            textSize = 19f
            setTextColor(0xFFF4F7FA.toInt())
            setPadding(0, dp(14), 0, dp(8))
        })
        sleepStatus = TextView(this).apply {
            textSize = 13f
            setTextColor(0xFFE0E8F0.toInt())
            setPadding(0, 0, 0, dp(10))
            isFocusable = false
        }
        panel.addView(sleepStatus)
        val presets = listOf(1, 2, 15, 30, 45, 60, 90, 120, 150, 180, 210, 220)
        val selector = TextView(this).apply {
            text = "Zeit auswählen  ›"
            textSize = 15f
            gravity = Gravity.CENTER_VERTICAL
            setTextColor(0xFFF4F7FA.toInt())
            background = focusTileBackground()
            setPadding(dp(16), dp(12), dp(16), dp(12))
            isFocusable = true
            isClickable = true
            setOnFocusChangeListener { view, focused -> applyGlassFocus(view, focused) }
            setOnClickListener {
                val labels = presets.map { if (it < 15) "$it Minute · Test" else "$it Minuten" }.toTypedArray()
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Sleep-Timer einstellen")
                    .setSingleChoiceItems(labels, -1) { dialog, which ->
                        val minutes = presets[which]
                        sleepQuickIndex = presets.indexOf(minutes)
                        profilePrefs.edit().putInt("sleep_quick_index", sleepQuickIndex).apply()
                        if (sleepTimer.start(minutes)) {
                            timerHandler.removeCallbacks(timerTicker)
                            renderSleepTimerStatus()
                            timerHandler.post(timerTicker)
                        } else {
                            Toast.makeText(this@MainActivity, "Timer konnte nicht gestartet werden", Toast.LENGTH_SHORT).show()
                        }
                        dialog.dismiss()
                    }
                    .setNegativeButton("Abbrechen", null)
                    .show()
            }
        }
        panel.addView(selector, LinearLayout.LayoutParams(-1, dp(54)).apply { bottomMargin = dp(8) })
        val cancel = TextView(this).apply {
            text = "Timer abbrechen"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(0xFFF4F7FA.toInt())
            background = focusTileBackground()
            isFocusable = true
            isClickable = true
            setOnFocusChangeListener { view, focused -> applyGlassFocus(view, focused) }
            setOnClickListener {
                sleepTimer.cancel()
                timerHandler.removeCallbacks(timerTicker)
                renderSleepTimerStatus()
            }
        }
        panel.addView(cancel, LinearLayout.LayoutParams(-1, dp(46)))
        renderSleepTimerStatus()
        if (sleepTimer.isRunning()) timerHandler.post(timerTicker)
    }

    private fun renderSleepTimerStatus() {
        val status = sleepStatus ?: return
        val remaining = sleepTimer.remainingMillis()
        if (remaining > 0L) {
            val totalSeconds = (remaining + 999L) / 1000L
            val hours = totalSeconds / 3600L
            val minutes = (totalSeconds % 3600L) / 60L
            val seconds = totalSeconds % 60L
            status.text = if (hours > 0L) {
                "Aktiv: %d:%02d:%02d verbleibend".format(hours, minutes, seconds)
            } else {
                "Aktiv: %02d:%02d verbleibend".format(minutes, seconds)
            }
        } else if (sleepTimer.hasExpired()) {
            status.text = "Timer abgelaufen. Standby ist auf diesem Gerät noch nicht angebunden."
        } else {
            status.text = "Aus · Timer bis 220 Minuten, kurze Testzeiten inklusive"
        }
    }


    private fun addActiveMediaSection(panel: LinearLayout) {
        panel.addView(TextView(this).apply {
            text = "Mediensteuerung"
            textSize = 19f
            setTextColor(0xFFF4F7FA.toInt())
            setPadding(0, dp(18), 0, dp(8))
        })
        mediaSessionTitle = TextView(this).apply {
            textSize = 14f
            setTextColor(0xFFEAF1F8.toInt())
            setPadding(0, 0, 0, dp(4))
            text = "Kein aktiver Mediaplayer erkannt."
        }
        panel.addView(mediaSessionTitle)
        mediaSessionStatus = TextView(this).apply {
            textSize = 11f
            setTextColor(0xFF9EADBD.toInt())
            setPadding(0, 0, 0, dp(8))
        }
        panel.addView(mediaSessionStatus)
        val access = TextView(this).apply {
            text = if (hasMediaNotificationAccess()) "Systemzugriff verwalten" else "Benachrichtigungszugriff erlauben"
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(0xFFF4F7FA.toInt())
            background = focusTileBackground()
            isFocusable = true
            isClickable = true
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setOnFocusChangeListener { view, focused -> applyGlassFocus(view, focused) }
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }
        panel.addView(access, LinearLayout.LayoutParams(-1, dp(46)))
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        fun createMediaButton(label: String, action: () -> Unit): TextView =
            TextView(this).apply {
                text = label
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(0xFFF4F7FA.toInt())
                background = focusTileBackground()
                isFocusable = false
                isClickable = true
                isEnabled = false
                alpha = 0.35f
                setOnFocusChangeListener { view, focused -> applyGlassFocus(view, focused) }
                setOnClickListener {
                    if (isEnabled) {
                        action()
                        refreshActiveMediaSession()
                    }
                }
            }
        mediaPreviousButton = createMediaButton("⏮") {
            activeMediaController?.transportControls?.skipToPrevious()
        }
        mediaToggleButton = createMediaButton("▶ / ⏸") { toggleActiveMediaPlayback() }
        mediaNextButton = createMediaButton("⏭") {
            activeMediaController?.transportControls?.skipToNext()
        }
        listOf(mediaPreviousButton, mediaToggleButton, mediaNextButton).forEach { button ->
            controls.addView(button, LinearLayout.LayoutParams(0, dp(44), 1f).apply {
                marginStart = dp(3)
                marginEnd = dp(3)
            })
        }
        panel.addView(controls, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(6) })
        refreshActiveMediaSession()
    }

    private fun hasMediaNotificationAccess(): Boolean {
        val component = ComponentName(this, MediaSessionAccessService::class.java).flattenToString()
        val enabled = Secure.getString(contentResolver, "enabled_notification_listeners").orEmpty()
        return enabled.split(":").any { it.equals(component, ignoreCase = true) }
    }

    private fun refreshActiveMediaSession() {
        val access = hasMediaNotificationAccess()
        mediaSessionStatus?.text = if (access) {
            "Systemzugriff freigegeben. Es werden aktive Mediensitzungen abgefragt."
        } else {
            "Optionaler Android-Zugriff nötig, um aktive Mediensitzungen zu erkennen. Ohne Freigabe bleibt die Steuerung deaktiviert."
        }
        val controller = if (access) runCatching {
            getSystemService(MediaSessionManager::class.java)
                ?.getActiveSessions(ComponentName(this, MediaSessionAccessService::class.java))
                ?.firstOrNull { session ->
                    val state = session.playbackState?.state
                    state == android.media.session.PlaybackState.STATE_PLAYING ||
                        state == android.media.session.PlaybackState.STATE_PAUSED ||
                        state == android.media.session.PlaybackState.STATE_BUFFERING
                }
        }.getOrNull() else null
        activeMediaController = controller
        val metadata = controller?.metadata
        val title = metadata?.getString(android.media.MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata?.getString(android.media.MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        val artist = metadata?.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(android.media.MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
        mediaSessionTitle?.text = when {
            !access -> "Medienerkennung nicht freigegeben."
            controller == null -> "Kein aktiver Mediaplayer erkannt."
            !title.isNullOrBlank() -> listOfNotNull(title, artist?.takeIf { it.isNotBlank() }).joinToString(" · ")
            else -> controller.packageName
        }
        val actions = controller?.playbackState?.actions ?: 0L
        fun setAvailable(button: TextView?, supported: Boolean) {
            button?.apply {
                visibility = if (supported) View.VISIBLE else View.GONE
                isEnabled = supported
                isFocusable = supported
                alpha = if (supported) 1f else 0.35f
            }
        }
        setAvailable(mediaPreviousButton,
            actions and android.media.session.PlaybackState.ACTION_SKIP_TO_PREVIOUS != 0L)
        setAvailable(mediaNextButton,
            actions and android.media.session.PlaybackState.ACTION_SKIP_TO_NEXT != 0L)
        setAvailable(mediaToggleButton,
            actions and (android.media.session.PlaybackState.ACTION_PLAY or
                android.media.session.PlaybackState.ACTION_PAUSE or
                android.media.session.PlaybackState.ACTION_PLAY_PAUSE) != 0L)
    }

    private fun toggleActiveMediaPlayback() {
        val controller = activeMediaController ?: return
        val state = controller.playbackState?.state
        val actions = controller.playbackState?.actions ?: 0L
        when {
            state == android.media.session.PlaybackState.STATE_PLAYING &&
                actions and android.media.session.PlaybackState.ACTION_PAUSE != 0L ->
                controller.transportControls.pause()
            state != android.media.session.PlaybackState.STATE_PLAYING &&
                actions and android.media.session.PlaybackState.ACTION_PLAY != 0L ->
                controller.transportControls.play()
            actions and android.media.session.PlaybackState.ACTION_PLAY_PAUSE != 0L ->
                controller.transportControls.play()
            else -> Toast.makeText(this, "Diese App bietet keine passende Wiedergabeaktion an.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun addSonySleepTimerSection(panel: LinearLayout) {
        panel.addView(TextView(this).apply {
            text = "Sony TV · Sleep-Timer"
            textSize = 19f
            setTextColor(0xFFF4F7FA.toInt())
            setPadding(0, dp(18), 0, dp(8))
        })
        val status = TextView(this).apply {
            textSize = 12f
            setTextColor(0xFFB7C4D0.toInt())
            text = if (sonyPrefs.getString("ip", null).isNullOrBlank()) {
                "Noch nicht mit dem Sony-Fernseher verbunden."
            } else {
                "Gespeicherte Sony-Verbindung: ${sonyPrefs.getString("ip", "")}"
            }
            setPadding(0, 0, 0, dp(8))
        }
        panel.addView(status)
        val configure = TextView(this).apply {
            text = "Sony-Verbindung einrichten / prüfen"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(0xFFF4F7FA.toInt())
            background = focusTileBackground()
            isFocusable = true
            isClickable = true
            setOnFocusChangeListener { view, focused -> applyGlassFocus(view, focused) }
            setOnClickListener { showSonyConnectionDialog(status) }
        }
        panel.addView(configure, LinearLayout.LayoutParams(-1, dp(48)))
    }

    private fun openSonyAudioOutput() {
        val ip = sonyPrefs.getString("ip", "").orEmpty()
        val psk = sonyPrefs.getString("psk", "").orEmpty()
        if (ip.isBlank() || psk.isBlank()) {
            Toast.makeText(this, "Bitte zuerst die Sony-Verbindung im Kontrollzentrum einrichten.", Toast.LENGTH_LONG).show()
            return
        }
        Toast.makeText(this, "Sony-Audio-Menü wird geöffnet …", Toast.LENGTH_SHORT).show()
        Thread {
            try {
                val client = SonyBraviaClient(ip, psk)
                val code = sonyPrefs.getString("action_menu_code", null)?.takeIf { it.isNotBlank() }
                    ?: client.getRemoteControllerInfo().actionMenuCode?.also {
                        sonyPrefs.edit().putString("action_menu_code", it).apply()
                    }
                    ?: throw IllegalStateException("Der Fernseher meldet keinen ActionMenu-/QuickSettings-Befehl.")
                client.sendIrcc(code)
                runOnUiThread {
                    closeControlCenter()
                    Toast.makeText(this, "Sony Quick Settings geöffnet. Dort Audioausgabe bzw. Lautsprecher auswählen.", Toast.LENGTH_LONG).show()
                }
            } catch (error: Exception) {
                runOnUiThread {
                    val detail = error.localizedMessage ?: "Sony-Befehl nicht verfügbar"
                    Toast.makeText(this, "Audio-Menü konnte nicht geöffnet werden: $detail", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun showSonyConnectionDialog(status: TextView) {
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        val ipInput = android.widget.EditText(this).apply {
            hint = "IP-Adresse des Sony-Fernsehers"
            isSingleLine = true
            inputType = android.text.InputType.TYPE_CLASS_TEXT
            setText(sonyPrefs.getString("ip", ""))
        }
        val keyInput = android.widget.EditText(this).apply {
            hint = "Pre-Shared Key"
            isSingleLine = true
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(sonyPrefs.getString("psk", ""))
        }
        form.addView(ipInput)
        form.addView(keyInput)
        form.addView(TextView(this).apply {
            text = "Am TV zuerst Einstellungen → Netzwerk → Heimnetzwerk einrichten → IP-Steuerung öffnen. Authentifizierung auf „Normal und Pre-Shared Key“ stellen und dort einen Schlüssel festlegen. Anschließend IP-Adresse und denselben Schlüssel hier eintragen. Beide Geräte müssen im selben vertrauenswürdigen Heimnetz sein."
            textSize = 11f
            setTextColor(0xFF9EADBD.toInt())
            setPadding(0, dp(8), 0, 0)
        })
        val dialog = AlertDialog.Builder(this)
            .setTitle("Sony BRAVIA verbinden")
            .setView(form)
            .setNegativeButton("Abbrechen", null)
            .setPositiveButton("Verbindung prüfen", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val ip = ipInput.text.toString().trim()
                val psk = keyInput.text.toString()
                if (ip.isBlank() || psk.isBlank()) {
                    Toast.makeText(this, "Bitte IP-Adresse und Pre-Shared Key eingeben.", Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                status.text = "Sony-Verbindung wird geprüft …"
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = false
                Thread {
                    try {
                        val info = SonyBraviaClient(ip, psk).getRemoteControllerInfo()
                        sonyPrefs.edit()
                            .putString("ip", ip)
                            .putString("psk", psk)
                            .putBoolean("sleep_timer_supported", info.sleepTimerCode != null)
                            .putBoolean("sleep_timer_matches_power_off", info.sleepTimerCode != null && info.sleepTimerCode == info.powerOffCode)
                            .putString("sleep_timer_code", info.sleepTimerCode)
                            .putString("action_menu_code", info.actionMenuCode)
                            .apply()
                        runOnUiThread {
                            val modelLabel = listOfNotNull(info.modelName, info.model).distinct().joinToString(" · ")
                                .ifBlank { "Sony BRAVIA" }
                            status.text = when {
                                info.sleepTimerCode == null ->
                                    "$modelLabel verbunden, aber Sony meldet keinen Sleep-Timer-Befehl. Ein alternativer Weg wird geprüft."
                                info.sleepTimerCode == info.powerOffCode ->
                                    "$modelLabel verbunden. Sony meldet SleepTimer, aber derselbe Code ist auch PowerOff/Sleep. Er wird nicht blind gesendet, damit der Fernseher nicht sofort ausgeht."
                                else ->
                                    "$modelLabel verbunden. Sony meldet einen eigenen Sleep-Timer-Befehl. Menüverhalten noch nicht bestätigt."
                            }
                            Toast.makeText(this, "Sony-Verbindung erfolgreich geprüft.", Toast.LENGTH_LONG).show()
                            dialog.dismiss()
                        }
                    } catch (error: Exception) {
                        runOnUiThread {
                            status.text = "Verbindung fehlgeschlagen: ${error.localizedMessage ?: "Unbekannter Fehler"}"
                            dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = true
                        }
                    }
                }.start()
            }
        }
        dialog.show()
    }

    private fun addControlAction(panel: LinearLayout, title: String, detail: String, action: String) {
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(10), dp(16), dp(10))
            background = focusTileBackground()
            isFocusable = true
            isClickable = true
            setOnClickListener { openSystemSettings(action) }
            setOnFocusChangeListener { view, focused ->
                applyGlassFocus(view, focused)
                view.alpha = if (focused) 1f else 0.9f
                view.scaleX = if (focused) 1.025f else 1f
                view.scaleY = if (focused) 1.025f else 1f
            }
        }
        item.addView(TextView(this).apply {
            text = title
            textSize = 17f
            setTextColor(0xFFF4F7FA.toInt())
        })
        item.addView(TextView(this).apply {
            text = detail
            textSize = 11f
            setTextColor(0xFF9EACBA.toInt())
            setPadding(0, dp(3), 0, 0)
        })
        panel.addView(item, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(66)).apply {
            bottomMargin = dp(9)
        })
    }

    private fun openSystemSettings(action: String) {
        if (action == "launcher.audio_output") {
            openSonyAudioOutput()
            return
        }
        if (action == "launcher.wallpaper") {
            chooseWallpaperSource()
            closeControlCenter()
            return
        }
        try {
            startActivity(Intent(action))
            closeControlCenter()
        } catch (_: Exception) {
            Toast.makeText(this, "Diese Einstellung wird vom Gerät nicht angeboten", Toast.LENGTH_LONG).show()
        }
    }

    private fun showAppOptions(app: LauncherApp, allApps: List<LauncherApp>) {
        val options = arrayOf("App ausblenden", "Nach oben verschieben", "Nach unten verschieben", "App deinstallieren")
        AlertDialog.Builder(this)
            .setTitle(app.title)
            .setItems(options) { _, choice ->
                val hidden = profilePrefs.getStringSet("hidden_apps", emptySet()).orEmpty().toMutableSet()
                when (choice) {
                    0 -> {
                        hidden.add(app.packageName)
                        profilePrefs.edit().putStringSet("hidden_apps", hidden).apply()
                        Toast.makeText(this, "${app.title} ausgeblendet", Toast.LENGTH_SHORT).show()
                        renderHome()
                    }
                    1, 2 -> {
                        val order = allApps.map { it.packageName }.toMutableList()
                        val index = order.indexOf(app.packageName)
                        val target = if (choice == 1) index - 1 else index + 1
                        if (index >= 0 && target in order.indices) {
                            val temp = order[index]; order[index] = order[target]; order[target] = temp
                            profilePrefs.edit().putString("app_order", order.joinToString("|")).apply()
                            renderHome()
                        }
                    }
                    3 -> {
                        try {
                            startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}")))
                        } catch (_: Exception) {
                            Toast.makeText(this, "Deinstallation kann nicht geöffnet werden", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            .setNegativeButton("Abbrechen", null)
            .show()
    }

    private fun addHiddenAppsSection(panel: LinearLayout) {
        val hidden = profilePrefs.getStringSet("hidden_apps", emptySet()).orEmpty().toList()
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(TextView(this).apply {
            text = "Ausgeblendete Apps"
            textSize = 18f
            setTextColor(0xFFF4F7FA.toInt())
        }, LinearLayout.LayoutParams(0, dp(48), 1f))
        val manage = TextView(this).apply {
            text = if (hidden.isEmpty()) "Keine" else "Verwalten (${hidden.size})"
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(0xFFF4F7FA.toInt())
            background = focusTileBackground()
            setPadding(dp(12), dp(10), dp(12), dp(10))
            isFocusable = true
            isClickable = true
            setOnFocusChangeListener { view, focused -> applyGlassFocus(view, focused) }
            setOnClickListener {
                if (hidden.isEmpty()) {
                    Toast.makeText(this@MainActivity, "Keine ausgeblendeten Apps", Toast.LENGTH_SHORT).show()
                } else {
                    val pm = packageManager
                    val labels = hidden.map { pkg ->
                        runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
                    }.toTypedArray()
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("Apps wieder einblenden")
                        .setItems(labels) { _, index ->
                            val updated = hidden.toMutableSet().apply { remove(hidden[index]) }
                            profilePrefs.edit().putStringSet("hidden_apps", updated).apply()
                            renderHome()
                            Toast.makeText(this@MainActivity, "${labels[index]} wieder eingeblendet", Toast.LENGTH_SHORT).show()
                        }
                        .setNegativeButton("Schließen", null)
                        .show()
                }
            }
        }
        row.addView(manage)
        panel.addView(row)
    }

    private fun openControlCenter() {
        if (controlCenterOpen) return
        controlCenterReturnFocus = currentFocus
        controlCenterOpen = true
        refreshActiveMediaSession()
        controlScrim.alpha = 0f
        controlScrim.visibility = View.VISIBLE
        controlScroll.visibility = View.VISIBLE
        val animated = effects().controlCenterAnimation
        controlScroll.alpha = if (animated) 0f else 1f
        controlScroll.translationX = if (animated) dp(52).toFloat() else 0f
        if (animated) {
            controlScrim.animate().alpha(1f).setDuration(220L).start()
            controlScroll.animate().alpha(1f).translationX(0f)
                .setDuration(260L).setInterpolator(android.view.animation.DecelerateInterpolator()).start()
        }
        controlScroll.post {
            firstFocusableDescendant(controlPanel)?.requestFocus() ?: controlPanel.requestFocus()
        }
    }

    private fun closeControlCenter() {
        if (!controlCenterOpen) return
        controlCenterOpen = false
        if (effects().controlCenterAnimation) {
            controlScroll.animate().alpha(0f).translationX(dp(44).toFloat())
                .setDuration(170L).withEndAction {
                    controlScroll.visibility = View.GONE
                    controlScroll.alpha = 1f
                    controlScroll.translationX = 0f
                    controlScrim.visibility = View.GONE
                    controlScrim.alpha = 1f
                    restoreControlCenterFocus()
                }.start()
            controlScrim.animate().alpha(0f).setDuration(170L).start()
        } else {
            controlScroll.visibility = View.GONE
            controlScrim.visibility = View.GONE
            restoreControlCenterFocus()
        }
    }

    private fun restoreControlCenterFocus() {
        val target = controlCenterReturnFocus?.takeIf { it.isAttachedToWindow && it.visibility == View.VISIBLE && it.isEnabled }
        controlCenterReturnFocus = null
        target?.requestFocus()
    }

    private fun firstFocusableDescendant(view: View): View? {
        if (view !== controlPanel && view.isFocusable && view.visibility == View.VISIBLE && view.isEnabled) return view
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                val candidate = firstFocusableDescendant(view.getChildAt(index))
                if (candidate != null) return candidate
            }
        }
        return null
    }

    private fun effects(): LauncherEffects = if (currentPreset == PerformancePreset.CUSTOM) customProfile().effects() else LauncherEffects.forPreset(currentPreset)

    private fun animateAppFocus(view: View, focused: Boolean) {
        view.background = appTileBackground(focused)
        val shadowsEnabled = currentPreset != PerformancePreset.CUSTOM || customProfile().shadows
        view.animate().cancel()
        if (!effects().appTransitions) {
            view.alpha = 1f
            view.scaleX = 1f
            view.scaleY = 1f
            view.translationX = 0f
            view.translationY = 0f
            view.translationZ = 0f
            view.elevation = if (focused && shadowsEnabled) dp(8).toFloat() else 0f
            return
        }
        view.animate()
            .alpha(1f)
            .scaleX(if (focused) 1.055f else 1f)
            .scaleY(if (focused) 1.055f else 1f)
            .translationX(0f)
            .translationY(if (focused) -dp(2).toFloat() else 0f)
            .setDuration(if (focused) 200L else 160L)
            .setInterpolator(android.view.animation.DecelerateInterpolator())
            .withLayer()
            .start()
        view.elevation = if (focused && shadowsEnabled) dp(8).toFloat() else 0f
    }

    private fun applyGlassFocus(view: View, focused: Boolean) {
        view.background = controlSurfaceBackground(focused)
        val shadowsEnabled = currentPreset != PerformancePreset.CUSTOM || customProfile().shadows
        view.elevation = if (focused && shadowsEnabled) dp(9).toFloat() else 0f
        // Keep tile geometry stable while navigating with the remote.
        view.scaleX = 1f
        view.scaleY = 1f
    }

    private fun glassStrength(): Int =
        if (currentPreset == PerformancePreset.CUSTOM) customProfile().glassOpacity else effects().glassOpacity

    private fun glassStyle(): GlassStyle =
        if (currentPreset == PerformancePreset.CUSTOM) customProfile().glassStyle else GlassStyle.FROSTED

    private fun controlSurfaceBackground(focused: Boolean): android.graphics.drawable.Drawable {
        val strength = glassStrength()
        val style = glassStyle()
        val baseAlpha = when (style) {
            GlassStyle.CLEAR -> strength * 62 / 100
            GlassStyle.FROSTED -> strength * 112 / 100
            GlassStyle.CRYSTAL -> strength * 82 / 100
        }
        val focusBoost = if (focused) 18 else 0
        val fillAlpha = (baseAlpha + focusBoost).coerceIn(0, 150)
        val strokeAlpha = when (style) {
            GlassStyle.CLEAR -> 70 + strength * 150 / 100
            GlassStyle.FROSTED -> 55 + strength * 175 / 100
            GlassStyle.CRYSTAL -> 95 + strength * 155 / 100
        }.coerceIn(55, 245)
        val first = when (style) {
            GlassStyle.CLEAR -> 0x00FFFFFF
            GlassStyle.FROSTED -> 0xFFEAF4FF.toInt()
            GlassStyle.CRYSTAL -> 0x00FFFFFF
        }
        val second = when (style) {
            GlassStyle.CLEAR -> 0x00DDEBFA
            GlassStyle.FROSTED -> 0x00AFC5D9
            GlassStyle.CRYSTAL -> 0x00C7E7FF
        }
        val colors = intArrayOf(
            (fillAlpha shl 24) or (first and 0x00FFFFFF),
            ((fillAlpha * 3 / 4) shl 24) or (second and 0x00FFFFFF)
        )
        val strokeColor = (strokeAlpha shl 24) or 0x00F2FAFF
        return android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TL_BR, colors
        ).apply {
            cornerRadius = dp(19).toFloat()
            setStroke(dp(1), strokeColor)
        }
    }

    private fun refreshGlassSurfaces() {
        fun refresh(view: View) {
            if (view.isFocusable && view !is android.widget.SeekBar) {
                val focused = view.hasFocus()
                view.background = if (view.tag == "launcher_app_tile") {
                    appTileBackground(focused)
                } else {
                    controlSurfaceBackground(focused)
                }
            }
            if (view is ViewGroup) {
                for (index in 0 until view.childCount) refresh(view.getChildAt(index))
            }
        }
        refresh(window.decorView)
    }

    private fun renderContinueWatching() {
        if (!::continueSection.isInitialized || !hasWatchNextPermission()) return
        continueSection.removeAllViews()
        val items = watchNext.load()
        if (items.isEmpty()) {
            continueSection.visibility = View.GONE
            return
        }
        continueSection.visibility = View.VISIBLE
        continueSection.addView(TextView(this).apply {
            text = "Weiterschauen"
            textSize = 20f
            setTextColor(0xFFE8EDF3.toInt())
            setPadding(0, dp(24), 0, dp(8))
        })

        // Each streaming portal gets its own horizontal filmstrip.
        items.groupBy { it.sourcePackage to it.sourceName }
            .toList()
            .sortedBy { it.first.second.lowercase() }
            .forEach { (portal, portalItems) ->
                continueSection.addView(TextView(this).apply {
                    text = portal.second
                    textSize = 17f
                    setTextColor(0xFFF4F7FA.toInt())
                    setPadding(0, dp(14), 0, dp(9))
                })

                val cards = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                portalItems.sortedByDescending { it.engagementTime }.forEach { item ->
                    val card = FrameLayout(this).apply {
                        background = focusTileBackground()
                        isFocusable = true
                        isClickable = true
                        contentDescription = "${item.title}, ${item.sourceName}, weiterschauen"
                        setOnClickListener { watchNext.open(item) }
                        setOnFocusChangeListener { view, focused -> animateAppFocus(view, focused) }
                        clipToOutline = true
                    }
                    val poster = ImageView(this).apply {
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        // Do not present a streaming-service logo as if it were
                        // the title's poster when Watch Next has no artwork URI.
                        setBackgroundColor(0xFF18212B.toInt())
                        contentDescription = "${item.title} Titelbild"
                    }
                    card.addView(poster, FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
                    ))
                    val details = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.BOTTOM
                        setPadding(dp(12), dp(28), dp(12), dp(10))
                        background = android.graphics.drawable.GradientDrawable(
                            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                            intArrayOf(0x00000000, 0xD9000000.toInt())
                        )
                    }
                    details.addView(TextView(this).apply {
                        text = item.title
                        textSize = 14f
                        maxLines = 2
                        ellipsize = android.text.TextUtils.TruncateAt.END
                        setTextColor(0xFFFFFFFF.toInt())
                    })
                    details.addView(TextView(this).apply {
                        text = item.sourceName
                        textSize = 10.5f
                        maxLines = 1
                        ellipsize = android.text.TextUtils.TruncateAt.END
                        setTextColor(0xFFBFCBD6.toInt())
                        setPadding(0, dp(2), 0, 0)
                    })
                    if (item.duration > 0L) {
                        val progress = (item.playbackPosition.toFloat() / item.duration.toFloat()).coerceIn(0f, 1f)
                        details.addView(android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                            max = 1000
                            this.progress = (progress * 1000).toInt()
                            progressTintList = android.content.res.ColorStateList.valueOf(0xFFFFFFFF.toInt())
                            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(0x66FFFFFF)
                        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(3)).apply {
                            topMargin = dp(7)
                        })
                    }
                    card.addView(details, FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT, dp(70), Gravity.BOTTOM
                    ))
                    item.posterArtUri?.let { loadWatchNextPoster(it, poster) }
                    cards.addView(card, LinearLayout.LayoutParams(dp(190), dp(108)).apply {
                        marginEnd = dp(14)
                    })
                }
                val filmstrip = HorizontalScrollView(this).apply {
                    isHorizontalScrollBarEnabled = false
                    isSmoothScrollingEnabled = true
                    isFocusable = false
                    descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
                    clipToPadding = false
                    setPadding(dp(2), dp(5), dp(26), dp(8))
                    addView(cards)
                }
                continueSection.addView(filmstrip, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(124)
                ))
            }
    }

    private fun loadWatchNextPoster(uri: String, target: ImageView) {
        target.tag = uri
        Thread {
            val bitmap = runCatching {
                val digest = MessageDigest.getInstance("SHA-256")
                    .digest(uri.toByteArray(Charsets.UTF_8))
                    .joinToString("") { "%02x".format(it) }
                val cacheDir = File(cacheDir, "watch-next-posters").apply { mkdirs() }
                val cached = File(cacheDir, "$digest.poster")
                if (!cached.isFile || cached.length() == 0L) {
                    val temporary = File(cacheDir, "$digest.part")
                    try {
                        copyWatchNextPosterToFile(Uri.parse(uri), temporary)
                        if (!temporary.renameTo(cached)) {
                            temporary.copyTo(cached, overwrite = true)
                            temporary.delete()
                        }
                    } finally {
                        if (temporary.exists()) temporary.delete()
                    }
                }
                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(cached.absolutePath, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    cached.delete()
                    return@runCatching null
                }
                var sample = 1
                while (bounds.outWidth / sample > 760 || bounds.outHeight / sample > 440) sample *= 2
                val options = android.graphics.BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                val decoded = android.graphics.BitmapFactory.decodeFile(cached.absolutePath, options)
                cacheDir.listFiles()?.filter { it.isFile && it.name.endsWith(".poster") }
                    ?.sortedBy { it.lastModified() }
                    ?.let { files ->
                        var total = files.sumOf { it.length() }
                        for (file in files) {
                            if (total <= 64L * 1024L * 1024L) break
                            val length = file.length()
                            if (file.delete()) total -= length
                        }
                    }
                decoded
            }.getOrNull()
            if (bitmap != null) runOnUiThread {
                if (target.tag == uri) target.setImageBitmap(bitmap)
                else bitmap.recycle()
            }
        }.start()
    }

    /**
     * Watch Next poster URIs are provider-owned and may be content:// or
     * network URLs. Resolve only explicitly supported schemes, bound network
     * time and bytes, and never let a provider URI write an unbounded cache file.
     */
    private fun copyWatchNextPosterToFile(uri: Uri, destination: File) {
        val scheme = uri.scheme?.lowercase()
        val input = when (scheme) {
            "content", "file", "android.resource" -> contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Poster-Quelle nicht lesbar")
            "https", "http" -> {
                val connection = (java.net.URL(uri.toString()).openConnection() as java.net.HttpURLConnection).apply {
                    connectTimeout = 7000
                    readTimeout = 10000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "RexoriasAndroidTVLauncher/0.7")
                }
                val status = connection.responseCode
                if (status !in 200..299) {
                    connection.disconnect()
                    throw IllegalStateException("Poster-Server antwortet mit HTTP $status")
                }
                if (connection.contentLength.toLong() > MAX_WATCH_NEXT_POSTER_BYTES) {
                    connection.disconnect()
                    throw IllegalStateException("Poster ist größer als erlaubt")
                }
                object : java.io.FilterInputStream(connection.inputStream) {
                    override fun close() {
                        try { super.close() } finally { connection.disconnect() }
                    }
                }
            }
            else -> throw IllegalArgumentException("Nicht unterstütztes Poster-URI-Schema")
        }
        input.use { source ->
            destination.outputStream().buffered().use { output ->
                val buffer = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val count = source.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > MAX_WATCH_NEXT_POSTER_BYTES) {
                        throw IllegalStateException("Poster ist größer als erlaubt")
                    }
                    output.write(buffer, 0, count)
                }
                if (total == 0L) throw IllegalStateException("Poster ist leer")
            }
        }
    }

    private fun requestWatchNextPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 26 && !hasWatchNextPermission()) {
            requestPermissions(arrayOf("android.permission.READ_TV_LISTINGS"), permissionRequest)
        }
    }

    private fun hasWatchNextPermission(): Boolean =
        Build.VERSION.SDK_INT < 26 ||
            checkSelfPermission("android.permission.READ_TV_LISTINGS") == PackageManager.PERMISSION_GRANTED

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == permissionRequest && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            renderContinueWatching()
        }
    }

    private fun appTileBackground(focused: Boolean = false): android.graphics.drawable.Drawable {
        val strength = glassStrength()
        val style = glassStyle()
        val baseAlpha = when (style) {
            GlassStyle.CLEAR -> strength * 30 / 100
            GlassStyle.FROSTED -> strength * 68 / 100
            GlassStyle.CRYSTAL -> strength * 46 / 100
        }
        val fillAlpha = (baseAlpha + if (focused) 12 else 0).coerceIn(0, 105)
        val edgeAlpha = when (style) {
            GlassStyle.CLEAR -> 65 + strength * 125 / 100
            GlassStyle.FROSTED -> 45 + strength * 145 / 100
            GlassStyle.CRYSTAL -> 85 + strength * 150 / 100
        }.coerceIn(45, 235)
        val topColor = when (style) {
            GlassStyle.CLEAR -> 0x00FFFFFF
            GlassStyle.FROSTED -> 0x00EAF4FF
            GlassStyle.CRYSTAL -> 0x00D9F0FF
        }
        val bottomColor = when (style) {
            GlassStyle.CLEAR -> 0x00DDEBFA
            GlassStyle.FROSTED -> 0x002B4358
            GlassStyle.CRYSTAL -> 0x004C7694
        }
        return android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
            intArrayOf(
                (fillAlpha shl 24) or topColor,
                ((fillAlpha * 3 / 4) shl 24) or bottomColor
            )
        ).apply {
            shape = android.graphics.drawable.GradientDrawable.RECTANGLE
            cornerRadius = dp(20).toFloat()
            setStroke(dp(1), (edgeAlpha shl 24) or 0x00DDEEFF)
        }
    }

    private fun controlPanelBackground(): android.graphics.drawable.Drawable {
        val alpha = (150 + glassStrength() * 0.65f).toInt().coerceIn(150, 218)
        val edge = (105 + glassStrength()).coerceIn(105, 235)
        return android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
            intArrayOf(
                (alpha shl 24) or 0x002D3C4D,
                ((alpha - 22) shl 24) or 0x00141E2B
            )
        ).apply {
            cornerRadius = dp(30).toFloat()
            setStroke(dp(1), (edge shl 24) or 0x00D5E7F5)
        }
    }

    private fun focusTileBackground() = android.graphics.drawable.GradientDrawable().apply {
        shape = android.graphics.drawable.GradientDrawable.RECTANGLE
        cornerRadius = dp(22).toFloat()
        setColor(0x332D4052.toInt())
        setStroke(dp(1), 0x227F9AAF)
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private companion object {
        const val MAX_WATCH_NEXT_POSTER_BYTES = 12L * 1024L * 1024L
    }
}
