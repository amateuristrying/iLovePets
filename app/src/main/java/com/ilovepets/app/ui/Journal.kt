package com.ilovepets.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ilovepets.app.data.JournalEntry
import com.ilovepets.app.data.JournalKind
import com.ilovepets.app.data.Profile
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.UUID
import kotlinx.coroutines.flow.first

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PetJournal(
    own: Profile,
    state: PetsState,
    model: PetsViewModel,
    onBack: () -> Unit,
    onAdd: (JournalKind) -> Unit,
    onEdit: (JournalEntry) -> Unit,
) {
    val today = localTime(activityClock()).toLocalDate()
    val groups = state.journal.sortedByDescending { it.happenedAt }.groupBy { localTime(it.happenedAt).toLocalDate() }
    val todayCount = groups[today]?.size ?: 0
    LaunchedEffect(Unit) {
        model.state.first { !it.busy }
        model.refreshJournal()
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 560.dp).fillMaxSize().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            item { BackButton(onBack) }
            item {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(SoftYellow).padding(15.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Portrait(own, Modifier.size(63.dp).clip(CircleShape))
                    Column(Modifier.weight(1f)) {
                        Text("${own.title}’s journal", fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(if (todayCount == 1) "1 entry today" else "$todayCount entries today",
                            color = Quiet, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            item {
                Text("Quick log", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    JournalKind.entries.forEach { kind ->
                        FilterChip(
                            selected = false, onClick = { onAdd(kind) },
                            label = { Text(kind.label) },
                            leadingIcon = { Symbol(kind.icon, Blue, Modifier.size(18.dp)) },
                        )
                    }
                }
                ErrorText(state.error)
                if (state.error != null) TextButton(onClick = model::refreshJournal, enabled = !state.busy) { Text("Refresh") }
            }
            if (!state.journalLoaded && state.journal.isEmpty() && state.error == null) {
                item { Box(Modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            } else if (state.journal.isEmpty() && state.error == null) {
                item { EmptyState("A little record of their day", "Log a walk, meal, or favorite moment. Your journal is private.") }
            }
            groups.forEach { (date, entries) ->
                item(key = date.toString()) {
                    val heading = if (date == today) "Today" else DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(date)
                    Text(heading, Modifier.padding(top = 7.dp), color = Quiet, fontWeight = FontWeight.Bold)
                }
                items(entries, key = { it.id }) { entry ->
                    Row(
                        Modifier.animateItem().fillMaxWidth().clip(RoundedCornerShape(19.dp)).background(Color.White)
                            .clickable(onClick = { onEdit(entry) }).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp),
                    ) {
                        Box(Modifier.size(39.dp).background(SoftBlue, CircleShape), contentAlignment = Alignment.Center) {
                            Symbol(entry.kind.icon, Blue, Modifier.size(21.dp))
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(entry.kind.label, fontWeight = FontWeight.SemiBold)
                            if (entry.note.isNotEmpty()) Text(entry.note, color = Quiet, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Text(entry.happenedAt.formattedTime(), color = Quiet, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun JournalEditor(
    original: JournalEntry?,
    initialKind: JournalKind,
    state: PetsState,
    model: PetsViewModel,
    onBack: () -> Unit,
    onFinish: () -> Unit,
) {
    val now = activityClock()
    val id = rememberSaveable(original?.id) { original?.id ?: UUID.randomUUID().toString() }
    var kind by rememberSaveable(id) { mutableStateOf(original?.kind ?: initialKind) }
    var happenedAt by rememberSaveable(id) { mutableLongStateOf(original?.happenedAt ?: System.currentTimeMillis()) }
    var note by rememberSaveable(id) { mutableStateOf(original?.note.orEmpty()) }
    var delete by rememberSaveable(id) { mutableStateOf(false) }
    val entry = JournalEntry(id, kind, happenedAt, note.trim())

    ActivityPage(onBack) {
        ActivityTitle(if (original == null) "Log an activity" else "Edit activity", "Only you can see this journal.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            JournalKind.entries.forEach { option ->
                FilterChip(
                    selected = option == kind, onClick = { kind = option }, enabled = !state.busy,
                    label = { Text(option.label) }, leadingIcon = { Symbol(option.icon, Blue, Modifier.size(18.dp)) },
                )
            }
        }
        ActivityDateTime(happenedAt, future = false, onChange = { happenedAt = it }, enabled = !state.busy)
        OutlinedTextField(
            note, { if (it.length <= 600) note = it }, Modifier.fillMaxWidth(),
            label = { Text(if (kind == JournalKind.NOTE) "Note" else "Note (optional)") },
            minLines = 3, maxLines = 6, enabled = !state.busy, shape = FieldShape,
        )
        if (happenedAt > now + 300_000) ErrorText("Choose a date and time that has passed.")
        ErrorText(state.error)
        PrimaryButton(
            if (state.busy) "Saving…" else "Save activity",
            { model.saveJournalEntry(entry, editing = original != null, onSaved = onFinish) },
            enabled = !state.busy && entry.valid(now),
        )
        if (original != null) TextButton(onClick = { delete = true }, enabled = !state.busy) { Text("Delete entry") }
    }
    if (delete) {
        AlertDialog(
            onDismissRequest = { delete = false },
            title = { Text("Delete this entry?") },
            text = { Text("It will be removed from your journal.") },
            confirmButton = {
                TextButton(onClick = {
                    delete = false
                    model.deleteJournalEntry(id, onFinish)
                }, enabled = !state.busy) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { delete = false }) { Text("Keep entry") } },
        )
    }
}
