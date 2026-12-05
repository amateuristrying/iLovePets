package com.ilovepets.app.data

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** The offline demo has isolated local accounts and fictional discovery profiles. */
class DemoRepository(context: Context) : PetsRepository {
    override val demo = true
    private val prefs = context.getSharedPreferences("demo", Context.MODE_PRIVATE)
    private val mutex = Mutex()

    private suspend fun <T> read(action: (JSONObject) -> T): T = access(false, action)
    private suspend fun <T> write(action: (JSONObject) -> T): T = access(true, action)

    private suspend fun <T> access(write: Boolean, action: (JSONObject) -> T): T = withContext(Dispatchers.IO) {
        mutex.withLock {
            val root = JSONObject(prefs.getString("state", "{}") ?: "{}")
            val result = action(root)
            if (write) check(prefs.edit().putString("state", root.toString()).commit()) {
                "Couldn’t save changes on this device."
            }
            result
        }
    }

    private fun JSONObject.objectAt(key: String): JSONObject =
        optJSONObject(key) ?: JSONObject().also { put(key, it) }

    private fun JSONObject.account(): JSONObject =
        objectAt("accounts").optJSONObject(optString("session"))
            ?: error("Sign in to continue.")

    override suspend fun currentProfile() = read {
        it.objectAt("accounts").optJSONObject(it.optString("session"))?.getJSONObject("profile")?.profile()
    }

    override suspend fun register(name: String, email: String, password: String, role: Role, mode: DiscoveryMode): Profile = write {
        val key = email.emailKey()
        validateCredentials(key, password)
        require(name.trim().length in 2..60) { "Enter your name." }
        val accounts = it.objectAt("accounts")
        require(!accounts.has(key)) { "An account already exists for this email." }
        val salt = ByteArray(16).also(SecureRandom()::nextBytes)
        val playmates = role == Role.OWNER && mode == DiscoveryMode.PLAYMATES
        val profile = Profile(UUID.randomUUID().toString(), name.trim(), role,
            playmatesEnabled = playmates, careEnabled = !playmates)
        accounts.put(key, JSONObject().put("profile", profile.json())
            .put("salt", encode(salt)).put("password", encode(passwordKey(password, salt))))
        it.put("session", key)
        profile
    }

    override suspend fun signIn(email: String, password: String): Profile = write {
        val key = email.emailKey()
        validateCredentials(key, password)
        val account = it.objectAt("accounts").optJSONObject(key) ?: error("Email or password is incorrect.")
        val expected = decode(account.getString("password"))
        require(MessageDigest.isEqual(expected, passwordKey(password, decode(account.getString("salt"))))) {
            "Email or password is incorrect."
        }
        it.put("session", key)
        account.getJSONObject("profile").profile()
    }

    override suspend fun saveProfile(profile: Profile): Profile = write {
        require(profile.complete) { "Complete each field to save your profile." }
        it.account().put("profile", profile.json())
        profile
    }

    override suspend fun discover(mode: DiscoveryMode): List<Profile> = read {
        val account = it.account()
        val profile = account.getJSONObject("profile").profile()
        val swipes = account.objectAt("swipes")
        samples.filter { candidate -> mode.accepts(profile, candidate) && !swipes.has(candidate.id) }
    }

    override suspend fun swipe(mode: DiscoveryMode, profile: Profile, liked: Boolean): SwipeResult = write {
        val account = it.account()
        val own = account.getJSONObject("profile").profile()
        val candidate = samples.firstOrNull { sample -> sample.id == profile.id && mode.accepts(own, sample) }
            ?: error("This profile is unavailable.")
        val swipes = account.objectAt("swipes")
        val matches = account.objectAt("matches")
        if (swipes.has(candidate.id)) return@write SwipeResult(candidate.takeIf { matches.has(it.id) })
        swipes.put(candidate.id, liked)
        if (liked && candidate.art != 1 && candidate.art != 4) {
            val greeting = when (mode) {
                DiscoveryMode.CARE -> "Hi! What kind of pet care are you looking for?"
                DiscoveryMode.PLAYMATES -> "Hi! Would your pet like to meet for a playdate?"
            }
            matches.put(candidate.id, JSONArray().put(
                JSONObject().put("id", "welcome-${candidate.id}").put("text", greeting)
                    .put("mine", false).put("sentAt", System.currentTimeMillis()),
            ))
            SwipeResult(candidate)
        } else SwipeResult()
    }

    override suspend fun connections(): List<Connection> = read {
        val matches = it.account().objectAt("matches")
        samples.filter { candidate -> matches.has(candidate.id) }.map { candidate ->
            val thread = matches.getJSONArray(candidate.id)
            Connection(candidate, thread.optJSONObject(thread.length() - 1)?.optString("text").orEmpty())
        }
    }

    override suspend fun messages(id: String): List<Message> = read {
        it.account().objectAt("matches").getJSONArray(id).mapItems(JSONObject::message)
    }

    override suspend fun sendMessage(id: String, clientId: String, text: String): List<Message> = write {
        require(text.isNotBlank() && text.length <= 1000) { "Write a message of up to 1,000 characters." }
        val thread = it.account().objectAt("matches").getJSONArray(id)
        if (thread.mapItems(JSONObject::message).none { message -> message.id == clientId }) {
            thread.put(JSONObject().put("id", clientId).put("text", text)
                .put("mine", true).put("sentAt", System.currentTimeMillis()))
        }
        thread.mapItems(JSONObject::message)
    }

    override suspend fun meetups(): List<Meetup> = write {
        val account = it.account()
        val own = account.getJSONObject("profile").profile()
        val matches = account.objectAt("matches")
        val plans = account.objectAt("meetups")
        samples.filter { sample -> matches.has(sample.id) }.forEach { sample ->
            val id = "demo-meetup-${sample.id}"
            if (!plans.has(id)) {
                val start = LocalDate.now().plusDays(1).atTime(17, 0)
                    .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                val playmate = DiscoveryMode.forPair(own.role, sample.role) == DiscoveryMode.PLAYMATES
                val title = if (playmate) "Meet for a playdate" else "Meet and talk about care"
                val plan = Meetup(id, sample.id, sample.title, title, "Cubbon Park, Bengaluru", start,
                    "Would this time work for you?", false, MeetupStatus.PROPOSED)
                plans.put(id, plan.json())
            }
        }
        plans.keys().asSequence().map { id -> plans.getJSONObject(id).meetup() }.toList()
    }

    override suspend fun proposeMeetup(draft: MeetupDraft): Meetup = write {
        val account = it.account()
        val plans = account.objectAt("meetups")
        val existing = plans.optJSONObject(draft.id)?.meetup()
        if (existing != null) {
            require(existing.proposedByMe && existing.contactId == draft.contactId &&
                existing.title == draft.title.trim() && existing.place == draft.place.trim() &&
                existing.startsAt == draft.startsAt && existing.note == draft.note.trim()) { "Refresh and try again." }
            return@write existing
        }
        require(draft.valid(System.currentTimeMillis())) { "Choose a future date and enter a title and meeting place." }
        val contact = samples.firstOrNull { sample -> sample.id == draft.contactId && account.objectAt("matches").has(sample.id) }
            ?: error("Choose one of your matches.")
        val plan = Meetup(draft.id, contact.id, contact.title, draft.title.trim(), draft.place.trim(), draft.startsAt,
            draft.note.trim(), true, MeetupStatus.PROPOSED)
        plans.put(plan.id, plan.json())
        plan
    }

    override suspend fun respondToMeetup(id: String, action: MeetupAction): Meetup = write {
        val plans = it.account().objectAt("meetups")
        val plan = plans.getJSONObject(id).meetup()
        require(action in plan.actions(System.currentTimeMillis())) { "This meetup has changed. Refresh and try again." }
        val updated = plan.copy(status = when (action) {
            MeetupAction.ACCEPT -> MeetupStatus.CONFIRMED
            MeetupAction.DECLINE -> MeetupStatus.DECLINED
            MeetupAction.CANCEL -> MeetupStatus.CANCELED
        })
        plans.put(id, updated.json())
        updated
    }

    private fun JSONObject.petJournal(): JSONObject {
        val account = account()
        require(account.getJSONObject("profile").profile().role == Role.OWNER) { "A pet owner profile is required." }
        return account.objectAt("journal")
    }

    override suspend fun journal(): List<JournalEntry> = read {
        val entries = it.petJournal()
        entries.keys().asSequence().map { id -> entries.getJSONObject(id).journalEntry() }.toList()
    }

    override suspend fun saveJournalEntry(entry: JournalEntry, editing: Boolean): JournalEntry = write {
        require(entry.valid(System.currentTimeMillis())) { "Check the activity date and note." }
        val entries = it.petJournal()
        val normalized = entry.copy(note = entry.note.trim())
        val existing = entries.optJSONObject(normalized.id)?.journalEntry()
        if (editing) require(existing != null) { "This journal entry is unavailable." }
        else require(existing == null || existing == normalized) { "This journal entry has changed." }
        entries.put(normalized.id, normalized.json())
        normalized
    }

    override suspend fun deleteJournalEntry(id: String) {
        write { it.petJournal().remove(id) }
    }

    override suspend fun signOut() {
        write { it.remove("session") }
    }

    private fun passwordKey(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, 600_000, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun decode(text: String) = Base64.decode(text, Base64.NO_WRAP)

    private val samples = listOf(
        Profile("maya", "Maya Rao", Role.CARETAKER, "Bengaluru", "", setOf("Dogs", "Small pets"),
            "Slow walks, sunny spots, and a lot of patience. I care for one household at a time so your pets can settle in at their own pace.", 0),
        Profile("arjun", "Arjun Shah", Role.CARETAKER, "Bengaluru", "", setOf("Cats", "Fish"),
            "I’m a cat person and a careful house sitter. Happy to follow feeding routines and send a photo after every visit.", 1),
        Profile("nisha", "Nisha Patel", Role.CARETAKER, "Bengaluru", "", setOf("Dogs", "Birds"),
            "I love early morning walks and helping shy pets warm up. Available for drop-ins and weekend sitting.", 2),
        Profile("maple", "Isha", Role.OWNER, "Bengaluru", "Maple", setOf("Dogs"),
            "Maple is a golden retriever who loves a slow sniff walk and gentle games of fetch.", 3, playmatesEnabled = true),
        Profile("miso", "Aarav", Role.OWNER, "Bengaluru", "Miso", setOf("Cats"),
            "Miso is a window watcher who takes her time meeting new people and pets.", 4, playmatesEnabled = true),
        Profile("pepper", "Riya", Role.OWNER, "Bengaluru", "Pepper", setOf("Dogs"),
            "Pepper loves puzzle toys, sunny nap spots, and running around with familiar dogs.", 5, playmatesEnabled = true),
    )
}
