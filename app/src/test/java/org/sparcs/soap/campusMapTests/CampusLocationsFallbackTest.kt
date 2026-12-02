package org.sparcs.soap.campusMapTests

import android.app.Application
import android.os.Looper
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.sparcs.soap.app.features.campusMap.CampusLocationsViewModel
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class CampusLocationsFallbackTest {
    @Test fun freshInstallShowsBundledPlacesAfter404AndRefreshesWhenServerRecovers() {
        val available = AtomicBoolean(false)
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val ok = available.get()
            val json = if (ok) {
                """[{"id":"server-id","code":"E9","name_en":"Library","notes":{"summary":"Updated library"},"latitude":36.37,"longitude":127.36,"is_visible":true}]"""
            } else """{"detail":"Not Found"}"""
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(if (ok) 200 else 404).message(if (ok) "OK" else "Not Found")
                .body(json.toResponseBody("application/json".toMediaType())).build()
        }.build()
        val retrofit = Retrofit.Builder().baseUrl("https://example.invalid/v1/").client(client)
            .addConverterFactory(GsonConverterFactory.create()).build()
        val vm = CampusLocationsViewModel(retrofit, RuntimeEnvironment.getApplication())
        awaitRefresh(vm)
        assertTrue(vm.offline)
        assertEquals(220, vm.model!!.data.places.size)
        assertTrue(vm.model!!.search("E11").isNotEmpty())

        val library = vm.model!!.data.places.single { it.id == "E9" }
        assertTrue(library.hours.isNotEmpty())
        assertFalse(library.description.isNullOrBlank())
        assertEquals("042-350-2316", vm.model!!.data.places.single { it.id == "O1" }.phone)

        available.set(true)
        vm.refresh()
        awaitRefresh(vm)
        assertFalse(vm.offline)
        val remote = vm.model!!.data.places.single()
        assertEquals("server-id", remote.id)
        assertEquals("Updated library", remote.description)
        assertEquals(library.hours, remote.hours)

        available.set(false)
        val reopened = CampusLocationsViewModel(retrofit, RuntimeEnvironment.getApplication())
        awaitRefresh(reopened)
        assertTrue(reopened.offline)
        assertEquals(remote, reopened.model!!.data.places.single())
    }

    private fun awaitRefresh(vm: CampusLocationsViewModel) {
        val deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(10)
        while (vm.loading && System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertFalse("Campus refresh timed out", vm.loading)
    }
}
