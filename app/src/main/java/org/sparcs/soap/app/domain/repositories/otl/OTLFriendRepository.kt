package org.sparcs.soap.app.domain.repositories.otl

import com.google.gson.Gson
import org.sparcs.soap.app.domain.models.otl.FriendList
import org.sparcs.soap.app.domain.models.otl.FriendTimetable
import org.sparcs.soap.app.domain.models.otl.FriendTimetableTerm
import org.sparcs.soap.app.domain.models.otl.LectureFriends
import org.sparcs.soap.app.networking.requestDTO.otl.AddFriendRequestDTO
import org.sparcs.soap.app.networking.requestDTO.otl.SetFriendFavoriteRequestDTO
import org.sparcs.soap.app.networking.responseDTO.safeApiCall
import org.sparcs.soap.app.networking.retrofitAPI.otl.OTLFriendApi
import javax.inject.Inject

interface OTLFriendRepositoryProtocol {
    suspend fun fetchFriends(): FriendList
    suspend fun addFriend(code: String)
    suspend fun deleteFriend(id: Int)
    suspend fun setFavorite(id: Int, isFavorite: Boolean)
    suspend fun fetchMyCode(): String
    /** The semesters a friend shows a timetable for, newest first. */
    suspend fun fetchSharedTimetableTerms(friendID: Int): List<FriendTimetableTerm>
    suspend fun fetchSharedTimetable(friendID: Int, term: FriendTimetableTerm): FriendTimetable
    suspend fun fetchLectureFriends(lectureID: Int): LectureFriends
}

class OTLFriendRepository @Inject constructor(
    private val api: OTLFriendApi,
    private val gson: Gson = Gson(),
) : OTLFriendRepositoryProtocol {

    override suspend fun fetchFriends(): FriendList = safeApiCall(gson) {
        api.fetchFriends()
    }.toModel()

    override suspend fun addFriend(code: String) = safeApiCall(gson) {
        api.addFriend(AddFriendRequestDTO(code = code))
    }

    override suspend fun deleteFriend(id: Int) = safeApiCall(gson) {
        api.deleteFriend(id)
    }

    override suspend fun setFavorite(id: Int, isFavorite: Boolean) = safeApiCall(gson) {
        api.setFavorite(id, SetFriendFavoriteRequestDTO(isFavorite = isFavorite))
    }

    override suspend fun fetchMyCode(): String = safeApiCall(gson) {
        api.fetchMyCode()
    }.code

    override suspend fun fetchSharedTimetableTerms(friendID: Int): List<FriendTimetableTerm> = safeApiCall(gson) {
        api.fetchSharedSemesters(friendID)
    }.toModel()

    override suspend fun fetchSharedTimetable(friendID: Int, term: FriendTimetableTerm): FriendTimetable = safeApiCall(gson) {
        api.fetchSharedTimetable(friendID, term.year, term.semester.intValue)
    }.toModel(friendID, term)

    override suspend fun fetchLectureFriends(lectureID: Int): LectureFriends = safeApiCall(gson) {
        api.fetchLectureFriends(lectureID)
    }.toModel()
}
