package org.sparcs.soap.app.networking.responseDTO.otl

import com.google.gson.annotations.SerializedName
import org.sparcs.soap.app.domain.models.otl.Timetable
import org.sparcs.soap.app.domain.models.otl.TimetableActivity


/**
 * A timetable's lectures and custom blocks, as `GET /timetables/{id}/items`, the items PATCH,
 * `my-timetable` and the shared timetable endpoints all answer.
 */
data class TimetableDTO(
    @SerializedName("lectures")
    val lectures: List<LectureDTO>,

    /** Absent from older responses; `my-timetable` sends it empty. */
    @SerializedName("customBlocks")
    val customBlocks: List<TimetableActivity>? = null,
) {
    fun toModel(id: String): Timetable {
        return Timetable(
            id = id,
            lectures = lectures.map { it.toModel() },
            customBlocks = customBlocks.orEmpty(),
        )
    }
}
