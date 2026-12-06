package com.ilovepets.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ilovepets.app.R
import com.ilovepets.app.data.DiscoveryMode
import com.ilovepets.app.data.Profile
import com.ilovepets.app.data.Role
import com.ilovepets.app.data.speciesOptions
import com.ilovepets.app.data.decodeProfilePhoto
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

@Composable
internal fun MarketPage(
    tab: MarketTab, onTab: (MarketTab) -> Unit, demo: Boolean, pending: Int, content: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 580.dp).fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 21.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Wordmark(34)
                if (demo) Pill("Demo", SoftYellow)
            }
            Box(Modifier.weight(1f)) { content() }
            NavigationBar(containerColor = Cream, windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0)) {
                MarketTab.entries.forEach { target ->
                    val selected = tab == target
                    NavigationBarItem(
                        selected = selected, onClick = { if (!selected) onTab(target) },
                        icon = {
                            BadgedBox(badge = {
                                if (target == MarketTab.PLANS && pending > 0) {
                                    Badge { Text(if (pending > 9) "9+" else pending.toString()) }
                                }
                            }) {
                                Symbol(target.icon, if (selected) Blue else Quiet, Modifier.size(23.dp))
                            }
                        },
                        label = { Text(target.label, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = SoftBlue, selectedTextColor = Blue),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DiscoverPage(own: Profile, state: PetsState, model: PetsViewModel, onDetails: (DiscoveryMode, Profile) -> Unit) {
    var species by rememberSaveable { mutableStateOf<String?>(null) }
    var local by rememberSaveable { mutableStateOf(false) }
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
    val mode = state.mode
    val available = mode.enabled(own)
    LaunchedEffect(mode, available) {
        if (available) {
            model.state.first { !it.busy }
            model.refreshDiscovery(mode)
        }
    }

    val candidates = remember(state.discovery, species, local, own.city, own.species) {
        state.discovery.filter { candidate ->
            (species == null || species in candidate.species) && (!local || candidate.city.equals(own.city, true))
        }.sortedWith(compareByDescending<Profile> { it.city.equals(own.city, true) }
            .thenByDescending { it.species.intersect(own.species).size })
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val modeBarSpace = if (own.role == Role.OWNER) 54.dp else 0.dp
        val chipSpace = if (available && own.city.isNotBlank()) 50.dp else 0.dp
        val cardHeight = (maxHeight - 138.dp - modeBarSpace - chipSpace).coerceIn(240.dp, 570.dp)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 3.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (own.role == Role.OWNER) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    DiscoveryMode.entries.forEachIndexed { index, option ->
                        SegmentedButton(
                            selected = mode == option,
                            onClick = { model.selectMode(option) },
                            shape = SegmentedButtonDefaults.itemShape(index, DiscoveryMode.entries.size),
                            label = { Text(option.label) },
                        )
                    }
                }
            }
            val panel = DiscoveryPanel(mode, available, candidates, state.discoveryLoaded, state.busy, state.error)
            AnimatedContent(
                targetState = panel,
                contentKey = { it.mode to it.available },
                transitionSpec = { fadeIn(tween(240, delayMillis = 50)) togetherWith fadeOut(tween(140)) },
                label = "Discovery mode",
            ) { screen ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            val title = when {
                                screen.mode == DiscoveryMode.PLAYMATES -> "Find a playmate"
                                own.role == Role.OWNER -> "Find your caretaker"
                                else -> "Meet pets to care for"
                            }
                            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            // Say what the deck actually holds, not just the user's own city.
                            val inCity = screen.candidates.count { it.city.equals(own.city, true) }
                            val elsewhere = screen.candidates.size - inCity
                            val where = when {
                                local -> "Only showing ${own.city}"
                                !screen.loaded || screen.candidates.isEmpty() -> own.city
                                inCity == 0 -> "No one in ${own.city} yet · showing other cities"
                                elsewhere == 0 -> "$inCity in ${own.city}"
                                else -> "$inCity in ${own.city} · $elsewhere in other cities"
                            }
                            Text(where, color = Quiet, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (screen.available) TextButton(onClick = { filtersOpen = true }) {
                            Text(if (local || species != null) "Filters •" else "Filters")
                        }
                    }
                    if (screen.available && own.city.isNotBlank()) {
                        FilterChip(
                            selected = local, onClick = { local = !local },
                            label = { Text("Only ${own.city}") },
                        )
                    }
                    val current = screen.candidates.firstOrNull()
                    when {
                        !screen.available -> {
                            val playmates = screen.mode == DiscoveryMode.PLAYMATES
                            EmptyState(
                                if (playmates) "Meet other pets" else "Find care for your pet",
                                if (playmates) "Enable Playmates to show your pet to other owners and find playdates."
                                else "Enable Care to show your pet to caretakers and browse their profiles.",
                            ) {
                                PrimaryButton(
                                    "Enable ${screen.mode.label}", { model.enableDiscovery(screen.mode) },
                                    enabled = !screen.busy && screen.mode == mode,
                                )
                            }
                        }
                        current != null -> key(current.id) {
                            SwipeDeck(
                                current, screen.candidates.getOrNull(1), screen.busy || screen.mode != mode, cardHeight,
                                { onDetails(screen.mode, current) },
                                { liked, rejected -> model.swipe(screen.mode, current, liked, rejected) },
                            )
                        }
                        !screen.loaded && screen.error == null -> Box(
                            Modifier.fillMaxWidth().height(cardHeight), contentAlignment = Alignment.Center,
                        ) { CircularProgressIndicator() }
                        else -> EmptyState(
                            if (screen.error != null) "Couldn’t load profiles" else "You’re all caught up",
                            when {
                                screen.error != null -> "Try refreshing the deck."
                                local || species != null -> "Adjust your filters to see more profiles."
                                model.demo -> "You’ve seen every demo profile in this deck."
                                else -> "Check back as more people join iLovePets."
                            },
                        ) {
                            TextButton(onClick = { model.refreshDiscovery(screen.mode) }, enabled = !screen.busy) {
                                Text("Refresh")
                            }
                        }
                    }
                    ErrorText(screen.error)
                }
            }
        }
    }

    if (filtersOpen) {
        AlertDialog(
            onDismissRequest = { filtersOpen = false },
            title = { Text("Filter discovery") },
            text = {
                Column {
                    FilterChip(local, { local = !local }, label = { Text("Only in ${own.city}") })
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        speciesOptions.forEach { option ->
                            FilterChip(species == option, { species = if (species == option) null else option },
                                label = { Text(option) })
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { filtersOpen = false }) { Text("Done") } },
            dismissButton = { TextButton(onClick = { species = null; local = false }) { Text("Clear") } },
        )
    }
}

private data class DiscoveryPanel(
    val mode: DiscoveryMode,
    val available: Boolean,
    val candidates: List<Profile>,
    val loaded: Boolean,
    val busy: Boolean,
    val error: String?,
)

@Composable
private fun SwipeDeck(
    card: Profile,
    next: Profile?,
    busy: Boolean,
    cardHeight: androidx.compose.ui.unit.Dp,
    onDetails: () -> Unit,
    onSwipe: (Boolean, () -> Unit) -> Unit,
) {
    val threshold = with(LocalDensity.current) { 81.dp.toPx() }
    val scope = rememberCoroutineScope()
    val settle = remember { Animatable(0f) }
    var drag by remember { mutableFloatStateOf(0f) }
    var settling by remember { mutableStateOf(false) }

    fun restoreCard() {
        scope.launch {
            settle.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
            settling = false
        }
    }

    fun finish(liked: Boolean?) {
        if (settling || busy) return
        settling = true
        scope.launch {
            settle.snapTo(drag)
            drag = 0f
            if (liked == null) {
                restoreCard()
            } else {
                settle.animateTo(threshold * if (liked) 6f else -6f, tween(245))
                onSwipe(liked, ::restoreCard)
            }
        }
    }

    val offset = if (settling) settle.value else drag
    val progress = (abs(offset) / (threshold * 3f)).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth().height(cardHeight).clipToBounds()) {
            if (next != null) {
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        scaleX = .95f + .05f * progress
                        scaleY = .95f + .05f * progress
                        translationY = 7.dp.toPx() * (1f - progress)
                    }.clip(RoundedCornerShape(27.dp)),
                ) { CardImage(next, showText = false) }
            }
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    translationX = offset
                    rotationZ = (offset / threshold * 5f).coerceIn(-13f, 13f)
                    alpha = (1f - ((abs(offset) / threshold - 1.1f).coerceAtLeast(0f) * .21f)).coerceIn(0f, 1f)
                }.clip(RoundedCornerShape(27.dp))
                    .pointerInput(card.id, busy) {
                        detectHorizontalDragGestures(
                            onDragEnd = { finish(when { drag > threshold -> true; drag < -threshold -> false; else -> null }) },
                            onDragCancel = { finish(null) },
                        ) { change, amount ->
                            if (!settling && !busy) { change.consume(); drag += amount }
                        }
                    }.clickable(enabled = !busy && !settling, onClickLabel = "View ${card.title}’s profile", onClick = onDetails),
            ) {
                CardImage(card)
                if (abs(offset) >= threshold * .52f) {
                    Box(Modifier.align(Alignment.TopStart).padding(19.dp)) {
                        Pill(if (offset > 0) "Interested" else "Pass", if (offset > 0) SoftBlue else SoftYellow)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
            Decision("Pass", "cross", false, !busy && !settling) { finish(false) }
            Decision("Interested", "heart", true, !busy && !settling) { finish(true) }
        }
    }
}

@Composable
private fun CardImage(profile: Profile, showText: Boolean = true) {
    Box(Modifier.fillMaxSize()) {
        Portrait(profile, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent, Color(0xE3121915))),
        ))
        if (showText) {
            Column(Modifier.align(Alignment.BottomStart).padding(23.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(profile.title, color = Color.White, fontSize = 34.sp, lineHeight = 37.sp,
                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(profile.subtitle, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(profile.species.joinToString(" · "), color = Color(0xFFE6F1FF), fontSize = 13.sp,
                    fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun Decision(label: String, icon: String, primary: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier.clip(shape).background(if (primary) Blue else Color.White)
            .border(1.dp, if (primary) Blue else Line, shape).clickable(enabled = enabled, onClick = onClick)
            .heightIn(min = 50.dp).padding(horizontal = 17.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val tint = if (primary) Color.White else Ink
        Symbol(icon, tint, Modifier.size(20.dp))
        Text(label, color = tint, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun Portrait(profile: Profile, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop) {
    val images = intArrayOf(R.drawable.sample_0, R.drawable.sample_1, R.drawable.sample_2,
        R.drawable.sample_3, R.drawable.sample_4, R.drawable.sample_5)
    val image = images.getOrNull(profile.art)
    val bitmap by produceState<ImageBitmap?>(null, profile.id, profile.photo) {
        value = null
        if (profile.photo.isNotEmpty()) {
            value = withContext(Dispatchers.Default) { decodeProfilePhoto(profile.photo)?.asImageBitmap() }
        }
    }
    val photo = bitmap
    if (photo != null) {
        Image(photo, null, modifier, contentScale = contentScale, alignment = Alignment.Center)
    } else if (image != null) {
        Image(painterResource(image), null, modifier, contentScale = contentScale, alignment = Alignment.TopCenter)
    } else {
        Box(modifier.background(Brush.linearGradient(listOf(SoftBlue, SoftYellow))), contentAlignment = Alignment.Center) {
            Symbol(if (profile.role == Role.OWNER) "paw" else "person", Blue, Modifier.size(44.dp))
        }
    }
}

@Composable
internal fun Pill(label: String, color: Color = SoftBlue) {
    Text(label, Modifier.background(color, CircleShape).padding(horizontal = 12.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelMedium, color = Ink, fontWeight = FontWeight.SemiBold)
}

@Composable
internal fun EmptyState(title: String, body: String, action: @Composable () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(11.dp)) {
        Box(Modifier.size(61.dp).background(SoftYellow, CircleShape), contentAlignment = Alignment.Center) {
            Symbol("paw", Ink, Modifier.size(34.dp))
        }
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(body, color = Quiet, textAlign = TextAlign.Center)
        action()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProfileDetails(profile: Profile?, back: () -> Unit, loading: Boolean) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)) {
        BackButton(back)
        if (profile == null) {
            if (loading) CircularProgressIndicator()
            else EmptyState("Profile unavailable", "Go back to continue discovering.")
        } else {
            Portrait(profile, Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(25.dp)))
            Text(profile.title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text(profile.subtitle, color = Quiet)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                profile.species.forEach { Pill(it) }
            }
            Text(if (profile.role == Role.OWNER) "About this pet" else "About this caretaker",
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(profile.bio, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
internal fun ProfilePage(
    profile: Profile, state: PetsState, onEdit: () -> Unit, onJournal: () -> Unit, onSignOut: () -> Unit,
) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.Start) {
        Portrait(profile, Modifier.size(96.dp).clip(CircleShape))
        Text(profile.title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text(profile.subtitle, color = Quiet)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill(profile.role.label, SoftYellow)
            if (profile.role == Role.OWNER && profile.careEnabled) Pill("Care")
            if (profile.playmatesEnabled) Pill("Playmates")
        }
        Text(profile.species.joinToString(" · "), fontWeight = FontWeight.SemiBold)
        if (profile.role == Role.OWNER) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(21.dp)).background(SoftBlue)
                    .clickable(onClick = onJournal).padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(43.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                    Symbol("note", Blue, Modifier.size(24.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text("Pet journal", fontWeight = FontWeight.Bold)
                    Text("Log walks, meals, and little moments", color = Quiet, style = MaterialTheme.typography.bodySmall)
                }
                Symbol("arrow", Blue, Modifier.size(21.dp))
            }
        }
        Text(profile.bio, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(8.dp))
        PrimaryButton("Edit Profile", onEdit)
        TextButton(onClick = { confirm = true }, enabled = !state.busy) { Text("Sign Out") }
        ErrorText(state.error)
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Sign out?") },
            text = { Text("Your profile and matches will be here when you return.") },
            confirmButton = { TextButton(onClick = { confirm = false; onSignOut() }) { Text("Sign Out") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
        )
    }
}
