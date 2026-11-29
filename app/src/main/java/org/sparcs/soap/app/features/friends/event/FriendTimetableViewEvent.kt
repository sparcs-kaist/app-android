package org.sparcs.soap.app.features.friends.event

import org.sparcs.soap.app.domain.enums.Event

sealed class FriendTimetableViewEvent : Event {
    data object TimetableLoaded : FriendTimetableViewEvent()
    data object SemesterChanged : FriendTimetableViewEvent()
    data object LectureOpened : FriendTimetableViewEvent()
    data object FavoriteToggled : FriendTimetableViewEvent()

    override val source: String
        get() = "FriendTimetableView"

    override val name: String
        get() = when (this) {
            is TimetableLoaded -> "friend_timetable_loaded"
            is SemesterChanged -> "friend_timetable_semester_changed"
            is LectureOpened -> "friend_timetable_lecture_opened"
            is FavoriteToggled -> "friend_timetable_favorite_toggled"
        }

    override val parameters: Map<String, Any>
        get() = mapOf("source" to source)
}
