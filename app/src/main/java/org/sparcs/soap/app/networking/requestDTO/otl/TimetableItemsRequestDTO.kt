package org.sparcs.soap.app.networking.requestDTO.otl

import com.google.gson.annotations.SerializedName
import org.sparcs.soap.app.domain.models.otl.ActivityDraft
import org.sparcs.soap.app.domain.models.otl.TimetableItemChange

/**
 * The grouped body of `PATCH /api/v2/timetables/{id}/items`, as the web sends it. The server
 * applies deletes, then updates, then adds, all at once, and answers with the whole timetable.
 * Every group must be present, even when empty; the `{changes}` body is its legacy form.
 */
data class TimetableItemsRequestDTO(
    val adds: Adds,
    val deletes: Deletes,
    val updates: Updates,
) {
    data class Adds(val lectureIds: List<Int>, val customBlocks: List<ActivityDataDTO>)
    data class Deletes(val lectureIds: List<Int>, val customBlockIds: List<Int>)
    data class Updates(val customBlocks: List<ActivityDataDTO>)

    /** `times` carries every range and replaces a block's existing ones on update. */
    data class ActivityDataDTO(
        val id: Int? = null,
        @SerializedName("block_name") val title: String,
        @SerializedName("place") val location: String,
        val times: List<TimeDTO>,
    )

    data class TimeDTO(val day: Int, val begin: Int, val end: Int)

    companion object {
        fun of(changes: List<TimetableItemChange>): TimetableItemsRequestDTO {
            val addLectureIDs = mutableListOf<Int>()
            val addBlocks = mutableListOf<ActivityDataDTO>()
            val deleteLectureIDs = mutableListOf<Int>()
            val deleteBlockIDs = mutableListOf<Int>()
            val updateBlocks = mutableListOf<ActivityDataDTO>()

            for (change in changes) when (change) {
                is TimetableItemChange.AddLecture -> addLectureIDs += change.lectureID
                is TimetableItemChange.RemoveLecture -> deleteLectureIDs += change.lectureID
                is TimetableItemChange.AddActivity -> addBlocks += data(change.draft)
                is TimetableItemChange.UpdateActivity -> updateBlocks += data(change.draft, id = change.activityID)
                is TimetableItemChange.RemoveActivity -> deleteBlockIDs += change.activityID
            }

            return TimetableItemsRequestDTO(
                adds = Adds(addLectureIDs, addBlocks),
                deletes = Deletes(deleteLectureIDs, deleteBlockIDs),
                updates = Updates(updateBlocks),
            )
        }

        private fun data(draft: ActivityDraft, id: Int? = null) = ActivityDataDTO(
            id = id,
            title = draft.title.trim(),
            location = draft.location.trim(),
            times = draft.times.map { TimeDTO(it.day, it.begin, it.end) },
        )
    }
}
