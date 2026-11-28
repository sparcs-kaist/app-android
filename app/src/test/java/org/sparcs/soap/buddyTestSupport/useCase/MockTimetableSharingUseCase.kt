package org.sparcs.soap.buddyTestSupport.useCase

import org.sparcs.soap.app.domain.models.otl.FriendTimetableTerm
import org.sparcs.soap.app.domain.models.otl.Semester
import org.sparcs.soap.app.domain.models.otl.Timetable
import org.sparcs.soap.app.domain.models.otl.TimetableSharing
import org.sparcs.soap.app.domain.usecases.otl.TimetableSharingUseCaseProtocol

class MockTimetableSharingUseCase : TimetableSharingUseCaseProtocol {
    var fetchSharableTermsResult: Result<List<FriendTimetableTerm>> = Result.success(emptyList())
    var fetchSharingResult: Result<TimetableSharing> = Result.success(TimetableSharing(emptyList(), null))
    /** What the user shares, by semester; an empty timetable for any other. */
    var sharedTimetables: Map<FriendTimetableTerm, Result<Timetable>> = emptyMap()
    var shareResult: Result<Unit> = Result.success(Unit)
    val shared = mutableListOf<Pair<Int?, Semester>>()

    override suspend fun fetchSharableTerms(): List<FriendTimetableTerm> = fetchSharableTermsResult.getOrThrow()

    override suspend fun fetchSharing(semester: Semester): TimetableSharing = fetchSharingResult.getOrThrow()

    override suspend fun fetchSharedTimetable(term: FriendTimetableTerm): Timetable =
        sharedTimetables[term]?.getOrThrow() ?: Timetable("shared-${term.id}", emptyList())

    override suspend fun share(timetableID: Int?, semester: Semester) {
        shared += timetableID to semester
        shareResult.getOrThrow()
    }
}
