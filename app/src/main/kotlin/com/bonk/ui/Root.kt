package com.bonk.ui

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bonk.CheckInRequest
import com.bonk.R
import com.bonk.bonk
import com.bonk.data.Moment
import com.bonk.data.Settings
import com.bonk.widget.Widgets
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

private enum class Tab(val label: String, @param:DrawableRes val icon: Int, @param:DrawableRes val selectedIcon: Int) {
    TODAY("Today", R.drawable.ic_home, R.drawable.ic_home_filled),
    INSIGHTS("Insights", R.drawable.ic_bar_chart, R.drawable.ic_bar_chart_filled),
    QUESTIONS("Questions", R.drawable.ic_chat_bubble, R.drawable.ic_chat_bubble_filled),
    SETTINGS("Settings", R.drawable.ic_settings, R.drawable.ic_settings_filled),
}

@Composable
fun BonkRoot(request: MutableStateFlow<CheckInRequest?>) {
    val app = LocalContext.current.bonk
    val scope = rememberCoroutineScope()
    val settings by app.prefs.settings.collectAsStateWithLifecycle()
    val asked by request.collectAsStateWithLifecycle()
    var checkIn by rememberSaveable { mutableLongStateOf(0L) }

    fun startCheckIn(moment: Moment) {
        scope.launch { app.repo.startCheckIn(moment, manual = true)?.let { checkIn = it.id } }
    }

    LaunchedEffect(asked, settings.setupDone) {
        val wanted = asked ?: return@LaunchedEffect
        request.value = null
        if (!settings.setupDone) return@LaunchedEffect
        when (wanted) {
            is CheckInRequest.Existing -> checkIn = wanted.id
            CheckInRequest.New -> startCheckIn(Moment.RANDOM)
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        when {
            !settings.setupDone -> SetupScreen()
            checkIn != 0L -> CheckInScreen(checkIn, onDone = { checkIn = 0 })
            else -> Tabs(settings, onCheckIn = { startCheckIn(Moment.RANDOM) }, onOpen = { checkIn = it })
        }
    }
}

/**
 * Every tab stays built once it has been opened, so going back to it is instant. The ones not opened yet are
 * built one at a time while the user isn't touching the screen.
 */
@Composable
private fun Tabs(settings: Settings, onCheckIn: () -> Unit, onOpen: (Long) -> Unit) {
    val app = LocalContext.current.bonk
    val scope = rememberCoroutineScope()
    val access = rememberAccess()
    val usage = rememberUsage(settings.watched, access.usage)
    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    val built = remember { mutableStateListOf(tab) }
    val touchedAt = remember { longArrayOf(0) }
    val fade = remember { Animatable(1f) }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val settingsList = rememberLazyListState()

    fun open(next: Tab) {
        if (next == tab) return
        scope.launch {
            fade.snapTo(0f)
            if (next !in built) built += next
            tab = next
            fade.animateTo(1f, tween(200))
        }
    }

    LaunchedEffect(Unit) {
        for (next in Tab.entries) {
            do delay(500) while (SystemClock.uptimeMillis() - touchedAt[0] < 1_000)
            if (next !in built) built += next
        }
    }

    BackHandler(enabled = tab != Tab.TODAY) { open(Tab.TODAY) }
    ModalNavigationDrawer(
        drawerState = drawer,
        gesturesEnabled = drawer.isOpen,
        drawerContent = {
            // An empty drawer has no closed position to rest in, so it needs a width from the start.
            if (Tab.SETTINGS !in built) Spacer(Modifier.fillMaxHeight().width(360.dp))
            else SettingsMenu(
                drawer, settings.look,
                onLook = { look ->
                    app.prefs.update { it.copy(look = look) }
                    tellAndroid(app, look)
                    app.scope.launch { Widgets.refresh(app) }
                },
                onJump = { part ->
                    scope.launch { drawer.close() }
                    scope.launch { settingsList.animateScrollToItem(part.ordinal) }
                },
            )
        },
    ) {
        Column(Modifier.fillMaxSize().noteTouches { touchedAt[0] = SystemClock.uptimeMillis() }) {
            Box(Modifier.weight(1f).graphicsLayer { alpha = fade.value }) {
                Tab.entries.filter { it in built }.forEach { item ->
                    key(item) {
                        Box(Modifier.fillMaxSize().placedIf { tab == item }) {
                            when (item) {
                                Tab.TODAY -> TodayScreen(settings, access, usage, onCheckIn, onOpen)
                                Tab.INSIGHTS -> InsightsScreen(usage)
                                Tab.QUESTIONS -> QuestionsScreen()
                                Tab.SETTINGS -> SettingsScreen(settings, access, settingsList, onMenu = { scope.launch { drawer.open() } })
                            }
                        }
                    }
                }
            }
            ShortNavigationBar(containerColor = MaterialTheme.colorScheme.bar) {
                Tab.entries.forEach { item ->
                    ShortNavigationBarItem(
                        selected = tab == item,
                        onClick = { open(item) },
                        icon = { Glyph(if (tab == item) item.selectedIcon else item.icon, null) },
                        label = { Text(item.label) },
                    )
                }
            }
        }
    }
}

/** Keeps content measured and ready, but off the screen and out of reach of touch and screen readers. */
private fun Modifier.placedIf(shown: () -> Boolean) = layout { measurable, constraints ->
    val content = measurable.measure(constraints)
    layout(content.width, content.height) { if (shown()) content.place(0, 0) }
}

private fun Modifier.noteTouches(onTouch: () -> Unit) = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent(PointerEventPass.Initial)
            onTouch()
        }
    }
}
