package org.sparcs.soap.app.networking.retrofitAPI.otl

import org.sparcs.soap.app.networking.requestDTO.otl.AddFriendRequestDTO
import org.sparcs.soap.app.networking.requestDTO.otl.SetFriendFavoriteRequestDTO
import org.sparcs.soap.app.networking.responseDTO.otl.FriendCodeResponseDTO
import org.sparcs.soap.app.networking.responseDTO.otl.FriendListResponseDTO
import org.sparcs.soap.app.networking.responseDTO.otl.LectureFriendsDTO
import org.sparcs.soap.app.networking.responseDTO.otl.SharedSemestersDTO
import org.sparcs.soap.app.networking.responseDTO.otl.SharedTimetableDTO
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.PUT
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface OTLFriendApi {
    @GET("api/v2/friends")
    suspend fun fetchFriends(): FriendListResponseDTO

    @POST("api/v2/friends")
    /** The raw answer, so a refusal's reason and wait can be read; see `OTLFriendRepository.addFriend`. */
    suspend fun addFriend(@Body request: AddFriendRequestDTO): Response<ResponseBody>

    @DELETE("api/v2/friends/{friendId}")
    suspend fun deleteFriend(@Path("friendId") friendID: Int)

    @PATCH("api/v2/friends/{friendId}/favorite")
    suspend fun setFavorite(
        @Path("friendId") friendID: Int,
        @Body request: SetFriendFavoriteRequestDTO,
    )

    @GET("api/v2/friends/code")
    suspend fun fetchMyCode(): FriendCodeResponseDTO

    /** Retires the user's code and issues a new one; friends already added stay. */
    @PUT("api/v2/friends/code")
    suspend fun regenerateMyCode(): FriendCodeResponseDTO

    /** The semesters a friend shares a timetable, or their enrolled lectures, in. */
    @GET("api/v2/friends/{friendId}/timetables/shared/semesters")
    suspend fun fetchSharedSemesters(@Path("friendId") friendID: Int): SharedSemestersDTO

    /** The timetable a friend shares for a semester, or their enrolled lectures. */
    @GET("api/v2/friends/{friendId}/timetables/shared")
    suspend fun fetchSharedTimetable(
        @Path("friendId") friendID: Int,
        @Query("year") year: Int,
        @Query("semester") semester: Int,
    ): SharedTimetableDTO

    /** Friends taking a lecture, and friends who took its course in another semester. */
    @GET("api/v2/friends/lectures/{lectureId}/overlaps")
    suspend fun fetchLectureFriends(@Path("lectureId") lectureID: Int): LectureFriendsDTO
}
