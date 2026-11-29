package org.sparcs.soap.friendsTests

import com.google.gson.Gson
import kotlinx.coroutines.test.runTest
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
import org.junit.Test
import org.sparcs.soap.app.domain.error.NetworkError
import org.sparcs.soap.app.domain.error.otl.AddFriendError
import org.sparcs.soap.app.domain.error.otl.FriendUseCaseError
import org.sparcs.soap.app.domain.helpers.FriendCode
import org.sparcs.soap.app.domain.enums.otl.SemesterType
import org.sparcs.soap.app.domain.models.otl.Friend
import org.sparcs.soap.app.domain.models.otl.FriendTimetable
import org.sparcs.soap.app.domain.models.otl.FriendTimetableTerm
import org.sparcs.soap.app.domain.models.otl.LectureFriends
import org.sparcs.soap.app.domain.repositories.otl.OTLFriendRepository
import org.sparcs.soap.app.domain.repositories.otl.OTLFriendRepositoryProtocol
import org.sparcs.soap.app.domain.models.otl.FriendList
import org.sparcs.soap.app.domain.usecases.otl.FriendUseCase
import org.sparcs.soap.app.networking.NetworkModule
import org.sparcs.soap.app.networking.responseDTO.otl.FriendListResponseDTO
import org.sparcs.soap.buddyTestSupport.MockCrashlyticsService
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.time.Instant

class FriendDataTest {
    private val gson = Gson()

    @Test fun `only six characters from the server's alphabet are accepted`() {
        assertEquals("ACD347", FriendCode.normalized(" acD347\n"))
        // B, I, O, 0, 1, 8 and the like are left out of the alphabet as look-alikes.
        listOf("", "ACD34", "ACD3477", "ACD!47", "ＡＣＤ３４７", "acdß47", "AC D47", "ABC123", "OO1I80").forEach {
            assertNull(it, FriendCode.normalized(it))
        }
    }

    @Test fun `sanitizing keeps only what a code can contain`() {
        assertEquals("ACD347", FriendCode.sanitized("a-c d3４47xyz"))
        assertEquals("", FriendCode.sanitized("가나다!!"))
        assertEquals("", FriendCode.sanitized("B0O1I8"))
        assertEquals("ACD", FriendCode.sanitized("abcd"))
    }

    @Test fun `friend list parses checkedAt with and without fractional seconds`() {
        val withFraction = """{"checkedAt":"2026-09-28T04:31:18.000Z","friends":[{"id":1,"name":"Sujin","isFavorite":true,"hasScheduleNow":false}]}"""
        val plain = """{"checkedAt":"2026-09-28T04:31:18Z","friends":[]}"""
        val expected = Instant.parse("2026-09-28T04:31:18Z")

        val list = gson.fromJson(withFraction, FriendListResponseDTO::class.java).toModel()
        assertEquals(expected, list.checkedAt)
        assertEquals(listOf(Friend(1, "Sujin", isFavorite = true, hasScheduleNow = false)), list.friends)
        assertEquals(expected, gson.fromJson(plain, FriendListResponseDTO::class.java).toModel().checkedAt)
    }

    @Test fun `hasScheduleNow keeps true, false and null from the server`() {
        val json = """{"checkedAt":null,"friends":[
            {"id":1,"name":"A","isFavorite":false,"hasScheduleNow":true},
            {"id":2,"name":"B","isFavorite":false,"hasScheduleNow":false},
            {"id":3,"name":"C","isFavorite":false,"hasScheduleNow":null},
            {"id":4,"name":"D","isFavorite":false}
        ]}"""
        val friends = gson.fromJson(json, FriendListResponseDTO::class.java).toModel().friends
        assertEquals(listOf(true, false, null, null), friends.map { it.hasScheduleNow })
    }

    @Test fun `missing or malformed checkedAt and friends degrade gracefully`() {
        val list = gson.fromJson("""{"checkedAt":"yesterday"}""", FriendListResponseDTO::class.java).toModel()
        assertNull(list.checkedAt)
        assertTrue(list.friends.isEmpty())
    }

    @Test fun `repository uses the iOS endpoints and request bodies`() = runTest {
        val requests = mutableListOf<Request>()
        val repository = repository(200) { requests.add(it) }

        repository.fetchFriends()
        repository.addFriend("ACD347")
        repository.deleteFriend(7)
        repository.setFavorite(7, isFavorite = true)
        repository.fetchMyCode()

        assertEquals(
            listOf(
                "GET /api/v2/friends",
                "POST /api/v2/friends",
                "DELETE /api/v2/friends/7",
                "PATCH /api/v2/friends/7/favorite",
                "GET /api/v2/friends/code"
            ),
            requests.map { "${it.method} ${it.url.encodedPath}" }
        )
        assertEquals(mapOf("code" to "ACD347"), requests[1].jsonBody())
        assertEquals(mapOf("isFavorite" to true), requests[3].jsonBody())
    }

    @Test fun `a friend's shared semesters come newest first`() = runTest {
        val requests = mutableListOf<Request>()
        val terms = repositoryAnswering("""{"semesters":[{"year":2025,"semester":3},{"year":2026,"semester":1}]}""") { requests += it }
            .fetchSharedTimetableTerms(7)
        assertEquals("GET /api/v2/friends/7/timetables/shared/semesters", requests.single().line())
        assertEquals(listOf(FriendTimetableTerm(2026, SemesterType.SPRING), FriendTimetableTerm(2025, SemesterType.AUTUMN)), terms)
    }

    @Test fun `a friend's shared timetable says where it comes from`() = runTest {
        val requests = mutableListOf<Request>()
        val term = FriendTimetableTerm(2026, SemesterType.AUTUMN)
        val shared = repositoryAnswering(
            """{"timetableType":"timetable","timetableId":9,"name":"Plan B","year":2026,"semester":3,"lectures":[],
            |"customBlocks":[{"id":3,"block_name":"Gym","place":"","day":0,"begin":540,"end":600}]}""".trimMargin()
        ) { requests += it }.fetchSharedTimetable(7, term)
        assertEquals("GET /api/v2/friends/7/timetables/shared?year=2026&semester=3", requests.single().line())
        assertEquals(FriendTimetable.Source.Shared("Plan B"), shared.source)
        assertEquals(term, shared.term)
        assertEquals("friend-7-2026-3", shared.timetable.id)
        assertEquals(1, shared.timetable.activities.size)

        val enrolled = repositoryAnswering("""{"timetableType":"scholar","timetableId":null,"name":"","lectures":[],"customBlocks":[]}""")
            .fetchSharedTimetable(7, term)
        assertEquals(FriendTimetable.Source.Enrolment, enrolled.source)
    }

    @Test fun `friends in a lecture are read from its overlaps`() = runTest {
        val requests = mutableListOf<Request>()
        val friends = repositoryAnswering(
            """{"sameLecture":[{"id":1,"name":"Sujin","isFavorite":true,"timetable":{"id":null,"year":2026,"semester":3}}],
            |"sameCourseOtherSemester":[{"id":2,"name":"Minho","isFavorite":false,"timetable":{"id":5,"year":2025,"semester":1}}]}""".trimMargin()
        ) { requests += it }.fetchLectureFriends(11)
        assertEquals("GET /api/v2/friends/lectures/11/overlaps", requests.single().line())
        assertEquals("Sujin", friends.sameLecture.single().friend.name)
        assertTrue(friends.sameLecture.single().friend.isFavorite)
        // The overlaps endpoint doesn't say whether the friend is in class now.
        assertNull(friends.sameLecture.single().friend.hasScheduleNow)
        assertEquals(FriendTimetableTerm(2025, SemesterType.SPRING), friends.sameCourse.single().term)
    }

    @Test fun `friends in a lecture list favourites first, then the newest semester, then by name`() = runTest {
        fun entry(id: Int, name: String, favorite: Boolean, year: Int, semester: Int) =
            """{"id":$id,"name":"$name","isFavorite":$favorite,"timetable":{"id":null,"year":$year,"semester":$semester}}"""
        val friends = repositoryAnswering(
            """{"sameLecture":[],"sameCourseOtherSemester":[
            |${entry(1, "Zoe", false, 2026, 1)},${entry(2, "minho", false, 2025, 3)},${entry(3, "Bora", true, 2024, 1)},
            |${entry(4, "Ari", false, 2026, 1)},${entry(5, "Chan", true, 2025, 1)}]}""".trimMargin()
        ).fetchLectureFriends(11)
        assertEquals(listOf("Chan", "Bora", "Ari", "Zoe", "minho"), friends.sameCourse.map { it.friend.name })
    }

    @Test fun `no overlaps is empty`() = runTest {
        assertTrue(repositoryAnswering("{}").fetchLectureFriends(11).isEmpty)
    }

    @Test fun `resetting the code replaces it`() = runTest {
        val requests = mutableListOf<Request>()
        val code = repositoryAnswering("""{"code":"TUVW79"}""") { requests += it }.regenerateMyCode()
        assertEquals("PUT /api/v2/friends/code", requests.single().line())
        assertEquals("TUVW79", code)
    }

    @Test fun `repository reads my code`() = runTest {
        assertEquals("ACD347", repository(200).fetchMyCode())
    }

    @Test fun `adding a friend tells the server's refusals apart`() = runTest {
        suspend fun refusal(status: Int, body: String = "", headers: Map<String, String> = emptyMap()): Throwable? = try {
            repositoryAnswering(body, status, headers).addFriend("ACD347")
            null
        } catch (e: Exception) {
            e
        }

        assertEquals(AddFriendError.InvalidCode, refusal(400, """{"statusCode":400,"message":"Invalid friend code"}"""))
        assertEquals(AddFriendError.InvalidCode, refusal(400, "not json"))
        // As production answers: the code nested in the error's message.
        assertEquals(
            AddFriendError.OwnCode,
            refusal(400, """{"message":{"code":"SELF_FRIENDSHIP","message":"You cannot add yourself as a friend"},"statusCode":400,"path":"/api/v2/friends"}""")
        )
        assertEquals(AddFriendError.OwnCode, refusal(400, """{"code":"SELF_FRIENDSHIP","message":"You cannot add yourself as a friend"}"""))
        assertEquals(AddFriendError.TooManyAttempts(120), refusal(429, headers = mapOf("Retry-After" to "120")))
        assertEquals(AddFriendError.TooManyAttempts(null), refusal(429))
        assertEquals(AddFriendError.Unavailable, refusal(503))
        assertTrue(refusal(404) is NetworkError.NotFound)
        assertEquals(500, (refusal(500) as NetworkError.ServerError).code)
        assertNull(refusal(201))
    }

    @Test fun `a refused code isn't reported as a crash`() = runTest {
        val crashlytics = MockCrashlyticsService()
        val useCase = FriendUseCase(FailingRepository(AddFriendError.OwnCode), crashlytics)

        val thrown = try {
            useCase.addFriend("ACD347")
            null
        } catch (e: Exception) {
            e
        }

        assertEquals(AddFriendError.OwnCode, thrown)
        assertNull(crashlytics.lastRecordedError)
    }

    @Test fun `use case records failures and wraps unknown errors`() = runTest {
        val crashlytics = MockCrashlyticsService()
        val useCase = FriendUseCase(FailingRepository(IllegalStateException("boom")), crashlytics)

        var thrown: Throwable? = null
        try {
            useCase.deleteFriend(3)
        } catch (error: Throwable) {
            thrown = error
        }

        assertTrue(thrown is FriendUseCaseError.Unknown)
        assertEquals("Friend", crashlytics.lastRecordedContext?.feature)
        assertEquals("deleteFriend", crashlytics.lastRecordedContext?.action)
        assertEquals("3", crashlytics.lastRecordedContext?.metadata?.get("friendID"))
    }

    @Test fun `use case passes network errors through unchanged`() = runTest {
        val useCase = FriendUseCase(FailingRepository(NetworkError.NotFound()), MockCrashlyticsService())
        var thrown: Throwable? = null
        try {
            useCase.fetchMyCode()
        } catch (error: Throwable) {
            thrown = error
        }
        assertTrue(thrown is NetworkError.NotFound)
    }

    private fun Request.jsonBody(): Map<*, *> {
        val buffer = Buffer()
        body!!.writeTo(buffer)
        return gson.fromJson(buffer.readUtf8(), Map::class.java)
    }

    private fun Request.line() = "$method ${url.encodedPath}${url.encodedQuery?.let { "?$it" }.orEmpty()}"

    private fun repositoryAnswering(
        body: String,
        status: Int = 200,
        headers: Map<String, String> = emptyMap(),
        onRequest: (Request) -> Unit = {},
    ): OTLFriendRepository {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            onRequest(chain.request())
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(status)
                .apply { headers.forEach { (name, value) -> header(name, value) } }
                .message("Test response")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }.build()
        val retrofit = Retrofit.Builder().baseUrl("https://example.test/")
            .client(client).addConverterFactory(GsonConverterFactory.create(gson)).build()
        return OTLFriendRepository(NetworkModule.provideOTLFriendApi(retrofit), gson)
    }

    private fun repository(status: Int, onRequest: (Request) -> Unit = {}): OTLFriendRepository {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            onRequest(chain.request())
            val path = chain.request().url.encodedPath
            val body = when {
                path.endsWith("/code") -> """{"code":"ACD347"}"""
                chain.request().method == "GET" -> """{"checkedAt":null,"friends":[]}"""
                else -> ""
            }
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
        return OTLFriendRepository(NetworkModule.provideOTLFriendApi(retrofit), gson)
    }

    private class FailingRepository(private val error: Exception) : OTLFriendRepositoryProtocol {
        override suspend fun fetchFriends(): FriendList = throw error
        override suspend fun addFriend(code: String) = throw error
        override suspend fun deleteFriend(id: Int) = throw error
        override suspend fun setFavorite(id: Int, isFavorite: Boolean) = throw error
        override suspend fun fetchMyCode(): String = throw error
        override suspend fun regenerateMyCode(): String = throw error
        override suspend fun fetchSharedTimetableTerms(friendID: Int): List<FriendTimetableTerm> = throw error
        override suspend fun fetchSharedTimetable(friendID: Int, term: FriendTimetableTerm): FriendTimetable = throw error
        override suspend fun fetchLectureFriends(lectureID: Int): LectureFriends = throw error
    }
}
