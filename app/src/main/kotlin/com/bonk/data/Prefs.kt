package com.bonk.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.bonk.engine.PolicySettings
import com.bonk.engine.PromptPlan
import com.bonk.engine.ShortVideoRule
import com.bonk.engine.StepIn
import com.bonk.engine.Style
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Which colors bonk uses. */
enum class Look(val label: String, val detail: String?) {
    PHONE("Same as phone", null),
    LIGHT("Light", null),
    DARK("Dark", null),
    AMOLED("AMOLED dark", "Pure black, which saves power on OLED screens"),
}

data class Settings(
    val setupDone: Boolean = false,
    val stepInOn: Boolean = true,
    /** Until this time bonk watches and asks, but doesn't get in the way. */
    val learningUntil: Long = 0,
    val style: Style = Style.BALANCED,
    val allowed: Set<StepIn> = StepIn.entries.toSet(),
    val watched: Set<String> = Apps.DEFAULT_WATCHED,
    val reels: ShortVideoRule = ShortVideoRule.DECIDE,
    val shorts: ShortVideoRule = ShortVideoRule.DECIDE,
    val instagramSponsored: Boolean = false,
    val youtubeSponsored: Boolean = false,
    val promptsPerDay: Int = 4,
    val wakeMinute: Int = 8 * 60,
    val sleepMinute: Int = 23 * 60,
    val awake: Boolean = true,
    val lastAskAt: Long = 0,
    val seed: Long = 0,
    val look: Look = Look.PHONE,
) {
    val policy: PolicySettings get() = PolicySettings(style, allowed)
    val promptPlan: PromptPlan get() = PromptPlan(seed, wakeMinute, sleepMinute, promptsPerDay)

    fun learning(now: Long = System.currentTimeMillis()): Boolean = now < learningUntil
    fun mayAsk(now: Long = System.currentTimeMillis()): Boolean = now - lastAskAt > ASK_EVERY_MS

    companion object {
        const val LEARNING_DAYS = 7
        const val ASK_EVERY_MS = 60 * 60_000L
    }
}

class Prefs(private val context: Context) {
    private val store: SharedPreferences = context.getSharedPreferences("bonk", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val settings: StateFlow<Settings> = state
    val now: Settings get() = state.value

    @Synchronized
    fun update(change: (Settings) -> Settings) {
        val next = change(state.value)
        store.edit {
            putBoolean("setupDone", next.setupDone)
            putBoolean("stepInOn", next.stepInOn)
            putLong("learningUntil", next.learningUntil)
            putString("style", next.style.name)
            putStringSet("allowed", next.allowed.map { it.name }.toSet())
            putStringSet("watched", next.watched)
            putString("reels", next.reels.name)
            putString("shorts", next.shorts.name)
            putBoolean("instagramSponsored", next.instagramSponsored)
            putBoolean("youtubeSponsored", next.youtubeSponsored)
            putInt("promptsPerDay", next.promptsPerDay)
            putInt("wakeMinute", next.wakeMinute)
            putInt("sleepMinute", next.sleepMinute)
            putBoolean("awake", next.awake)
            putLong("lastAskAt", next.lastAskAt)
            putString("look", next.look.name)
        }
        state.value = next
    }

    /** Widgets whose picker preview is out for this install. They only change when the app does. */
    var previewsDone: Set<String>
        get() = store.getStringSet("previews$installedAt", null).orEmpty()
        set(value) = store.edit { putStringSet("previews$installedAt", value) }

    private val installedAt by lazy { context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime }

    private fun read(): Settings {
        val base = Settings()
        if (!store.contains("seed")) store.edit { putLong("seed", Random.nextLong()) }
        return Settings(
            setupDone = store.getBoolean("setupDone", base.setupDone),
            stepInOn = store.getBoolean("stepInOn", base.stepInOn),
            learningUntil = store.getLong("learningUntil", base.learningUntil),
            style = enumOr(store.getString("style", null), base.style),
            allowed = store.getStringSet("allowed", null)
                ?.mapNotNull { name -> StepIn.entries.find { it.name == name } }?.toSet() ?: base.allowed,
            watched = store.getStringSet("watched", null)?.toSet() ?: base.watched,
            reels = enumOr(store.getString("reels", null), base.reels),
            shorts = enumOr(store.getString("shorts", null), base.shorts),
            instagramSponsored = store.getBoolean("instagramSponsored", base.instagramSponsored),
            youtubeSponsored = store.getBoolean("youtubeSponsored", base.youtubeSponsored),
            promptsPerDay = store.getInt("promptsPerDay", base.promptsPerDay),
            wakeMinute = store.getInt("wakeMinute", base.wakeMinute),
            sleepMinute = store.getInt("sleepMinute", base.sleepMinute),
            awake = store.getBoolean("awake", base.awake),
            lastAskAt = store.getLong("lastAskAt", base.lastAskAt),
            seed = store.getLong("seed", 0),
            look = enumOr(store.getString("look", null), base.look),
        )
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String?, fallback: T): T =
        enumValues<T>().find { it.name == name } ?: fallback
}
