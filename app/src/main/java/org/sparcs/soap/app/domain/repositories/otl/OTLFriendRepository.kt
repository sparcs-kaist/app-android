package org.sparcs.soap.app.domain.repositories.otl

import com.google.gson.Gson
import com.google.gson.JsonObject
import org.sparcs.soap.app.domain.error.NetworkError
import org.sparcs.soap.app.domain.error.otl.AddFriendError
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
    /** Retires the user's code, which stops working, and returns a new one. Friends stay. */
    suspend fun regenerateMyCode(): String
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

    /** Turns the server's refusals into [AddFriendError]s the user can act on. */
    override suspend fun addFriend(code: String) {
        val response = safeApiCall(gson) { api.addFriend(AddFriendRequestDTO(code = code)) }
        response.errorBody().use { errorBody ->
            when (response.code()) {
                in 200..299 -> return
                400 -> {
                    val errorCode = errorBody?.string()?.let(::errorCode)
                    throw if (errorCode == "SELF_FRIENDSHIP") AddFriendError.OwnCode else AddFriendError.InvalidCode
                }
                429 -> throw AddFriendError.TooManyAttempts(response.headers()["Retry-After"]?.trim()?.toLongOrNull())
                503 -> throw AddFriendError.Unavailable
                401 -> throw NetworkError.Unauthorized()
                404 -> throw NetworkError.NotFound()
                else -> throw NetworkError.ServerError(response.code(), null)
            }
        }
    }

    /**
     * The machine-readable `code` some otlplus-server errors carry, such as `SELF_FRIENDSHIP`.
     * Production nests it in the error's `message` (`{"message":{"code":…},"statusCode":400}`);
     * a bare `{"code":…}` is read too.
     */
    private fun errorCode(body: String): String? = try {
        val json = gson.fromJson(body, JsonObject::class.java)
        val nested = json?.get("message")?.takeIf { it.isJsonObject }?.asJsonObject
        listOfNotNull(nested?.get("code"), json?.get("code"))
            .firstOrNull { it.isJsonPrimitive }?.asString
    } catch (e: Exception) {
        null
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

    override suspend fun regenerateMyCode(): String = safeApiCall(gson) {
        api.regenerateMyCode()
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
