package org.sparcs.soap.networkingTests

import com.google.gson.Gson
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test
import org.sparcs.soap.app.domain.models.otl.ActivityConflictException
import org.sparcs.soap.app.domain.models.otl.ActivityTime
import org.sparcs.soap.app.domain.models.otl.TimetableCreation
import org.sparcs.soap.app.domain.models.otl.TimetableItemChange
import org.sparcs.soap.app.domain.repositories.otl.OTLTimetableRepository
import org.sparcs.soap.app.networking.requestDTO.otl.TimetableItemsRequestDTO
import org.sparcs.soap.app.networking.responseDTO.otl.SemesterDTO
import org.sparcs.soap.app.networking.responseDTO.otl.SemesterListDTO
import org.sparcs.soap.app.networking.responseDTO.otl.TimetableDTO
import org.sparcs.soap.app.networking.responseDTO.otl.TimetableSummaryListDTO
import org.sparcs.soap.app.networking.retrofitAPI.otl.CreateTableRequest
import org.sparcs.soap.app.networking.retrofitAPI.otl.DeleteTableRequest
import org.sparcs.soap.app.networking.retrofitAPI.otl.OTLTimetableApi
import org.sparcs.soap.app.networking.retrofitAPI.otl.RenameTableRequest
import retrofit2.HttpException
import retrofit2.Response

/** Timetables are read from, and edited through, `/timetables/{id}/items`. */
class OTLTimetableRepositoryTest {
    private val gson = Gson()
    private val table = """{"lectures":[],"customBlocks":[{"id":3,"block_name":"Gym","place":"Hall","day":0,"begin":540,"end":600,
        |"times":[{"day":0,"begin":540,"end":600},{"day":2,"begin":1200,"end":1260}]}]}""".trimMargin()

    @Test fun `a timetable is read with its custom blocks and every time`() = runBlocking {
        val api = FakeApi(items = table)
        val read = OTLTimetableRepository(api, gson).getTimetable(12)
        assertEquals("12", read.id)
        val block = read.activities.single()
        assertEquals("Gym", block.title)
        assertEquals(listOf(ActivityTime(0, 540, 600), ActivityTime(2, 1200, 1260)), block.ranges)
    }

    @Test fun `an edit returns the timetable the server answered with`() = runBlocking {
        val api = FakeApi(patchAnswer = table)
        val edited = OTLTimetableRepository(api, gson).updateItems(12, listOf(TimetableItemChange.RemoveLecture(7)))
        assertEquals("12", edited!!.id)
        assertEquals(3, edited.activities.single().id)
        assertEquals(listOf(7), api.sent!!.deletes.lectureIds)
    }

    @Test fun `an answer that can't be read still counts as applied`() = runBlocking {
        for (answer in listOf("", "{}", """{"results":[{"index":0,"id":1}]}""", "not json")) {
            val api = FakeApi(patchAnswer = answer)
            assertNull(answer, OTLTimetableRepository(api, gson).updateItems(12, listOf(TimetableItemChange.AddLecture(1))))
        }
    }

    @Test fun `an overlap the server finds is a conflict`() = runBlocking {
        val api = FakeApi(patchStatus = 409)
        try {
            OTLTimetableRepository(api, gson).updateItems(12, listOf(TimetableItemChange.AddLecture(1)))
            fail("Expected a conflict")
        } catch (_: ActivityConflictException) {
        }
    }

    private class FakeApi(
        private val items: String = "",
        private val patchAnswer: String = "",
        private val patchStatus: Int = 200,
    ) : OTLTimetableApi {
        var sent: TimetableItemsRequestDTO? = null

        override suspend fun updateItems(timetableId: Int, request: TimetableItemsRequestDTO): ResponseBody {
            sent = request
            if (patchStatus != 200) {
                throw HttpException(Response.error<Any>(patchStatus, "{}".toResponseBody("application/json".toMediaType())))
            }
            return patchAnswer.toResponseBody("application/json".toMediaType())
        }

        override suspend fun fetchTimeTable(timetableId: Int): TimetableDTO =
            Gson().fromJson(items, TimetableDTO::class.java)

        override suspend fun fetchTimeTables(year: Int, semester: Int): TimetableSummaryListDTO = error("unused")
        override suspend fun fetchMyTimetable(year: Int, semester: Int): TimetableDTO = error("unused")
        override suspend fun createTable(request: CreateTableRequest): TimetableCreation = error("unused")
        override suspend fun deleteTable(request: DeleteTableRequest) = error("unused")
        override suspend fun renameTable(request: RenameTableRequest): TimetableDTO = error("unused")
        override suspend fun fetchSemesters(): SemesterListDTO = error("unused")
        override suspend fun fetchCurrentSemester(): SemesterDTO = error("unused")
    }
}
