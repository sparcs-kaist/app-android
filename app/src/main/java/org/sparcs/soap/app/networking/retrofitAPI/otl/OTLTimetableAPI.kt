package org.sparcs.soap.app.networking.retrofitAPI.otl

import org.sparcs.soap.app.domain.models.otl.TimetableCreation
import org.sparcs.soap.app.networking.requestDTO.otl.TimetableItemsRequestDTO
import org.sparcs.soap.app.networking.responseDTO.otl.SemesterDTO
import org.sparcs.soap.app.networking.responseDTO.otl.SemesterListDTO
import org.sparcs.soap.app.networking.responseDTO.otl.TimetableDTO
import org.sparcs.soap.app.networking.responseDTO.otl.TimetableSummaryListDTO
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

data class CreateTableRequest(
    val year: Int,
    val semester: Int,
    val lectureIds: List<Int> = emptyList()
)

data class DeleteTableRequest(
    val id: Int
)

data class RenameTableRequest(
    val id: Int,
    val name: String
)