package org.sparcs.soap.app.features.friends.sharing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.sparcs.soap.R
import org.sparcs.soap.app.domain.helpers.AlertState
import org.sparcs.soap.app.domain.models.otl.FriendTimetableTerm
import org.sparcs.soap.app.domain.models.otl.Semester
import org.sparcs.soap.app.domain.models.otl.Timetable
import org.sparcs.soap.app.domain.models.otl.TimetableSharing
import org.sparcs.soap.app.domain.services.AnalyticsServiceProtocol
import org.sparcs.soap.app.domain.services.CrashlyticsServiceProtocol
import org.sparcs.soap.app.domain.usecases.otl.TimetableSharingUseCaseProtocol
import org.sparcs.soap.app.domain.usecases.otl.TimetableUseCaseProtocol
import org.sparcs.soap.app.features.friends.event.FriendsListViewEvent
import org.sparcs.soap.app.shared.extensions.toAlertState
import javax.inject.Inject

interface TimetableSharingViewModelProtocol {
    val listState: StateFlow<TimetableSharingViewModel.ListState>

    /** The semesters with something to share, newest first. */
    val semesters: StateFlow<List<Semester>>

    /** Each semester's choices and which one friends see, by [Semester.id]. */
    val sharings: StateFlow<Map<String, TimetableSharingViewModel.SharingState>>

    /** What each choice looks like, by [TimetableSharingViewModel.previewKey]. Absent while it loads. */
    val previews: StateFlow<Map<String, Timetable>>

    /** Semesters whose choice is being saved; their choices wait until it's done. */
    val savingSemesters: StateFlow<Set<String>>
    val alertState: StateFlow<AlertState?>

    /** A pull-to-refresh is in flight: until the list and every semester it reloads have answered. */
    val isRefreshing: StateFlow<Boolean>

    fun load()
    fun refresh()
    fun loadSharing(semester: Semester)
    fun share(timetableID: Int?, semester: Semester)
    fun loadPreview(timetableID: Int?, semester: Semester)
    fun dismissAlert()
}

/**
 * Which timetable friends see, semester by semester. Backs both the semester list and each
 * semester's page, so a choice made on a page shows in the list as soon as the user goes back.
 */
@HiltViewModel
class TimetableSharingViewModel @Inject constructor(
    private val timetableUseCase: TimetableUseCaseProtocol,
    private val sharingUseCase: TimetableSharingUseCaseProtocol,
    private val crashlyticsService: CrashlyticsServiceProtocol,
    private val analyticsService: AnalyticsServiceProtocol,
) : ViewModel(), TimetableSharingViewModelProtocol {

    sealed interface ListState {
        data object Loading : ListState
        data object Loaded : ListState
        data class Error(val error: Exception) : ListState
    }

    sealed interface SharingState {
        data object Loading : SharingState
        data class Loaded(val sharing: TimetableSharing) : SharingState
        data class Error(val error: Exception) : SharingState
    }

    private val _listState = MutableStateFlow<ListState>(ListState.Loading)
    override val listState: StateFlow<ListState> = _listState.asStateFlow()

    private val _semesters = MutableStateFlow<List<Semester>>(emptyList())
    override val semesters: StateFlow<List<Semester>> = _semesters.asStateFlow()

    private val _sharings = MutableStateFlow<Map<String, SharingState>>(emptyMap())
    override val sharings: StateFlow<Map<String, SharingState>> = _sharings.asStateFlow()

    private val _previews = MutableStateFlow<Map<String, Timetable>>(emptyMap())
    override val previews: StateFlow<Map<String, Timetable>> = _previews.asStateFlow()

    private val _savingSemesters = MutableStateFlow<Set<String>>(emptySet())
    override val savingSemesters: StateFlow<Set<String>> = _savingSemesters.asStateFlow()

    private val _alertState = MutableStateFlow<AlertState?>(null)
    override val alertState: StateFlow<AlertState?> = _alertState.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    override val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    /**
     * Per semester, bumped by every load and every change, so an answer to an older request,
     * such as a load that began before the user chose, can't replace a newer one.
     */
    private val requestGenerations = mutableMapOf<String, Int>()

    /** Per semester, what the server last confirmed, to fall back to if a change fails. */
    private val confirmed = mutableMapOf<String, TimetableSharing>()

    /** Previews being fetched, so each is fetched once. */
    private val loadingPreviews = mutableSetOf<String>()

    /** Previews shown as an empty grid because they couldn't load; the next request fetches them again. */
    private val failedPreviews = mutableSetOf<String>()

    init {
        load()
    }

    /**
     * Lists the semesters with the user's timetables or enrolled lectures, and the current one
     * even when it has neither, since that's the one friends look at most.
     */
    override fun load() {
        viewModelScope.launch { fetchSemesters() }
    }

    /** Reloads the list and every semester in it, and says so until all of them have answered. */
    override fun refresh() {
        if (_isRefreshing.value) return
        _isRefreshing.value = true
        viewModelScope.launch {
            try {
                coroutineScope {
                    launch { fetchSemesters() }
                    _semesters.value.forEach { semester ->
                        startSharingLoad(semester)?.let { request -> launch { fetchSharing(semester, request) } }
                    }
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    private suspend fun fetchSemesters() {
        try {
            val (all, sharable, current) = coroutineScope {
                val all = async { timetableUseCase.getSemesters() }
                val sharable = async { sharingUseCase.fetchSharableTerms() }
                val current = async {
                    try {
                        timetableUseCase.getCurrentSemester()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        null
                    }
                }
                Triple(all.await(), sharable.await().toSet(), current.await())
            }
            _semesters.value = all
                .filter { it == current || FriendTimetableTerm(it.year, it.semesterType) in sharable }
                .sortedDescending()
            _listState.value = ListState.Loaded
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            crashlyticsService.recordException(e)
            _listState.value = ListState.Error(e)
        }
    }

    override fun loadSharing(semester: Semester) {
        val request = startSharingLoad(semester) ?: return
        viewModelScope.launch { fetchSharing(semester, request) }
    }

    /** Claims the next request for [semester], or `null` when a load shouldn't start now. */
    private fun startSharingLoad(semester: Semester): Int? {
        // A save under way already knows the newest choice; a load now could return the old one.
        if (semester.id in _savingSemesters.value) return null
        val request = nextRequest(semester)
        if (_sharings.value[semester.id] !is SharingState.Loaded) setSharing(semester, SharingState.Loading)
        return request
    }

    private suspend fun fetchSharing(semester: Semester, request: Int) {
        try {
            val sharing = sharingUseCase.fetchSharing(semester)
            if (!isLatest(request, semester)) return
            confirmed[semester.id] = sharing
            setSharing(semester, SharingState.Loaded(sharing))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isLatest(request, semester)) return
            crashlyticsService.recordException(e)
            setSharing(semester, SharingState.Error(e))
        }
    }

    /**
     * Shares [timetableID], or the enrolled lectures when it's `null`. The checkmark moves at once
     * and moves back if the server refuses. One change per semester at a time, so two can't reach
     * the server out of order.
     */
    override fun share(timetableID: Int?, semester: Semester) {
        if (semester.id in _savingSemesters.value) return
        val sharing = (_sharings.value[semester.id] as? SharingState.Loaded)?.sharing ?: return
        if (sharing.sharedTimetableID == timetableID) return
        _savingSemesters.update { it + semester.id }
        // Turns away any load already under way: it may answer with the choice from before.
        val request = nextRequest(semester)
        val chosen = sharing.sharing(timetableID)
        setSharing(semester, SharingState.Loaded(chosen))
        viewModelScope.launch {
            try {
                sharingUseCase.share(timetableID, semester)
                confirmed[semester.id] = chosen
                analyticsService.logEvent(FriendsListViewEvent.SharedTimetableChanged)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                crashlyticsService.recordException(e)
                if (isLatest(request, semester)) {
                    setSharing(semester, SharingState.Loaded(confirmed[semester.id] ?: sharing))
                }
                _alertState.value = e.toAlertState(R.string.error_unknown_try_again)
                    .copy(titleResId = R.string.timetable_sharing_error)
            } finally {
                _savingSemesters.update { it - semester.id }
            }
        }
    }

    /** Loads what friends would see for a choice: the timetable itself, or the enrolled lectures. */
    override fun loadPreview(timetableID: Int?, semester: Semester) {
        val key = previewKey(timetableID, semester)
        if ((key in _previews.value && key !in failedPreviews) || !loadingPreviews.add(key)) return
        viewModelScope.launch {
            val table = try {
                val table = if (timetableID != null) timetableUseCase.getTable(timetableID)
                else timetableUseCase.getMyTable(semester)
                failedPreviews.remove(key)
                table
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The choice can still be made without a preview; the grid stays empty until a
                // later request loads it.
                crashlyticsService.recordException(e)
                failedPreviews.add(key)
                _previews.value[key] ?: Timetable(key, emptyList())
            } finally {
                loadingPreviews.remove(key)
            }
            _previews.update { it + (key to table) }
        }
    }

    override fun dismissAlert() {
        _alertState.value = null
    }

    private fun setSharing(semester: Semester, state: SharingState) {
        _sharings.update { it + (semester.id to state) }
    }

    private fun nextRequest(semester: Semester): Int {
        val next = (requestGenerations[semester.id] ?: 0) + 1
        requestGenerations[semester.id] = next
        return next
    }

    private fun isLatest(request: Int, semester: Semester) = requestGenerations[semester.id] == request

    companion object {
        fun previewKey(timetableID: Int?, semester: Semester): String =
            timetableID?.let { "table-$it" } ?: "enrolled-${semester.id}"
    }
}
