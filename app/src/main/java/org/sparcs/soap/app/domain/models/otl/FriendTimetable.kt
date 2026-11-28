package org.sparcs.soap.app.domain.models.otl

import org.sparcs.soap.app.domain.enums.otl.SemesterType
import java.text.Collator

/** A semester someone has a timetable for: one they shared, or the lectures they enrolled in. */
data class FriendTimetableTerm(
    val year: Int,
    val semester: SemesterType,
) : Comparable<FriendTimetableTerm> {
    val id: String get() = "$year-${semester.intValue}"

    override fun compareTo(other: FriendTimetableTerm): Int =
        compareValuesBy(this, other, { it.year }, { it.semester.intValue })
}

/** What a friend shows their friends for one semester. */
data class FriendTimetable(
    val term: FriendTimetableTerm,
    val source: Source,
    val timetable: Timetable,
) {
    sealed interface Source {
        /** A timetable the friend chose to share, by its name. */
        data class Shared(val name: String) : Source

        /** The friend's enrolled lectures, shown when they haven't shared a timetable that semester. */
        data object Enrolment : Source
    }
}

/** Friends who take a lecture, or took its course in another semester. */
data class LectureFriends(
    val sameLecture: List<Entry>,
    val sameCourse: List<Entry>,
) {
    /** A friend, and the semester whose timetable shows the lecture or course. */
    data class Entry(
        val friend: Friend,
        val term: FriendTimetableTerm,
    )

    val isEmpty: Boolean get() = sameLecture.isEmpty() && sameCourse.isEmpty()

    companion object {
        /** Favourites first, then the most recent semester, then by name so the order holds still. */
        fun ordered(entries: List<Entry>): List<Entry> {
            val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
            return entries.sortedWith(
                compareByDescending<Entry> { it.friend.isFavorite }
                    .thenByDescending { it.term }
                    .thenComparator { lhs, rhs -> collator.compare(lhs.friend.name, rhs.friend.name) }
            )
        }
    }
}

/** Which of a semester's timetables the user's friends see. */
data class TimetableSharing(
    /** The semester's own timetables, in the user's order. */
    val timetables: List<TimetableSummary>,
    /** The timetable friends see, or `null` when they see the user's enrolled lectures. */
    val sharedTimetableID: Int?,
) {
    fun sharing(timetableID: Int?): TimetableSharing = copy(sharedTimetableID = timetableID)
}
