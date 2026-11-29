package org.sparcs.soap.timetableTests

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.sparcs.soap.app.domain.helpers.TimetableSelectionStore
import org.sparcs.soap.app.domain.models.otl.Semester
import org.sparcs.soap.app.shared.mocks.otl.mockList
import org.sparcs.soap.wearable.isWatchTimetable

@RunWith(RobolectricTestRunner::class)
class WatchTimetableSelectionTest {
    private val store get() = TimetableSelectionStore(RuntimeEnvironment.getApplication())
    private val semesters = Semester.mockList().take(2)
    private val current = semesters.last()
    private val past = semesters.first()

    @Before fun reset() = store.clear()

    @Test fun watchFollowsTheCurrentSemestersChoiceNotTheSemesterViewedLast() {
        store.save(current, 5)
        store.save(past, 6)

        assertTrue(isWatchTimetable(store, null, 5, current))
        assertFalse(isWatchTimetable(store, null, 6, current))
        assertFalse(isWatchTimetable(store, current, null, current))
    }

    @Test fun withoutAChoiceTheWatchShowsTheCurrentAcademicTimetable() {
        store.save(past, 6)

        assertTrue(isWatchTimetable(store, current, null, current))
        assertFalse(isWatchTimetable(store, past, null, current))
        assertFalse(isWatchTimetable(store, null, 6, current))
    }

    @Test fun beforeTheCurrentSemesterIsKnownTheWatchFollowsTheSemesterViewedLast() {
        store.save(past, 6)

        assertTrue(isWatchTimetable(store, null, 6, null))
        assertFalse(isWatchTimetable(store, current, null, null))
    }
}
