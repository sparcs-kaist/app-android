package org.sparcs.soap.app.features.lectureSearch.event

import org.sparcs.soap.app.domain.enums.Event

sealed class LectureSearchViewEvent : Event {
    data object LecturesSearched : LectureSearchViewEvent()
    data object OrderChanged : LectureSearchViewEvent()

    override val source: String
        get() = "LectureSearchView"

    override val name: String
        get() = when (this) {
            is LecturesSearched -> "lectures_searched"
            is OrderChanged -> "lecture_search_order_changed"
        }

    override val parameters: Map<String, Any>
        get() = mapOf("source" to source)
}