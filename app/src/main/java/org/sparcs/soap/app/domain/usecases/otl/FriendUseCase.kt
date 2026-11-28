package org.sparcs.soap.app.domain.usecases.otl

import kotlinx.coroutines.CancellationException
import org.sparcs.soap.app.domain.error.CrashContext
import org.sparcs.soap.app.domain.error.NetworkError
import org.sparcs.soap.app.domain.error.otl.AddFriendError
import org.sparcs.soap.app.domain.error.otl.FriendUseCaseError
import org.sparcs.soap.app.domain.models.otl.FriendList
import org.sparcs.soap.app.domain.models.otl.FriendTimetable
import org.sparcs.soap.app.domain.models.otl.FriendTimetableTerm
import org.sparcs.soap.app.domain.models.otl.LectureFriends
import org.sparcs.soap.app.domain.repositories.otl.OTLFriendRepositoryProtocol
import org.sparcs.soap.app.domain.services.CrashlyticsServiceProtocol
import javax.inject.Inject

interface FriendUseCaseProtocol {
    suspend fun fetchFriends(): FriendList
    suspend fun addFriend(code: String)
    suspend fun deleteFriend(id: Int)
    suspend fun setFavorite(id: Int, isFavorite: Boolean)
    suspend fun fetchMyCode(): String
    /** Retires the user's code, which stops working, and returns a new one. Friends stay. */
    suspend fun regenerateMyCode(): String
    /** The semesters a friend shows a timetable for, newest first. */
    suspend fun fetchSharedTimetableTerms(friendID: Int): List<FriendTimetableTerm>
    /** The timetable a friend shares for [term], or their enrolled lectures. */
    suspend fun fetchSharedTimetable(friendID: Int, term: FriendTimetableTerm): FriendTimetable
    /** Friends taking a lecture, and friends who took its course in another semester. */
    suspend fun fetchLectureFriends(lectureID: Int): LectureFriends
}

class FriendUseCase @Inject constructor(
    private val friendRepository: OTLFriendRepositoryProtocol,
    private val crashlyticsService: CrashlyticsServiceProtocol? = null,
) : FriendUseCaseProtocol {

    // MARK: - Properties
    private val feature: String = "Friend"

    // MARK: - Functions
    override suspend fun fetchFriends(): FriendList = execute("fetchFriends") {
        friendRepository.fetchFriends()
    }

    override suspend fun addFriend(code: String) = execute("addFriend") {
        friendRepository.addFriend(code)
    }

    override suspend fun deleteFriend(id: Int) = execute("deleteFriend", "friendID" to id.toString()) {
        friendRepository.deleteFriend(id)
    }

    override suspend fun setFavorite(id: Int, isFavorite: Boolean) = execute(
        "setFavorite",
        "friendID" to id.toString(),
        "isFavorite" to isFavorite.toString()
    ) {
        friendRepository.setFavorite(id, isFavorite)
    }

    override suspend fun fetchMyCode(): String = execute("fetchMyCode") {
        friendRepository.fetchMyCode()
    }

    override suspend fun regenerateMyCode(): String = execute("regenerateMyCode") {
        friendRepository.regenerateMyCode()
    }

    override suspend fun fetchSharedTimetableTerms(friendID: Int): List<FriendTimetableTerm> =
        execute("fetchSharedTimetableTerms", "friendID" to friendID.toString()) {
            friendRepository.fetchSharedTimetableTerms(friendID)
        }

    override suspend fun fetchSharedTimetable(friendID: Int, term: FriendTimetableTerm): FriendTimetable =
        execute("fetchSharedTimetable", "friendID" to friendID.toString(), "term" to term.id) {
            friendRepository.fetchSharedTimetable(friendID, term)
        }

    override suspend fun fetchLectureFriends(lectureID: Int): LectureFriends =
        execute("fetchLectureFriends", "lectureID" to lectureID.toString()) {
            friendRepository.fetchLectureFriends(lectureID)
        }

    // MARK: - Private Helper
    private suspend fun <T> execute(
        operation: String,
        vararg metadata: Pair<String, String>,
        action: suspend () -> T,
    ): T {
        val context = CrashContext(
            feature = feature,
            action = operation,
            metadata = mapOf(*metadata)
        )
        return try {
            action()
        } catch (e: CancellationException) {
            throw e
        } catch (refusal: AddFriendError) {
            // The user's to fix, such as a mistyped code, so not a crash to report.
            throw refusal
        } catch (networkError: NetworkError) {
            crashlyticsService?.record(networkError as Throwable, context)
            throw networkError
        } catch (e: Exception) {
            val mappedError = FriendUseCaseError.Unknown(underlying = e)
            crashlyticsService?.record(mappedError as Throwable, context)
            throw mappedError
        }
    }
}
