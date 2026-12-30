package com.bonk.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumExtendedFloatingActionButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bonk.R
import com.bonk.bonk
import com.bonk.data.Moment
import com.bonk.data.Question
import com.bonk.data.QuestionType
import com.bonk.widget.Widgets
import kotlinx.coroutines.launch

@Composable
fun QuestionsScreen() {
    val app = LocalContext.current.bonk
    val questions by remember { app.dao.questions() }.collectAsStateWithLifecycle(emptyList())
    var editing by remember { mutableStateOf<Question?>(null) }

    fun change(block: suspend () -> Unit) {
        app.scope.launch {
            block()
            Widgets.refresh(app)
        }
    }

    BonkScreen(
        title = "Questions",
        floating = {
            MediumExtendedFloatingActionButton(
                onClick = { editing = Question(text = "", type = QuestionType.CHOICE, moment = Moment.RANDOM, position = 100) },
                icon = { Glyph(R.drawable.ic_add, "New question") },
                text = { Text("New question") },
            )
        },
    ) {
        block {
            Section("When you start scrolling", "Asked in the app itself, at most once an hour.") {
                GroupRow(0, 1, title = "What brought you here?", detail = "Built in. bonk uses it to decide when to step in.")
            }
        }
        Moment.entries.forEach { moment ->
            val group = questions.filter { it.moment == moment }
            if (group.isNotEmpty()) block(key = moment.name) {
                Section(moment.label, moment.detail + ".") {
                    group.forEachIndexed { index, question ->
                        GroupRow(
                            index, group.size,
                            onClick = { editing = question },
                            title = question.text,
                            detail = if (question.role == Question.ROLE_WORTH_IT) "${question.type.label}. bonk uses it to decide when to step in." else question.type.label,
                            trailing = { Switch(
                                question.enabled, { on -> change { app.dao.saveQuestion(question.copy(enabled = on)) } },
                                Modifier.semantics { contentDescription = "Ask: ${question.text}" },
                            ) },
                        )
                    }
                }
            }
        }
    }

    editing?.let { question ->
        EditSheet(
            question,
            onSave = { saved -> change { app.dao.saveQuestion(saved) }; editing = null },
            onDelete = { change { app.dao.deleteQuestion(question.id) }; editing = null },
            onDismiss = { editing = null },
        )
    }
}

@Composable
private fun EditSheet(question: Question, onSave: (Question) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var draft by remember { mutableStateOf(question) }
    // bonk reads the answers to these, so only the wording can change.
    val fixed = question.role != null
    val hasOptions = draft.type == QuestionType.CHOICE || draft.type == QuestionType.SEVERAL
    val valid = draft.text.isNotBlank() && (draft.type != QuestionType.CHOICE || draft.optionList.size >= 2)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(if (question.id == 0L) "New question" else "Edit question", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                draft.text, { draft = draft.copy(text = it.replace("\n", " ")) }, Modifier.fillMaxWidth(), label = { Text("Question") },
                shape = MaterialTheme.shapes.large, keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
            )
            if (fixed) {
                Text("bonk uses these answers itself, so only the wording can change.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Picker("Answer", QuestionType.entries, draft.type, { it.label }) { draft = draft.copy(type = it) }
                if (hasOptions) {
                    OutlinedTextField(
                        draft.options, { draft = draft.copy(options = it) }, Modifier.fillMaxWidth(), minLines = 3,
                        label = { Text("Options") },
                        supportingText = { Text(if (draft.type == QuestionType.CHOICE) "One per line, at least two" else "One per line. New answers get added as you use them") },
                        shape = MaterialTheme.shapes.large, keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
                    )
                }
                Picker("When", Moment.entries, draft.moment, { it.label }) { draft = draft.copy(moment = it) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                if (question.id != 0L && !fixed) TextButton(onClick = onDelete, shapes = ButtonDefaults.shapes()) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                Button(onClick = { onSave(draft.copy(text = draft.text.trim())) }, enabled = valid, shapes = ButtonDefaults.shapes()) { Text("Save") }
            }
        }
    }
}

@Composable
private fun <T> Picker(title: String, options: List<T>, selected: T, label: (T) -> String, onPick: (T) -> Unit) = Column {
    Text(title, style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { FilterChip(it == selected, { onPick(it) }, { Text(label(it)) }) }
    }
}
