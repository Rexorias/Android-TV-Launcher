package de.rexorias.androidtvlauncher

import android.content.Context
import android.content.Intent
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable

data class LauncherApp(
    val title: String,
    val packageName: String,
    val activityName: String,
    val icon: Drawable,
    val banner: Drawable?
)

class AppCatalog(private val context: Context) {
    @Suppress("DEPRECATION")
    fun loadApps(): List<LauncherApp> {
        val pm = context.packageManager
        val tvIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        val ordinaryIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return (pm.queryIntentActivities(tvIntent, 0) + pm.queryIntentActivities(ordinaryIntent, 0))
            .mapNotNull { info: ResolveInfo ->
                val activity = info.activityInfo ?: return@mapNotNull null
                val banner = try {
                    val bannerId = when {
                        activity.banner != 0 -> activity.banner
                        activity.applicationInfo.banner != 0 -> activity.applicationInfo.banner
                        else -> 0
                    }
                    if (bannerId != 0) pm.getDrawable(activity.packageName, bannerId, activity.applicationInfo) else null
                } catch (_: Exception) {
                    null
                }
                LauncherApp(
                    title = info.loadLabel(pm)?.toString().orEmpty(),
                    packageName = activity.packageName,
                    activityName = activity.name,
                    icon = info.loadIcon(pm),
                    banner = banner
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
