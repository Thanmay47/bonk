package com.bonk.prompt

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.bonk.BonkApp
import com.bonk.MainActivity
import com.bonk.R
import com.bonk.bonk
import com.bonk.data.Ask
import com.bonk.data.CheckIn
import com.bonk.data.Moment
import com.bonk.data.Prefs
import com.bonk.data.QuestionType
import com.bonk.data.Repo
import com.bonk.data.startOfToday
import com.bonk.widget.Widgets
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.launch

/** Sets the next alarm of each kind. Alarms are inexact, which is fine for prompts meant to be a surprise. */
class Scheduler(private val context: Context, private val prefs: Prefs) {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    fun scheduleAll() {
        schedulePrompt()
        scheduleWake()
    }

    fun nextPrompt(): LocalDateTime? = prefs.now.promptPlan.next(LocalDateTime.now())

    private fun schedulePrompt() = set(AlarmReceiver.ACTION_PROMPT, nextPrompt())

    private fun scheduleWake() {
        val wake = LocalDate.now().atStartOfDay().plusMinutes(prefs.now.wakeMinute.toLong())
        set(AlarmReceiver.ACTION_WAKE, if (wake.isAfter(LocalDateTime.now())) wake else wake.plusDays(1))
    }

    private fun set(action: String, at: LocalDateTime?) {
        val intent = PendingIntent.getBroadcast(
            context, 0, Intent(context, AlarmReceiver::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        if (at == null) alarms.cancel(intent)
        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), intent)
    }
}

/** Every way a check-in starts or gets answered goes through here, so notification and widgets stay in step. */
object CheckIns {
    suspend fun start(app: BonkApp, moment: Moment, sessionId: Long? = null): CheckIn? {
        val checkIn = app.repo.startCheckIn(moment, sessionId = sessionId) ?: return null
        app.notifier.show(app.repo.ask(checkIn.id))
        Widgets.refresh(app)
        return checkIn
    }

    suspend fun answer(app: BonkApp, checkInId: Long, questionId: Long, value: String): Ask? {
        val next = app.repo.answer(checkInId, questionId, value)
        // Only a notification that is already up moves on to the next question.
        app.notifier.show(next, onlyIfShowing = true)
        Widgets.refresh(app)
        return next
    }

    suspend fun dismiss(app: BonkApp, checkInId: Long) {
        app.repo.dismiss(checkInId)
        app.notifier.show(null)
        Widgets.refresh(app)
    }

    suspend fun setAwake(app: BonkApp, awake: Boolean): CheckIn? {
        if (app.prefs.now.awake == awake) return null
        app.prefs.update { it.copy(awake = awake) }
        return start(app, if (awake) Moment.WAKE else Moment.SLEEP)
    }
}

class Notifier(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun createChannel() {
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Check-ins", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Short questions you can answer from the notification"
            },
        )
    }

    fun allowed(): Boolean = manager.areNotificationsEnabled() &&
        (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    fun show(ask: Ask?, onlyIfShowing: Boolean = false) {
        if (ask == null) return manager.cancel(ID)
        if (onlyIfShowing && manager.activeNotifications.none { it.id == ID }) return
        if (!allowed()) return
        val open = PendingIntent.getActivity(
            context, 0, MainActivity.checkInIntent(context, ask.checkIn.id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val quick = if (ask.question.type == QuestionType.SCALE) emptyList() else ask.options.take(3)
        val left = Repo.CHECK_IN_LASTS_MS - (System.currentTimeMillis() - ask.checkIn.at)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_bonk)
            .setContentTitle(ask.question.text)
            .setContentText(ask.about ?: if (quick.isEmpty()) "Tap to answer" else "Question ${ask.index + 1} of ${ask.total}")
            .setContentIntent(open)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setTimeoutAfter(left.coerceAtLeast(1_000))
        quick.forEachIndexed { index, option ->
            notification.addAction(0, option, answerIntent(ask, option, index))
        }
        manager.notify(ID, notification.build())
    }

    private fun answerIntent(ask: Ask, option: String, index: Int): PendingIntent = PendingIntent.getBroadcast(
        context, index + 1,
        Intent(context, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_ANSWER)
            .putExtra(AlarmReceiver.EXTRA_CHECK_IN, ask.checkIn.id)
            .putExtra(AlarmReceiver.EXTRA_QUESTION, ask.question.id)
            .putExtra(AlarmReceiver.EXTRA_VALUE, option),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private companion object {
        const val CHANNEL = "check_ins"
        const val ID = 1
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.bonk
        val result = goAsync()
        app.scope.launch {
            try {
                handle(app, intent)
            } finally {
                result.finish()
            }
        }
    }

    private suspend fun handle(app: BonkApp, intent: Intent) {
        when (intent.action) {
            ACTION_PROMPT -> {
                if (app.prefs.now.awake) CheckIns.start(app, Moment.RANDOM)
                app.scheduler.scheduleAll()
            }
            ACTION_WAKE -> {
                // Starting the day here means a forgotten switch can't silence bonk for good.
                app.prefs.update { it.copy(awake = true) }
                // Someone who switched to awake earlier has already been asked.
                if (app.dao.checkInCount(Moment.WAKE, startOfToday()) == 0) CheckIns.start(app, Moment.WAKE)
                app.scheduler.scheduleAll()
            }
            ACTION_ANSWER -> CheckIns.answer(
                app,
                intent.getLongExtra(EXTRA_CHECK_IN, 0),
                intent.getLongExtra(EXTRA_QUESTION, 0),
                intent.getStringExtra(EXTRA_VALUE) ?: return,
            )
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            -> {
                if (app.prefs.now.setupDone) app.scheduler.scheduleAll()
                Widgets.refresh(app)
            }
        }
    }

    companion object {
        const val ACTION_PROMPT = "com.bonk.PROMPT"
        const val ACTION_WAKE = "com.bonk.WAKE"
        const val ACTION_ANSWER = "com.bonk.ANSWER"
        const val EXTRA_CHECK_IN = "checkIn"
        const val EXTRA_QUESTION = "question"
        const val EXTRA_VALUE = "value"
    }
}
