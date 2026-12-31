package com.bonk

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Path
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.provider.Settings.Secure
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.ContextCompat
import com.bonk.data.Apps
import com.bonk.data.DecisionLog
import com.bonk.data.Moment as AskMoment
import com.bonk.data.Session
import com.bonk.data.partOf
import com.bonk.engine.Decision
import com.bonk.engine.Moment
import com.bonk.engine.Reason
import com.bonk.engine.SessionTracker
import com.bonk.engine.ShortVideoRule
import com.bonk.engine.StepIn
import com.bonk.engine.StepInPolicy
import com.bonk.engine.Trigger
import com.bonk.overlay.AskCard
import com.bonk.overlay.NoticeCard
import com.bonk.overlay.OverlayWindow
import com.bonk.overlay.PauseScreen
import com.bonk.prompt.CheckIns
import com.bonk.web.WebVisit
import com.bonk.widget.Widgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Watches the apps the user picked, asks [StepInPolicy] what to do when they start scrolling fast or open short
 * videos, and does it. Events and overlays run on the main thread. Storage work goes through [work], in order.
 * Searching another app's screen waits for that app to answer, so that happens on [looking] instead.
 */
class BonkAccessibilityService : AccessibilityService() {
    private val app get() = bonk
    private val detector = ScrollDoomDetector()
    private val tracker = SessionTracker()
    private val policy = StepInPolicy()
    private val dim by lazy { TormentOverlay(this) }
    private val overlay by lazy { OverlayWindow(this) }
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val work = Channel<suspend () -> Unit>(Channel.UNLIMITED)
    private val looking = Dispatchers.Default.limitedParallelism(1)
    private val nativeFeed by lazy {
        NativeFeedIntervention(this, main, scope, Dispatchers.Default.limitedParallelism(1))
    }

    private var deciding = false
    private var lastDecisionAt = 0L
    private var pushBackUntil = 0L
    private var lastPushAt = 0L
    private var lastBrowserCheckAt = 0L
    private var lastPlayerCheckAt = 0L
    private var checkingPlayer = false
    private var playerCheckPending = false
    private var windowRevision = 0
    private var lastScrollAt = 0L
    private var playerOpen = false
    private var inWebView = false
    private var backsInARow = 0
    private var lastBackAt = 0L
    private var keyboard: String? = null

    private val timeUp = Runnable { onTimeUp() }
    private val endSession = Runnable { tracker.endIfGone(System.currentTimeMillis())?.let(::onSessionEnded) }
    private val stopDimming = Runnable { dim.hide() }
    private val playerRecheck = Runnable { tracker.current?.app?.let(::checkForShortVideo) }

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = onForeground(null)
    }

    override fun onServiceConnected() {
        ContextCompat.registerReceiver(this, screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED)
        scope.launch { for (job in work) runCatching { job() } }
        scope.launch(Dispatchers.Main) { WebVisit.current.collect(::onWebVisit) }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val packageName = event?.packageName?.toString() ?: return
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                if (isPassing(packageName, event.className?.toString())) {
                    if (packageName != this.packageName) {
                        windowRevision++
                        nativeFeed.clear()
                    }
                    return
                }
                windowRevision++
                nativeFeed.clear()
                val target = resolve(packageName)
                if (target != null && !tracker.inApp && !isInFront(packageName)) return
                onForeground(target)
                checkForShortVideo(packageName, force = true)
                checkNativeFeed(packageName)
            }
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                checkForShortVideo(packageName)
                checkNativeFeed(packageName)
            }
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
                onScrolled(packageName)
                checkForShortVideo(packageName)
                checkNativeFeed(packageName, scrolled = true)
            }
        }
    }

    override fun onInterrupt() = clearScreen()

    override fun onDestroy() {
        runCatching { unregisterReceiver(screenOff) }
        main.removeCallbacksAndMessages(null)
        clearScreen()
        work.close()
        scope.cancel()
        super.onDestroy()
    }

    // Following the user

    /** The notification shade, the keyboard and bonk's own overlays sit on top of an app without leaving it. */
    private fun isPassing(packageName: String, className: String?): Boolean {
        if (packageName == "com.android.systemui" || packageName == "android") return true
        if (packageName == this.packageName) return className != MainActivity::class.java.name
        if (keyboard == null) {
            keyboard = Secure.getString(contentResolver, Secure.DEFAULT_INPUT_METHOD)
                ?.let(ComponentName::unflattenFromString)?.packageName.orEmpty()
        }
        return packageName == keyboard
    }

    /** Apps can send one more event just after you leave them, or from a floating video. Those aren't visits. */
    private fun isInFront(packageName: String): Boolean =
        rootInActiveWindow?.packageName.let { it == null || it == packageName }

    private fun resolve(packageName: String): String? =
        TargetResolver.resolve(packageName, app.prefs.now.watched) { rootInActiveWindow }

    private fun onForeground(target: String?) {
        val now = System.currentTimeMillis()
        when (val change = tracker.onForeground(target, now)) {
            is SessionTracker.Change.Started -> {
                change.ended?.let(::onSessionEnded)
                detector.reset()
                playerOpen = false
                lastDecisionAt = 0
                clearScreen()
                main.removeCallbacks(timeUp)
                watchContent(ShortVideoDetector.covers(change.session.app))
                val session = change.session
                work.trySend { session.id = app.dao.insertSession(Session(app = session.app, startedAt = session.startedAt)) }
            }
            is SessionTracker.Change.Left -> {
                detector.reset()
                playerOpen = false
                clearScreen()
                watchContent(false)
                main.removeCallbacks(endSession)
                main.postDelayed(endSession, GRACE_MS + 500)
            }
            is SessionTracker.Change.Returned -> {
                watchContent(ShortVideoDetector.covers(change.session.app))
                if (change.session.grantedUntil in 1..now) onTimeUp()
            }
            SessionTracker.Change.None -> Unit
        }
    }

    private fun onSessionEnded(session: SessionTracker.Session) {
        val length = session.lastSeenAt - session.startedAt
        work.trySend {
            app.dao.endSession(session.id, session.lastSeenAt)
            val prefs = app.prefs
            if (length >= ASK_AFTER_MS && prefs.now.awake && prefs.now.mayAsk()) {
                if (CheckIns.start(app, AskMoment.AFTER, session.id) != null) {
                    prefs.update { it.copy(lastAskAt = System.currentTimeMillis()) }
                }
            }
            Widgets.refresh(app)
        }
    }

    /** bonk's own web view says when it is in front, so its window events don't need reading. */
    private fun onWebVisit(visit: WebVisit?) {
        val target = visit?.app?.takeIf { it in app.prefs.now.watched }
        if (target == null) {
            if (inWebView) onForeground(null)
            inWebView = false
            return
        }
        inWebView = true
        onForeground(target)
        // The page reports its own address, so there is no screen to search for a player.
        watchContent(false)
        val opened = visit.shortVideo && !playerOpen
        playerOpen = visit.shortVideo
        if (opened) consider(Trigger.SHORT_VIDEO)
    }

    /** Content events are frequent, so bonk only asks for them inside apps that have a short-video player. */
    private fun watchContent(on: Boolean) {
        val info = serviceInfo ?: return
        val content = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        val types = if (on) info.eventTypes or content else info.eventTypes and content.inv()
        if (types != info.eventTypes) serviceInfo = info.apply { eventTypes = types }
    }

    // Noticing

    private fun onScrolled(packageName: String) {
        val now = System.currentTimeMillis()
        if (!tracker.inApp || TargetResolver.isBrowser(packageName) && now - lastBrowserCheckAt > BROWSER_CHECK_MS) {
            lastBrowserCheckAt = now
            // Coming back from the lock screen doesn't always announce a new window, but scrolling gives it away.
            if (!isInFront(packageName)) return
            resolve(packageName)?.let(::onForeground) ?: return onForegroundIfBrowser(packageName)
        }
        if (!tracker.inApp) return
        lastScrollAt = now
        if (now < pushBackUntil) return pushBack(now)
        val fast = detector.recordScroll(now)
        // Each swipe in a short-video player is another video, however slowly they come.
        if (playerOpen || tracker.current?.app == Apps.TIKTOK) consider(Trigger.SHORT_VIDEO)
        else if (fast) consider(Trigger.SCROLLING)
    }

    private fun onForegroundIfBrowser(packageName: String) {
        if (TargetResolver.isBrowser(packageName)) onForeground(null)
    }

    private fun checkNativeFeed(packageName: String, scrolled: Boolean = false) {
        if (!inWebView && tracker.inApp && tracker.current?.app == packageName) {
            nativeFeed.changed(packageName, scrolled)
        }
    }

    private fun checkForShortVideo(packageName: String, force: Boolean = false) {
        if (!ShortVideoDetector.covers(packageName) || tracker.current?.app != packageName || !tracker.inApp || inWebView) return
        val rule = if (packageName == Apps.YOUTUBE) app.prefs.now.shorts else app.prefs.now.reels
        if (rule == ShortVideoRule.ALLOW || !app.prefs.now.stepInOn) return
        if (checkingPlayer) {
            playerCheckPending = true
            return
        }
        val now = System.currentTimeMillis()
        if (!force) {
            val gap = when {
                rule == ShortVideoRule.BLOCK -> BLOCK_PLAYER_CHECK_MS
                !playerOpen && now - lastScrollAt < STILL_MS -> PLAYER_CHECK_SCROLLING_MS
                else -> PLAYER_CHECK_MS
            }
            val delay = lastPlayerCheckAt + gap - now
            if (delay > 0) {
                if (rule == ShortVideoRule.BLOCK) {
                    main.removeCallbacks(playerRecheck)
                    main.postDelayed(playerRecheck, delay)
                }
                return
            }
        }

        main.removeCallbacks(playerRecheck)
        lastPlayerCheckAt = now
        checkingPlayer = true
        playerCheckPending = false
        val revision = windowRevision
        scope.launch(looking) {
            val open = runCatching {
                rootInActiveWindow?.takeIf { it.packageName == packageName }
                    ?.let { ShortVideoDetector.isPlaying(packageName, it, thorough = force) }
            }.getOrNull()
            withContext(Dispatchers.Main) {
                checkingPlayer = false
                if (open != null && revision == windowRevision && tracker.inApp && tracker.current?.app == packageName) {
                    onPlayerChecked(packageName, rule, open)
                }
                if (playerCheckPending) {
                    playerCheckPending = false
                    tracker.current?.app?.let(::checkForShortVideo)
                }
            }
        }
    }

    private fun onPlayerChecked(packageName: String, rule: ShortVideoRule, open: Boolean) {
        val wasOpen = playerOpen
        playerOpen = open
        if (!open) return
        when (rule) {
            ShortVideoRule.BLOCK -> {
                // It's about to close. Scrolling in whatever comes next isn't a short video.
                playerOpen = false
                val now = System.currentTimeMillis()
                val remaining = lastBackAt + BACK_COOLDOWN_MS - now
                if (remaining > 0) {
                    main.removeCallbacks(playerRecheck)
                    main.postDelayed(playerRecheck, remaining)
                } else {
                    goBack(now, packageName)
                }
            }
            else -> if (!wasOpen) consider(Trigger.SHORT_VIDEO)
        }
    }

    private fun goBack(now: Long, packageName: String) {
        backsInARow = if (now - lastBackAt < 5_000) backsInARow + 1 else 1
        lastBackAt = now
        // Back can lead straight into another short, so don't fight it forever.
        performGlobalAction(if (backsInARow <= 3) GLOBAL_ACTION_BACK else GLOBAL_ACTION_HOME)
        if (backsInARow > 1) return
        val name = if (packageName == Apps.YOUTUBE) "Shorts" else "Reels"
        val session = tracker.current ?: return
        work.trySend {
            app.dao.insertDecision(
                DecisionLog(at = now, app = session.app, sessionId = session.id, trigger = Trigger.SHORT_VIDEO, kind = null, risk = 1.0, why = "You block $name.", byRule = true),
            )
        }
    }

    private fun onTimeUp() {
        if (tracker.inApp) consider(Trigger.TIME_UP)
    }

    // Deciding

    private fun consider(trigger: Trigger) {
        val now = System.currentTimeMillis()
        val session = tracker.current ?: return
        val settings = app.prefs.now
        if (!settings.stepInOn || deciding || overlay.isShowing) return
        if (trigger != Trigger.TIME_UP && now - lastDecisionAt < BETWEEN_DECISIONS_MS) return
        deciding = true
        lastDecisionAt = now

        val granted = trigger != Trigger.TIME_UP && now < session.grantedUntil
        val moment = Moment(
            app = session.app,
            appLabel = app.apps.label(session.app),
            part = partOf(now),
            trigger = trigger,
            minutesIn = session.minutesIn(now),
            // Once the time they asked for is spent, "on purpose" no longer covers the session.
            reason = session.reason.takeUnless { session.wasGranted && !granted },
            timeGranted = granted,
            ignored = session.ignored.toSet(),
            mayAsk = settings.mayAsk(now),
            learning = settings.learning(now),
        )
        work.trySend {
            val decision = policy.decide(moment, app.repo.history(), settings.policy)
            val intent = if (decision.kind == StepIn.PAUSE) app.repo.todaysIntent() else null
            withContext(Dispatchers.Main) {
                deciding = false
                // The user may have left while bonk was thinking.
                if (tracker.current === session && tracker.inApp) act(session, moment, decision, intent)
            }
        }
    }

    // Acting

    private fun act(session: SessionTracker.Session, moment: Moment, decision: Decision, intent: String?) {
        val now = System.currentTimeMillis()
        val kind = decision.kind
        log(session, moment, decision, now)
        if (moment.trigger == Trigger.TIME_UP) session.grantedUntil = 0

        when (kind) {
            null -> Unit
            StepIn.PUSH_BACK -> {
                pushBackUntil = now + PUSH_BACK_MS
                dim.show()
                main.removeCallbacks(stopDimming)
                main.postDelayed(stopDimming, PUSH_BACK_MS)
                pushBack(now)
            }
            StepIn.ASK -> {
                app.prefs.update { it.copy(lastAskAt = now) }
                overlay.show(fullScreen = false) {
                    AskCard(
                        app = moment.appLabel,
                        askOnly = moment.learning,
                        onReason = { reason -> onReason(session, reason) },
                        onGrant = { minutes -> onGrant(session, minutes) },
                        onLeave = ::leave,
                        onDismiss = overlay::hide,
                    )
                }
            }
            StepIn.PAUSE -> overlay.show(fullScreen = true) {
                PauseScreen(moment.appLabel, decision.why, intent, onLeave = ::leave, onStay = overlay::hide)
            }
            StepIn.CLOSE -> {
                leave()
                overlay.show(fullScreen = false, outlivesApp = true) {
                    NoticeCard("bonk closed ${moment.appLabel}", decision.why, onDismiss = overlay::hide)
                }
            }
        }
    }

    private fun log(session: SessionTracker.Session, moment: Moment, decision: Decision, now: Long) {
        val kind = decision.kind
        val entry = DecisionLog(
            at = now, app = session.app, sessionId = session.id, trigger = moment.trigger,
            kind = kind, risk = decision.risk, why = decision.why,
        )
        if (kind == null) {
            // Holding off for the same reason over and over is one entry, not twenty.
            if (session.heldFor.add(decision.why)) work.trySend { app.dao.insertDecision(entry) }
            return
        }
        var id = 0L
        work.trySend { id = app.dao.insertDecision(entry) }
        main.postDelayed({
            // Staying after saying "on purpose", or while bonk is only learning, isn't a step-in that failed.
            if (kind == StepIn.ASK && (moment.learning || session.reason == Reason.ON_PURPOSE)) return@postDelayed
            val stayed = tracker.inApp && tracker.current?.app == session.app
            if (stayed) session.ignored += kind
            work.trySend { app.dao.setOutcome(id, left = !stayed) }
        }, OUTCOME_MS)
    }

    private fun onReason(session: SessionTracker.Session, reason: Reason) {
        session.reason = reason
        work.trySend { app.dao.setReason(session.id, reason) }
    }

    private fun onGrant(session: SessionTracker.Session, minutes: Int) {
        overlay.hide()
        session.wasGranted = true
        session.grantedUntil = System.currentTimeMillis() + minutes * 60_000L
        main.removeCallbacks(timeUp)
        main.postDelayed(timeUp, minutes * 60_000L)
    }

    private fun leave() {
        overlay.hide()
        if (playerOpen) {
            // Going straight home would leave the video playing in a floating window.
            performGlobalAction(GLOBAL_ACTION_BACK)
            main.postDelayed({ performGlobalAction(GLOBAL_ACTION_HOME) }, 400)
        } else {
            performGlobalAction(GLOBAL_ACTION_HOME)
        }
    }

    private fun clearScreen() {
        windowRevision++
        main.removeCallbacks(playerRecheck)
        playerCheckPending = false
        nativeFeed.clear()
        pushBackUntil = 0
        main.removeCallbacks(stopDimming)
        dim.hide()
        if (!overlay.outlivesApp) overlay.hide()
    }

    private fun pushBack(now: Long) {
        if (now - lastPushAt < PUSH_EVERY_MS) return
        lastPushAt = now
        scope.launch(looking) {
            val scrolled = runCatching {
                rootInActiveWindow?.let(::mainFeed)?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
            }.getOrNull()
            // The user may have left while bonk was looking.
            if (scrolled != true) withContext(Dispatchers.Main) { if (tracker.inApp && now < pushBackUntil) dragDown() }
        }
    }

    /** The biggest thing on screen that can scroll back, so a row of tabs or filters isn't mistaken for the feed. */
    private fun mainFeed(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val bounds = Rect()
        var best: AccessibilityNodeInfo? = null
        var bestArea = 0
        fun visit(node: AccessibilityNodeInfo) {
            if (node.isScrollable && AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD in node.actionList) {
                node.getBoundsInScreen(bounds)
                val area = bounds.width() * bounds.height()
                if (area > bestArea) {
                    best = node
                    bestArea = area
                }
            }
            for (index in 0 until node.childCount) node.getChild(index)?.let(::visit)
        }
        visit(root)
        return best
    }

    private fun dragDown() {
        val metrics = resources.displayMetrics
        val path = Path().apply {
            moveTo(metrics.widthPixels / 2f, metrics.heightPixels * 0.42f)
            lineTo(metrics.widthPixels / 2f, metrics.heightPixels * 0.62f)
        }
        dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0L, 180L)).build(), null, null)
    }

    private companion object {
        const val GRACE_MS = 30_000L
        const val BROWSER_CHECK_MS = 5_000L
        const val PLAYER_CHECK_MS = 500L
        const val BLOCK_PLAYER_CHECK_MS = 300L
        const val BACK_COOLDOWN_MS = 700L
        const val PLAYER_CHECK_SCROLLING_MS = 1_500L
        const val STILL_MS = 400L
        const val PUSH_EVERY_MS = 1_500L
        const val PUSH_BACK_MS = 20_000L
        const val BETWEEN_DECISIONS_MS = 90_000L

        /** How long after a step-in bonk checks whether it worked. Shorter than the gap between decisions. */
        const val OUTCOME_MS = 85_000L

        /** Sessions shorter than this aren't worth a question. */
        const val ASK_AFTER_MS = 3 * 60_000L
    }
}
