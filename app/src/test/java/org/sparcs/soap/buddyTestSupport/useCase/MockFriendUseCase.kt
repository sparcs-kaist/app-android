package org.sparcs.soap.buddyTestSupport.useCase

import kotlinx.coroutines.CompletableDeferred
import org.sparcs.soap.app.domain.models.otl.Friend
import org.sparcs.soap.app.domain.models.otl.FriendList
import org.sparcs.soap.app.domain.models.otl.FriendTimetable
import org.sparcs.soap.app.domain.models.otl.FriendTimetableTerm
import org.sparcs.soap.app.domain.models.otl.LectureFriends
import org.sparcs.soap.app.domain.models.otl.Timetable
import org.sparcs.soap.app.domain.usecases.otl.FriendUseCaseProtocol
import org.sparcs.soap.app.shared.mocks.otl.mockList

class MockFriendUseCase : FriendUseCaseProtocol {

    var fetchFriendsResult: Result<FriendList> =
        Result.success(FriendList(checkedAt = null, friends = Friend.mockList()))
    var addFriendResult: Result<Unit> = Result.success(Unit)
    var deleteFriendResult: Result<Unit> = Result.success(Unit)
    var setFavoriteResult: Result<Unit> = Result.success(Unit)
    var fetchMyCodeResult: Result<String> = Result.success("ACD347")
    var regenerateMyCodeResult: Result<String> = Result.success("TUVW79")
    var regenerateMyCodeCallCount = 0
    var fetchSharedTimetableTermsResult: Result<List<FriendTimetableTerm>> = Result.success(emptyList())
    var fetchSharedTimetableResult: Result<FriendTimetable>? = null
    val fetchedSharedTimetableTerms = mutableListOf<FriendTimetableTerm>()
    val fetchedLectureFriendIDs = mutableListOf<Int>()
    var fetchLectureFriendsResult: Result<LectureFriends> = Result.success(LectureFriends(emptyList(), emptyList()))

    var fetchFriendsCallCount = 0

    /** When set, a fetch takes the result as it is now but answers only once this completes. */
    var fetchFriendsGate: CompletableDeferred<Unit>? = null
    var fetchMyCodeCallCount = 0
    var lastAddedCode: String? = null
    var lastDeletedID: Int? = null
    var lastFavorite: Pair<Int, Boolean>? = null

    override suspend fun fetchFriends(): FriendList {
        fetchFriendsCallCount += 1
        val result = fetchFriendsResult
        fetchFriendsGate?.await()
        return result.getOrThrow()
    }

    override suspend fun addFriend(code: String) {
        lastAddedCode = code
        addFriendResult.getOrThrow()
    }

    override suspend fun deleteFriend(id: Int) {
        lastDeletedID = id
        deleteFriendResult.getOrThrow()
    }

    override suspend fun setFavorite(id: Int, isFavorite: Boolean) {
        lastFavorite = id to isFavorite
        setFavoriteResult.getOrThrow()
    }

    override suspend fun fetchMyCode(): String {
        fetchMyCodeCallCount += 1
        return fetchMyCodeResult.getOrThrow()
    }

    override suspend fun regenerateMyCode(): String {
        regenerateMyCodeCallCount += 1
        return regenerateMyCodeResult.getOrThrow()
    }

    override suspend fun fetchSharedTimetableTerms(friendID: Int): List<FriendTimetableTerm> =
        fetchSharedTimetableTermsResult.getOrThrow()

    override suspend fun fetchSharedTimetable(friendID: Int, term: FriendTimetableTerm): FriendTimetable {
        fetchedSharedTimetableTerms += term
        return fetchSharedTimetableResult?.getOrThrow()
            ?: FriendTimetable(term, FriendTimetable.Source.Enrolment, Timetable("friend-$friendID-${term.id}", emptyList()))
    }

    override suspend fun fetchLectureFriends(lectureID: Int): LectureFriends {
        fetchedLectureFriendIDs += lectureID
        return fetchLectureFriendsResult.getOrThrow()
    }
}
