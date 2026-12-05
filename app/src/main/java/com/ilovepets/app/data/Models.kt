package com.ilovepets.app.data

enum class Role(val label: String) {
    OWNER("Pet owner"), CARETAKER("Caretaker");

    val other: Role get() = if (this == OWNER) CARETAKER else OWNER
}

enum class DiscoveryMode(val label: String) {
    CARE("Care"), PLAYMATES("Playmates");

    fun enabled(profile: Profile): Boolean = when (this) {
        CARE -> profile.careEnabled
        PLAYMATES -> profile.role == Role.OWNER && profile.playmatesEnabled
    }

    fun accepts(viewer: Profile, candidate: Profile): Boolean =
        candidate.id != viewer.id && enabled(viewer) && enabled(candidate) && when (this) {
            CARE -> candidate.role == viewer.role.other
            PLAYMATES -> true
        }

    companion object {
        fun forPair(viewer: Role, contact: Role): DiscoveryMode =
            if (viewer == Role.OWNER && contact == Role.OWNER) PLAYMATES else CARE
    }
}

val speciesOptions = listOf("Dogs", "Cats", "Birds", "Fish", "Small pets")

data class Profile(
    val id: String = "",
    val name: String = "",
    val role: Role = Role.OWNER,
    val city: String = "",
    val pet: String = "",
    val species: Set<String> = emptySet(),
    val bio: String = "",
    val art: Int = -1,
    val photo: String = "",
    val playmatesEnabled: Boolean = false,
    val careEnabled: Boolean = true,
) {
    val title: String get() = pet.ifBlank { name }
    val subtitle: String get() = if (pet.isBlank()) city else "With $name · $city"
    val complete: Boolean get() = city.isNotBlank() && species.isNotEmpty() && bio.isNotBlank() &&
        (role == Role.CARETAKER || pet.isNotBlank())
}

data class Message(val id: String, val text: String, val mine: Boolean, val sentAt: Long)
data class Connection(val profile: Profile, val lastMessage: String = "")
data class SwipeResult(val matched: Profile? = null)

interface PetsRepository {
    val demo: Boolean
    suspend fun currentProfile(): Profile?
    suspend fun register(name: String, email: String, password: String, role: Role, mode: DiscoveryMode): Profile
    suspend fun signIn(email: String, password: String): Profile
    suspend fun saveProfile(profile: Profile): Profile
    suspend fun discover(mode: DiscoveryMode): List<Profile>
    suspend fun swipe(mode: DiscoveryMode, profile: Profile, liked: Boolean): SwipeResult
    suspend fun connections(): List<Connection>
    suspend fun messages(id: String): List<Message>
    suspend fun sendMessage(id: String, clientId: String, text: String): List<Message>
    suspend fun meetups(): List<Meetup>
    suspend fun proposeMeetup(draft: MeetupDraft): Meetup
    suspend fun respondToMeetup(id: String, action: MeetupAction): Meetup
    suspend fun journal(): List<JournalEntry>
    suspend fun saveJournalEntry(entry: JournalEntry, editing: Boolean): JournalEntry
    suspend fun deleteJournalEntry(id: String)
    suspend fun signOut()
}

internal fun String.emailKey() = trim().lowercase()

internal fun validateCredentials(email: String, password: String) {
    require(Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]+").matches(email) && email.length <= 254) {
        "Enter a valid email address."
    }
    require(password.length in 12..128) { "Use 12 to 128 characters for your password." }
}
