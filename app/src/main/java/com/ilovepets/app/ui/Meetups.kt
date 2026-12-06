package com.ilovepets.app.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ilovepets.app.data.DiscoveryMode
import com.ilovepets.app.data.Meetup
import com.ilovepets.app.data.MeetupAction
import com.ilovepets.app.data.MeetupDraft
import com.ilovepets.app.data.MeetupStatus
import com.ilovepets.app.data.Role
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.flow.first

@Composable
internal fun PlansPage(state: PetsState, model: PetsViewModel, onCreate: () -> Unit, onDetails: (Meetup) -> Unit) {
    val now = activityClock()
    LaunchedEffect(Unit) {
        model.state.first { !it.busy }
        model.refreshMeetups()
    }
    val active = state.meetups.filterNot { it.isPast(now) }.sortedBy { it.startsAt }
    val needsReply = active.filter { it.status == MeetupStatus.PROPOSED && !it.proposedByMe }
    val upcoming = active - needsReply.toSet()
    val history = state.meetups.filter { it.isPast(now) }.sortedByDescending { it.startsAt }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text("Your plans", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                TextButton(onClick = model::refreshMeetups, enabled = !state.busy) { Text("Refresh") }
            }
            ErrorText(state.error)
        }
        if (!state.meetupsLoaded && state.meetups.isEmpty() && state.error == null) {
            item { Box(Modifier.fillMaxWidth().padding(42.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        } else {
            if (state.meetups.isEmpty() && state.error == null) {
                item { EmptyState("Make a plan", "Set a time and place for a playdate or a care meetup with one of your matches.") }
            }
            item { PrimaryButton("Propose a meetup", onCreate, enabled = !state.busy, arrow = true) }
            listOf("Needs your reply" to needsReply, "Upcoming" to upcoming, "History" to history)
                .forEach { (heading, plans) ->
                    if (plans.isNotEmpty()) {
                        item(key = heading) {
                            Text(heading, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold, color = Quiet)
                        }
                        items(plans, key = { it.id }) { plan ->
                            MeetupCard(plan, now, Modifier.animateItem()) { onDetails(plan) }
                        }
                    }
                }
        }
    }
}

@Composable
private fun MeetupCard(plan: Meetup, now: Long, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color.White)
            .clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(46.dp).background(SoftBlue, CircleShape), contentAlignment = Alignment.Center) {
            Symbol("calendar", Blue, Modifier.size(24.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(plan.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
            Text("With ${plan.contactName} · ${plan.startsAt.formattedDateTime()}",
                color = Quiet, style = MaterialTheme.typography.bodySmall, maxLines = 2)
            Text(plan.label(now), color = if (plan.isPast(now)) Quiet else Blue,
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
        Symbol("arrow", Blue, Modifier.size(20.dp))
    }
}

@Composable
internal fun MeetupDetails(id: String, state: PetsState, model: PetsViewModel, onBack: () -> Unit, onChat: (String) -> Unit) {
    val now = activityClock()
    val context = LocalContext.current
    var calendarError by rememberSaveable(id) { mutableStateOf(false) }
    var cancel by rememberSaveable(id) { mutableStateOf(false) }
    val plan = state.meetups.firstOrNull { it.id == id }
    LaunchedEffect(id) {
        if (plan == null) {
            model.state.first { !it.busy }
            model.refreshMeetups()
        }
    }
    ActivityPage(onBack) {
        if (plan == null) {
            if (!state.meetupsLoaded && state.error == null) CircularProgressIndicator()
            else EmptyState("Meetup unavailable", "Go back to see your plans.")
            ErrorText(state.error)
            return@ActivityPage
        }
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(25.dp)).background(SoftBlue)
                .padding(19.dp).animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(50.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                Symbol("calendar", Blue, Modifier.size(27.dp))
            }
            ActivityTitle(plan.title, "With ${plan.contactName}")
            Text(plan.startsAt.formattedDateTime(), fontWeight = FontWeight.SemiBold)
            Text(plan.place, color = Quiet)
            Pill(plan.label(now), if (plan.status == MeetupStatus.CONFIRMED && !plan.isPast(now)) SoftYellow else Color.White)
        }
        if (plan.note.isNotBlank()) Text(plan.note, style = MaterialTheme.typography.bodyLarge)
        ErrorText(state.error)
        val actions = plan.actions(now)
        if (MeetupAction.ACCEPT in actions) {
            PrimaryButton("Accept", { model.respondToMeetup(id, MeetupAction.ACCEPT) }, enabled = !state.busy)
        }
        if (MeetupAction.DECLINE in actions) {
            OutlinedButton(onClick = { model.respondToMeetup(id, MeetupAction.DECLINE) }, enabled = !state.busy) {
                Text("Decline")
            }
        }
        if (MeetupAction.CANCEL in actions) {
            OutlinedButton(onClick = { cancel = true }, enabled = !state.busy) { Text("Cancel meetup") }
        }
        if (plan.status == MeetupStatus.CONFIRMED && !plan.isPast(now)) {
            OutlinedButton(onClick = {
                val intent = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
                    .putExtra(CalendarContract.Events.TITLE, plan.title)
                    .putExtra(CalendarContract.Events.EVENT_LOCATION, plan.place)
                    .putExtra(CalendarContract.Events.DESCRIPTION, plan.note)
                    .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, plan.startsAt)
                try {
                    context.startActivity(intent)
                    calendarError = false
                } catch (_: ActivityNotFoundException) {
                    calendarError = true
                }
            }) { Text("Add to calendar") }
        }
        if (calendarError) ErrorText("A calendar app is unavailable on this device.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { onChat(plan.contactId) }) { Text("Open chat") }
            TextButton(onClick = model::refreshMeetups, enabled = !state.busy) { Text("Refresh") }
        }
    }
    if (cancel) {
        AlertDialog(
            onDismissRequest = { cancel = false },
            title = { Text("Cancel this meetup?") },
            text = { Text("The other person will see it marked as canceled.") },
            confirmButton = {
                TextButton(onClick = {
                    cancel = false
                    model.respondToMeetup(id, MeetupAction.CANCEL)
                }, enabled = !state.busy) { Text("Cancel meetup") }
            },
            dismissButton = { TextButton(onClick = { cancel = false }) { Text("Keep meetup") } },
        )
    }
}

@Composable
internal fun MeetupProposal(
    fixedContact: String?,
    role: Role,
    state: PetsState,
    model: PetsViewModel,
    onBack: () -> Unit,
    onSaved: (Meetup) -> Unit,
) {
    val now = activityClock()
    val id = rememberSaveable { UUID.randomUUID().toString() }
    var contactId by rememberSaveable { mutableStateOf(fixedContact.orEmpty()) }
    var title by rememberSaveable { mutableStateOf("") }
    var place by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var startsAt by rememberSaveable {
        mutableLongStateOf(LocalDate.now().plusDays(1).atTime(17, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
    }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val contact = state.connections.firstOrNull { it.profile.id == contactId }?.profile
    val mode = contact?.let { DiscoveryMode.forPair(role, it.role) }
    val draft = MeetupDraft(id, contactId, title.trim(), place.trim(), startsAt, note.trim())
    LaunchedEffect(Unit) {
        model.state.first { !it.busy }
        if (model.state.value.connections.isEmpty()) model.refreshConnections()
    }
    ActivityPage(onBack) {
        ActivityTitle(
            "Propose a meetup",
            when (mode) {
                DiscoveryMode.PLAYMATES -> "Pick a time and place for a playdate."
                DiscoveryMode.CARE -> "Pick a time and place to meet and talk about care."
                null -> "Send an invitation to one of your matches."
            },
        )
        if (fixedContact != null) {
            Pill("With ${contact?.title ?: "your match"}")
        } else if (!state.busy && state.connections.isEmpty() && state.error == null) {
            EmptyState("Match first", "Once you match with someone, you can invite them to meet.")
        } else {
            Box {
                OutlinedButton(onClick = { choosing = true }, enabled = !state.busy && state.connections.isNotEmpty()) {
                    Text(contact?.title ?: "Choose a match")
                }
                DropdownMenu(choosing, onDismissRequest = { choosing = false }) {
                    state.connections.forEach { match ->
                        DropdownMenuItem(
                            text = { Text(match.profile.title) },
                            onClick = { contactId = match.profile.id; choosing = false },
                        )
                    }
                }
            }
        }
        OutlinedTextField(title, { if (it.length <= 60) title = it }, Modifier.fillMaxWidth(),
            label = { Text("Meetup title") },
            placeholder = { Text(if (mode == DiscoveryMode.PLAYMATES) "Saturday playdate" else "Meet at the park") },
            singleLine = true, enabled = !state.busy, shape = FieldShape)
        ActivityDateTime(startsAt, future = true, onChange = { startsAt = it }, enabled = !state.busy)
        OutlinedTextField(place, { if (it.length <= 120) place = it }, Modifier.fillMaxWidth(),
            label = { Text("Meeting place") }, singleLine = true, enabled = !state.busy, shape = FieldShape)
        OutlinedTextField(note, { if (it.length <= 400) note = it }, Modifier.fillMaxWidth(),
            label = { Text("Note (optional)") }, minLines = 2, maxLines = 4, enabled = !state.busy, shape = FieldShape)
        if (startsAt <= now) ErrorText("Choose a future date and time.")
        ErrorText(state.error)
        PrimaryButton("Send invitation", { model.proposeMeetup(draft, onSaved) },
            enabled = !state.busy && draft.valid(now), arrow = true)
    }
}
