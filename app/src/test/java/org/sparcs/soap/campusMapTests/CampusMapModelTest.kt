package org.sparcs.soap.campusMapTests

import org.junit.Assert.*
import org.junit.Test
import org.sparcs.soap.app.features.campusMap.*
import java.time.LocalDateTime

class CampusMapModelTest {
    private val origin = CampusCoordinate(36.37225, 127.36045)
    private fun place() = CampusPlace("N11", "학생식당", "Cafeteria", CampusCategory.Cafeteria,
        36.373643, 127.359197, code = "N11", keywords = listOf("카마", "Kaimaru"))

    @Test fun aliasesCodesAndEnglishAreSearchable() {
        assertTrue(place().matches(" 카마 "))
        assertTrue(place().matches("n11"))
        assertTrue(place().matches("kaimaru"))
        assertFalse(place().matches("E11"))
    }
    @Test fun closingTimeIsExclusiveAndLunchBreakIsClosed() {
        val place = place().copy(hours = listOf(CampusDayHours(1,
            listOf(CampusHoursInterval(540, 720), CampusHoursInterval(780, 1080)))))
        val monday = LocalDateTime.of(2026, 11, 16, 11, 45)
        assertEquals(CampusOpeningState.ClosingSoon, place.openingState(monday))
        assertEquals(CampusOpeningState.Closed, place.openingState(monday.withHour(12).withMinute(0)))
        assertEquals(CampusOpeningState.Open, place.openingState(monday.withHour(13).withMinute(0)))
    }
    @Test fun shuttleRollsPastWeekendAndHonorsStopOffset() {
        val timetable = CampusOlevTimetable(listOf(520, 535), listOf(CampusOlevStop("OV3", 4, emptyList())))
        val friday = LocalDateTime.of(2026, 11, 20, 23, 0)
        assertEquals(LocalDateTime.of(2026, 11, 23, 8, 44), timetable.upcoming("OV3", friday).first())
        assertTrue(timetable.upcoming("missing", friday).isEmpty())
        assertTrue(timetable.busPositions(friday.plusDays(1)).isEmpty())
    }
    @Test fun editingReviewReplacesOwnReviewAndPreservesOtherReviews() {
        val other = CampusReview("other", "N11", "다른 사용자", 4, "예시")
        val model = CampusMapViewModel(CampusMapData(listOf(place()), origin, reviews = listOf(other)))
        model.saveReview("N11", 0, "잘못된 별점", emptyList())
        assertEquals(listOf(other), model.reviews)
        model.saveReview("N11", 3, " 첫 리뷰 ", emptyList())
        model.saveReview("N11", 5, "수정 리뷰", emptyList())
        assertEquals(2, model.reviews.size)
        assertEquals("수정 리뷰", model.reviews.single { it.isMine }.text)
        model.deleteReview("N11")
        assertEquals(listOf(other), model.reviews)
    }
}
