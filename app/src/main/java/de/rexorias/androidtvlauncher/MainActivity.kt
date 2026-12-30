package de.rexorias.androidtvlauncher

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val catalog by lazy { AppCatalog(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.setBackgroundColor(0xFF10151D.toInt())
        renderHome()
    }

    private fun renderHome() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 0, 36, 24)
            setBackgroundColor(0xFF10151D.toInt())
            isFocusable = true
        }

        // Unlabelled hero area: personal or library wallpaper will be connected here.
        val hero = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(210)
            )
            setBackgroundColor(0xFF263747.toInt())
            contentDescription = "Wallpaper"
        }
        root.addView(hero)

        val apps = catalog.loadApps()
        val rowSize = 5
        apps.chunked(rowSize).forEach { rowApps ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(12), 0, dp(4))
            }
            rowApps.forEach { app ->
                val tile = ImageView(this).apply {
                    setImageDrawable(app.icon)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    contentDescription = app.title
                    isFocusable = true
                    isFocusableInTouchMode = true
                    background = focusTileBackground()
                    setPadding(dp(18), dp(12), dp(18), dp(12))
                    setOnClickListener { catalog.launch(app) }
                    setOnFocusChangeListener { view, focused ->
                        view.alpha = if (focused) 1f else 0.88f
                        view.scaleX = if (focused) 1.06f else 1f
                        view.scaleY = if (focused) 1.06f else 1f
                    }
                }
                val params = LinearLayout.LayoutParams(0, dp(88), 1f).apply {
                    marginEnd = dp(12)
                }
                row.addView(tile, params)
            }
            root.addView(row)
        }

        // The continuation section is intentionally not populated with fake items.
        val continueLabel = TextView(this).apply {
            text = "Weiterschauen"
            textSize = 22f
            setTextColor(0xFFE8EDF3.toInt())
            setPadding(0, dp(24), 0, dp(12))
            visibility = View.GONE
        }
        root.addView(continueLabel)

        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(root)
        }
        setContentView(scroll)
    }

    private fun focusTileBackground() = android.graphics.drawable.GradientDrawable().apply {
        shape = android.graphics.drawable.GradientDrawable.RECTANGLE
        cornerRadius = dp(12).toFloat()
        setColor(0xFF263747.toInt())
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
