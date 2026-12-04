package org.sparcs.soap.app.features.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.sparcs.soap.app.ChannelManager
import org.sparcs.soap.app.domain.repositories.AppVersionRepositoryProtocol
import org.sparcs.soap.app.domain.usecases.AuthUseCaseProtocol
import org.sparcs.soap.app.domain.usecases.UserUseCaseProtocol
import org.sparcs.soap.app.domain.usecases.taxi.TaxiLocationUseCaseProtocol
import org.sparcs.soap.app.shared.extensions.isUpdateRequired
import timber.log.Timber
import javax.inject.Inject
import org.sparcs.soap.app.domain.services.TaxiUnreadStoreProtocol
import org.sparcs.soap.app.domain.services.NotificationInboxStoreProtocol

@HiltViewModel
class MainViewModel @Inject constructor(
    private val appVersionRepository: AppVersionRepositoryProtocol,
    private val authUseCase: AuthUseCaseProtocol,
    private val userUseCase: UserUseCaseProtocol,
    private val taxiLocationUseCase: TaxiLocationUseCaseProtocol,
    taxiUnreadStore: TaxiUnreadStoreProtocol,
    private val notificationInboxStore: NotificationInboxStoreProtocol,
) : ViewModel() {

    /**
     * Marks the Feed or Ara notification you opened read in the Feed tab's list. It may have been
     * read there already, so the count is fetched again rather than lowered. If you're signed out,
     * it waits until you sign in again.
     */
    fun markNotificationRead(inboxId: String) {
        viewModelScope.launch {
            authUseCase.isAuthenticatedFlow.first { it }
            try {
                notificationInboxStore.markRead(inboxId, wasUnread = false)
                // A failed mark already fetches the count again.
                notificationInboxStore.refreshNow()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to mark the opened notification read")
            }
        }
    }

    /** Unread Taxi chats, for the Taxi tab's badge. */
    val taxiUnreadCount: StateFlow<Int> = taxiUnreadStore.totalCount

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _mustUpdate = MutableStateFlow(false)
    val mustUpdate: StateFlow<Boolean> = _mustUpdate.asStateFlow()

    private var lastCheckTime: Long? = null
    private var activationJob: Job? = null

    val isAuthenticated: StateFlow<Boolean?> = authUseCase.isAuthenticatedFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch {
            authUseCase.isAuthenticatedFlow.collect { authStatus ->
                Timber.d("Auth Status changed: $authStatus")
            }
        }
    }

    fun onActivation(currentVersion: String) {
        if (activationJob?.isActive == true) return

        activationJob = viewModelScope.launch {
            _isLoading.value = true
            try {
                checkUpdateIfNeeded(currentVersion)
            } catch (e: Exception) {
                Timber.e(e, "Update check failed")
            } finally {
                if (!_mustUpdate.value) {
                    _isLoading.value = false
                }
            }
        }
    }

    fun fetchUsersIfNeeded() {
        viewModelScope.launch {
            if (userUseCase.araUser != null && userUseCase.feedUser != null && userUseCase.taxiUser != null) {
                Timber.d("Users already fetched, skipping...")
                return@launch
            }

            if (isAuthenticated.value == false) return@launch

            try {
                Timber.d("Fetching users on activation/resume")
                userUseCase.fetchUsers()
                ChannelManager.updateProfile(
                    name = userUseCase.taxiUser?.name,
                    email = userUseCase.taxiUser?.email,
                    mobile = userUseCase.taxiUser?.phoneNumber,
                    memberId = userUseCase.feedUser?.id
                )
            } catch (e: Exception) {
                Timber.e(e, "User fetch failed")
            }
        }
    }
    private suspend fun checkUpdateIfNeeded(currentVersion: String) {
        val now = System.currentTimeMillis()
        val oneHourInMillis = 3600 * 1000L

        if (lastCheckTime == null || now - lastCheckTime!! > oneHourInMillis) {
            try {
                val versionInfo = appVersionRepository.fetchMinimumVersion()
                versionInfo.android?.let { minVersion ->
                    _mustUpdate.value = currentVersion.isUpdateRequired(minVersion)
                }
                lastCheckTime = now
            } catch (e: Exception) {
                Timber.e(e, "Version check failed")
            }
        }
    }

    fun fetchTaxiLocations() {
        viewModelScope.launch {
            try {
                taxiLocationUseCase.fetchLocations()
            } catch (e: Exception) {
                Timber.e(e, "Location fetch failed")
            }
        }
    }

    fun resetTimer() {
        lastCheckTime = null
    }
}