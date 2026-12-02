package org.sparcs.soap.campusMapTests

import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import org.sparcs.soap.app.features.campusMap.CampusCategory
import org.sparcs.soap.app.features.campusMap.CampusLocationsApi
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class CampusLocationsApiTest {
    @Test fun loadsListAndDetailUsingLocationContract() = runBlocking {
        val building = """{"id":"parent","name_ko":"학생회관","code":"N13","latitude":36.37,"longitude":127.36,"category":"BUILDING","is_visible":true}"""
        val cafe = """{"id":"child","building_id":"parent","name_en":"Cafe","category":"CAFE","is_visible":true}"""
        val detail = cafe.dropLast(1) + ""","keywords":"카페, 커피","time_info":{"opens_at":"09:00:00","closes_at":"17:00:00"}}"""
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val json = when (chain.request().url.encodedPath) {
                "/v1/locations" -> "[$building,$cafe]"
                "/v1/locations/child" -> detail
                else -> error("Unexpected path")
            }
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(200).message("OK").body(json.toResponseBody("application/json".toMediaType())).build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://example.invalid/v1/").client(client)
            .addConverterFactory(GsonConverterFactory.create()).build().create(CampusLocationsApi::class.java)
        val rows = api.locations().associateBy { it.id }
        val child = rows.getValue("child")
        val parent = rows.getValue("parent")
        val place = child.toPlace(rows[child.buildingId])!!
        assertEquals("N13", place.buildingCode)
        assertEquals(36.37, place.latitude, 0.0)
        assertEquals(CampusCategory.Cafe, place.category)
        assertNull(child.copy(visible = false).toPlace(parent))
        assertNull(child.toPlace(null))
        val full = api.detail(place.id).toPlace(parent)!!
        assertTrue(full.matches("커피"))
        assertEquals(7, full.hours.size)
        assertEquals(540, full.hours.first().intervals.single().opens)
        assertEquals(1020, full.hours.first().intervals.single().closes)
        val sparse = com.google.gson.Gson().fromJson(
            """{"id":"child","notes":{"summary":"Coffee shop","floor":"1F","phone_number":42}}""",
            org.sparcs.soap.app.features.campusMap.LocationDto::class.java
        ).mergeDetail(full)
        assertEquals("Coffee shop", sparse.description)
        assertEquals("1F", sparse.floor)
        assertNull(sparse.phone)
        assertEquals(full.hours, sparse.hours)
    }
}
