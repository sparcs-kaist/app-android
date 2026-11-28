package org.sparcs.soap.networkingTests

import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.sparcs.soap.app.domain.enums.otl.SemesterType
import org.sparcs.soap.app.domain.models.otl.ActivityConflictException
import org.sparcs.soap.app.domain.models.otl.ActivityTime
import org.sparcs.soap.app.domain.models.otl.FriendTimetableTerm
import org.sparcs.soap.app.domain.models.otl.TimetableItemChange
import org.sparcs.soap.app.domain.repositories.otl.OTLTimetableRepository
import org.sparcs.soap.app.domain.usecases.otl.TimetableSharingUseCase
import org.sparcs.soap.app.networking.NetworkModule
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/** Timetables are read from, edited and shared through the endpoints the web uses. */
class OTLTimetableRepositoryTest {
    private val gson = Gson()
    private val requests = mutableListOf<Request>()
    private val table = """{"lectures":[],"customBlocks":[{"id":3,"block_name":"Gym","place":"Hall","day":0,"begin":540,"end":600,
        |"times":[{"day":0,"begin":540,"end":600},{"day":2,"begin":1200,"end":1260}]}]}""".trimMargin()

    @Test fun `a timetable is read with its custom blocks and every time`() = runBlocking {
        val read = repository(body = table).getTimetable(12)
        assertEquals("GET /api/v2/timetables/12/items", requests.single().line())
        assertEquals("12", read.id)
        val block = read.activities.single()
        assertEquals("Gym", block.title)
        assertEquals(listOf(ActivityTime(0, 540, 600), ActivityTime(2, 1200, 1260)), block.ranges)
    }

    @Test fun `an edit returns the timetable the server answered with`() = runBlocking {
        val edited = repository(body = table).updateItems(12, listOf(TimetableItemChange.RemoveLecture(7)))
        assertEquals("PATCH /api/v2/timetables/12/items", requests.single().line())
        assertEquals("[7]", requests.single().json()["deletes"].asJsonObject["lectureIds"].toString())
        assertEquals("12", edited!!.id)
        assertEquals(3, edited.activities.single().id)
    }

    @Test fun `an answer that can't be read still counts as applied`() = runBlocking {
        for (answer in listOf("", "{}", """{"results":[{"index":0,"id":1}]}""", "not json")) {
            assertNull(answer, repository(body = answer).updateItems(12, listOf(TimetableItemChange.AddLecture(1))))
        }
    }

    @Test fun `an overlap the server finds is a conflict`() = runBlocking {
        try {
            repository(status = 409, body = "{}").updateItems(12, listOf(TimetableItemChange.AddLecture(1)))
            fail("Expected a conflict")
        } catch (_: ActivityConflictException) {
        }
    }

    @Test fun `copying a table asks the server to copy it, and only that`() = runBlocking {
        val creation = repository(body = """{"id":77}""").copyTable(42, 2026, SemesterType.AUTUMN)
        assertEquals("POST /api/v2/timetables", requests.single().line())
        val body = requests.single().json()
        assertEquals(42, body["sourceTimetableId"].asInt)
        assertEquals(2026, body["year"].asInt)
        assertEquals(3, body["semester"].asInt)
        // The server takes exactly one of the two.
        assertTrue(!body.has("lectureIds"))
        assertEquals(77, creation.id)
    }

    @Test fun `a new table still sends no lectures and no source`() = runBlocking {
        repository(body = """{"id":78}""").createTable(2026, SemesterType.AUTUMN)
        val body = requests.single().json()
        assertEquals("[]", body["lectureIds"].toString())
        assertTrue(!body.has("sourceTimetableId"))
    }

    @Test fun `sharing reads which timetable friends see, in the user's order`() = runBlocking {
        val sharing = repository(
            body = """{"timetables":[
                |{"id":9,"name":"Plan B","year":2026,"semester":3,"timeTableOrder":1,"isMain":false,"isShared":true},
                |{"id":4,"name":"Plan A","year":2026,"semester":3,"timeTableOrder":0,"isMain":true,"isShared":false}]}""".trimMargin()
        ).getSharing(2026, SemesterType.AUTUMN)
        assertEquals("GET /api/v2/timetables?year=2026&semester=3", requests.single().line())
        assertEquals(listOf("Plan A", "Plan B"), sharing.timetables.map { it.title })
        assertEquals(9, sharing.sharedTimetableID)
    }

    @Test fun `nothing marked shared means the enrolled lectures are`() = runBlocking {
        val sharing = repository(body = """{"timetables":[{"id":4,"name":"A","year":2026,"semester":3,"timeTableOrder":0}]}""")
            .getSharing(2026, SemesterType.AUTUMN)
        assertNull(sharing.sharedTimetableID)
    }

    @Test fun `sharing the enrolled lectures sends a null timetable`() = runBlocking {
        val repository = repository(body = """{"timetableType":"scholar","timetableId":null,"name":"","year":2026,"semester":3}""")
        repository.setSharedTimetable(2026, SemesterType.AUTUMN, null)
        repository.setSharedTimetable(2026, SemesterType.AUTUMN, 9)
        assertEquals(listOf("PATCH /api/v2/timetables/shared", "PATCH /api/v2/timetables/shared"), requests.map { it.line() })
        val enrolled = requests[0].json()
        assertTrue(enrolled.has("timetableId") && enrolled["timetableId"].isJsonNull)
        assertEquals(2026, enrolled["year"].asInt)
        assertEquals(3, enrolled["semester"].asInt)
        assertEquals(9, requests[1].json()["timetableId"].asInt)
    }

    @Test fun `shared semesters come newest first`() = runBlocking {
        val terms = repository(body = """{"semesters":[{"year":2025,"semester":3},{"year":2026,"semester":1},{"year":2025,"semester":4}]}""")
            .getSharedSemesters()
        assertEquals("GET /api/v2/timetables/shared/semesters", requests.single().line())
        assertEquals(
            listOf(FriendTimetableTerm(2026, SemesterType.SPRING), FriendTimetableTerm(2025, SemesterType.WINTER), FriendTimetableTerm(2025, SemesterType.AUTUMN)),
            terms,
        )
    }

    @Test fun `what friends see is read with its custom blocks`() = runBlocking {
        val shared = repository(body = """{"timetableType":"timetable","timetableId":9,"name":"Plan B","year":2026,"semester":3,
            |"lectures":[],"customBlocks":[{"id":3,"block_name":"Gym","place":"","day":0,"begin":540,"end":600}]}""".trimMargin())
            .getSharedTimetable(2026, SemesterType.AUTUMN)
        assertEquals("GET /api/v2/timetables/shared?year=2026&semester=3", requests.single().line())
        assertEquals(listOf(ActivityTime(0, 540, 600)), shared.activities.single().ranges)
    }

    @Test fun `the semesters with timetables are read from by-semester`() = runBlocking {
        val terms = repository(body = """{"semesters":[{"year":2026,"semester":3,"timetables":[{"id":4,"name":"A"}]}]}""")
            .getTimetableSemesters()
        assertEquals("GET /api/v2/timetables/by-semester", requests.single().line())
        assertEquals(listOf(FriendTimetableTerm(2026, SemesterType.AUTUMN)), terms)
    }

    @Test fun `sharable semesters join shared and owned ones, newest first, once each`() = runBlocking {
        val repository = repository(
            bodies = mapOf(
                "/api/v2/timetables/shared/semesters" to """{"semesters":[{"year":2025,"semester":1},{"year":2026,"semester":3}]}""",
                "/api/v2/timetables/by-semester" to """{"semesters":[{"year":2026,"semester":3,"timetables":[]},{"year":2026,"semester":1,"timetables":[]}]}""",
            )
        )
        assertEquals(
            listOf(FriendTimetableTerm(2026, SemesterType.AUTUMN), FriendTimetableTerm(2026, SemesterType.SPRING), FriendTimetableTerm(2025, SemesterType.SPRING)),
            TimetableSharingUseCase(repository).fetchSharableTerms(),
        )
    }

    private fun Request.line() = "$method ${url.encodedPath}${url.encodedQuery?.let { "?$it" }.orEmpty()}"

    private fun Request.json(): JsonObject {
        val buffer = Buffer()
        body!!.writeTo(buffer)
        return gson.fromJson(buffer.readUtf8(), JsonObject::class.java)
    }

    private fun repository(status: Int = 200, body: String = "", bodies: Map<String, String> = emptyMap()): OTLTimetableRepository {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            requests += chain.request()
            val body = bodies[chain.request().url.encodedPath] ?: body
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(status)
                .message("Test response")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }.build()
        val retrofit = Retrofit.Builder().baseUrl("https://example.test/")
            .client(client).addConverterFactory(GsonConverterFactory.create(gson)).build()
        return OTLTimetableRepository(NetworkModule.provideOTLTimetableApi(retrofit), gson)
    }
}
