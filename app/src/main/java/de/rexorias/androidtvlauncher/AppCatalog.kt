package de.rexorias.androidtvlauncher

import android.content.Context
import android.content.Intent
import android.content.pm.ResolveInfo

data class LauncherApp(
    val title: String,
    val packageName: String,
    val activityName: String,
    val icon: android.graphics.drawable.Drawable
)

class AppCatalog(private val context: Context) {
    @Suppress("DEPRECATION")
    fun loadApps(): List<LauncherApp> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return context.packageManager.queryIntentActivities(intent, 0)
            .mapNotNull { info: ResolveInfo ->
                val activity = info.activityInfo ?: return@mapNotNull null
                LauncherApp(
                    title = info.loadLabel(context.packageManager)?.toString().orEmpty(),
                    packageName = activity.packageName,
                    activityName = activity.name,
                    icon = info.loadIcon(context.packageManager)
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.title.lowercase() }
    }

    fun launch(app: LauncherApp): Boolean = try {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            setClassName(app.packageName, app.activityName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }
}
