package com.ilovepets.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.animateContentSize
import com.ilovepets.app.data.MeetupAction
import com.ilovepets.app.data.Meetup
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.ilovepets.app.data.DiscoveryMode
import com.ilovepets.app.data.Message
import com.ilovepets.app.data.Profile
import com.ilovepets.app.data.Role
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

@Composable
internal fun ConnectionsPage(state: PetsState, role: Role, model: PetsViewModel, onChat: (Profile) -> Unit) {
    LaunchedEffect(Unit) {
        model.state.first { !it.busy }
        model.refreshConnections()
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text("Your matches", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                TextButton(onClick = model::refreshConnections, enabled = !state.busy) { Text("Refresh") }
            }
            ErrorText(state.error)
        }
        if (state.connections.isEmpty() && !state.busy && state.error == null) {
            item { EmptyState("No matches yet", "When you both show interest, you can start a conversation here.") }
        }
        items(state.connections, key = { it.profile.id }) { match ->
            val shape = RoundedCornerShape(21.dp)
            Row(
                Modifier.animateItem().fillMaxWidth().clip(shape).background(Color.White)
                    .clickable { onChat(match.profile) }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Portrait(match.profile, Modifier.size(57.dp).clip(CircleShape))
                Column(Modifier.weight(1f)) {
                    Text(match.profile.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(match.lastMessage.ifBlank { "Say hello" }, color = Quiet, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val mode = DiscoveryMode.forPair(role, match.profile.role)
                Pill(mode.label, if (mode == DiscoveryMode.PLAYMATES) SoftYellow else SoftBlue)
                Symbol("arrow", Blue, Modifier.size(20.dp))
            }
        }
    }
}

/** Match reveal: both portraits slide together, a heart pops between them, hearts float up. */
@Composable
internal fun MatchDialog(profile: Profile, own: Profile?, mode: DiscoveryMode, onDismiss: () -> Unit, onChat: () -> Unit) {
    val meet = remember(profile.id) { androidx.compose.animation.core.Animatable(0f) }
    val heart = remember(profile.id) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(profile.id) {
        meet.animateTo(1f, spring(dampingRatio = .62f, stiffness = 260f))
    }
    LaunchedEffect(profile.id) {
        kotlinx.coroutines.delay(260)
        heart.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 380f))
    }
    val float = androidx.compose.animation.core.rememberInfiniteTransition(label = "hearts")
    val rise by float.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(
        androidx.compose.animation.core.tween(2600, easing = androidx.compose.animation.core.LinearEasing)), label = "rise")
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(Cream).padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
                // Floating hearts behind the portraits.
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    for (i in 0 until 6) {
                        val p = (rise + i / 6f) % 1f
                        val x = size.width * (0.12f + 0.76f * ((i * 37) % 100) / 100f)
                        val y = size.height * (1f - p)
                        val s = 10.dp.toPx() + (i % 3) * 4.dp.toPx()
                        val alpha = (kotlin.math.sin(p * Math.PI).toFloat() * 0.55f).coerceAtLeast(0f)
                        translate(x - s / 2, y - s / 2) {
                            drawPath(heartPath(s, s), (if (i % 2 == 0) Blue else Yellow).copy(alpha = alpha))
                        }
                    }
                }
                val offset = (1f - meet.value) * 120f
                Row(horizontalArrangement = Arrangement.spacedBy((-22).dp), verticalAlignment = Alignment.CenterVertically) {
                    val ring = Modifier.size(112.dp).clip(CircleShape).background(Color.White).padding(4.dp).clip(CircleShape)
                    Box(Modifier.graphicsLayer { translationX = -offset; rotationZ = -6f * (1f - meet.value) - 4f }) {
                        if (own != null) Portrait(own, ring) else Box(ring.background(SoftYellow))
                    }
                    Box(Modifier.graphicsLayer { translationX = offset; rotationZ = 6f * (1f - meet.value) + 4f }) {
                        Portrait(profile, ring)
                    }
                }
                Box(
                    Modifier.size(48.dp).graphicsLayer { scaleX = heart.value; scaleY = heart.value }
                        .clip(CircleShape).background(Blue).padding(12.dp),
                ) {
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) { drawPath(heartPath(size.width, size.height), Color.White) }
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                if (mode == DiscoveryMode.PLAYMATES) "It’s a playmate match!" else "It’s a care match!",
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Ink,
                modifier = Modifier.graphicsLayer { alpha = meet.value.coerceIn(0f, 1f); translationY = (1f - meet.value) * 24f },
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (mode == DiscoveryMode.PLAYMATES) "You and ${profile.title} both showed interest. Say hello and plan a playdate."
                else "You and ${profile.title} both showed interest. Say hello and talk about care.",
                color = Quiet, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer { alpha = meet.value.coerceIn(0f, 1f) },
            )
            Spacer(Modifier.height(22.dp))
            PrimaryButton("Say Hello", onChat, arrow = true)
            TextButton(onClick = onDismiss) { Text("Keep Browsing", color = Blue, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
internal fun ChatPage(
    id: String, profile: Profile?, role: Role, state: PetsState, model: PetsViewModel,
    onBack: () -> Unit, onMeetup: (Meetup) -> Unit = {}, onPlan: () -> Unit,
) {
    LaunchedEffect(id) { model.ensureMeetups() }
    val now = activityClock()
    val plans = state.meetups.filter { it.contactId == id && !it.isPast(now) }.sortedBy { it.startsAt }
    val mode = profile?.let { DiscoveryMode.forPair(role, it.role) }
    var draft by rememberSaveable(id) { mutableStateOf("") }
    var clientId by rememberSaveable(id) { mutableStateOf(UUID.randomUUID().toString()) }
    val scroll = rememberLazyListState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val messages = if (state.threadId == id) state.messages else emptyList()

    DisposableEffect(id) {
        model.openThread(id)
        onDispose { model.closeThread(id) }
    }
    LaunchedEffect(id, lifecycle) {
        if (!model.demo) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(5_000)
                model.refreshThread(id, silent = true)
            }
        }
    }
    LaunchedEffect(messages.lastOrNull()?.id) {
        if (messages.isNotEmpty()) scroll.animateScrollToItem(messages.lastIndex)
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 620.dp).fillMaxSize().imePadding().padding(horizontal = 13.dp)) {
            Row(Modifier.padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                BackButton(onBack)
                profile?.let { Portrait(it, Modifier.size(43.dp).clip(CircleShape)) }
                Column(Modifier.weight(1f)) {
                    Text(profile?.title ?: "Conversation", style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val subtitle = listOfNotNull(mode?.label, "Demo".takeIf { model.demo }).joinToString(" · ")
                    if (subtitle.isNotEmpty()) Text(subtitle, color = Quiet, style = MaterialTheme.typography.labelMedium)
                }
                if (profile != null) TextButton(onClick = onPlan) { Text("Plan meetup") }
            }
            // Plans with this person, so a proposal is visible right in the conversation.
            plans.forEach { meetup -> PlanStrip(meetup, now, state.busy, onOpen = { onMeetup(meetup) }) { action -> model.respondToMeetup(meetup.id, action) } }
            LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 5.dp),
                state = scroll, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (messages.isEmpty() && !state.busy && state.error == null) {
                    item {
                        val hint = if (mode == DiscoveryMode.PLAYMATES) "Ask about play styles or suggest a place to meet."
                        else "Ask about availability, routines, or what your pet needs."
                        EmptyState("Say hello", hint)
                    }
                }
                items(messages, key = { it.id }) { ChatBubble(it, Modifier.animateItem()) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { ErrorText(state.error) }
                if (state.error != null) TextButton(onClick = { model.refreshThread(id) }) { Text("Refresh") }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = draft, onValueChange = {
                        if (it.length <= 1000) {
                            draft = it
                            clientId = UUID.randomUUID().toString()
                        }
                    },
                    placeholder = { Text("Write a message") },
                    shape = RoundedCornerShape(22.dp), maxLines = 4, modifier = Modifier.weight(1f),
                    enabled = !state.sending,
                )
                TextButton(
                    onClick = {
                        model.sendMessage(id, clientId, draft.trim()) {
                            draft = ""
                            clientId = UUID.randomUUID().toString()
                        }
                    },
                    enabled = draft.isNotBlank() && !state.sending,
                ) { Text("Send", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun ChatBubble(message: Message, modifier: Modifier) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = if (message.mine) Alignment.End else Alignment.Start) {
        Text(
            message.text,
            Modifier.widthIn(max = 440.dp)
                .background(if (message.mine) Blue else Color.White, RoundedCornerShape(19.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            color = if (message.mine) Color.White else Ink,
        )
    }
}

@Composable
private fun PlanStrip(meetup: Meetup, now: Long, busy: Boolean, onOpen: () -> Unit, onAction: (MeetupAction) -> Unit) {
    val needsReply = MeetupAction.ACCEPT in meetup.actions(now)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 4.dp).clip(RoundedCornerShape(20.dp))
            .background(if (needsReply) SoftYellow else SoftBlue).clickable(onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 11.dp).animateContentSize(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Symbol("calendar", Blue, Modifier.size(22.dp))
        Spacer(Modifier.size(11.dp))
        Column(Modifier.weight(1f)) {
            Text(meetup.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${meetup.startsAt.formattedDateTime()} · ${meetup.place}", color = Quiet,
                style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(meetup.label(now), color = Blue, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
        if (needsReply) {
            TextButton(onClick = { onAction(MeetupAction.DECLINE) }, enabled = !busy) { Text("Decline", color = Quiet) }
            TextButton(onClick = { onAction(MeetupAction.ACCEPT) }, enabled = !busy) { Text("Accept", fontWeight = FontWeight.Bold) }
        }
    }
}
