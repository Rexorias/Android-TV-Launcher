package de.rexorias.androidtvlauncher

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val catalog by lazy { AppCatalog(this) }
    private val watchNext by lazy { WatchNextRepository(this) }
    private lateinit var continueSection: LinearLayout
    private val permissionRequest = 4102

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.setBackgroundColor(0xFF10151D.toInt())
        renderHome()
        requestWatchNextPermissionIfNeeded()
    }

    override fun onResume() {
        super.onResume()
        if (::continueSection.isInitialized && hasWatchNextPermission()) renderContinueWatching()
    }

    private fun renderHome() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(36), 0, dp(36), dp(24))
            setBackgroundColor(0xFF10151D.toInt())
            isFocusable = true
        }
        root.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(210)
            )
            setBackgroundColor(0xFF263747.toInt())
            contentDescription = "Wallpaper"
        })

        catalog.loadApps().chunked(4).forEach { rowApps ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(12), 0, dp(4))
            }
            rowApps.forEach { app ->
                val tile = ImageView(this).apply {
                    setImageDrawable(app.banner ?: app.icon)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    contentDescription = app.title
                    isFocusable = true
                    background = focusTileBackground()
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                    setOnClickListener {
                        if (!catalog.launch(app)) Toast.makeText(
                            this@MainActivity, "App konnte nicht gestartet werden", Toast.LENGTH_SHORT
                        ).show()
                    }
                    setOnFocusChangeListener { view, focused ->
                        view.alpha = if (focused) 1f else 0.88f
                        view.scaleX = if (focused) 1.06f else 1f
                        view.scaleY = if (focused) 1.06f else 1f
                    }
                }
                row.addView(tile, LinearLayout.LayoutParams(dp(224), dp(126)).apply {
                    marginEnd = dp(12)
                })
            }
            root.addView(row)
        }

        continueSection = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        root.addView(continueSection)
        setContentView(ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(root)
        })
        renderContinueWatching()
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
            textSize = 22f
            setTextColor(0xFFE8EDF3.toInt())
            setPadding(0, dp(24), 0, dp(12))
        })
        val cards = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        items.forEach { item ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = focusTileBackground()
                isFocusable = true
                contentDescription = "${item.title}, ${item.sourceName}"
                setOnClickListener { watchNext.open(item) }
            }
            card.addView(TextView(this).apply {
                text = item.title
                textSize = 16f
                maxLines = 2
                setTextColor(0xFFF4F6F8.toInt())
            })
            card.addView(TextView(this).apply {
                text = item.sourceName
                textSize = 12f
                setTextColor(0xFF9EACBA.toInt())
                setPadding(0, dp(8), 0, 0)
            })
            cards.addView(card, LinearLayout.LayoutParams(dp(220), dp(112)).apply {
                marginEnd = dp(12)
            })
        }
        continueSection.addView(HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(cards)
        })
    }

    private fun requestWatchNextPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 26 && !hasWatchNextPermission()) {
            requestPermissions(arrayOf(Manifest.permission.READ_TV_LISTINGS), permissionRequest)
        }
    }

    private fun hasWatchNextPermission(): Boolean =
        Build.VERSION.SDK_INT < 26 ||
            checkSelfPermission(Manifest.permission.READ_TV_LISTINGS) == PackageManager.PERMISSION_GRANTED

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == permissionRequest && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            renderContinueWatching()
        }
    }

    private fun focusTileBackground() = android.graphics.drawable.GradientDrawable().apply {
        shape = android.graphics.drawable.GradientDrawable.RECTANGLE
        cornerRadius = dp(12).toFloat()
        setColor(0xFF263747.toInt())
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
