package com.ilovepets.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ilovepets.app.data.Connection
import com.ilovepets.app.data.DiscoveryMode
import com.ilovepets.app.data.JournalEntry
import com.ilovepets.app.data.Meetup
import com.ilovepets.app.data.MeetupAction
import com.ilovepets.app.data.MeetupDraft
import com.ilovepets.app.data.Message
import com.ilovepets.app.data.PetsRepository
import com.ilovepets.app.data.Profile
import com.ilovepets.app.data.Role
import com.ilovepets.app.data.SessionExpired
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PetsState(
    val starting: Boolean = true,
    val startError: String? = null,
    val profile: Profile? = null,
    val busy: Boolean = false,
    val sending: Boolean = false,
    val error: String? = null,
    val mode: DiscoveryMode = DiscoveryMode.CARE,
    val discovery: List<Profile> = emptyList(),
    val discoveryLoaded: Boolean = false,
    val connections: List<Connection> = emptyList(),
    val threadId: String? = null,
    val messages: List<Message> = emptyList(),
    val newMatch: Profile? = null,
    val meetups: List<Meetup> = emptyList(),
    val meetupsLoaded: Boolean = false,
    val journal: List<JournalEntry> = emptyList(),
    val journalLoaded: Boolean = false,
)

class PetsViewModel(private val repository: PetsRepository) : ViewModel() {
    val demo = repository.demo
    private val _state = MutableStateFlow(PetsState())
    val state = _state.asStateFlow()
    private var threadGeneration = 0
    private var threadRequest = 0
    private var meetupsGeneration = 0

    init { restore() }

    fun restore() {
        viewModelScope.launch {
            _state.value = PetsState()
            try {
                val profile = repository.currentProfile()
                _state.value = PetsState(starting = false, profile = profile, mode = preferredMode(profile))
            } catch (_: SessionExpired) {
                _state.value = PetsState(starting = false, error = "Your session expired. Sign in again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = PetsState(starting = false, startError = e.message ?: "Couldn’t open iLovePets.")
            }
        }
    }

    fun clearError() = _state.update { it.copy(error = null) }
    fun dismissMatch() = _state.update { it.copy(newMatch = null) }

    fun authenticate(name: String, email: String, password: String, role: Role?, mode: DiscoveryMode) = runAction {
        val profile = if (role == null) repository.signIn(email, password)
        else repository.register(name, email, password, role, mode)
        _state.update { it.copy(profile = profile, mode = preferredMode(profile)) }
    }

    private fun preferredMode(profile: Profile?): DiscoveryMode =
        if (profile?.playmatesEnabled == true) DiscoveryMode.PLAYMATES else DiscoveryMode.CARE

    fun saveProfile(profile: Profile, onSaved: () -> Unit = {}) = runAction {
        val saved = repository.saveProfile(profile)
        _state.update { it.copy(profile = saved, discovery = emptyList(), discoveryLoaded = false) }
        onSaved()
    }

    fun selectMode(mode: DiscoveryMode) {
        _state.update { current ->
            if (current.profile?.role != Role.OWNER || current.mode == mode) current
            else current.copy(mode = mode, discovery = emptyList(), discoveryLoaded = false, error = null)
        }
    }

    fun enableDiscovery(mode: DiscoveryMode) {
        val profile = _state.value.profile?.takeIf { it.role == Role.OWNER } ?: return
        val updated = when (mode) {
            DiscoveryMode.CARE -> profile.copy(careEnabled = true)
            DiscoveryMode.PLAYMATES -> profile.copy(playmatesEnabled = true)
        }
        saveProfile(updated)
    }

    fun refreshDiscovery(mode: DiscoveryMode) = runAction {
        val current = _state.value
        if (current.mode != mode || current.profile?.let(mode::enabled) != true) {
            return@runAction
        }
        val profiles = repository.discover(mode)
        _state.update {
            if (it.mode != mode) it else it.copy(discovery = profiles, discoveryLoaded = true)
        }
    }

    fun swipe(mode: DiscoveryMode, profile: Profile, liked: Boolean, restoreCard: () -> Unit) =
        runAction(onRejected = restoreCard) {
            if (_state.value.mode != mode) {
                restoreCard()
                return@runAction
            }
            val result = repository.swipe(mode, profile, liked)
            _state.update { current ->
                val matches = result.matched?.let { matched ->
                    current.connections.filterNot { it.profile.id == matched.id } + Connection(matched)
                } ?: current.connections
                val remaining = if (current.mode == mode) current.discovery.filterNot { it.id == profile.id } else current.discovery
                current.copy(discovery = remaining, newMatch = result.matched, connections = matches)
            }
        }

    fun refreshConnections() = runAction {
        val connections = repository.connections()
        _state.update { it.copy(connections = connections) }
    }

    fun openThread(id: String) {
        threadGeneration++
        _state.update { it.copy(threadId = id, messages = emptyList(), error = null) }
        refreshThread(id)
    }

    fun refreshThread(id: String, silent: Boolean = false) {
        if (_state.value.threadId != id || _state.value.sending) return
        val generation = threadGeneration
        val request = ++threadRequest
        if (!silent) clearError()
        viewModelScope.launch {
            try {
                val messages = repository.messages(id)
                if (generation == threadGeneration && request == threadRequest) {
                    _state.update { it.copy(messages = messages) }
                }
            } catch (_: SessionExpired) {
                if (generation == threadGeneration) expireSession()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!silent && generation == threadGeneration) {
                    _state.update { it.copy(error = e.message ?: "Couldn’t load messages.") }
                }
            }
        }
    }

    fun closeThread(id: String) {
        if (_state.value.threadId != id) return
        threadGeneration++
        _state.update { it.copy(threadId = null, messages = emptyList()) }
    }

    fun sendMessage(id: String, clientId: String, body: String, onSent: () -> Unit) {
        if (_state.value.sending) return
        val generation = threadGeneration
        threadRequest++
        _state.update { it.copy(sending = true, error = null) }
        viewModelScope.launch {
            try {
                val messages = repository.sendMessage(id, clientId, body)
                if (generation == threadGeneration) {
                    _state.update { it.copy(messages = messages) }
                    onSent()
                }
            } catch (_: SessionExpired) {
                if (generation == threadGeneration) expireSession()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (generation == threadGeneration) _state.update { it.copy(error = e.message ?: "Couldn’t send your message.") }
            } finally {
                _state.update { it.copy(sending = false) }
            }
        }
    }

    fun refreshMeetups() = runAction {
        meetupsGeneration++
        val plans = repository.meetups()
        _state.update { it.copy(meetups = plans, meetupsLoaded = true) }
    }

    /** Loads plans once without blocking other actions (used by chat to show shared plans). */
    fun ensureMeetups() {
        if (_state.value.meetupsLoaded || _state.value.profile == null) return
        viewModelScope.launch {
            try {
                val plans = repository.meetups()
                _state.update { it.copy(meetups = plans, meetupsLoaded = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // The Plans tab surfaces errors; chat simply shows no plan strip.
            }
        }
    }

    suspend fun syncMeetups() {
        val profileId = _state.value.profile?.id ?: return
        if (demo || _state.value.busy) return
        val generation = meetupsGeneration
        try {
            val plans = repository.meetups()
            if (generation == meetupsGeneration && _state.value.profile?.id == profileId) {
                _state.update { it.copy(meetups = plans, meetupsLoaded = true) }
            }
        } catch (_: SessionExpired) {
            if (generation == meetupsGeneration && _state.value.profile?.id == profileId) expireSession()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // A foreground refresh will surface errors, and the next sync can retry.
        }
    }

    fun proposeMeetup(draft: MeetupDraft, onSaved: (Meetup) -> Unit) = runAction {
        meetupsGeneration++
        val saved = repository.proposeMeetup(draft)
        updateMeetup(saved)
        onSaved(saved)
    }

    fun respondToMeetup(id: String, action: MeetupAction) = runAction {
        meetupsGeneration++
        updateMeetup(repository.respondToMeetup(id, action))
    }

    private fun updateMeetup(saved: Meetup) = _state.update { state ->
        state.copy(meetups = state.meetups.filterNot { it.id == saved.id } + saved)
    }

    fun refreshJournal() = runAction {
        val entries = repository.journal()
        _state.update { it.copy(journal = entries, journalLoaded = true) }
    }

    fun saveJournalEntry(entry: JournalEntry, editing: Boolean, onSaved: () -> Unit) = runAction {
        val saved = repository.saveJournalEntry(entry, editing)
        _state.update { state -> state.copy(journal = state.journal.filterNot { it.id == saved.id } + saved) }
        onSaved()
    }

    fun deleteJournalEntry(id: String, onDeleted: () -> Unit) = runAction {
        repository.deleteJournalEntry(id)
        _state.update { state -> state.copy(journal = state.journal.filterNot { it.id == id }) }
        onDeleted()
    }

    fun signOut() = runAction {
        meetupsGeneration++
        repository.signOut()
        threadGeneration++
        _state.value = PetsState(starting = false)
    }

    private fun expireSession() {
        threadGeneration++
        meetupsGeneration++
        _state.value = PetsState(starting = false, error = "Your session expired. Sign in again.")
    }

    private fun runAction(onRejected: () -> Unit = {}, action: suspend () -> Unit) {
        if (_state.value.busy) {
            onRejected()
            return
        }
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                action()
            } catch (_: SessionExpired) {
                expireSession()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.message ?: "Something went wrong. Try again.") }
                onRejected()
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }
}
