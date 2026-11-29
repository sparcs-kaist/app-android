package org.sparcs.soap.timetableTests

import android.app.Application
import org.junit.Assert.*
import org.sparcs.soap.app.cache.*
import org.sparcs.soap.app.domain.models.otl.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.sparcs.soap.app.domain.enums.otl.SemesterType
import org.sparcs.soap.app.domain.error.NetworkError
import org.sparcs.soap.app.domain.repositories.otl.OTLTimetableRepositoryProtocol
import org.sparcs.soap.app.domain.usecases.otl.TimetableUseCase
import org.sparcs.soap.app.domain.usecases.otl.TimetableUseCaseBackground
import org.sparcs.soap.wearable.WearableDataManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ActivityUseCaseTest {
    private val repository = Repository()
    private val dao = CacheDAO()
    private val cache = TimetableCache(dao)
    private fun useCase() = TimetableUseCase(repository, null, cache, WearableDataManager(RuntimeEnvironment.getApplication()))

    @Test fun createRefetchesAndCachesServerResult() = runBlocking {
        val result = useCase().saveActivity(12, null, ActivityDraft("Study"))
        assertEquals(listOf("get", "create", "get"), repository.calls)
        assertEquals(41, result.activities.single().id)
        assertEquals(result.activities, cache.timetable("12")!!.activities)
    }
    @Test fun editAndDeleteRefetch() = runBlocking {
        val useCase = useCase()
        useCase.saveActivity(12, null, ActivityDraft("Study"))
        repository.calls.clear()
        val edited = useCase.saveActivity(12, 41, ActivityDraft("Edited"))
        assertEquals("Edited", edited.activities.single().title)
        assertEquals(listOf("get", "edit", "get"), repository.calls)
        repository.calls.clear()
        assertTrue(useCase.deleteActivity(12, 41).activities.isEmpty())
        assertEquals(listOf("delete", "get"), repository.calls)
    }
    @Test fun editsKeepTheAnsweredTableWithoutRefetching() = runBlocking {
        val useCase = useCase()
        repository.answersEdits = true
        val created = useCase.saveActivity(12, null, ActivityDraft("Study"))
        // The conflict check still reads the server's copy first; nothing is read after.
        assertEquals(listOf("get", "create"), repository.calls)
        assertEquals(created.activities, cache.timetable("12")!!.activities)
        repository.calls.clear()
        assertTrue(useCase.deleteActivity(12, 41).activities.isEmpty())
        assertEquals(listOf("delete"), repository.calls)
        assertTrue(cache.timetable("12")!!.activities.isEmpty())
    }
    @Test fun aReadThatBeganBeforeAnEditCantUndoIt() = runBlocking {
        val useCase = useCase()
        repository.answersEdits = true
        useCase.saveActivity(12, null, ActivityDraft("Study"))
        val gate = CompletableDeferred<Unit>()
        repository.readGate = gate

        // A refresh reads the table with the activity, then the delete finishes before it answers.
        val stale = async { useCase.getTable(12, forceRefresh = true) }
        yield()
        repository.readGate = null
        assertTrue(useCase.deleteActivity(12, 41).activities.isEmpty())
        gate.complete(Unit)

        assertTrue("The edit's table, not the read's", stale.await().activities.isEmpty())
        assertTrue("The cache keeps the edit's table", cache.timetable("12")!!.activities.isEmpty())
    }

    @Test fun theReadAfterAnUnreadableEditCantUndoALaterEdit() = runBlocking {
        val useCase = useCase()
        repository.answersEdits = true
        useCase.saveActivity(12, null, ActivityDraft("Study"))
        val gate = CompletableDeferred<Unit>()
        repository.readGate = gate

        // Adding a lecture answers with nothing readable, so it reads the table, which still has
        // the activity; the delete finishes before that read answers.
        val added = async { useCase.addLecture(12, 7) }
        yield()
        repository.readGate = null
        assertTrue(useCase.deleteActivity(12, 41).activities.isEmpty())
        gate.complete(Unit)

        assertTrue("The later edit's table, not the read's", added.await().activities.isEmpty())
        assertTrue("The cache keeps the later edit's table", cache.timetable("12")!!.activities.isEmpty())
    }

    @Test fun conflictFromFreshServerDataPreventsWrite() = runBlocking {
        repository.table = repository.table.copy(customBlocks = listOf(TimetableActivity(9, "Busy", "", 0, 540, 600)))
        try { useCase().saveActivity(12, null, ActivityDraft("Study")); fail("Expected conflict") }
        catch (_: ActivityConflictException) { }
        assertEquals(listOf("get"), repository.calls)
    }
    @Test fun successfulWriteWithFailedRefreshNeverRepeatsPost() = runBlocking {
        val useCase = useCase()
        repository.failRefresh = true
        try { useCase.saveActivity(12, null, ActivityDraft("Study")); fail("Expected refresh error") }
        catch (_: ActivityRefreshRequiredException) { }
        assertNull(cache.timetable("12"))
        repository.failRefresh = false
        assertEquals(1, useCase.getTable(12, true).activities.size)
        assertEquals(1, repository.calls.count { it == "create" })
    }
    @Test fun offlineUsesCachedActivitiesButAuthorizationErrorsDoNot() = runBlocking {
        val useCase = useCase()
        useCase.saveActivity(12, null, ActivityDraft("Study"))
        repository.failure = NetworkError.NoConnection()
        assertEquals(1, useCase.getTable(12).activities.size)
        repository.failure = NetworkError.Unauthorized()
        try { useCase.getTable(12); fail("Expected unauthorized") } catch (_: NetworkError.Unauthorized) { }
    }

    @Test fun widgetBackgroundFetchCachesActivitiesAndKeepsThemOffline() = runBlocking {
        useCase().saveActivity(12, null, ActivityDraft("Study"))
        val background = TimetableUseCaseBackground(repository, cache)
        assertEquals(1, background.getTable(12).activities.size)
        repository.failure = NetworkError.NoConnection()
        assertEquals(1, background.getTable(12).activities.size)
        cache.invalidate("12")
        try { background.getTable(12); fail("Should preserve the rendered widget, not return an empty table") }
        catch (_: NetworkError.NoConnection) { }
    }

    private class CacheDAO : TimetableCacheDAO {
        override suspend fun getSummaries(): List<CachedTimetable> = emptyList()
        override suspend fun clear() {}

        val records = mutableMapOf<String, CachedTimetable>()
        override suspend fun getTimetable(key: String) = records[key]
        override suspend fun saveTimetable(timetable: CachedTimetable) { records[timetable.cacheKey] = timetable }
        override suspend fun invalidate(key: String) { records.remove(key) }
    }
    private class Repository : OTLTimetableRepositoryProtocol {
        var table = Timetable("12", emptyList())
        val calls = mutableListOf<String>()
        var failRefresh = false
        var failure: Exception? = null
        /** Whether edits answer with the table, as the items PATCH does, or with nothing readable. */
        var answersEdits = false
        /** When set, a read takes the table as it is now but answers only once this completes. */
        var readGate: CompletableDeferred<Unit>? = null

        override suspend fun getTimetable(timetableID: Int): Timetable {
            calls += "get"
            failure?.let { throw it }
            if (failRefresh && table.activities.isNotEmpty()) throw NetworkError.NoConnection()
            val snapshot = table
            readGate?.await()
            return snapshot
        }
        override suspend fun saveActivity(timetableID: Int, activityID: Int?, draft: ActivityDraft): Timetable? {
            calls += if (activityID == null) "create" else "edit"
            table = table.copy(customBlocks = listOf(TimetableActivity(activityID ?: 41, draft.title, draft.location, draft.day, draft.begin, draft.end)))
            return table.takeIf { answersEdits }
        }
        override suspend fun deleteActivity(timetableID: Int, activityID: Int): Timetable? {
            calls += "delete"
            table = table.copy(customBlocks = emptyList())
            return table.takeIf { answersEdits }
        }
        override suspend fun getTimetables(year: Int, semester: SemesterType) = emptyList<TimetableSummary>()
        override suspend fun getMyTimetable(year: Int, semester: SemesterType) = Timetable("myTable", emptyList())
        override suspend fun createTable(year: Int, semester: SemesterType): TimetableCreation = error("unused")
        override suspend fun copyTable(timetableID: Int, year: Int, semester: SemesterType): TimetableCreation = error("unused")
        override suspend fun deleteTable(timetableID: Int) = Unit
        override suspend fun renameTable(timetableID: Int, title: String) = Unit
        override suspend fun addLecture(timetableID: Int, lectureID: Int): Timetable? = null
        override suspend fun deleteLecture(timetableID: Int, lectureID: Int): Timetable? = null
        override suspend fun getSemesters() = emptyList<Semester>()
        override suspend fun getCurrentSemester(): Semester = error("unused")
        override suspend fun updateItems(timetableID: Int, changes: List<TimetableItemChange>): Timetable? = error("unused")
        override suspend fun getSharing(year: Int, semester: SemesterType): TimetableSharing = error("unused")
        override suspend fun getSharedTimetable(year: Int, semester: SemesterType): Timetable = error("unused")
        override suspend fun getSharedSemesters(): List<FriendTimetableTerm> = error("unused")
        override suspend fun getTimetableSemesters(): List<FriendTimetableTerm> = error("unused")
        override suspend fun setSharedTimetable(year: Int, semester: SemesterType, timetableID: Int?): Unit = error("unused")
    }
}
