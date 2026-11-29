package org.sparcs.soap.app.domain.usecases.otl

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.sparcs.soap.app.cache.TimetableCache
import org.sparcs.soap.app.domain.error.CrashContext
import org.sparcs.soap.app.domain.error.NetworkError
import org.sparcs.soap.app.domain.error.otl.TimetableUseCaseError
import org.sparcs.soap.app.domain.models.otl.ActivityConflictException
import org.sparcs.soap.app.domain.models.otl.ActivityDraft
import org.sparcs.soap.app.domain.models.otl.ActivityRefreshRequiredException
import org.sparcs.soap.app.domain.models.otl.Semester
import org.sparcs.soap.app.domain.models.otl.TableDuplication
import org.sparcs.soap.app.domain.models.otl.Timetable
import org.sparcs.soap.app.domain.models.otl.TimetableCachedState
import org.sparcs.soap.app.domain.models.otl.TimetableCreation
import org.sparcs.soap.app.domain.models.otl.TimetableItemChange
import org.sparcs.soap.app.domain.models.otl.TimetableSummary
import org.sparcs.soap.app.domain.repositories.otl.OTLTimetableRepositoryProtocol
import org.sparcs.soap.app.domain.services.CrashlyticsServiceProtocol
import org.sparcs.soap.app.shared.mocks.otl.mock
import org.sparcs.soap.app.shared.mocks.otl.mockList
import org.sparcs.soap.wearable.WearableDataManager
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

interface TimetableUseCaseProtocol {
    suspend fun cachedState(semester: Semester? = null, timetableID: Int? = null): TimetableCachedState = TimetableCachedState()
    suspend fun refreshSemesters(): List<Semester> = getSemesters()
    suspend fun refreshCurrentSemester(): Semester = getCurrentSemester()
    suspend fun refreshTimetableList(semester: Semester): List<TimetableSummary> = getTimetableList(semester)

    suspend fun saveActivity(timetableID: Int, activityID: Int?, draft: ActivityDraft): Timetable
    suspend fun deleteActivity(timetableID: Int, activityID: Int): Timetable

    suspend fun getSemesters(): List<Semester>

    suspend fun getCurrentSemester(): Semester

    suspend fun getTimetableList(semester: Semester): List<TimetableSummary>

    suspend fun getTable(id: Int, forceRefresh: Boolean = false): Timetable

    suspend fun getMyTable(semester: Semester, forceRefresh: Boolean = false): Timetable

    suspend fun deleteTable(id: Int)

    suspend fun renameTable(id: Int, title: String)

    suspend fun createTable(semester: Semester): TimetableCreation

    /**
     * Creates a new table for the semester holding a copy of the table [sourceID], which the server
     * makes in one request, or of the semester's Academic Timetable when it is null, copied lecture
     * by lecture.
     */
    suspend fun duplicateTable(semester: Semester, sourceID: Int?, title: String): TableDuplication

    /** Each edit returns the timetable after it, as the server answered. */
    suspend fun addLecture(timetableID: Int, lectureID: Int): Timetable

    suspend fun deleteLecture(timetableID: Int, lectureID: Int): Timetable

    suspend fun updateItems(timetableID: Int, changes: List<TimetableItemChange>): Timetable
}

private const val DUPLICATE_CONCURRENCY = 4

@Singleton
class TimetableUseCase @Inject constructor(
    private val otlTimetableRepository: OTLTimetableRepositoryProtocol,
    private val crashlyticsService: CrashlyticsServiceProtocol? = null,
    private val timetableCache: TimetableCache,
    private val wearableDataManager: WearableDataManager,
) : TimetableUseCaseProtocol {
    // MARK: - Properties
    private val feature: String = "Timetable"

    // MARK: - Cached State
    private val externalScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val updateJobs = ConcurrentHashMap<String, Job>()

    /**
     * Per table, how many edits have finished and the table the latest one left (`null` when its
     * answer couldn't be read). A fetch that started before an edit finished may hold the table
     * from before it, so it must not be saved over the edit's result.
     */
    private val edits = ConcurrentHashMap<Int, EditRecord>()

    private data class EditRecord(val version: Int, val table: Timetable?)

    override suspend fun cachedState(semester: Semester?, timetableID: Int?): TimetableCachedState =
        timetableCache.state(semester, timetableID)

    override suspend fun getSemesters(): List<Semester> {
        timetableCache.semesters()?.let {
            launchUpdate("semesters") { refreshSemesters() }
            return it
        }
        return refreshSemesters()
    }

    override suspend fun refreshSemesters(): List<Semester> = timetableCache.withSession {
        val result = otlTimetableRepository.getSemesters()
        currentCoroutineContext().ensureActive()
        timetableCache.storeSemesters(result)
        result
    }

    override suspend fun getCurrentSemester(): Semester {
        timetableCache.currentSemester()?.let {
            launchUpdate("current-semester") { refreshCurrentSemester() }
            return it
        }
        return refreshCurrentSemester()
    }

    override suspend fun refreshCurrentSemester(): Semester = timetableCache.withSession {
        val result = otlTimetableRepository.getCurrentSemester()
        currentCoroutineContext().ensureActive()
        timetableCache.storeCurrentSemester(result)
        wearableDataManager.updateCurrentSemester(result)
        result
    }

    override suspend fun getTimetableList(semester: Semester): List<TimetableSummary> {
        timetableCache.timetableSummaries(semester)?.let {
            launchUpdate("${semester.id}-summaries") { refreshTimetableList(semester) }
            return it
        }
        return refreshTimetableList(semester)
    }

    override suspend fun refreshTimetableList(semester: Semester): List<TimetableSummary> = timetableCache.withSession {
        val result = otlTimetableRepository.getTimetables(semester.year, semester.semesterType)
        currentCoroutineContext().ensureActive()
        timetableCache.storeTimetableSummaries(result, semester)
        result
    }

    override suspend fun getTable(id: Int, forceRefresh: Boolean): Timetable {

        val key = id.toString()
        val context = CrashContext(feature, metadata = mapOf("timetableID" to key))

        return execute(context) { fetchTable(id, forceRefresh) }
    }

    /** [getTable] without its error reporting, for callers already inside [execute]. */
    private suspend fun fetchTable(id: Int, forceRefresh: Boolean): Timetable {
        val key = id.toString()
        return try {
            val version = editVersion(id)
            val result = otlTimetableRepository.getTimetable(id)
            currentCoroutineContext().ensureActive()
            // An edit finished while this was in flight: its answer is at least as new as this one.
            if (editVersion(id) != version) return edits[id]?.table ?: result
            timetableCache.store(result, key)
            wearableDataManager.pushToWatchIfSelected(result, timetableID = id, currentSemester = timetableCache.currentSemester())
            result
        } catch (e: Exception) {
            if (e is CancellationException || forceRefresh || !(e is NetworkError.NoConnection || e is NetworkError.Timeout || (e is NetworkError.ServerError && e.code >= 500))) throw e
            // Offline launch can still show the last complete table, including activities.
            timetableCache.timetable(key) ?: throw e
        }
    }

    override suspend fun getMyTable(semester: Semester, forceRefresh: Boolean): Timetable = timetableCache.withSession {
        val key = "${semester.id}-myTable"
        if (!forceRefresh) {
            timetableCache.timetable(key)?.let {
                launchUpdate(key) { getMyTable(semester, forceRefresh = true) }
                return@withSession it
            }
        }
        val result = otlTimetableRepository.getMyTimetable(semester.year, semester.semesterType)
        currentCoroutineContext().ensureActive()
        timetableCache.store(result, key)
        wearableDataManager.pushToWatchIfSelected(
            result, semester = semester, currentSemester = timetableCache.currentSemester()
        )
        result
    }

    override suspend fun deleteTable(id: Int) {
        val context = CrashContext(feature, metadata = mapOf("timetableID" to id.toString()))
        execute(context) {
            otlTimetableRepository.deleteTable(id)
            timetableCache.invalidate(id.toString())
            timetableCache.updateTimetableSummary(id, null)
        }
    }

    override suspend fun renameTable(id: Int, title: String) {
        val context = CrashContext(
            feature,
            metadata = mapOf("timetableID" to id.toString(), "title" to title)
        )
        execute(context) {
            otlTimetableRepository.renameTable(id, title)
            timetableCache.updateTimetableSummary(id, title)
        }
    }

    override suspend fun createTable(semester: Semester): TimetableCreation {
        val context = CrashContext(
            feature,
            metadata = mapOf(
                "year" to semester.year.toString(),
                "semester" to semester.semesterType.toString()
            )
        )
        return execute(context) {
            otlTimetableRepository.createTable(semester.year, semester.semesterType)
        }
    }

    override suspend fun duplicateTable(semester: Semester, sourceID: Int?, title: String): TableDuplication {
        val context = CrashContext(
            feature,
            metadata = mapOf(
                "year" to semester.year.toString(),
                "semester" to semester.semesterType.toString(),
                "source" to (sourceID?.toString() ?: "myTable")
            )
        )

        if (sourceID != null) return copyTable(sourceID, semester, title, context)
        return execute(context) {
            // Copy from the server, not the cache, so the duplicate matches what the user sees on
            // other devices too.
            val (source, creation) = coroutineScope {
                val source = async {
                    if (sourceID == null) otlTimetableRepository.getMyTimetable(semester.year, semester.semesterType)
                    else otlTimetableRepository.getTimetable(sourceID)
                }
                val creation = async { otlTimetableRepository.createTable(semester.year, semester.semesterType) }
                source.await() to creation.await()
            }

            val permits = Semaphore(DUPLICATE_CONCURRENCY)
            suspend fun countFailures(actions: List<suspend () -> Unit>): Int = coroutineScope {
                actions.map { action ->
                    async {
                        permits.withPermit {
                            try {
                                action()
                                0
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                crashlyticsService?.record(e, context)
                                1
                            }
                        }
                    }
                }.awaitAll().sum()
            }

            val skippedLectures = countFailures(source.lectures.map { lecture ->
                suspend { otlTimetableRepository.addLecture(creation.id, lecture.id); Unit }
            })
            val skippedActivities = countFailures(source.activities.map { activity ->
                suspend { otlTimetableRepository.saveActivity(creation.id, null, activity.draft()); Unit }
            })

            if (title.isNotBlank()) {
                // A failed rename leaves a usable, correctly populated table.
                try {
                    otlTimetableRepository.renameTable(creation.id, title)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    crashlyticsService?.record(e, context)
                }
            }

            timetableCache.invalidate(creation.id.toString())

            TableDuplication(
                id = creation.id,
                skippedLectureCount = skippedLectures,
                skippedActivityCount = skippedActivities
            )
        }
    }

    /**
     * One of the user's own tables: the server copies it in one go, lectures and activities alike,
     * so nothing is skipped; only the name is set after.
     */
    private suspend fun copyTable(sourceID: Int, semester: Semester, title: String, context: CrashContext): TableDuplication =
        execute(context) {
            val creation = otlTimetableRepository.copyTable(sourceID, semester.year, semester.semesterType)
            if (title.isNotBlank()) {
                // A failed rename leaves a usable, complete copy under the server's default name.
                try {
                    otlTimetableRepository.renameTable(creation.id, title)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    crashlyticsService?.record(e, context)
                }
            }
            timetableCache.invalidate(creation.id.toString())
            TableDuplication(id = creation.id, skippedLectureCount = 0, skippedActivityCount = 0)
        }

    override suspend fun addLecture(timetableID: Int, lectureID: Int): Timetable {
        val context = CrashContext(
            feature,
            metadata = mapOf(
                "timetableID" to timetableID.toString(),
                "lectureID" to lectureID.toString()
            )
        )
        return execute(context) {
            keepEdited(timetableID, otlTimetableRepository.addLecture(timetableID, lectureID))
        }
    }

    override suspend fun deleteLecture(timetableID: Int, lectureID: Int): Timetable {
        val context = CrashContext(
            feature,
            metadata = mapOf(
                "timetableID" to timetableID.toString(),
                "lectureID" to lectureID.toString()
            )
        )
        return execute(context) {
            keepEdited(timetableID, otlTimetableRepository.deleteLecture(timetableID, lectureID))
        }
    }

    override suspend fun updateItems(timetableID: Int, changes: List<TimetableItemChange>): Timetable {
        val context = CrashContext(feature, metadata = mapOf("timetableID" to timetableID.toString()))
        return execute(context) {
            updateJobs[timetableID.toString()]?.cancel()
            keepEdited(timetableID, otlTimetableRepository.updateItems(timetableID, changes))
        }
    }

    override suspend fun saveActivity(timetableID: Int, activityID: Int?, draft: ActivityDraft): Timetable = timetableCache.withSession {
        require(draft.isValid)
        updateJobs[timetableID.toString()]?.cancel()
        val fresh = getTable(timetableID, forceRefresh = true)
        if (draft.conflict(fresh, activityID)) throw ActivityConflictException()
        val edited = otlTimetableRepository.saveActivity(timetableID, activityID, draft.copy(title = draft.title.trim(), location = draft.location.trim()))
        edited?.also { keepEdit(it, timetableID) } ?: refreshAfterActivityWrite(timetableID)
    }

    override suspend fun deleteActivity(timetableID: Int, activityID: Int): Timetable = timetableCache.withSession {
        updateJobs[timetableID.toString()]?.cancel()
        val edited = otlTimetableRepository.deleteActivity(timetableID, activityID)
        edited?.also { keepEdit(it, timetableID) } ?: refreshAfterActivityWrite(timetableID)
    }

    /**
     * Keeps the timetable an edit answered with: it is the server's copy after the edit, so
     * there is nothing to fetch again. When the answer couldn't be read the edit still went
     * through, so the table is fetched once instead.
     */
    private suspend fun keepEdited(timetableID: Int, edited: Timetable?): Timetable {
        if (edited != null) return edited.also { keepEdit(it, timetableID) }
        // Fetches that began before the edit can't tell their table from the edit's.
        recordEdit(timetableID, null)
        // Version-checked, so an edit that finishes while this is in flight keeps its table.
        return fetchTable(timetableID, forceRefresh = true)
    }

    /** Keeps the table an edit answered with, and marks the edit finished. */
    private suspend fun keepEdit(table: Timetable, timetableID: Int) {
        recordEdit(timetableID, table)
        keep(table, timetableID)
    }

    private fun editVersion(timetableID: Int): Int = edits[timetableID]?.version ?: 0

    /** Marks an edit of [timetableID] as finished, leaving [table], or nothing known when `null`. */
    private fun recordEdit(timetableID: Int, table: Timetable?) {
        edits.compute(timetableID) { _, record -> EditRecord((record?.version ?: 0) + 1, table) }
    }

    /** Saves a fresh copy of a table and passes it on to the watch. */
    private suspend fun keep(table: Timetable, timetableID: Int) {
        timetableCache.store(table, timetableID.toString())
        wearableDataManager.pushToWatchIfSelected(table, timetableID = timetableID, currentSemester = timetableCache.currentSemester())
    }

    private suspend fun refreshAfterActivityWrite(timetableID: Int): Timetable {
        // Fetches that began before the edit can't tell their table from the edit's.
        recordEdit(timetableID, null)
        timetableCache.invalidate(timetableID.toString())
        return try { getTable(timetableID, forceRefresh = true) }
        catch (e: Exception) {
            if (e is CancellationException) throw e
            throw ActivityRefreshRequiredException(e)
        }
    }

    private suspend fun launchUpdate(key: String, block: suspend CoroutineScope.() -> Unit) {
        if (updateJobs[key]?.isActive == true) return

        val session = timetableCache.sessionContext()
        updateJobs[key] = externalScope.launch(session) {
            try {
                timetableCache.withSession { block() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                try {
                    Timber.e(e, "Background update failed for key: $key")
                } catch (e: Exception) {
                    Timber.e(e, "Update failed")
                }
            }
        }
    }

    private suspend fun <T> execute(context: CrashContext, operation: suspend () -> T): T {
        return try {
            timetableCache.withSession { operation() }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            val mappedError = e as? NetworkError ?: TimetableUseCaseError.Unknown(e)
            crashlyticsService?.record(mappedError as Throwable, context)
            throw mappedError
        }
    }
}

class MockTimetableUseCase(
    private val defaultTimetable: Timetable = Timetable.mock(),
    private val defaultSemesters: List<Semester> = Semester.mockList(),
    private val defaultSummaries: List<TimetableSummary> = TimetableSummary.mockList()
) : TimetableUseCaseProtocol {

    override suspend fun saveActivity(
        timetableID: Int,
        activityID: Int?,
        draft: ActivityDraft
    ): Timetable = defaultTimetable

    override suspend fun deleteActivity(
        timetableID: Int,
        activityID: Int
    ): Timetable = defaultTimetable

    override suspend fun getSemesters(): List<Semester> = defaultSemesters

    override suspend fun getCurrentSemester(): Semester =
        defaultSemesters.firstOrNull() ?: Semester.mockList().first()

    override suspend fun getTimetableList(semester: Semester): List<TimetableSummary> =
        defaultSummaries

    override suspend fun getTable(id: Int, forceRefresh: Boolean): Timetable =
        defaultTimetable

    override suspend fun getMyTable(semester: Semester, forceRefresh: Boolean): Timetable =
        defaultTimetable

    override suspend fun deleteTable(id: Int) {}

    override suspend fun renameTable(id: Int, title: String) {}

    override suspend fun createTable(semester: Semester): TimetableCreation =
        TimetableCreation(id = 1)

    override suspend fun duplicateTable(semester: Semester, sourceID: Int?, title: String): TableDuplication =
        TableDuplication(id = 1, skippedLectureCount = 0, skippedActivityCount = 0)

    override suspend fun addLecture(timetableID: Int, lectureID: Int): Timetable = defaultTimetable

    override suspend fun deleteLecture(timetableID: Int, lectureID: Int): Timetable = defaultTimetable

    override suspend fun updateItems(timetableID: Int, changes: List<TimetableItemChange>): Timetable = defaultTimetable
}
