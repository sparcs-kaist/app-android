package org.sparcs.soap.friendsTests

import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.sparcs.soap.R
import org.sparcs.soap.app.domain.enums.otl.SemesterType
import org.sparcs.soap.app.domain.error.NetworkError
import org.sparcs.soap.app.domain.models.otl.FriendTimetable
import org.sparcs.soap.app.domain.models.otl.FriendTimetableTerm
import org.sparcs.soap.app.domain.models.otl.Lecture
import org.sparcs.soap.app.domain.models.otl.Semester
import org.sparcs.soap.app.domain.models.otl.Timetable
import org.sparcs.soap.app.shared.mocks.otl.mockList
import org.sparcs.soap.app.features.friends.FriendTimetableViewModel
import org.sparcs.soap.app.features.friends.FriendTimetableViewModel.ViewState
import org.sparcs.soap.app.features.friends.event.FriendTimetableViewEvent
import org.sparcs.soap.buddyTestSupport.MockCrashlyticsService
import org.sparcs.soap.buddyTestSupport.RecordingAnalyticsService
import org.sparcs.soap.buddyTestSupport.useCase.MockFriendUseCase
import org.sparcs.soap.buddyTestSupport.useCase.MockTimetableSharingUseCase
import org.sparcs.soap.buddyTestSupport.useCase.MockTimetableUseCase
import org.sparcs.soap.testSupport.MainDispatcherRule

class FriendTimetableViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val autumn = FriendTimetableTerm(2026, SemesterType.AUTUMN)
    private val spring = FriendTimetableTerm(2026, SemesterType.SPRING)
    private lateinit var useCase: MockFriendUseCase
    private lateinit var analytics: RecordingAnalyticsService
    private lateinit var sharing: MockTimetableSharingUseCase
    private lateinit var timetable: MockTimetableUseCase

    @Before
    fun setup() {
        useCase = MockFriendUseCase()
        useCase.fetchSharedTimetableTermsResult = Result.success(listOf(autumn, spring))
        analytics = RecordingAnalyticsService()
        sharing = MockTimetableSharingUseCase()
        timetable = MockTimetableUseCase()
    }

    private fun viewModel(vararg args: Pair<String, Any?>) = FriendTimetableViewModel(
        SavedStateHandle(mapOf("friendId" to 7, "name" to "Sujin") + args),
        useCase,
        sharing,
        timetable,
        MockCrashlyticsService(),
        analytics,
    )

    @Test
    fun `opens on the newest semester`() {
        val viewModel = viewModel()

        assertEquals("Sujin", viewModel.friendName)
        assertEquals(listOf(autumn, spring), viewModel.terms.value)
        assertEquals(autumn, viewModel.selectedTerm.value)
        assertEquals(autumn, (viewModel.state.value as ViewState.Loaded).timetable.term)
        assertFalse(viewModel.isLoadingTimetable.value)
        assertTrue(FriendTimetableViewEvent.TimetableLoaded in analytics.events)
    }

    private fun currentSemester(term: FriendTimetableTerm) =
        Semester.mockList().first().copy(year = term.year, semesterType = term.semester)

    @Test
    fun `opens on the current semester`() {
        timetable.getCurrentSemesterResult = Result.success(currentSemester(spring))
        val viewModel = viewModel()

        assertEquals(spring, viewModel.selectedTerm.value)
        assertEquals(listOf(spring), useCase.fetchedSharedTimetableTerms)
    }

    @Test
    fun `a current semester the friend has no timetable for falls back to the newest`() {
        timetable.getCurrentSemesterResult = Result.success(currentSemester(FriendTimetableTerm(2027, SemesterType.SPRING)))

        assertEquals(autumn, viewModel().selectedTerm.value)
    }

    @Test
    fun `an unreadable current semester falls back to the newest`() {
        timetable.getCurrentSemesterResult = Result.failure(NetworkError.NoConnection())

        assertEquals(autumn, viewModel().selectedTerm.value)
    }

    @Test
    fun `a given semester wins over the current one`() {
        timetable.getCurrentSemesterResult = Result.success(currentSemester(spring))

        assertEquals(autumn, viewModel("year" to 2026, "semester" to 3).selectedTerm.value)
    }

    @Test
    fun `opens on the semester it was given`() {
        val viewModel = viewModel("year" to 2026, "semester" to 1)

        assertEquals(spring, viewModel.selectedTerm.value)
        assertEquals(listOf(spring), useCase.fetchedSharedTimetableTerms)
    }

    @Test
    fun `a given semester the friend has no timetable for falls back to the newest`() {
        val viewModel = viewModel("year" to 2019, "semester" to 3)

        assertEquals(autumn, viewModel.selectedTerm.value)
    }

    @Test
    fun `selecting a semester shows its timetable`() {
        val viewModel = viewModel()

        viewModel.select(spring)

        assertEquals(spring, (viewModel.state.value as ViewState.Loaded).timetable.term)
        assertEquals(listOf(autumn, spring), useCase.fetchedSharedTimetableTerms)
        assertTrue(FriendTimetableViewEvent.SemesterChanged in analytics.events)
    }

    @Test
    fun `selecting the shown or an unknown semester does nothing`() {
        val viewModel = viewModel()

        viewModel.select(autumn)
        viewModel.select(FriendTimetableTerm(2019, SemesterType.AUTUMN))

        assertEquals(listOf(autumn), useCase.fetchedSharedTimetableTerms)
    }

    @Test
    fun `no semesters is empty`() {
        useCase.fetchSharedTimetableTermsResult = Result.success(emptyList())

        val viewModel = viewModel()

        assertEquals(ViewState.Empty, viewModel.state.value)
        assertNull(viewModel.selectedTerm.value)
    }

    @Test
    fun `a failed load shows an error and a reload recovers`() {
        useCase.fetchSharedTimetableTermsResult = Result.failure(NetworkError.NoConnection())
        val viewModel = viewModel()
        assertTrue(viewModel.state.value is ViewState.Error)

        useCase.fetchSharedTimetableTermsResult = Result.success(listOf(autumn))
        viewModel.load()

        assertTrue(viewModel.state.value is ViewState.Loaded)
    }

    @Test
    fun `the source says whether the friend shared a timetable`() {
        useCase.fetchSharedTimetableResult = Result.success(
            FriendTimetable(autumn, FriendTimetable.Source.Shared("Plan B"), Timetable("t", emptyList()))
        )

        val viewModel = viewModel()

        assertEquals(FriendTimetable.Source.Shared("Plan B"), (viewModel.state.value as ViewState.Loaded).timetable.source)
    }

    @Test
    fun `lectures the user shares that semester are marked`() {
        val lectures = Lecture.mockList().take(3)
        useCase.fetchSharedTimetableResult = Result.success(
            FriendTimetable(autumn, FriendTimetable.Source.Enrolment, Timetable("t", lectures))
        )
        sharing.sharedTimetables = mapOf(autumn to Result.success(Timetable("mine", listOf(lectures[1], Lecture.mockList().last()))))

        val viewModel = viewModel()

        assertEquals(setOf(lectures[1].id), viewModel.sharedLectureIDs.value)
    }

    @Test
    fun `nothing is marked when the user's side can't be read`() {
        useCase.fetchSharedTimetableResult = Result.success(
            FriendTimetable(autumn, FriendTimetable.Source.Enrolment, Timetable("t", Lecture.mockList().take(3)))
        )
        sharing.sharedTimetables = mapOf(autumn to Result.failure(NetworkError.NoConnection()))

        val viewModel = viewModel()

        assertTrue(viewModel.state.value is ViewState.Loaded)
        assertTrue(viewModel.sharedLectureIDs.value.isEmpty())
    }

    @Test
    fun `switching semesters compares with that semester`() {
        val lecture = Lecture.mockList().first()
        useCase.fetchSharedTimetableResult = Result.success(
            FriendTimetable(autumn, FriendTimetable.Source.Enrolment, Timetable("t", listOf(lecture)))
        )
        sharing.sharedTimetables = mapOf(autumn to Result.success(Timetable("mine", listOf(lecture))))
        val viewModel = viewModel()
        assertEquals(setOf(lecture.id), viewModel.sharedLectureIDs.value)

        viewModel.select(spring)

        assertTrue(viewModel.sharedLectureIDs.value.isEmpty())
    }

    @Test
    fun `starring a friend saves it and says so`() {
        val viewModel = viewModel("favorite" to false)
        var changed = false

        viewModel.toggleFavorite { changed = true }

        assertTrue(viewModel.isFavorite.value)
        assertEquals(7 to true, useCase.lastFavorite)
        assertTrue(changed)
        assertTrue(FriendTimetableViewEvent.FavoriteToggled in analytics.events)
    }

    @Test
    fun `a refused star moves back and says why`() {
        useCase.setFavoriteResult = Result.failure(NetworkError.NoConnection())
        val viewModel = viewModel("favorite" to true)
        var changed = false

        viewModel.toggleFavorite { changed = true }

        assertTrue(viewModel.isFavorite.value)
        assertFalse(changed)
        assertEquals(R.string.friends_error_title, viewModel.alertState.value?.titleResId)
        viewModel.dismissAlert()
        assertNull(viewModel.alertState.value)
    }
}
