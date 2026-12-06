package com.ilovepets.app.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ilovepets.app.data.DiscoveryMode
import com.ilovepets.app.data.JournalKind
import com.ilovepets.app.data.Meetup
import com.ilovepets.app.data.MeetupStatus
import com.ilovepets.app.data.Profile
import com.ilovepets.app.data.Role
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

private const val WelcomeRoute = "welcome"
private const val RolesRoute = "roles"
private const val SignInRoute = "signin"
private const val MarketRoute = "market"
private const val EditRoute = "edit"
private const val ChatRoute = "chat/{id}"
private const val DetailsRoute = "details/{mode}/{id}"
private const val NewMeetupRoute = "new-meetup/{contact}"
private const val MeetupRoute = "meetup/{id}"
private const val JournalRoute = "journal"
private const val JournalAddRoute = "journal/add/{kind}"
private const val JournalEditRoute = "journal/edit/{id}"

internal enum class MarketTab(val label: String, val icon: String) {
    DISCOVER("Discover", "paw"), MATCHES("Matches", "heart"), PLANS("Plans", "calendar"), PROFILE("Profile", "person"),
}

private enum class AccountPhase { LOADING, ONBOARDING, SETUP, MARKET }

private val PetsState.phase: AccountPhase
    get() = when {
        starting || startError != null -> AccountPhase.LOADING
        profile == null -> AccountPhase.ONBOARDING
        !profile.complete -> AccountPhase.SETUP
        else -> AccountPhase.MARKET
    }

@Composable
fun PetsApp(model: PetsViewModel) {
    val state by model.state.collectAsStateWithLifecycle()
    AnimatedContent(
        targetState = state,
        contentKey = { it.phase },
        modifier = Modifier.fillMaxSize().background(Cream).windowInsetsPadding(WindowInsets.safeDrawing).clipToBounds(),
        transitionSpec = {
            phaseSwap(forward = targetState.phase.ordinal >= initialState.phase.ordinal)
        },
        label = "Account flow",
    ) { screen ->
        // Keep the outgoing screen on its own state until the animation has finished.
        when (screen.phase) {
            AccountPhase.LOADING -> if (screen.startError == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Wordmark(37)
                        ErrorText(screen.startError)
                        TextButton(onClick = model::restore) { Text("Try Again") }
                    }
                }
            }
            AccountPhase.ONBOARDING -> OnboardingFlow(model, screen)
            AccountPhase.SETUP -> screen.profile?.let { profile ->
                EditProfile(profile, screen, leading = {
                    TextButton(onClick = model::signOut, enabled = !screen.busy) { Text("Sign Out") }
                }, onSave = { model.saveProfile(it) })
            }
            AccountPhase.MARKET -> screen.profile?.let { MarketFlow(model, screen, it) }
        }
    }
}

@Composable
private fun OnboardingFlow(model: PetsViewModel, state: PetsState) {
    val nav = rememberNavController()
    val latestState by rememberUpdatedState(state)
    fun back() {
        model.clearError()
        nav.popBackStack()
    }
    fun register(role: Role, mode: DiscoveryMode) {
        model.clearError()
        nav.navigate("register/${role.name}/${mode.name}") { launchSingleTop = true }
    }

    SlidingNav(nav, WelcomeRoute) {
        composable(WelcomeRoute) {
            Welcome { nav.navigate(RolesRoute) { launchSingleTop = true } }
        }
        composable(RolesRoute) {
            ChooseRole(
                onRole = { register(it, DiscoveryMode.CARE) },
                onPlaymates = { register(Role.OWNER, DiscoveryMode.PLAYMATES) },
                onSignIn = { nav.navigate(SignInRoute) { launchSingleTop = true } },
            )
        }
        composable("register/{role}/{mode}") { entry ->
            val role = Role.valueOf(entry.arguments?.getString("role") ?: Role.OWNER.name)
            val mode = DiscoveryMode.valueOf(entry.arguments?.getString("mode") ?: DiscoveryMode.CARE.name)
            AuthPage(role, mode, latestState, model, ::back) {
                model.clearError()
                nav.navigate(SignInRoute) {
                    popUpTo(RolesRoute)
                    launchSingleTop = true
                }
            }
        }
        composable(SignInRoute) {
            AuthPage(null, DiscoveryMode.CARE, latestState, model, ::back) { back() }
        }
    }
}

@Composable
private fun MarketFlow(model: PetsViewModel, state: PetsState, own: Profile) {
    val nav = rememberNavController()
    val latestState by rememberUpdatedState(state)
    val latestOwn by rememberUpdatedState(own)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(model, lifecycle) {
        if (!model.demo) lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                model.syncMeetups()
                delay(15_000)
            }
        }
    }
    fun forward(route: String) {
        model.clearError()
        nav.navigate(route) { launchSingleTop = true }
    }
    fun back() {
        model.clearError()
        nav.popBackStack()
    }
    fun openChat(id: String) {
        val previous = nav.previousBackStackEntry
        if (previous?.destination?.route == ChatRoute && previous.arguments?.getString("id") == id) back()
        else forward("chat/${Uri.encode(id)}")
    }
    val onChat: (Profile) -> Unit = { openChat(it.id) }

    SlidingNav(nav, MarketRoute) {
        composable(MarketRoute) {
            MarketHome(
                model, latestState, latestOwn, onChat,
                onDetails = { mode, profile -> forward("details/${mode.name}/${Uri.encode(profile.id)}") },
                onEdit = { forward(EditRoute) },
                onJournal = { forward(JournalRoute) },
                onNewMeetup = { forward("new-meetup/choose") },
                onMeetup = { forward("meetup/${Uri.encode(it.id)}") },
            )
        }
        composable(EditRoute) {
            EditProfile(latestOwn, latestState, { BackButton(::back) }) { model.saveProfile(it, ::back) }
        }
        composable(ChatRoute) { entry ->
            val id = entry.arguments?.getString("id").orEmpty()
            val contact = latestState.connections.firstOrNull { it.profile.id == id }?.profile
            LaunchedEffect(id) {
                if (contact == null) {
                    model.state.first { !it.busy }
                    model.refreshConnections()
                }
            }
            ChatPage(id, contact, latestOwn.role, latestState, model, ::back, onMeetup = { forward("meetup/${Uri.encode(it.id)}") }) {
                forward("new-meetup/${Uri.encode(id)}")
            }
        }
        composable(NewMeetupRoute) { entry ->
            val fixedContact = entry.arguments?.getString("contact")?.takeUnless { it == "choose" }
            MeetupProposal(fixedContact, latestOwn.role, latestState, model, ::back) { meetup ->
                if (nav.currentBackStackEntry == entry) {
                    nav.navigate("meetup/${Uri.encode(meetup.id)}") {
                        popUpTo(NewMeetupRoute) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
        }
        composable(MeetupRoute) { entry ->
            val id = entry.arguments?.getString("id").orEmpty()
            MeetupDetails(id, latestState, model, ::back, ::openChat)
        }
        composable(JournalRoute) {
            if (latestOwn.role == Role.OWNER) {
                PetJournal(
                    latestOwn, latestState, model, ::back,
                    onAdd = { forward("journal/add/${it.name}") },
                    onEdit = { forward("journal/edit/${Uri.encode(it.id)}") },
                )
            }
        }
        composable(JournalAddRoute) { entry ->
            val kind = JournalKind.valueOf(entry.arguments?.getString("kind") ?: JournalKind.NOTE.name)
            JournalEditor(null, kind, latestState, model, ::back) {
                if (nav.currentBackStackEntry == entry) back()
            }
        }
        composable(JournalEditRoute) { entry ->
            val id = entry.arguments?.getString("id").orEmpty()
            val current = latestState.journal.firstOrNull { it.id == id }
            var retained by remember(id) { mutableStateOf(current) }
            LaunchedEffect(current) {
                if (current != null) retained = current
            }
            val original = current ?: retained
            LaunchedEffect(id) {
                if (original == null) {
                    model.state.first { !it.busy }
                    model.refreshJournal()
                }
            }
            if (original == null) {
                ActivityPage(::back) {
                    if (!latestState.journalLoaded && latestState.error == null) CircularProgressIndicator()
                    else Text("This journal entry is unavailable.")
                    ErrorText(latestState.error)
                }
            } else {
                JournalEditor(original, original.kind, latestState, model, ::back) {
                    if (nav.currentBackStackEntry == entry) back()
                }
            }
        }
        composable(DetailsRoute) { entry ->
            val id = entry.arguments?.getString("id").orEmpty()
            val mode = DiscoveryMode.valueOf(entry.arguments?.getString("mode") ?: DiscoveryMode.CARE.name)
            val candidate = latestState.discovery.firstOrNull { it.id == id }
            LaunchedEffect(id, mode) {
                if (candidate == null) {
                    model.selectMode(mode)
                    model.state.first { !it.busy }
                    model.refreshDiscovery(mode)
                }
            }
            ProfileDetails(candidate, ::back, loading = latestState.busy)
        }
    }

    state.newMatch?.let {
        MatchDialog(it, latestOwn, DiscoveryMode.forPair(own.role, it.role), onDismiss = model::dismissMatch) {
            model.dismissMatch()
            onChat(it)
        }
    }
}

@Composable
private fun MarketHome(
    model: PetsViewModel,
    state: PetsState,
    own: Profile,
    onChat: (Profile) -> Unit,
    onDetails: (DiscoveryMode, Profile) -> Unit,
    onEdit: () -> Unit,
    onJournal: () -> Unit,
    onNewMeetup: () -> Unit,
    onMeetup: (Meetup) -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(MarketTab.DISCOVER) }
    val tabs = rememberSaveableStateHolder()
    fun select(tabToOpen: MarketTab) {
        model.clearError()
        tab = tabToOpen
    }

    val now = activityClock()
    val pending = state.meetups.count { it.status == MeetupStatus.PROPOSED && !it.proposedByMe && !it.isPast(now) }
    BackHandler(enabled = tab != MarketTab.DISCOVER) { select(MarketTab.DISCOVER) }
    MarketPage(tab, ::select, model.demo, pending) {
        AnimatedContent(
            targetState = tab,
            modifier = Modifier.fillMaxSize().clipToBounds(),
            transitionSpec = { tabSwap },
            label = "Main navigation",
        ) { screen ->
            tabs.SaveableStateProvider(screen.name) {
                when (screen) {
                    MarketTab.DISCOVER -> DiscoverPage(own, state, model, onDetails)
                    MarketTab.MATCHES -> ConnectionsPage(state, own.role, model, onChat)
                    MarketTab.PLANS -> PlansPage(state, model, onNewMeetup, onMeetup)
                    MarketTab.PROFILE -> ProfilePage(own, state, onEdit, onJournal, model::signOut)
                }
            }
        }
    }
}

// Emphasized curves from Material motion: fast start, long soft landing.
private val Decelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val Accelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

/** Page push: the new page glides in over a gently receding one (parallax). */
private fun screenEnter(forward: Boolean): EnterTransition =
    if (forward) {
        slideInHorizontally(tween(460, easing = Decelerate)) { it / 3 } +
            fadeIn(tween(260, delayMillis = 40))
    } else {
        slideInHorizontally(tween(460, easing = Decelerate)) { -it / 8 } +
            scaleIn(tween(460, easing = Decelerate), initialScale = 0.96f) +
            fadeIn(tween(300))
    }

private fun screenExit(forward: Boolean): ExitTransition =
    if (forward) {
        slideOutHorizontally(tween(460, easing = Decelerate)) { -it / 8 } +
            scaleOut(tween(460, easing = Decelerate), targetScale = 0.96f) +
            fadeOut(tween(300, easing = Accelerate))
    } else {
        slideOutHorizontally(tween(380, easing = Decelerate)) { it / 3 } +
            fadeOut(tween(220, easing = Accelerate))
    }

/** Bottom tabs: Material fade-through, so sibling pages swap without sliding. */
private val tabSwap: ContentTransform
    get() = (fadeIn(tween(240, delayMillis = 80)) +
        scaleIn(tween(340, delayMillis = 80, easing = Decelerate), initialScale = 0.94f)) togetherWith
        fadeOut(tween(100, easing = Accelerate))

/** Account steps (welcome, profile setup, main app): a deeper zoom so the jump feels bigger. */
private fun phaseSwap(forward: Boolean): ContentTransform =
    (fadeIn(tween(380, delayMillis = 120)) +
        scaleIn(tween(620, delayMillis = 120, easing = Decelerate), initialScale = if (forward) 0.9f else 1.08f)) togetherWith
        (fadeOut(tween(220, easing = Accelerate)) +
            scaleOut(tween(340, easing = Accelerate), targetScale = if (forward) 1.06f else 0.94f))

@Composable
private fun SlidingNav(nav: NavHostController, start: String, graph: NavGraphBuilder.() -> Unit) {
    NavHost(
        navController = nav,
        startDestination = start,
        modifier = Modifier.fillMaxSize().clipToBounds(),
        enterTransition = { screenEnter(forward = true) },
        exitTransition = { screenExit(forward = true) },
        popEnterTransition = { screenEnter(forward = false) },
        popExitTransition = { screenExit(forward = false) },
        builder = graph,
    )
}
