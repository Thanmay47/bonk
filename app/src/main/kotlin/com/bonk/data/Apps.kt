package com.bonk.data

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InstalledApp(val id: String, val label: String)

class Apps(private val context: Context) {
    private val labels = ConcurrentHashMap<String, String>()

    fun label(app: String): String = labels.getOrPut(app) {
        runCatching {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(app, 0)).toString()
        }.getOrNull() ?: KNOWN[app] ?: app.substringAfterLast('.')
    }

    /** [bitmap] is null when the app has no icon, usually because it isn't installed. */
    class Icon(val bitmap: ImageBitmap?)

    private val icons = ConcurrentHashMap<String, Icon>()

    fun loadedIcon(app: String): Icon? = icons[app]

    /** Decoding an icon can take longer than a frame, so it happens off the main thread and only once. */
    suspend fun icon(app: String): Icon = icons[app] ?: withContext(Dispatchers.IO) {
        val drawable = runCatching { context.packageManager.getApplicationIcon(app) }.getOrNull()
        val bitmap = drawable?.toBitmap(ICON_PX, ICON_PX)?.apply { prepareToDraw() }
        Icon(bitmap?.asImageBitmap()).also { icons[app] = it }
    }

    /** Apps with a launcher icon, plus the usual suspects first. */
    fun launchable(): List<InstalledApp> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return context.packageManager.queryIntentActivities(intent, 0)
            .map { it.activityInfo.packageName }
            .distinct()
            .filter { it != context.packageName }
            .map { InstalledApp(it, label(it)) }
            .sortedWith(compareBy({ it.id !in KNOWN }, { it.label.lowercase() }))
    }

    companion object {
        private const val ICON_PX = 96

        const val TIKTOK = "com.zhiliaoapp.musically"
        const val INSTAGRAM = "com.instagram.android"
        const val YOUTUBE = "com.google.android.youtube"

        val DEFAULT_WATCHED = setOf(TIKTOK, INSTAGRAM, YOUTUBE)

        private val KNOWN = mapOf(
            INSTAGRAM to "Instagram",
            TIKTOK to "TikTok",
            YOUTUBE to "YouTube",
            "com.facebook.katana" to "Facebook",
            "com.twitter.android" to "X",
            "com.reddit.frontpage" to "Reddit",
            "com.snapchat.android" to "Snapchat",
            "com.instagram.barcelona" to "Threads",
            "com.pinterest" to "Pinterest",
            "com.linkedin.android" to "LinkedIn",
        )
    }
}
