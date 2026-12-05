package com.ilovepets.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal class SessionExpired : IOException("Your session expired. Sign in again.")

class ApiRepository(context: Context, private val base: String) : PetsRepository {
    override val demo = false
    private val prefs = context.getSharedPreferences("api-session", Context.MODE_PRIVATE)
    private val token get() = prefs.getString("token", null)

    override suspend fun currentProfile(): Profile? = if (token == null) null else request("/me").profile()

    override suspend fun register(name: String, email: String, password: String, role: Role, mode: DiscoveryMode): Profile =
        authenticate("/register", credentials(email, password).put("name", name).put("role", role.name)
            .put("playmatesEnabled", role == Role.OWNER && mode == DiscoveryMode.PLAYMATES)
            .put("careEnabled", role != Role.OWNER || mode == DiscoveryMode.CARE))

    override suspend fun signIn(email: String, password: String): Profile =
        authenticate("/signin", credentials(email, password))

    private fun credentials(email: String, password: String) = JSONObject()
        .put("email", email.emailKey()).put("password", password)

    private suspend fun authenticate(route: String, data: JSONObject): Profile {
        val result = request(route, "POST", data, authenticated = false)
        prefs.edit().putString("token", result.getString("token")).apply()
        return result.getJSONObject("profile").profile()
    }

    override suspend fun saveProfile(profile: Profile) = request("/me", "PUT", profile.json()).profile()
    override suspend fun discover(mode: DiscoveryMode) =
        request("/discover?mode=${mode.name}").getJSONArray("profiles").mapItems(JSONObject::profile)

    override suspend fun swipe(mode: DiscoveryMode, profile: Profile, liked: Boolean): SwipeResult {
        val data = JSONObject().put("id", profile.id).put("liked", liked).put("mode", mode.name)
        return SwipeResult(request("/swipes", "POST", data).optJSONObject("match")?.profile())
    }

    override suspend fun connections() = request("/matches").getJSONArray("matches").mapItems {
        Connection(it.getJSONObject("profile").profile(), it.optString("lastMessage"))
    }

    override suspend fun messages(id: String) =
        request("/matches/$id/messages").getJSONArray("messages").mapItems(JSONObject::message)

    override suspend fun sendMessage(id: String, clientId: String, text: String) =
        request("/matches/$id/messages", "POST", JSONObject().put("id", clientId).put("text", text))
            .getJSONArray("messages").mapItems(JSONObject::message)

    override suspend fun meetups() = request("/meetups").getJSONArray("meetups").mapItems(JSONObject::meetup)

    override suspend fun proposeMeetup(draft: MeetupDraft) = request("/meetups", "POST", draft.json()).meetup()

    override suspend fun respondToMeetup(id: String, action: MeetupAction) =
        request("/meetups/$id", "PUT", JSONObject().put("action", action.name)).meetup()

    override suspend fun journal() = request("/journal").getJSONArray("entries").mapItems(JSONObject::journalEntry)

    override suspend fun saveJournalEntry(entry: JournalEntry, editing: Boolean) =
        if (editing) request("/journal/${entry.id}", "PUT", entry.json()).journalEntry()
        else request("/journal", "POST", entry.json()).journalEntry()

    override suspend fun deleteJournalEntry(id: String) {
        request("/journal/$id", "DELETE")
    }

    override suspend fun signOut() {
        if (token != null) request("/signout", "POST", JSONObject())
        prefs.edit().remove("token").apply()
    }

    private suspend fun request(
        route: String,
        method: String = "GET",
        data: JSONObject? = null,
        authenticated: Boolean = true,
    ): JSONObject = withContext(Dispatchers.IO) {
        val connection = URL("$base$route").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.setRequestProperty("Accept", "application/json")
            val session = if (authenticated) token else null
            session?.let { connection.setRequestProperty("Authorization", "Bearer $it") }
            if (data != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.use { it.write(data.toString().toByteArray(Charsets.UTF_8)) }
            }
            val status = connection.responseCode
            if (status == 401 && authenticated) {
                if (token == session) prefs.edit().remove("token").apply()
                throw SessionExpired()
            }
            val ok = status in 200..299
            val stream = if (ok) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val result = runCatching { JSONObject(body) }.getOrNull()
            if (!ok) error(result?.optString("error")?.takeIf(String::isNotBlank) ?: "The service is unavailable.")
            result ?: error("The service returned an invalid response.")
        } catch (e: SessionExpired) {
            throw e
        } catch (_: IOException) {
            error("Couldn’t reach iLovePets. Check your connection and try again.")
        } finally {
            connection.disconnect()
        }
    }
}
