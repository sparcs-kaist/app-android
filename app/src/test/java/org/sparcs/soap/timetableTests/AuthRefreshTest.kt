package org.sparcs.soap.timetableTests

import androidx.activity.ComponentActivity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import androidx.work.Configuration
import androidx.work.WorkManager
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.sparcs.soap.app.cache.CachedTimetable
import org.sparcs.soap.app.cache.TimetableCache
import org.sparcs.soap.app.cache.TimetableCacheDAO
import org.sparcs.soap.app.domain.error.NetworkError
import org.sparcs.soap.app.domain.error.auth.AuthUseCaseError
import org.sparcs.soap.app.domain.helpers.CreditSummarySnapshotStore
import org.sparcs.soap.app.domain.helpers.TokenStorageProtocol
import org.sparcs.soap.app.domain.models.otl.CreditSummarySnapshot
import org.sparcs.soap.app.domain.repositories.AuthRepositoryProtocol
import org.sparcs.soap.app.domain.services.AuthenticationServiceProtocol
import org.sparcs.soap.app.domain.helpers.NotificationCategory
import org.sparcs.soap.app.domain.usecases.AuthUseCase
import org.sparcs.soap.app.networking.responseDTO.auth.SignInResponseDTO
import org.sparcs.soap.app.domain.usecases.FCMUseCaseProtocol
import org.sparcs.soap.app.networking.responseDTO.auth.TokenResponseDTO
import org.sparcs.soap.testSupport.MainDispatcherRule
import org.sparcs.soap.wearable.WearableDataManager
import org.sparcs.soap.widgets.WidgetSyncHelper
import org.sparcs.soap.widgets.buddyCreditsWidget.CreditSummarySyncManager
import org.sparcs.soap.widgets.buddyTimetableWidget.TimetableWidgetSyncManager
import org.sparcs.soap.widgets.buddyUpcomingClassWidget.UpComingWidgetSyncManager
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.lang.reflect.Proxy
import java.util.Date

@RunWith(RobolectricTestRunner::class)
class AuthRefreshTest {
    @get:Rule val dispatcher = MainDispatcherRule()
    private val storage = Storage()
    private val service = Service()
    private val authRepository = Repository()
    private val fcm = Fcm()

    // Sign-out clears the widgets, which schedules a WorkManager sync.
    @Before fun initWorkManager() {
        runCatching {
            WorkManager.initialize(RuntimeEnvironment.getApplication(), Configuration.Builder().build())
        }
    }

    private fun useCase(): AuthUseCase {
        val context = RuntimeEnvironment.getApplication()
        val dao = object : TimetableCacheDAO {
            override suspend fun getTimetable(key: String): CachedTimetable? = null
            override suspend fun saveTimetable(timetable: CachedTimetable) = Unit
            override suspend fun invalidate(key: String) = Unit
            override suspend fun getSummaries(): List<CachedTimetable> = emptyList()
            override suspend fun clear() = Unit
        }
        return AuthUseCase(
            service, authRepository, storage, unused(), unused(), unused(), fcm,
            WidgetSyncHelper(context, TimetableWidgetSyncManager(context), UpComingWidgetSyncManager(context),
                CreditSummarySyncManager(context, CreditSummarySnapshotStore(context), storage, WearableDataManager(context))),
            TimetableCache(dao),
        )
    }

    @Test fun validTokenIsReusedEvenDuringRefreshCooldown() = runTest {
        val model = useCase()
        service.failure = NetworkError.NoConnection()
        assertTrue(runCatching { model.refreshAccessToken() }.isFailure)
        storage.access = "valid"
        storage.expired = false
        model.refreshAccessToken()
        assertEquals("valid", model.getValidAccessToken())
        assertEquals(1, service.calls)
        assertTrue(model.isAuthenticatedFlow.first())
    }

    @Test fun missingAccessTokenRefreshesEvenWithFutureExpiration() = runTest {
        storage.expired = false
        val model = useCase()
        assertEquals("new-access", model.getValidAccessToken())
        assertEquals(1, service.calls)
        assertEquals("new-refresh", storage.refresh)
    }

    @Test fun unreadableRefreshTokenDoesNotSignOutOrClearStorage() = runTest {
        val failure = IOException("Keystore unavailable")
        storage.readFailure = failure
        val model = useCase()
        val error = runCatching { model.refreshAccessToken() }.exceptionOrNull()
        assertTrue(error is IOException)
        assertEquals(failure.message, error?.message)
        assertEquals(0, storage.clears)
        assertEquals(0, service.calls)
        assertTrue(model.isAuthenticatedFlow.first())
    }

    @Test fun writeFailureIsNotReportedAsRefreshSuccess() = runTest {
        val failure = IOException("Storage unavailable")
        storage.saveFailure = failure
        val model = useCase()
        val error = runCatching { model.getValidAccessToken() }.exceptionOrNull()
        assertTrue(error is IOException)
        assertEquals(failure.message, error?.message)
        assertEquals("old-refresh", storage.refresh)
        assertEquals(0, storage.clears)
        assertTrue(model.isAuthenticatedFlow.first())
    }

    @Test fun networkFailureRetainsItsCauseAndSession() = runTest {
        val failure = NetworkError.NoConnection()
        service.failure = failure
        val model = useCase()
        assertSame(failure, runCatching { model.getValidAccessToken() }.exceptionOrNull())
        assertEquals(0, storage.clears)
        assertTrue(model.isAuthenticatedFlow.first())
    }

    @Test fun rejectedRefreshClearsCreditSnapshotAndAuthentication() = runTest {
        val store = CreditSummarySnapshotStore(RuntimeEnvironment.getApplication())
        store.save(CreditSummarySnapshot(4.0, 100, 138))
        val model = useCase()
        service.failure = HttpException(Response.error<Any>(401, "Unauthorized".toResponseBody()))
        assertTrue(runCatching { model.refreshAccessToken(force = true) }.isFailure)
        assertFalse(model.isAuthenticatedFlow.first())
        assertNull(store.snapshot)
        assertEquals(1, storage.clears)
    }

    @Test fun refreshBeforeFirstTokensDoesNotClearSession() = runTest {
        storage.refresh = null
        val model = useCase()
        val error = runCatching { model.refreshAccessToken() }.exceptionOrNull()
        assertTrue(error is AuthUseCaseError.NoAccessToken)
        assertEquals(0, storage.clears)
        assertEquals(0, service.calls)
        assertFalse(model.isAuthenticatedFlow.first())
    }

    @Test fun rejectedRefreshForgetsThisDevicesRegistration() = runTest {
        val model = useCase()
        service.failure = HttpException(Response.error<Any>(401, "Unauthorized".toResponseBody()))
        assertTrue(runCatching { model.refreshAccessToken(force = true) }.isFailure)
        // So whoever signs in next registers this device rather than skipping it as unchanged.
        assertEquals(1, fcm.forgotten)
    }

    @Test fun missingRefreshTokenClearsCreditSnapshot() = runTest {
        val store = CreditSummarySnapshotStore(RuntimeEnvironment.getApplication())
        store.save(CreditSummarySnapshot(4.0, 100, 138))
        val model = useCase()
        storage.refresh = null
        assertTrue(runCatching { model.refreshAccessToken(force = true) }.isFailure)
        assertFalse(model.isAuthenticatedFlow.first())
        assertNull(store.snapshot)
        assertEquals(1, storage.clears)
    }

    @Test fun signOutWaitsForRefreshAndRevokesRotatedToken() = runTest {
        val model = useCase()
        service.gate = CompletableDeferred()
        val refresh = launch { runCatching { model.refreshAccessToken(force = true) } }
        service.started.await()

        val signOut = async { model.signOut() }
        testScheduler.runCurrent()
        service.gate!!.complete(Unit)
        refresh.join()
        signOut.await()

        assertEquals(listOf("new-refresh"), authRepository.logoutTokens)
        assertEquals(1, storage.clears)
        assertFalse(model.isAuthenticatedFlow.first())
    }

    @Test fun remoteSignOutFailureStillClearsLocalSession() = runTest {
        val model = useCase()
        authRepository.logoutFailure = NetworkError.NoConnection()

        model.signOut()

        assertEquals(listOf("old-refresh"), authRepository.logoutTokens)
        assertEquals(1, storage.clears)
        assertFalse(model.isAuthenticatedFlow.first())
    }

    private class Storage : TokenStorageProtocol {
        var access: String? = null
        var refresh: String? = "old-refresh"
        var expired = true
        var clears = 0
        var readFailure: Exception? = null
        var saveFailure: Exception? = null
        override fun save(accessToken: String, refreshToken: String) {
            saveFailure?.let { throw it }
            access = accessToken
            refresh = refreshToken
            expired = false
        }
        override fun getAccessToken() = access
        override fun getRefreshToken(): String? = refresh
        override fun hasStoredRefreshToken() = refresh != null
        override fun readRefreshToken(): String? {
            readFailure?.let { throw it }
            return refresh
        }
        override fun isTokenExpired() = expired
        override fun getTokenExpirationDate(): Date? = null
        override fun clearTokens() { clears++ }
    }

    private class Service : AuthenticationServiceProtocol {
        var calls = 0
        var failure: Exception? = null
        var gate: CompletableDeferred<Unit>? = null
        val started = CompletableDeferred<Unit>()
        override suspend fun authenticate(activity: ComponentActivity): Nothing = error("Unexpected sign in")
        override suspend fun refreshAccessToken(refreshToken: String): TokenResponseDTO {
            calls++
            started.complete(Unit)
            gate?.await()
            failure?.let { throw it }
            return TokenResponseDTO("new-access", "new-refresh")
        }
    }

    private class Repository : AuthRepositoryProtocol {
        val logoutTokens = mutableListOf<String>()
        var logoutFailure: Exception? = null
        override suspend fun requestToken(session: String, codeVerifier: String): SignInResponseDTO =
            error("Unexpected token request")
        override suspend fun refreshToken(refreshToken: String): TokenResponseDTO =
            error("Refresh goes through the authentication service")
        override suspend fun logout(refreshToken: String) {
            logoutTokens += refreshToken
            logoutFailure?.let { throw it }
        }
    }

    private inline fun <reified T> unused(): T = Proxy.newProxyInstance(
        T::class.java.classLoader, arrayOf(T::class.java),
    ) { _, method, _ -> error("Unexpected call: ${method.name}") } as T

    private class Fcm : FCMUseCaseProtocol {
        var forgotten = 0
        override suspend fun register(fcmToken: String) = Unit
        override suspend fun unregister() = Unit
        override fun forgetRegistration() { forgotten += 1 }
        override suspend fun notificationPreferences(): Map<NotificationCategory, Boolean> = emptyMap()
        override suspend fun setNotifications(category: NotificationCategory, enabled: Boolean) = Unit
    }
}
