package org.sparcs.soap.app.features.friends

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.sparcs.soap.R
import org.sparcs.soap.app.domain.enums.otl.SemesterType
import org.sparcs.soap.app.domain.helpers.AlertState
import org.sparcs.soap.app.shared.extensions.toAlertState
import org.sparcs.soap.app.domain.models.otl.FriendTimetable
import org.sparcs.soap.app.domain.models.otl.FriendTimetableTerm
import org.sparcs.soap.app.domain.services.AnalyticsServiceProtocol
import org.sparcs.soap.app.domain.services.CrashlyticsServiceProtocol
import org.sparcs.soap.app.domain.usecases.otl.FriendUseCaseProtocol
import org.sparcs.soap.app.domain.usecases.otl.TimetableSharingUseCaseProtocol
import org.sparcs.soap.app.domain.usecases.otl.TimetableUseCaseProtocol
import org.sparcs.soap.app.features.friends.event.FriendTimetableViewEvent
import javax.inject.Inject

interface FriendTimetableViewModelProtocol {
    val friendName: String

    /** Whether the friend was in class when the screen was opened; `null` when the server couldn't tell. */
    val isInClass: Boolean?
    val state: StateFlow<FriendTimetableViewModel.ViewState>

    /** The semesters the friend has a timetable for, newest first. */
    val terms: StateFlow<List<FriendTimetableTerm>>
    val selectedTerm: StateFlow<FriendTimetableTerm?>

    /**
     * A timetable request is in flight. The table already on screen stays there meanwhile, so
     * switching semesters swaps one table for the next instead of flashing a spinner.
     */
    val isLoadingTimetable: StateFlow<Boolean>

    /** The shown semester's lectures the user takes too, by what the user shares for it. */
    val sharedLectureIDs: StateFlow<Set<Int>>

    val isFavorite: StateFlow<Boolean>
    val alertState: StateFlow<AlertState?>

    fun load()
    fun select(term: FriendTimetableTerm)
    fun lectureOpened()

    /**
     * Stars or unstars the friend. The star moves at once and moves back if the server refuses;
     * [onChanged] runs once the server has the change.
     */
    fun toggleFavorite(onChanged: () -> Unit = {})
    fun dismissAlert()
}

/**
 * A friend's timetable, one semester at a time: the one they share, or their enrolled lectures
 * when they share none. Opens on the semester it was given, such as the one a lecture they share
 * with the user is in, or else the current semester, or the newest when the friend has none for it.
 */
@HiltViewModel
class FriendTimetableViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val friendUseCase: FriendUseCaseProtocol,
    private val sharingUseCase: TimetableSharingUseCaseProtocol,
    private val timetableUseCase: TimetableUseCaseProtocol,
    private val crashlyticsService: CrashlyticsServiceProtocol,
    private val analyticsService: AnalyticsServiceProtocol,
) : ViewModel(), FriendTimetableViewModelProtocol {

    sealed interface ViewState {
        data object Loading : ViewState
        data class Loaded(val timetable: FriendTimetable) : ViewState

        /** The friend has neither shared a timetable nor enrolled in any lectures. */
        data object Empty : ViewState
        data class Error(val error: Exception) : ViewState
    }

    private val friendID: Int = checkNotNull(savedStateHandle[ARG_FRIEND_ID])
    override val friendName: String = savedStateHandle.get<String>(ARG_NAME).orEmpty()
    override val isInClass: Boolean? = when (savedStateHandle.get<Int>(ARG_IN_CLASS)) {
        1 -> true
        0 -> false
        else -> null
    }

    private val _state = MutableStateFlow<ViewState>(ViewState.Loading)
    override val state: StateFlow<ViewState> = _state.asStateFlow()

    private val _terms = MutableStateFlow<List<FriendTimetableTerm>>(emptyList())
    override val terms: StateFlow<List<FriendTimetableTerm>> = _terms.asStateFlow()

    private val _selectedTerm = MutableStateFlow(initialTerm(savedStateHandle))
    override val selectedTerm: StateFlow<FriendTimetableTerm?> = _selectedTerm.asStateFlow()

    private val _isLoadingTimetable = MutableStateFlow(false)
    override val isLoadingTimetable: StateFlow<Boolean> = _isLoadingTimetable.asStateFlow()

    private val _isFavorite = MutableStateFlow(savedStateHandle.get<Boolean>(ARG_FAVORITE) ?: false)
    override val isFavorite: StateFlow<Boolean> = _isFavorite.asStateFlow()

    private val _alertState = MutableStateFlow<AlertState?>(null)
    override val alertState: StateFlow<AlertState?> = _alertState.asStateFlow()

    /** A favourite change on its way to the server; another waits until it's done. */
    private var isSavingFavorite = false

    private val _sharedLectureIDs = MutableStateFlow<Set<Int>>(emptySet())
    override val sharedLectureIDs: StateFlow<Set<Int>> = _sharedLectureIDs.asStateFlow()

    /** The load or semester switch under way. A newer one cancels it, so its answer is never shown. */
    private var job: Job? = null

    init {
        load()
    }

    /**
     * Loads the friend's semesters, then the selected one's timetable, keeping the selection across
     * reloads. With nothing selected yet it opens on the current semester, or else the newest.
     */
    override fun load() {
        job?.cancel()
        job = viewModelScope.launch {
            try {
                val terms = coroutineScope {
                    val current = if (_selectedTerm.value == null) async { currentTerm() } else null
                    val terms = friendUseCase.fetchSharedTimetableTerms(friendID)
                    current?.await()?.takeIf { it in terms }?.let { _selectedTerm.value = it }
                    terms
                }
                _terms.value = terms
                val term = _selectedTerm.value?.takeIf { it in terms } ?: terms.firstOrNull()
                if (term == null) {
                    _selectedTerm.value = null
                    _state.value = ViewState.Empty
                    return@launch
                }
                show(term)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                crashlyticsService.recordException(e)
                _state.value = ViewState.Error(e)
            }
        }
    }

    override fun select(term: FriendTimetableTerm) {
        if (term == _selectedTerm.value || term !in _terms.value) return
        analyticsService.logEvent(FriendTimetableViewEvent.SemesterChanged)
        job?.cancel()
        job = viewModelScope.launch { show(term) }
    }

    override fun lectureOpened() {
        analyticsService.logEvent(FriendTimetableViewEvent.LectureOpened)
    }

    override fun toggleFavorite(onChanged: () -> Unit) {
        if (isSavingFavorite) return
        isSavingFavorite = true
        val chosen = !_isFavorite.value
        _isFavorite.value = chosen
        viewModelScope.launch {
            try {
                friendUseCase.setFavorite(friendID, chosen)
                analyticsService.logEvent(FriendTimetableViewEvent.FavoriteToggled)
                onChanged()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                crashlyticsService.recordException(e)
                _isFavorite.value = !chosen
                _alertState.value = e.toAlertState(R.string.error_unknown_try_again)
                    .copy(titleResId = R.string.friends_error_title)
            } finally {
                isSavingFavorite = false
            }
        }
    }

    override fun dismissAlert() {
        _alertState.value = null
    }

    private suspend fun show(term: FriendTimetableTerm) {
        if (_state.value !is ViewState.Loaded) _state.value = ViewState.Loading
        _selectedTerm.value = term
        _isLoadingTimetable.value = true
        try {
            val (timetable, ownIDs) = coroutineScope {
                val own = async { ownLectureIDs(term) }
                friendUseCase.fetchSharedTimetable(friendID, term) to own.await()
            }
            _sharedLectureIDs.value = timetable.timetable.lectures.map { it.id }.filterTo(mutableSetOf()) { it in ownIDs }
            _state.value = ViewState.Loaded(timetable)
            analyticsService.logEvent(FriendTimetableViewEvent.TimetableLoaded)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            crashlyticsService.recordException(e)
            _state.value = ViewState.Error(e)
        } finally {
            _isLoadingTimetable.value = false
        }
    }

    /** The semester under way, or `null` when it can't be read. */
    private suspend fun currentTerm(): FriendTimetableTerm? = try {
        timetableUseCase.getCurrentSemester().let { FriendTimetableTerm(it.year, it.semesterType) }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    /**
     * Compared with what the user shares for the semester, as the web does. Nothing is marked
     * when it can't be read.
     */
    private suspend fun ownLectureIDs(term: FriendTimetableTerm): Set<Int> = try {
        sharingUseCase.fetchSharedTimetable(term).lectures.mapTo(mutableSetOf()) { it.id }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        emptySet()
    }

    companion object {
        const val ARG_FRIEND_ID = "friendId"
        const val ARG_NAME = "name"
        const val ARG_FAVORITE = "favorite"
        const val ARG_IN_CLASS = "inClass"
        const val ARG_YEAR = "year"
        const val ARG_SEMESTER = "semester"

        /** The semester the screen was opened on, when one was given. */
        private fun initialTerm(savedStateHandle: SavedStateHandle): FriendTimetableTerm? {
            val year = savedStateHandle.get<Int>(ARG_YEAR)?.takeIf { it > 0 } ?: return null
            val semester = savedStateHandle.get<Int>(ARG_SEMESTER)?.takeIf { it in 1..4 } ?: return null
            return FriendTimetableTerm(year, SemesterType.fromRawValue(semester))
        }
    }
}
