package com.ilovepets.app.data

import org.json.JSONArray
import org.json.JSONObject

internal fun <T> JSONArray.mapItems(transform: (JSONObject) -> T): List<T> =
    List(length()) { transform(getJSONObject(it)) }

internal fun JSONObject.profile() = Profile(
    id = getString("id"),
    name = getString("name"),
    role = Role.valueOf(getString("role")),
    city = optString("city"),
    pet = optString("pet"),
    species = optJSONArray("species")?.let { a -> List(a.length()) { a.getString(it) }.toSet() }.orEmpty(),
    bio = optString("bio"),
    art = optInt("art", -1),
    photo = optString("photo"),
    playmatesEnabled = optBoolean("playmatesEnabled"),
    careEnabled = optBoolean("careEnabled", true),
)

internal fun Profile.json() = JSONObject()
    .put("id", id).put("name", name).put("role", role.name)
    .put("city", city).put("pet", pet).put("species", JSONArray(species.toList()))
    .put("bio", bio).put("art", art).put("photo", photo)
    .put("playmatesEnabled", playmatesEnabled).put("careEnabled", careEnabled)

internal fun JSONObject.message() = Message(
    getString("id"), getString("text"), getBoolean("mine"), getLong("sentAt"),
)

internal fun JSONObject.meetup() = Meetup(
    id = getString("id"), contactId = getString("contactId"), contactName = getString("contactName"),
    title = getString("title"), place = getString("place"), startsAt = getLong("startsAt"),
    note = optString("note"), proposedByMe = getBoolean("proposedByMe"),
    status = MeetupStatus.valueOf(getString("status")),
)

internal fun Meetup.json() = JSONObject()
    .put("id", id).put("contactId", contactId).put("contactName", contactName).put("title", title)
    .put("place", place).put("startsAt", startsAt).put("note", note)
    .put("proposedByMe", proposedByMe).put("status", status.name)

internal fun MeetupDraft.json() = JSONObject()
    .put("id", id).put("contactId", contactId).put("title", title.trim()).put("place", place.trim())
    .put("startsAt", startsAt).put("note", note.trim())

internal fun JSONObject.journalEntry() = JournalEntry(
    getString("id"), JournalKind.valueOf(getString("kind")), getLong("happenedAt"), optString("note"),
)

internal fun JournalEntry.json() = JSONObject()
    .put("id", id).put("kind", kind.name).put("happenedAt", happenedAt).put("note", note.trim())
