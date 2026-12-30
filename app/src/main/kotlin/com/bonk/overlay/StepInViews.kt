package com.bonk.overlay

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bonk.engine.Reason
import com.bonk.ui.BonkFace
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val GRANT_MINUTES = listOf(5, 10, 20, 40)

/** Bottom card that asks why the app is open, then acts on the answer. */
@Composable
fun AskCard(
    app: String,
    /** While learning, bonk takes the answer and gets out of the way. */
    askOnly: Boolean,
    onReason: (Reason) -> Unit,
    onGrant: (Int) -> Unit,
    onLeave: () -> Unit,
    onDismiss: () -> Unit,
) {
    var reason by remember { mutableStateOf<Reason?>(null) }

    fun choose(choice: Reason) {
        onReason(choice)
        if (askOnly) onDismiss() else reason = choice
    }

    LaunchedEffect(reason) {
        delay(20_000)
        onDismiss()
    }

    Surface(
        modifier = Modifier.padding(12.dp).padding(bottom = 24.dp).fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 6.dp,
    ) {
        AnimatedContent(reason, label = "ask") { answered ->
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    BonkFace(size = 44.dp)
                    Text(
                        when {
                            answered == null -> "What brought you to $app?"
                            answered.unwanted -> "Thanks. Want to stop here?"
                            else -> "How long do you need?"
                        },
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                when {
                    answered == null -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Reason.entries.forEach { option ->
                            FilledTonalButton(onClick = { choose(option) }, shapes = ButtonDefaults.shapes()) { Text(option.label) }
                        }
                    }
                    answered.unwanted -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onLeave, shapes = ButtonDefaults.shapes()) { Text("Close $app") }
                        TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text("Keep going") }
                    }
                    else -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GRANT_MINUTES.forEach { minutes ->
                            FilledTonalButton(onClick = { onGrant(minutes) }, shapes = ButtonDefaults.shapes()) { Text("$minutes min") }
                        }
                    }
                }
            }
        }
    }
}

private const val BREATHS = 2
private const val BREATH_HALF_MS = 3_000

/** Full-screen pause. Leaving is always one tap. Staying takes a couple of breaths. */
@Composable
fun PauseScreen(app: String, why: String, intent: String?, onLeave: () -> Unit, onStay: () -> Unit) {
    val size = remember { Animatable(0.62f) }
    val turn = remember { Animatable(0f) }
    var breathingIn by remember { mutableStateOf(true) }
    var secondsLeft by remember { mutableIntStateOf(BREATHS * 2 * BREATH_HALF_MS / 1000) }

    LaunchedEffect(Unit) {
        launch {
            while (secondsLeft > 0) {
                delay(1_000)
                secondsLeft--
            }
        }
        launch { turn.animateTo(120f, tween(BREATHS * 2 * BREATH_HALF_MS)) }
        repeat(BREATHS) {
            breathingIn = true
            size.animateTo(1f, tween(BREATH_HALF_MS, easing = FastOutSlowInEasing))
            breathingIn = false
            size.animateTo(0.62f, tween(BREATH_HALF_MS, easing = FastOutSlowInEasing))
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp, vertical = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            Box(Modifier.size(260.dp), contentAlignment = Alignment.Center) {
                Box(
                    // Read while drawing, so breathing doesn't rebuild the screen on every frame.
                    Modifier.fillMaxSize().graphicsLayer {
                        scaleX = size.value
                        scaleY = size.value
                        rotationZ = turn.value
                    }
                        .background(MaterialTheme.colorScheme.primaryContainer, MaterialShapes.Cookie12Sided.toShape()),
                )
                Text(
                    when {
                        secondsLeft == 0 -> "Ready?"
                        breathingIn -> "Breathe in"
                        else -> "Breathe out"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Spacer(Modifier.height(24.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Still want $app?", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                Text(why, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                if (intent != null) {
                    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.tertiaryContainer) {
                        Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                            Text("You wanted today to go to", style = MaterialTheme.typography.labelMedium)
                            Text(intent, style = MaterialTheme.typography.titleMedium, maxLines = 3)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            Column(Modifier.widthIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onLeave, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text("Close $app", style = MaterialTheme.typography.titleMedium)
                }
                TextButton(onClick = onStay, enabled = secondsLeft == 0, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text(if (secondsLeft == 0) "Keep going" else "Keep going in $secondsLeft")
                }
            }
        }
    }
}

/** Small card that says what bonk just did, so closing an app never feels like a crash. */
@Composable
fun NoticeCard(title: String, why: String, onDismiss: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(5_000)
        onDismiss()
    }
    Surface(
        onClick = onDismiss,
        modifier = Modifier.padding(12.dp).padding(bottom = 24.dp).fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 6.dp,
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            BonkFace(size = 44.dp)
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(why, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
