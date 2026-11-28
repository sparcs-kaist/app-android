package org.sparcs.soap.app.networking.responseDTO.otl

import org.sparcs.soap.app.domain.enums.otl.SemesterType
import org.sparcs.soap.app.domain.models.otl.Friend
import org.sparcs.soap.app.domain.models.otl.FriendTimetable
import org.sparcs.soap.app.domain.models.otl.FriendTimetableTerm
import org.sparcs.soap.app.domain.models.otl.LectureFriends
import org.sparcs.soap.app.domain.models.otl.Timetable
import org.sparcs.soap.app.domain.models.otl.TimetableActivity
import org.sparcs.soap.app.domain.models.otl.TimetableSharing
import org.sparcs.soap.app.domain.models.otl.TimetableSummary

/**
 * `GET /api/v2/friends/{id}/timetables/shared/semesters` and
 * `GET /api/v2/timetables/shared/semesters`, which answer the same shape.
 */
data class SharedSemestersDTO(
    val semesters: List<Term>?,
) {
    data class Term(val year: Int, val semester: Int)

    /** Newest first, as the web lists them. */
    fun toModel(): List<FriendTimetableTerm> = semesters.orEmpty()
        .map { FriendTimetableTerm(it.year, SemesterType.fromRawValue(it.semester)) }
        .sortedDescending()
}

/**
 * `GET /api/v2/friends/{id}/timetables/shared?year&semester`, and the user's own
 * `GET /api/v2/timetables/shared?year&semester`.
 */
data class SharedTimetableDTO(
    val lectures: List<LectureDTO>?,
    val customBlocks: List<TimetableActivity>?,
    /** `timetable` for a timetable that was shared, `scholar` for the enrolled lectures. */
    val timetableType: String?,
    val name: String?,
) {
    fun toModel(friendID: Int, term: FriendTimetableTerm): FriendTimetable = FriendTimetable(
        term = term,
        source = if (timetableType == "timetable") FriendTimetable.Source.Shared(name.orEmpty())
            else FriendTimetable.Source.Enrolment,
        timetable = toTimetable(id = "friend-$friendID-${term.id}"),
    )

    fun toTimetable(id: String): Timetable = Timetable(
        id = id,
        lectures = lectures.orEmpty().map { it.toModel() },
        customBlocks = customBlocks.orEmpty(),
    )
}

/** `GET /api/v2/friends/lectures/{lectureId}/overlaps` */
data class LectureFriendsDTO(
    val sameLecture: List<Entry>?,
    val sameCourseOtherSemester: List<Entry>?,
) {
    data class Entry(
        val id: Int,
        val name: String,
        val isFavorite: Boolean,
        val timetable: TermDTO,
    ) {
        /** `id` is `null` for the friend's enrolled lectures. */
        data class TermDTO(val id: Int?, val year: Int, val semester: Int)

        fun toModel() = LectureFriends.Entry(
            // This endpoint doesn't say whether the friend is in class now.
            friend = Friend(id = id, name = name, isFavorite = isFavorite, hasScheduleNow = false),
            term = FriendTimetableTerm(timetable.year, SemesterType.fromRawValue(timetable.semester)),
        )
    }

    fun toModel() = LectureFriends(
        sameLecture = LectureFriends.ordered(sameLecture.orEmpty().map { it.toModel() }),
        sameCourse = LectureFriends.ordered(sameCourseOtherSemester.orEmpty().map { it.toModel() }),
    )
}

/**
 * `GET /api/v2/timetables?year&semester`, read for its sharing flags. Kept apart from
 * [TimetableSummaryListDTO] so the cached [TimetableSummary] doesn't change shape.
 */
data class TimetableSharingDTO(
    val timetables: List<Item>?,
) {
    data class Item(
        val id: Int,
        val name: String,
        val year: Int,
        val semester: Int,
        val timeTableOrder: Int?,
        val isShared: Boolean?,
    )

    fun toModel(): TimetableSharing {
        val ordered = timetables.orEmpty().sortedWith(compareBy({ it.timeTableOrder ?: 0 }, { it.id }))
        return TimetableSharing(
            timetables = ordered.map {
                TimetableSummary(id = it.id, title = it.name, year = it.year, semester = SemesterType.fromRawValue(it.semester))
            },
            sharedTimetableID = ordered.firstOrNull { it.isShared == true }?.id,
        )
    }
}

/** `GET /api/v2/timetables/by-semester`, read for the semesters the user has timetables in. */
data class TimetablesBySemesterDTO(
    val semesters: List<SharedSemestersDTO.Term>?,
) {
    fun toModel(): List<FriendTimetableTerm> = semesters.orEmpty()
        .map { FriendTimetableTerm(it.year, SemesterType.fromRawValue(it.semester)) }
}
