package org.sparcs.soap.app.domain.usecases.otl

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.sparcs.soap.app.domain.error.CrashContext
import org.sparcs.soap.app.domain.models.otl.FriendTimetableTerm
import org.sparcs.soap.app.domain.models.otl.Semester
import org.sparcs.soap.app.domain.models.otl.Timetable
import org.sparcs.soap.app.domain.models.otl.TimetableSharing
import org.sparcs.soap.app.domain.repositories.otl.OTLTimetableRepositoryProtocol
import org.sparcs.soap.app.domain.services.CrashlyticsServiceProtocol
import javax.inject.Inject

/** Which timetable the user's friends see, semester by semester. */
interface TimetableSharingUseCaseProtocol {
    /** Every semester the user shares in or has a timetable in, newest first. */
    suspend fun fetchSharableTerms(): List<FriendTimetableTerm>

    /** Which of [semester]'s timetables friends see. */
    suspend fun fetchSharing(semester: Semester): TimetableSharing

    /** What friends see for [term], as they see it. */
    suspend fun fetchSharedTimetable(term: FriendTimetableTerm): Timetable

    /** Shares [timetableID] with every friend, or the enrolled lectures when it's `null`. */
    suspend fun share(timetableID: Int?, semester: Semester)
}

class TimetableSharingUseCase @Inject constructor(
    private val otlTimetableRepository: OTLTimetableRepositoryProtocol,
    private val crashlyticsService: CrashlyticsServiceProtocol? = null,
) : TimetableSharingUseCaseProtocol {

    override suspend fun fetchSharableTerms(): List<FriendTimetableTerm> = execute("fetchSharableTerms") {
        coroutineScope {
            val shared = async { otlTimetableRepository.getSharedSemesters() }
            val owned = async { otlTimetableRepository.getTimetableSemesters() }
            (shared.await() + owned.await()).distinct().sortedDescending()
        }
    }

    override suspend fun fetchSharing(semester: Semester): TimetableSharing = execute("fetchSharing") {
        otlTimetableRepository.getSharing(semester.year, semester.semesterType)
    }

    override suspend fun fetchSharedTimetable(term: FriendTimetableTerm): Timetable = execute("fetchSharedTimetable") {
        otlTimetableRepository.getSharedTimetable(term.year, term.semester)
    }

    override suspend fun share(timetableID: Int?, semester: Semester) = execute("share") {
        otlTimetableRepository.setSharedTimetable(semester.year, semester.semesterType, timetableID)
    }

    private suspend fun <T> execute(operation: String, action: suspend () -> T): T = try {
        action()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        crashlyticsService?.record(e, CrashContext(feature = "TimetableSharing", action = operation))
        throw e
    }
}
