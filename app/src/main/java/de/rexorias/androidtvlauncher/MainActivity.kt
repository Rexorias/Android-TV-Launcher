package de.rexorias.androidtvlauncher

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.setBackgroundColor(0xFF10151D.toInt())
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 24, 40, 24)
            gravity = Gravity.TOP
        }
        val hero = TextView(this).apply {
            text = ""
            height = 230
            setBackgroundColor(0xFF263747.toInt())
            contentDescription = "Wallpaper area"
        }
        root.addView(hero)
        setContentView(root)
    }
}
