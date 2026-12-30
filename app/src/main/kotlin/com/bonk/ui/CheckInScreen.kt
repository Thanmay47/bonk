package com.bonk.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bonk.R
import com.bonk.bonk
import com.bonk.data.Ask
import com.bonk.data.QuestionType
import com.bonk.data.Repo
import com.bonk.prompt.CheckIns
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Asks one question per page. */
@Composable
fun CheckInScreen(checkInId: Long, onDone: () -> Unit) {
    val app = LocalContext.current.bonk
    val scope = rememberCoroutineScope()
    var ask by remember { mutableStateOf<Ask?>(null) }
    var finished by remember { mutableStateOf(false) }

    LaunchedEffect(checkInId) {
        ask = app.repo.ask(checkInId)
        if (ask == null) onDone()
    }
    LaunchedEffect(finished) {
        if (finished) {
            delay(1_100)
            onDone()
        }
    }

    fun answer(current: Ask, value: String) {
        scope.launch {
            ask = CheckIns.answer(app, checkInId, current.question.id, value)
            finished = ask == null
        }
    }

    fun close() {
        app.scope.launch { CheckIns.dismiss(app, checkInId) }
        onDone()
    }
    BackHandler(enabled = !finished, onBack = ::close)

    Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
        if (finished) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                BonkFace(size = 120.dp, awake = app.prefs.now.awake)
                Text("Saved", style = MaterialTheme.typography.headlineMedium)
            }
            return@Box
        }
        val shown = ask ?: return@Box
        Column(Modifier.widthIn(max = 560.dp).fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconButton(onClick = ::close, shapes = IconButtonDefaults.shapes()) { Glyph(R.drawable.ic_close, "Close") }
                LinearWavyProgressIndicator(progress = { (shown.index + 1f) / shown.total }, modifier = Modifier.weight(1f))
            }
            AnimatedContent(shown, Modifier.weight(1f), contentKey = { it.question.id }, label = "question") { page ->
                QuestionPage(page) { answer(page, it) }
            }
        }
    }
}

@Composable
private fun QuestionPage(ask: Ask, onAnswer: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf(setOf<String>()) }
    var added by remember { mutableStateOf(listOf<String>()) }
    val type = ask.question.type

    fun addOwn() {
        val own = text.trim()
        if (own.isEmpty()) return
        if (own !in ask.options) added = (added + own).distinct()
        picked = picked + own
        text = ""
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ask.about?.let { Text(it, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Text(ask.question.text, style = MaterialTheme.typography.displaySmall)
            }
            when (type) {
                QuestionType.CHOICE, QuestionType.YES_NO -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ask.options.forEach { option ->
                        FilledTonalButton(onClick = { onAnswer(option) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
                            Text(option, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                QuestionType.SCALE -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ask.options.forEach { option ->
                        FilledTonalButton(
                            onClick = { onAnswer(option) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f).heightIn(min = 72.dp),
                            contentPadding = ButtonDefaults.ExtraSmallContentPadding,
                        ) { Text(option, style = MaterialTheme.typography.headlineSmall) }
                    }
                }
                QuestionType.SEVERAL -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (ask.options.take(12) + added).distinct().forEach { option ->
                            FilterChip(
                                selected = option in picked,
                                onClick = { picked = if (option in picked) picked - option else picked + option },
                                label = { Text(option, Modifier.padding(vertical = 10.dp), style = MaterialTheme.typography.titleSmall) },
                            )
                        }
                    }
                    OutlinedTextField(
                        text, { text = it }, Modifier.fillMaxWidth(), label = { Text("Add your own") }, singleLine = true,
                        shape = MaterialTheme.shapes.large,
                        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions { addOwn() },
                        trailingIcon = { if (text.isNotBlank()) IconButton(onClick = ::addOwn) { Glyph(R.drawable.ic_add, "Add") } },
                    )
                }
                QuestionType.NUMBER -> OutlinedTextField(
                    text, { new -> if (new.isEmpty() || new.toDoubleOrNull() != null) text = new }, Modifier.fillMaxWidth(), singleLine = true,
                    shape = MaterialTheme.shapes.large, textStyle = MaterialTheme.typography.headlineMedium,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                QuestionType.NOTE -> OutlinedTextField(
                    text, { text = it }, Modifier.fillMaxWidth(), minLines = 3, shape = MaterialTheme.shapes.large,
                    keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            TextButton(onClick = { onAnswer(Repo.SKIPPED) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.heightIn(min = 56.dp)) { Text("Skip") }
            val typed = type == QuestionType.SEVERAL || type == QuestionType.NUMBER || type == QuestionType.NOTE
            if (typed) {
                val own = text.trim()
                val value = if (type == QuestionType.SEVERAL) (picked + own).filter { it.isNotEmpty() }.distinct().joinToString("\n") else own
                Button(onClick = { onAnswer(value) }, enabled = value.isNotEmpty(), shapes = ButtonDefaults.shapes(), modifier = Modifier.heightIn(min = 56.dp)) {
                    Text(if (ask.index == ask.total - 1) "Save" else "Next")
                }
            }
        }
    }
}
