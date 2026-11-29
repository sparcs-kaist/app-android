package org.sparcs.soap.friendsTests

import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.sparcs.soap.R
import org.sparcs.soap.app.domain.enums.otl.SemesterType
import org.sparcs.soap.app.domain.error.NetworkError
import org.sparcs.soap.app.domain.models.otl.FriendTimetableTerm
import org.sparcs.soap.app.domain.models.otl.Semester
import org.sparcs.soap.app.domain.models.otl.Timetable
import org.sparcs.soap.app.domain.models.otl.TimetableSharing
import org.sparcs.soap.app.domain.models.otl.TimetableSummary
import org.sparcs.soap.app.features.friends.event.FriendsListViewEvent
import org.sparcs.soap.app.features.friends.sharing.TimetableSharingViewModel
import org.sparcs.soap.app.features.friends.sharing.TimetableSharingViewModel.ListState
import org.sparcs.soap.app.features.friends.sharing.TimetableSharingViewModel.SharingState
import org.sparcs.soap.app.shared.mocks.otl.mockList
import org.sparcs.soap.buddyTestSupport.MockCrashlyticsService
import org.sparcs.soap.buddyTestSupport.RecordingAnalyticsService
import org.sparcs.soap.buddyTestSupport.useCase.MockTimetableSharingUseCase
import org.sparcs.soap.buddyTestSupport.useCase.MockTimetableUseCase
import org.sparcs.soap.testSupport.MainDispatcherRule

class TimetableSharingViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val base = Semester.mockList().first()
    private val spring = base.copy(year = 2026, semesterType = SemesterType.SPRING)
    private val autumn = base.copy(year = 2026, semesterType = SemesterType.AUTUMN)
    private val older = base.copy(year = 2024, semesterType = SemesterType.AUTUMN)
    private val unshared = base.copy(year = 2020, semesterType = SemesterType.SPRING)

    private val planA = TimetableSummary(4, "Plan A", 2026, SemesterType.AUTUMN)
    private val planB = TimetableSummary(9, "Plan B", 2026, SemesterType.AUTUMN)

    private lateinit var timetables: MockTimetableUseCase
    private lateinit var sharing: MockTimetableSharingUseCase
    private lateinit var analytics: RecordingAnalyticsService

    @Before
    fun setup() {
        timetables = MockTimetableUseCase()
        timetables.getSemestersResult = Result.success(listOf(older, unshared, spring, autumn))
        timetables.getCurrentSemesterResult = Result.success(autumn)
        sharing = MockTimetableSharingUseCase()
        sharing.fetchSharableTermsResult = Result.success(
            listOf(FriendTimetableTerm(2026, SemesterType.SPRING), FriendTimetableTerm(2024, SemesterType.AUTUMN))
        )
        sharing.fetchSharingResult = Result.success(TimetableSharing(listOf(planA, planB), sharedTimetableID = null))
        analytics = RecordingAnalyticsService()
    }

    private fun viewModel() = TimetableSharingViewModel(timetables, sharing, MockCrashlyticsService(), analytics)

    private fun TimetableSharingViewModel.shown(semester: Semester) =
        (sharings.value[semester.id] as SharingState.Loaded).sharing

    @Test
    fun `lists the semesters with something to share and the current one, newest first`() {
        val viewModel = viewModel()

        assertEquals(ListState.Loaded, viewModel.listState.value)
        assertEquals(listOf(autumn, spring, older), viewModel.semesters.value)
    }

    @Test
    fun `the current semester is optional`() {
        timetables.getCurrentSemesterResult = Result.failure(NetworkError.NoConnection())

        val viewModel = viewModel()

        assertEquals(listOf(spring, older), viewModel.semesters.value)
    }

    @Test
    fun `a failed list shows an error`() {
        sharing.fetchSharableTermsResult = Result.failure(NetworkError.NoConnection())

        assertTrue(viewModel().listState.value is ListState.Error)
    }

    @Test
    fun `sharing a timetable moves the choice and saves it`() {
        val viewModel = viewModel()
        viewModel.loadSharing(autumn)

        viewModel.share(9, autumn)

        assertEquals(9, viewModel.shown(autumn).sharedTimetableID)
        assertEquals(listOf<Pair<Int?, Semester>>(9 to autumn), sharing.shared)
        assertTrue(FriendsListViewEvent.SharedTimetableChanged in analytics.events)
    }

    @Test
    fun `choosing what is already shared sends nothing`() {
        val viewModel = viewModel()
        viewModel.loadSharing(autumn)

        viewModel.share(null, autumn)

        assertTrue(sharing.shared.isEmpty())
    }

    @Test
    fun `a refused change moves the choice back and says so`() {
        sharing.shareResult = Result.failure(NetworkError.NoConnection())
        val viewModel = viewModel()
        viewModel.loadSharing(autumn)

        viewModel.share(9, autumn)

        assertEquals(null, viewModel.shown(autumn).sharedTimetableID)
        assertEquals(R.string.timetable_sharing_error, viewModel.alertState.value?.titleResId)
        assertTrue(autumn.id !in viewModel.savingSemesters.value)
    }

    @Test
    fun `a choice waits for the one being saved`() {
        val gate = CompletableDeferred<Unit>()
        sharing.shareGate = gate
        val viewModel = viewModel()
        viewModel.loadSharing(autumn)

        viewModel.share(9, autumn)
        assertTrue(autumn.id in viewModel.savingSemesters.value)
        viewModel.share(4, autumn)
        gate.complete(Unit)

        assertEquals(listOf<Pair<Int?, Semester>>(9 to autumn), sharing.shared)
        assertEquals(9, viewModel.shown(autumn).sharedTimetableID)
        assertTrue(viewModel.savingSemesters.value.isEmpty())
    }

    @Test
    fun `a load that began before a choice can't undo it`() {
        val viewModel = viewModel()
        viewModel.loadSharing(autumn)
        val gate = CompletableDeferred<Unit>()
        sharing.fetchSharingGate = gate

        viewModel.loadSharing(autumn)
        viewModel.share(9, autumn)
        gate.complete(Unit)

        assertEquals(9, viewModel.shown(autumn).sharedTimetableID)
    }

    @Test
    fun `a load while a choice is saving is skipped`() {
        sharing.shareGate = CompletableDeferred()
        val viewModel = viewModel()
        viewModel.loadSharing(autumn)
        viewModel.share(9, autumn)
        val calls = sharing.fetchSharingCallCount

        viewModel.loadSharing(autumn)

        assertEquals(calls, sharing.fetchSharingCallCount)
    }

    @Test
    fun `previews load a timetable or the enrolled lectures, once each`() {
        val table = Timetable("9", emptyList())
        val enrolled = Timetable("mine", emptyList())
        timetables.getTableResult = Result.success(table)
        timetables.getMyTableResult = Result.success(enrolled)
        val viewModel = viewModel()

        viewModel.loadPreview(9, autumn)
        viewModel.loadPreview(null, autumn)
        timetables.getTableResult = Result.failure(IllegalStateException("fetched twice"))
        viewModel.loadPreview(9, autumn)

        assertEquals(table, viewModel.previews.value[TimetableSharingViewModel.previewKey(9, autumn)])
        assertEquals(enrolled, viewModel.previews.value[TimetableSharingViewModel.previewKey(null, autumn)])
    }

    @Test
    fun `a preview that can't load is an empty grid`() {
        timetables.getTableResult = Result.failure(NetworkError.NoConnection())
        val viewModel = viewModel()

        viewModel.loadPreview(9, autumn)

        assertNotNull(viewModel.previews.value[TimetableSharingViewModel.previewKey(9, autumn)])
        assertTrue(viewModel.previews.value.values.single().lectures.isEmpty())
    }

    @Test
    fun `a preview that couldn't load is fetched again next time`() {
        val table = Timetable("9", emptyList())
        timetables.getTableResult = Result.failure(NetworkError.NoConnection())
        val viewModel = viewModel()
        viewModel.loadPreview(9, autumn)

        timetables.getTableResult = Result.success(table)
        viewModel.loadPreview(9, autumn)

        assertEquals(table, viewModel.previews.value[TimetableSharingViewModel.previewKey(9, autumn)])
    }

    @Test
    fun `a refresh lasts until every loaded semester has answered again`() {
        val viewModel = viewModel()
        viewModel.loadSharing(autumn)
        val gate = CompletableDeferred<Unit>()
        sharing.fetchSharingGate = gate

        viewModel.refresh()
        assertTrue(viewModel.isRefreshing.value)
        gate.complete(Unit)

        assertFalse(viewModel.isRefreshing.value)
    }
}
