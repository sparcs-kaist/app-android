package org.sparcs.soap.app.domain.models.otl

import androidx.annotation.StringRes
import org.sparcs.soap.R

data class LectureSearchRequest(
    val semester: Semester,
    val keyword: String,
    val limit: Int,
    val offset: Int,
    val type: List<String>? = null,
    val department: List<Int>? = null,
    val level: List<String>? = null,
    val term: String? = null,
    val time: LectureTimeFilter = LectureTimeFilter(),
    val order: LectureSearchOrder = LectureSearchOrder.CODE,
)

/** How the server orders lecture search results. [value] is the `order` the OTL API takes. */
enum class LectureSearchOrder(val value: String, @get:StringRes val labelResId: Int) {
    /** Newest semester first, then by course code and section, as OTL has always listed them. */
    CODE("code", R.string.lecture_search_order_code),

    /** Most reviewed courses first. */
    POPULAR("popular", R.string.lecture_search_order_popular),

    /** Most enrolled lectures first. */
    STUDENT_COUNT("studentCount", R.string.lecture_search_order_student_count),
}
