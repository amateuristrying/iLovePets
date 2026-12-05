package com.ilovepets.app.data

enum class MeetupStatus(val label: String) {
    PROPOSED("Awaiting reply"), CONFIRMED("Confirmed"), DECLINED("Declined"), CANCELED("Canceled"),
}

enum class MeetupAction { ACCEPT, DECLINE, CANCEL }

data class Meetup(
    val id: String,
    val contactId: String,
    val contactName: String,
    val title: String,
    val place: String,
    val startsAt: Long,
    val note: String,
    val proposedByMe: Boolean,
    val status: MeetupStatus,
) {
    fun label(now: Long): String = when {
        startsAt <= now && status == MeetupStatus.PROPOSED -> "Expired"
        startsAt <= now && status == MeetupStatus.CONFIRMED -> "Past meetup"
        status == MeetupStatus.PROPOSED && !proposedByMe -> "Needs your reply"
        else -> status.label
    }

    fun actions(now: Long): List<MeetupAction> {
        if (startsAt <= now) return emptyList()
        return when (status) {
            MeetupStatus.PROPOSED -> if (proposedByMe) listOf(MeetupAction.CANCEL)
                else listOf(MeetupAction.ACCEPT, MeetupAction.DECLINE)
            MeetupStatus.CONFIRMED -> listOf(MeetupAction.CANCEL)
            MeetupStatus.DECLINED, MeetupStatus.CANCELED -> emptyList()
        }
    }

    fun isPast(now: Long) = startsAt <= now || status == MeetupStatus.DECLINED || status == MeetupStatus.CANCELED
}

data class MeetupDraft(
    val id: String,
    val contactId: String,
    val title: String,
    val place: String,
    val startsAt: Long,
    val note: String,
) {
    fun valid(now: Long) = contactId.isNotBlank() && title.trim().length in 2..60 &&
        place.trim().length in 2..120 && startsAt > now &&
        startsAt - now <= 365L * 24 * 60 * 60 * 1000 && note.trim().length <= 400
}

enum class JournalKind(val label: String, val icon: String) {
    WALK("Walk", "paw"), MEAL("Meal", "bowl"), PLAY("Play", "heart"), GROOMING("Grooming", "spark"), NOTE("Note", "note"),
}

data class JournalEntry(
    val id: String,
    val kind: JournalKind,
    val happenedAt: Long,
    val note: String,
) {
    fun valid(now: Long) = happenedAt > 0 && happenedAt <= now + 5 * 60 * 1000 &&
        note.trim().length <= 600 && (kind != JournalKind.NOTE || note.isNotBlank())
}
