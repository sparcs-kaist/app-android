package org.sparcs.soap.app.networking.retrofitAPI.otl

import org.sparcs.soap.app.domain.models.otl.TimetableCreation
import org.sparcs.soap.app.networking.requestDTO.otl.TimetableItemsRequestDTO
import org.sparcs.soap.app.networking.responseDTO.otl.SemesterDTO
import org.sparcs.soap.app.networking.responseDTO.otl.SemesterListDTO
import org.sparcs.soap.app.networking.responseDTO.otl.TimetableDTO
import org.sparcs.soap.app.networking.responseDTO.otl.SharedSemestersDTO
import org.sparcs.soap.app.networking.responseDTO.otl.SharedTimetableDTO
import org.sparcs.soap.app.networking.responseDTO.otl.TimetableSharingDTO
import org.sparcs.soap.app.networking.responseDTO.otl.TimetableSummaryListDTO
import org.sparcs.soap.app.networking.responseDTO.otl.TimetablesBySemesterDTO
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface OTLTimetableApi {
    /**
     * Answers with the whole timetable after the change. Read as a raw body: the change is
     * applied even when this client can't read the answer.
     */
    @PATCH("api/v2/timetables/{timetableId}/items")
    suspend fun updateItems(
        @Path("timetableId") timetableId: Int,
        @Body request: TimetableItemsRequestDTO,
    ): ResponseBody

    @GET("api/v2/timetables")
    suspend fun fetchTimeTables(
        @Query("year") year: Int,
        @Query("semester") semester: Int,
    ): TimetableSummaryListDTO

    /** The same list as [fetchTimeTables], read for which timetable friends see. */
    @GET("api/v2/timetables")
    suspend fun fetchSharing(
        @Query("year") year: Int,
        @Query("semester") semester: Int,
    ): TimetableSharingDTO

    @GET("api/v2/timetables/by-semester")
    suspend fun fetchTablesBySemester(): TimetablesBySemesterDTO

    /** What the user's friends see for a semester. */
    @GET("api/v2/timetables/shared")
    suspend fun fetchSharedTimetable(
        @Query("year") year: Int,
        @Query("semester") semester: Int,
    ): SharedTimetableDTO

    /** The semesters the user shares a timetable, or their enrolled lectures, in. */
    @GET("api/v2/timetables/shared/semesters")
    suspend fun fetchSharedSemesters(): SharedSemestersDTO

    /**
     * Shares a timetable with every friend, or the enrolled lectures when `timetableId` is
     * `null`. A raw body, because that `null` must be sent and Gson drops nulls by default.
     */
    @PATCH("api/v2/timetables/shared")
    suspend fun setSharedTimetable(@Body request: RequestBody): ResponseBody

    @GET("api/v2/timetables/my-timetable")
    suspend fun fetchMyTimetable(
        @Query("year") year: Int,
        @Query("semester") semester: Int
    ): TimetableDTO

    /** Lectures and custom blocks together, as the web reads a timetable. */
    @GET("api/v2/timetables/{timetableId}/items")
    suspend fun fetchTimeTable(
        @Path("timetableId") timetableId: Int
    ): TimetableDTO

    @POST("api/v2/timetables")
    suspend fun createTable(
        @Body request: CreateTableRequest
    ): TimetableCreation

    @HTTP(method = "DELETE", path = "api/v2/timetables", hasBody = true)
    suspend fun deleteTable(
        @Body request: DeleteTableRequest
    )

    @PATCH("/api/v2/timetables")
    suspend fun renameTable(
        @Body request: RenameTableRequest
    ): TimetableDTO

    @GET("api/v2/semesters")
    suspend fun fetchSemesters(): SemesterListDTO

    @GET("api/v2/semesters/current")
    suspend fun fetchCurrentSemester(): SemesterDTO
}

/**
 * The server takes exactly one of [lectureIds] and [sourceTimetableId]; Gson leaves the `null`
 * one out of the body.
 */
data class CreateTableRequest(
    val year: Int,
    val semester: Int,
    val lectureIds: List<Int>? = emptyList(),
    /** Copies this table's lectures and activities into the new one, in one go. */
    val sourceTimetableId: Int? = null,
)

data class DeleteTableRequest(
    val id: Int
)

data class RenameTableRequest(
    val id: Int,
    val name: String
)