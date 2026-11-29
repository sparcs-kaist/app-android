package org.sparcs.soap.timetableTests

import android.content.Context
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.sparcs.soap.R
import org.sparcs.soap.app.domain.helpers.TimetableSelectionStore
import org.sparcs.soap.app.domain.models.otl.ActivityDraft
import org.sparcs.soap.app.domain.models.otl.ActivityTime
import org.sparcs.soap.app.domain.models.otl.Lecture
import org.sparcs.soap.app.domain.models.otl.Semester
import org.sparcs.soap.app.domain.models.otl.TableDuplication
import org.sparcs.soap.app.domain.models.otl.Timetable
import org.sparcs.soap.app.domain.models.otl.TimetableActivity
import org.sparcs.soap.app.domain.models.otl.TimetableCreation
import org.sparcs.soap.app.domain.models.otl.TimetableItemChange
import org.sparcs.soap.app.domain.models.otl.TimetableSummary
import org.sparcs.soap.app.domain.usecases.otl.TimetableUseCaseProtocol
import org.sparcs.soap.app.features.timetable.TimetableViewModel
import org.sparcs.soap.app.shared.mocks.otl.mock
import org.sparcs.soap.app.shared.mocks.otl.mockList
import org.sparcs.soap.app.shared.tips.TimetableOnboarding
import org.sparcs.soap.app.shared.tips.TipStore
import org.sparcs.soap.buddyTestSupport.MockAnalyticsService
import org.sparcs.soap.buddyTestSupport.MockCrashlyticsService
import org.sparcs.soap.buddyTestSupport.helper.testTipStore
import org.sparcs.soap.buddyTestSupport.useCase.MockTimetableUseCase
import org.sparcs.soap.testSupport.MainDispatcherRule

@RunWith(RobolectricTestRunner::class)
class TimetableViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var mockTimetableUseCase: MockTimetableUseCase
    private lateinit var viewModel: TimetableViewModel
    private lateinit var tipStore: TipStore
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before
    fun setup() {
        TimetableSelectionStore(context).clear()
        mockTimetableUseCase = MockTimetableUseCase()
        tipStore = testTipStore(context)
    }

    private fun createViewModel(useCase: TimetableUseCaseProtocol = mockTimetableUseCase) {
        viewModel = TimetableViewModel(
            timetableUseCase = useCase,
            crashlyticsService = MockCrashlyticsService(),
            analyticsService = MockAnalyticsService(),
            context = context,
            tipStore = tipStore,
        )
    }

    @Test
    fun `overlapping lecture edits load the table afresh instead of trusting either answer`() = runTest {
        val lecture = Lecture.mock()
        val other = lecture.copy(id = lecture.id + 1)
        val fresh = Timetable("5", listOf(other))
        var reads = 0
        val addGate = CompletableDeferred<Unit>()
        val useCase = object : TimetableUseCaseProtocol by mockTimetableUseCase {
            override suspend fun getTable(id: Int, forceRefresh: Boolean): Timetable {
                reads += 1
                // The add's own check reads an empty table; the reload after the edits reads the server's.
                return if (addGate.isCompleted) fresh else Timetable("5", emptyList())
            }
            override suspend fun updateItems(timetableID: Int, changes: List<TimetableItemChange>): Timetable {
                addGate.await()
                return Timetable("5", listOf(lecture))
            }
            override suspend fun deleteLecture(timetableID: Int, lectureID: Int) = Timetable("5", emptyList())
        }
        createViewModel(useCase)
        viewModel.selectTimetable(5)
        val readsBefore = reads

        viewModel.addLecture(lecture)
        viewModel.deleteLecture(other)
        addGate.complete(Unit)

        assertEquals(fresh, viewModel.selectedTimetable.value)
        assertTrue(reads > readsBefore + 1)
    }

    @Test
    fun `a lecture edit on its own shows the server's answer without reloading`() = runTest {
        val lecture = Lecture.mock()
        val answered = Timetable("5", emptyList())
        var reads = 0
        val useCase = object : TimetableUseCaseProtocol by mockTimetableUseCase {
            override suspend fun getTable(id: Int, forceRefresh: Boolean): Timetable {
                reads += 1
                return Timetable("5", listOf(lecture))
            }
            override suspend fun deleteLecture(timetableID: Int, lectureID: Int) = answered
        }
        createViewModel(useCase)
        viewModel.selectTimetable(5)
        val readsBefore = reads

        viewModel.deleteLecture(lecture)

        assertEquals(answered, viewModel.selectedTimetable.value)
        assertEquals(readsBefore, reads)
    }

    @Test
    fun `adding a conflicting lecture replaces only overlapping items in one batch`() = runTest {
        val original = Lecture.mock()
        val slot = original.classes.first().copy(begin = 600, end = 660)
        val replacement = original.copy(id = 901, classes = listOf(slot))
        val overlapping = original.copy(id = 902, classes = listOf(slot))
        val adjacent = original.copy(id = 903, classes = listOf(slot.copy(begin = 660, end = 720)))
        val activity = TimetableActivity(904, "Meeting", "", slot.day.value, 630, 690)
        val table = Timetable("5", listOf(overlapping, adjacent), listOf(activity))
        val useCase = object : TimetableUseCaseProtocol by mockTimetableUseCase {
            override suspend fun getTable(id: Int, forceRefresh: Boolean) = table
        }
        createViewModel(useCase)
        viewModel.selectTimetable(5)
        viewModel.setCandidateLecture(replacement)

        viewModel.addLecture(replacement)

        assertEquals(
            listOf(
                listOf(
                    TimetableItemChange.RemoveActivity(904),
                    TimetableItemChange.RemoveLecture(902),
                    TimetableItemChange.AddLecture(901),
                )
            ),
            mockTimetableUseCase.updatedItems,
        )
        assertNull(viewModel.candidateLecture.value)
    }

    @Test
    fun `an activity on another of its days still conflicts with an added lecture`() = runTest {
        val original = Lecture.mock()
        val slot = original.classes.first().copy(begin = 600, end = 660)
        val replacement = original.copy(id = 901, classes = listOf(slot))
        val elsewhere = (slot.day.value + 1) % 7
        val activity = TimetableActivity(
            904, "Gym", "", listOf(ActivityTime(elsewhere, 600, 660), ActivityTime(slot.day.value, 630, 690))
        )
        val table = Timetable("5", emptyList(), listOf(activity))
        val useCase = object : TimetableUseCaseProtocol by mockTimetableUseCase {
            override suspend fun getTable(id: Int, forceRefresh: Boolean) = table
        }
        createViewModel(useCase)
        viewModel.selectTimetable(5)

        viewModel.addLecture(replacement)

        assertEquals(
            listOf(listOf(TimetableItemChange.RemoveActivity(904), TimetableItemChange.AddLecture(901))),
            mockTimetableUseCase.updatedItems,
        )
    }

    @Test
    fun `a failed replacement batch makes no further changes and shows an alert`() = runTest {
        val original = Lecture.mock()
        val slot = original.classes.first().copy(begin = 600, end = 660)
        val replacement = original.copy(id = 901, classes = listOf(slot))
        val overlapping = original.copy(id = 902, classes = listOf(slot))
        val calls = mutableListOf<String>()
        val useCase = object : TimetableUseCaseProtocol by mockTimetableUseCase {
            override suspend fun getTable(id: Int, forceRefresh: Boolean) = Timetable("5", listOf(overlapping))
            override suspend fun updateItems(timetableID: Int, changes: List<TimetableItemChange>): Timetable {
                calls += "batch:${changes.size}"
                throw IllegalStateException("Batch failed")
            }
            override suspend fun addLecture(timetableID: Int, lectureID: Int): Timetable { calls += "add:$lectureID"; return Timetable("5", emptyList()) }
            override suspend fun deleteLecture(timetableID: Int, lectureID: Int): Timetable { calls += "delete:$lectureID"; return Timetable("5", emptyList()) }
            override suspend fun saveActivity(timetableID: Int, activityID: Int?, draft: ActivityDraft): Timetable {
                calls += "save"
                return Timetable("5", emptyList())
            }
        }
        createViewModel(useCase)
        viewModel.selectTimetable(5)
        viewModel.setCandidateLecture(replacement)

        viewModel.addLecture(replacement)

        assertEquals(listOf("batch:2"), calls)
        assertTrue(viewModel.isAlertPresented)
        assertEquals(replacement, viewModel.candidateLecture.value)
    }

    @Test
    fun `adding an already contained lecture makes no changes`() = runTest {
        val lecture = Lecture.mock()
        var changed = false
        val useCase = object : TimetableUseCaseProtocol by mockTimetableUseCase {
            override suspend fun getTable(id: Int, forceRefresh: Boolean) = Timetable("5", listOf(lecture))
            override suspend fun deleteLecture(timetableID: Int, lectureID: Int): Timetable { changed = true; return Timetable("5", emptyList()) }
            override suspend fun addLecture(timetableID: Int, lectureID: Int): Timetable { changed = true; return Timetable("5", emptyList()) }
        }
        createViewModel(useCase)
        viewModel.selectTimetable(5)
        viewModel.addLecture(lecture)
        assertFalse(changed)
    }

    @Test
    fun `conflicts added elsewhere block the add instead of being deleted`() = runTest {
        val lecture = Lecture.mock()
        val unseen = lecture.copy(id = lecture.id + 1)
        var table = Timetable("5", emptyList())
        val calls = mutableListOf<String>()
        val useCase = object : TimetableUseCaseProtocol by mockTimetableUseCase {
            override suspend fun getTable(id: Int, forceRefresh: Boolean) = table
            override suspend fun deleteLecture(timetableID: Int, lectureID: Int): Timetable { calls += "delete:$lectureID"; return Timetable("5", emptyList()) }
            override suspend fun addLecture(timetableID: Int, lectureID: Int): Timetable { calls += "add:$lectureID"; return Timetable("5", emptyList()) }
        }
        createViewModel(useCase)
        viewModel.selectTimetable(5)
        table = Timetable("5", listOf(unseen))

        viewModel.addLecture(lecture)

        assertTrue(calls.isEmpty())
        assertTrue(viewModel.isAlertPresented)
        assertEquals(R.string.timetable_changed_title, viewModel.alertState?.titleResId)
        assertEquals(listOf(unseen), viewModel.selectedTimetable.value?.lectures)
    }

    @Test
    fun `a lecture added elsewhere is shown instead of silently ignored`() = runTest {
        val lecture = Lecture.mock()
        var table = Timetable("5", emptyList())
        val useCase = object : TimetableUseCaseProtocol by mockTimetableUseCase {
            override suspend fun getTable(id: Int, forceRefresh: Boolean) = table
        }
        createViewModel(useCase)
        viewModel.selectTimetable(5)
        viewModel.setCandidateLecture(lecture)
        table = Timetable("5", listOf(lecture))

        viewModel.addLecture(lecture)

        assertNull(viewModel.candidateLecture.value)
        assertEquals(true, viewModel.selectedTimetable.value?.contains(lecture))
        assertFalse(viewModel.isAlertPresented)
    }

    @Test
    fun `fetchData populates semesters and loads my table`() = runTest {
        val semesters = Semester.mockList()
        mockTimetableUseCase.getSemestersResult = Result.success(semesters)
        mockTimetableUseCase.getCurrentSemesterResult = Result.success(semesters.first())

        createViewModel()

        assertEquals(semesters, viewModel.semesters.value)
        assertEquals(semesters.first(), viewModel.selectedSemester.value)
        assertNotNull(viewModel.selectedTimetable.value)
        assertFalse(viewModel.isLoading.value)
    }

    @Test
    fun `fetchData failure shows inline status`() = runTest {
        mockTimetableUseCase.getSemestersResult = Result.failure(Exception("Test failure"))

        createViewModel()

        assertFalse(viewModel.isAlertPresented)
        assertTrue(viewModel.loadState.value.refreshFailed)
        assertFalse(viewModel.isLoading.value)
    }

    @Test
    fun `setCandidateLecture updates candidate`() = runTest {
        createViewModel()
        val lecture = Lecture.mock()

        viewModel.setCandidateLecture(lecture)

        assertEquals(lecture, viewModel.candidateLecture.value)
    }

    @Test
    fun `selectTimetable loads the chosen table and deleteLecture delegates`() = runTest {
        createViewModel()

        viewModel.selectTimetable(5)
        assertEquals(5, viewModel.selectedTimetableID.value)
        assertNotNull(viewModel.selectedTimetable.value)

        viewModel.deleteLecture(Lecture.mock())
        assertEquals(1, mockTimetableUseCase.deleteLectureCallCount)
    }

    private fun configureDuplication(existingTitles: List<String> = emptyList()): List<Semester> {
        val semesters = Semester.mockList().take(3)
        mockTimetableUseCase.getSemestersResult = Result.success(semesters)
        mockTimetableUseCase.getCurrentSemesterResult = Result.success(semesters.last())
        val semester = semesters.last()
        mockTimetableUseCase.getTimetableListResult = Result.success(
            existingTitles.mapIndexed { index, title ->
                TimetableSummary(99 - index, title, semester.year, semester.semesterType)
            }
        )
        return semesters
    }

    @Test
    fun `duplicateTable selects the copy and names it without clashing`() = runTest {
        val copy = context.getString(R.string.timetable_duplicate_title)
        configureDuplication(listOf("$copy 2", copy))

        createViewModel()
        viewModel.duplicateTable()

        assertEquals(listOf("$copy 3"), mockTimetableUseCase.duplicatedTitles)
        assertEquals(listOf<Int?>(null), mockTimetableUseCase.duplicatedSources)
        assertEquals(99, viewModel.selectedTimetableID.value)
        assertFalse(viewModel.isDuplicatingTable.value)
        assertFalse(viewModel.isAlertPresented)
    }

    @Test
    fun `duplicateTable copies the selected table under its own name`() = runTest {
        configureDuplication(listOf("Plan B"))

        createViewModel()
        viewModel.selectTimetable(99)
        viewModel.duplicateTable()

        assertEquals(listOf<Int?>(99), mockTimetableUseCase.duplicatedSources)
        assertEquals(
            listOf(context.getString(R.string.timetable_duplicate_title_of, "Plan B")),
            mockTimetableUseCase.duplicatedTitles
        )
    }

    @Test
    fun `an incomplete copy is reported but still selected`() = runTest {
        configureDuplication()
        mockTimetableUseCase.duplicateTableResult =
            Result.success(TableDuplication(id = 99, skippedLectureCount = 2))

        createViewModel()
        viewModel.duplicateTable()

        assertTrue(viewModel.isAlertPresented)
        assertEquals(R.string.timetable_duplicate_partial_title, viewModel.alertState?.titleResId)
        assertEquals(R.string.timetable_duplicate_partial_message, viewModel.alertState?.messageResId)
    }

    @Test
    fun `a failed duplication shows an error and frees the menu entry`() = runTest {
        configureDuplication()
        mockTimetableUseCase.duplicateTableResult = Result.failure(Exception("Test failure"))

        createViewModel()
        viewModel.duplicateTable()

        assertTrue(viewModel.isAlertPresented)
        assertEquals(R.string.error, viewModel.alertState?.titleResId)
        assertEquals(R.string.error_duplicate_table, viewModel.alertState?.messageResId)
        assertFalse(viewModel.isDuplicatingTable.value)
    }

    private fun configureSelection(): List<Semester> {
        val semesters = Semester.mockList().take(3)
        mockTimetableUseCase.getSemestersResult = Result.success(semesters)
        mockTimetableUseCase.getCurrentSemesterResult = Result.success(semesters.last())
        mockTimetableUseCase.getTimetableListResult = Result.success(listOf(
            TimetableSummary(5, "Plan", semesters[1].year, semesters[1].semesterType)
        ))
        mockTimetableUseCase.getTableResult = Result.success(Timetable("5", emptyList()))
        mockTimetableUseCase.getMyTableResult = Result.success(Timetable("my", emptyList()))
        return semesters
    }

    @Test
    fun `launch selects the current semester even when another semester was viewed last`() = runTest {
        val semesters = configureSelection()
        createViewModel()
        viewModel.selectPreviousSemester()
        viewModel.selectTimetable(5)

        createViewModel()

        assertEquals(semesters.last(), viewModel.selectedSemester.value)
        assertNull(viewModel.selectedTimetableID.value)
        assertEquals("my", viewModel.selectedTimetable.value?.id)

        viewModel.selectPreviousSemester()

        assertEquals(semesters[1], viewModel.selectedSemester.value)
        assertEquals(5, viewModel.selectedTimetableID.value)
        assertEquals("5", viewModel.selectedTimetable.value?.id)
    }

    @Test
    fun `each semester remembers its own timetable across switches and restarts`() = runTest {
        val semesters = configureSelection()
        mockTimetableUseCase.getTimetableListResult = Result.success(listOf(
            TimetableSummary(5, "Plan", semesters[1].year, semesters[1].semesterType),
            TimetableSummary(6, "Other", semesters[1].year, semesters[1].semesterType),
        ))
        createViewModel()
        viewModel.selectTimetable(5)

        viewModel.selectPreviousSemester()
        assertNull(viewModel.selectedTimetableID.value)
        viewModel.selectTimetable(6)

        viewModel.selectNextSemester()
        assertEquals(semesters.last(), viewModel.selectedSemester.value)
        assertEquals(5, viewModel.selectedTimetableID.value)
        viewModel.selectPreviousSemester()
        assertEquals(6, viewModel.selectedTimetableID.value)
        viewModel.selectPreviousSemester()
        assertEquals(semesters[0], viewModel.selectedSemester.value)
        assertNull(viewModel.selectedTimetableID.value)

        createViewModel()
        assertEquals(semesters.last(), viewModel.selectedSemester.value)
        assertEquals(5, viewModel.selectedTimetableID.value)
        viewModel.selectPreviousSemester()
        assertEquals(6, viewModel.selectedTimetableID.value)
        viewModel.selectPreviousSemester()
        assertNull(viewModel.selectedTimetableID.value)
    }

    @Test
    fun `offline cold launch without a current semester opens the semester viewed last`() = runTest {
        val semesters = configureSelection()
        TimetableSelectionStore(context).save(semesters[1], 5)
        mockTimetableUseCase.getCurrentSemesterResult = Result.failure(Exception("Offline"))

        createViewModel()

        assertEquals(semesters[1], viewModel.selectedSemester.value)
        assertEquals(5, viewModel.selectedTimetableID.value)

        mockTimetableUseCase.getCurrentSemesterResult = Result.success(semesters.last())
        viewModel.fetchData()

        assertEquals(semesters.last(), viewModel.selectedSemester.value)
        assertNull(viewModel.selectedTimetableID.value)
        assertEquals(5, TimetableSelectionStore(context).timetableID(semesters[1].id))
    }

    @Test
    fun `a late current semester does not override a semester the user picked`() = runTest {
        val semesters = configureSelection()
        TimetableSelectionStore(context).save(semesters[1], 5)
        val current = CompletableDeferred<Semester>()
        val api = object : TimetableUseCaseProtocol by mockTimetableUseCase {
            override suspend fun refreshCurrentSemester() = current.await()
        }
        createViewModel(api)
        assertEquals(semesters[1], viewModel.selectedSemester.value)

        viewModel.selectPreviousSemester()
        current.complete(semesters.last())
        assertEquals(semesters[0], viewModel.selectedSemester.value)

        viewModel.fetchData()
        assertEquals(semesters[0], viewModel.selectedSemester.value)
    }

    @Test
    fun `a selection saved by older builds becomes its semester's remembered choice`() = runTest {
        val semesters = configureSelection()
        context.getSharedPreferences("timetable_selection", Context.MODE_PRIVATE).edit()
            .clear()
            .putString("semester_id", semesters[1].id)
            .putInt("timetable_id", 5)
            .commit()

        assertEquals(5, TimetableSelectionStore(context).timetableID(semesters[1].id))
        assertNull(TimetableSelectionStore(context).timetableID(semesters.last().id))

        createViewModel()
        assertEquals(semesters.last(), viewModel.selectedSemester.value)
        viewModel.selectPreviousSemester()
        assertEquals(5, viewModel.selectedTimetableID.value)
        assertEquals("5", viewModel.selectedTimetable.value?.id)
    }

    @Test
    fun `choosing the Academic Timetable replaces the saved table choice`() = runTest {
        val semesters = configureSelection()
        createViewModel()
        viewModel.selectPreviousSemester()
        viewModel.selectTimetable(5)
        viewModel.selectTimetable(TimetableViewModel.MY_TABLE_ID)

        createViewModel()
        viewModel.selectPreviousSemester()

        assertEquals(semesters[1], viewModel.selectedSemester.value)
        assertNull(viewModel.selectedTimetableID.value)
        assertEquals("my", viewModel.selectedTimetable.value?.id)
    }

    @Test
    fun `refresh keeps the selected semester and timetable`() = runTest {
        val semesters = configureSelection()
        createViewModel()
        viewModel.selectPreviousSemester()
        viewModel.selectTimetable(5)

        viewModel.fetchData()

        assertEquals(semesters[1], viewModel.selectedSemester.value)
        assertEquals(5, viewModel.selectedTimetableID.value)
        assertEquals("5", viewModel.selectedTimetable.value?.id)
    }

    @Test
    fun `missing saved timetable falls back to the Academic Timetable and persists fallback`() = runTest {
        val semesters = configureSelection()
        TimetableSelectionStore(context).save(semesters[1], 5)
        mockTimetableUseCase.getTimetableListResult = Result.success(emptyList())

        createViewModel()
        viewModel.selectPreviousSemester()

        assertEquals(semesters[1], viewModel.selectedSemester.value)
        assertNull(viewModel.selectedTimetableID.value)
        assertEquals("my", viewModel.selectedTimetable.value?.id)
        assertNull(TimetableSelectionStore(context).timetableID(semesters[1].id))
    }

    @Test
    fun `unavailable semester falls back to current semester`() = runTest {
        val semesters = configureSelection()
        TimetableSelectionStore(context).save(semesters[1].copy(year = 1990), 5)

        createViewModel()

        assertEquals(semesters.last(), viewModel.selectedSemester.value)
        assertNull(viewModel.selectedTimetableID.value)
        assertEquals(semesters.last().id, TimetableSelectionStore(context).selection?.semesterID)
    }

    @Test
    fun `failed list fetch preserves saved choice for next restart`() = runTest {
        val semesters = configureSelection()
        TimetableSelectionStore(context).save(semesters[1], 5)
        mockTimetableUseCase.getTimetableListResult = Result.failure(Exception("Offline"))

        createViewModel()
        viewModel.selectPreviousSemester()

        assertFalse(viewModel.isAlertPresented)
        assertTrue(viewModel.loadState.value.isReadOnly)
        assertEquals(semesters[1], viewModel.selectedSemester.value)
        assertEquals(5, viewModel.selectedTimetableID.value)
        assertEquals(5, TimetableSelectionStore(context).timetableID(semesters[1].id))
        configureSelection()
        createViewModel()
        viewModel.selectPreviousSemester()
        assertEquals("5", viewModel.selectedTimetable.value?.id)
    }

    @Test
    fun `failed semester fetch does not overwrite saved preference`() = runTest {
        val semesters = configureSelection()
        val store = TimetableSelectionStore(context)
        store.save(semesters[1], 5)
        mockTimetableUseCase.getSemestersResult = Result.failure(Exception("Offline"))

        createViewModel()

        assertEquals(TimetableSelectionStore.Selection(semesters[1].id, 5), store.selection)
    }

    @Test
    fun `semester navigation saves a consistent choice even when loading fails`() = runTest {
        val semesters = configureSelection()
        createViewModel()
        viewModel.selectTimetable(5)
        mockTimetableUseCase.getTimetableListResult = Result.failure(Exception("Offline"))

        viewModel.selectPreviousSemester()

        assertEquals(TimetableSelectionStore.Selection(semesters[1].id, null), TimetableSelectionStore(context).selection)
        assertNull(viewModel.selectedTimetableID.value)
        assertEquals("my", viewModel.selectedTimetable.value?.id)
    }

    @Test
    fun `creating and deleting selected table updates the restored choice`() = runTest {
        val semesters = configureSelection()
        val api = object : TimetableUseCaseProtocol by mockTimetableUseCase {
            override suspend fun createTable(semester: Semester) = TimetableCreation(5)
        }
        createViewModel(api)
        viewModel.selectPreviousSemester()
        viewModel.createTable()
        createViewModel()
        viewModel.selectPreviousSemester()
        assertEquals(5, viewModel.selectedTimetableID.value)

        viewModel.deleteTable()
        createViewModel()
        viewModel.selectPreviousSemester()

        assertEquals(semesters[1], viewModel.selectedSemester.value)
        assertNull(viewModel.selectedTimetableID.value)
        assertEquals("my", viewModel.selectedTimetable.value?.id)
    }

    @Test
    fun `late timetable response cannot replace a newer selection`() = runTest {
        configureSelection()
        val delayedTable = CompletableDeferred<Timetable>()
        val api = object : TimetableUseCaseProtocol by mockTimetableUseCase {
            override suspend fun getTable(id: Int, forceRefresh: Boolean) = delayedTable.await()
        }
        createViewModel(api)
        viewModel.selectTimetable(5)
        viewModel.selectTimetable(TimetableViewModel.MY_TABLE_ID)

        delayedTable.complete(Timetable("5", emptyList()))

        assertNull(viewModel.selectedTimetableID.value)
        assertEquals("my", viewModel.selectedTimetable.value?.id)
        assertNull(TimetableSelectionStore(context).selection?.timetableID)
    }

    @Test
    fun `late list refresh cannot clear a newer saved choice`() = runTest {
        configureSelection()
        val delayedList = CompletableDeferred<List<TimetableSummary>>()
        var delayRefresh = false
        val api = object : TimetableUseCaseProtocol by mockTimetableUseCase {
            override suspend fun refreshTimetableList(semester: Semester): List<TimetableSummary> =
                if (delayRefresh) delayedList.await() else mockTimetableUseCase.getTimetableList(semester)
        }
        createViewModel(api)
        delayRefresh = true
        viewModel.fetchData()
        viewModel.selectTimetable(5)

        delayedList.complete(emptyList())

        assertEquals(5, viewModel.selectedTimetableID.value)
        assertEquals("5", viewModel.selectedTimetable.value?.id)
        assertEquals(5, TimetableSelectionStore(context).selection?.timetableID)
    }

    @Test
    fun `clearing session preference starts with the default selection`() = runTest {
        val semesters = configureSelection()
        val store = TimetableSelectionStore(context)
        store.save(semesters[1], 5)
        store.save(semesters.last(), 6)
        store.clear()

        assertNull(store.selection)
        assertNull(store.timetableID(semesters[1].id))
        assertNull(TimetableSelectionStore(context).timetableID(semesters.last().id))

        createViewModel()

        assertEquals(semesters.last(), viewModel.selectedSemester.value)
        assertNull(viewModel.selectedTimetableID.value)
        viewModel.selectPreviousSemester()
        assertNull(viewModel.selectedTimetableID.value)
    }

    @Test
    fun `activity save and deletion update selected table through view model`() = runTest {
        configureSelection()
        createViewModel()
        viewModel.selectTimetable(5)
        val saved = Timetable("5", emptyList(), listOf(TimetableActivity(1, "Study", "", 0, 600, 660)))
        mockTimetableUseCase.getTableResult = Result.success(saved)
        assertEquals(saved, viewModel.saveActivity(5, null, ActivityDraft("Study")))
        assertEquals(saved, viewModel.selectedTimetable.value)
        val deleted = Timetable("5", emptyList())
        mockTimetableUseCase.getTableResult = Result.success(deleted)
        assertEquals(deleted, viewModel.deleteActivity(5, 1))
        assertEquals(deleted, viewModel.selectedTimetable.value)
    }

    @Test
    fun `refreshing another activity table does not replace current selection`() = runTest {
        configureSelection()
        createViewModel()
        viewModel.selectTimetable(5)
        val other = Timetable("44", emptyList())
        mockTimetableUseCase.getTableResult = Result.success(other)
        assertEquals(other, viewModel.refreshActivityTable(44))
        assertEquals("5", viewModel.selectedTimetable.value?.id)
    }

    @Test
    fun `loading tables made before the onboarding skips to the preview tips`() = runTest {
        mockTimetableUseCase.getTimetableListResult = Result.success(TimetableSummary.mockList())
        createViewModel()
        advanceUntilIdle()

        assertTrue(tipStore.onboarding.hasCheckedForExistingTables)
        assertEquals(TimetableOnboarding.Step.ResizePreview, tipStore.onboarding.current)
    }

    @Test
    fun `a user without tables starts the onboarding from making a table`() = runTest {
        createViewModel()
        advanceUntilIdle()

        assertTrue(tipStore.onboarding.hasCheckedForExistingTables)
        assertEquals(TimetableOnboarding.Step.StartEditing, tipStore.onboarding.current)
    }

    @Test
    fun `adding the first lecture ends the onboarding only when the batch succeeds`() = runTest {
        val lecture = Lecture.mock()
        val useCase = object : TimetableUseCaseProtocol by mockTimetableUseCase {
            override suspend fun getTable(id: Int, forceRefresh: Boolean) = Timetable("5", emptyList())
        }
        createViewModel(useCase)
        advanceUntilIdle()
        listOf(
            TimetableOnboarding.Step.StartEditing,
            TimetableOnboarding.Step.AddButton,
            TimetableOnboarding.Step.ResizePreview,
            TimetableOnboarding.Step.TogglePreview,
        ).forEach(tipStore::completeOnboarding)
        viewModel.selectTimetable(5)

        mockTimetableUseCase.updateItemsResult = Result.failure(Exception("offline"))
        viewModel.addLecture(lecture)
        advanceUntilIdle()
        assertEquals(TimetableOnboarding.Step.AddLecture, tipStore.onboarding.current)

        mockTimetableUseCase.updateItemsResult = Result.success(Unit)
        viewModel.addLecture(lecture)
        advanceUntilIdle()
        assertEquals(TimetableOnboarding.Step.Done, tipStore.onboarding.current)
    }
}
