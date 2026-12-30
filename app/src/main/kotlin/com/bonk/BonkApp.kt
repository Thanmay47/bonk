package com.bonk

import android.app.Application
import android.content.Context
import com.bonk.data.Apps
import com.bonk.data.BonkDb
import com.bonk.data.Export
import com.bonk.data.Prefs
import com.bonk.data.Repo
import com.bonk.data.UsageReader
import com.bonk.prompt.Notifier
import com.bonk.prompt.Scheduler
import com.bonk.ui.warmFonts
import com.bonk.widget.Widgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Holds the few objects the app, service, widgets and receivers share. */
class BonkApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val prefs by lazy { Prefs(this) }
    val apps by lazy { Apps(this) }
    val dao by lazy { BonkDb.open(this).dao() }
    val repo by lazy { Repo(dao, apps) }
    val usage by lazy { UsageReader(this) }
    val export by lazy { Export(dao, apps) }
    val scheduler by lazy { Scheduler(this, prefs) }
    val notifier by lazy { Notifier(this) }

    override fun onCreate() {
        super.onCreate()
        notifier.createChannel()
        scope.launch { repo.seedQuestions() }
        scope.launch {
            Widgets.publishPreviews(this@BonkApp)
        }
        scope.launch { warmFonts(this@BonkApp) }
        scope.launch { if (prefs.now.setupDone) scheduler.scheduleAll() }
    }
}

val Context.bonk: BonkApp get() = applicationContext as BonkApp
