package org.sparcs.soap.app.features.lectureDetail

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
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
import org.sparcs.soap.app.domain.helpers.AlertState
import org.sparcs.soap.app.domain.models.otl.LectureFriends
import org.sparcs.soap.app.domain.usecases.otl.FriendUseCaseProtocol
import org.sparcs.soap.app.domain.models.otl.Course
import org.sparcs.soap.app.domain.models.otl.Lecture
import org.sparcs.soap.app.domain.models.otl.LectureHistory
import org.sparcs.soap.app.domain.models.otl.LectureReview
import org.sparcs.soap.app.domain.models.otl.Semester
import org.sparcs.soap.app.domain.services.AnalyticsServiceProtocol
import org.sparcs.soap.app.domain.services.CrashlyticsServiceProtocol
import org.sparcs.soap.app.domain.usecases.UserUseCaseProtocol
import org.sparcs.soap.app.domain.usecases.otl.CourseUseCaseProtocol
import org.sparcs.soap.app.domain.usecases.otl.ReviewUseCaseProtocol
import org.sparcs.soap.app.domain.usecases.otl.TimetableUseCaseProtocol
import org.sparcs.soap.app.features.lectureDetail.event.LectureDetailViewEvent
import org.sparcs.soap.app.shared.extensions.toAlertState
import org.sparcs.soap.app.shared.extensions.unescapeHash
import org.sparcs.soap.app.shared.viewModels.TextProcessingProtocol
import timber.log.Timber
import java.util.Date
import javax.inject.Inject

interface LectureDetailViewModelProtocol : TextProcessingProtocol {
    val lecture: StateFlow<Lecture>
    val course: StateFlow<Course?>
    val state: StateFlow<LectureDetailViewModel.ViewState>
    val reviews: StateFlow<List<LectureReview>>

    val writtenReview: StateFlow<LectureReview?>

    /** Friends sharing this lecture or its course; `null` until loaded, or when it couldn't be. */
    val friends: StateFlow<LectureFriends?>
    val canWriteReview: StateFlow<Boolean>

    val alertState: AlertState?
    var isAlertPresented: Boolean

    fun translateReview(content: String, targetLanguage: String, allowDownload: Boolean = false)
    fun summarizeReview(content: String)

    fun fetchCourse(courseID: Int)
    fun fetchReviews(lecture: Lecture)
    fun toggleReviewLike(review: LectureReview)
    fun updateWrittenReview(newReview: LectureReview)
}

@HiltViewModel
class LectureDetailViewModel @Inject constructor(
    private val courseUseCase: CourseUseCaseProtocol,
    private val reviewUseCase: ReviewUseCaseProtocol,
    private val timetableUseCase: TimetableUseCaseProtocol,
    private val userUseCase: UserUseCaseProtocol,
    private val friendUseCase: FriendUseCaseProtocol,
    private val crashlyticsService: CrashlyticsServiceProtocol,
    private val analyticsService: AnalyticsServiceProtocol,
    private val textProcessingDelegate: TextProcessingProtocol,
    savedStateHandle: SavedStateHandle,
) : ViewModel(), LectureDetailViewModelProtocol, TextProcessingProtocol by textProcessingDelegate {

    sealed class ViewState {
        data object Loading : ViewState()
        data object Loaded : ViewState()
        data class Error(val error: Exception) : ViewState()
    }

    private val initialLecture: Lecture by lazy {
        val json = savedStateHandle.get<String>("lecture_json")?.unescapeHash()
            ?: throw IllegalStateException("lecture_json is null. LectureDetailViewModel requires a lecture_json to initialize.")
        Gson().fromJson(json, Lecture::class.java)
    }

    // MARK: - Properties
    private val _lecture = MutableStateFlow(initialLecture)
    override val lecture: StateFlow<Lecture> = _lecture.asStateFlow()

    private val _course = MutableStateFlow<Course?>(null)
    override val course: StateFlow<Course?> = _course.asStateFlow()

    private val _state = MutableStateFlow<ViewState>(ViewState.Loading)
    override val state: StateFlow<ViewState> = _state

    private val _reviews = MutableStateFlow<List<LectureReview>>(emptyList())
    override val reviews: StateFlow<List<LectureReview>> = _reviews.asStateFlow()

    private val _writtenReview = MutableStateFlow<LectureReview?>(null)
    override val writtenReview: StateFlow<LectureReview?> = _writtenReview.asStateFlow()

    private val _canWriteReview = MutableStateFlow(false)

    private val _friends = MutableStateFlow<LectureFriends?>(null)
    override val friends: StateFlow<LectureFriends?> = _friends.asStateFlow()
    override val canWriteReview: StateFlow<Boolean> = _canWriteReview.asStateFlow()

    override var alertState: AlertState? by mutableStateOf(null)
    override var isAlertPresented: Boolean by mutableStateOf(false)

    private var reviewsJob: Job? = null

    init {
        fetchReviews(initialLecture)
        fetchCourse(initialLecture.courseID)
        fetchFriends(initialLecture.id)
    }

    /** Not worth an error on screen: without it the detail simply has no Friends section. */
    private fun fetchFriends(lectureID: Int) {
        viewModelScope.launch {
            try {
                _friends.value = friendUseCase.fetchLectureFriends(lectureID)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                crashlyticsService.recordException(e)
            }
        }
    }

    override fun fetchCourse(courseID: Int) {
        viewModelScope.launch {
            try {
                _course.value = courseUseCase.getCourse(courseID = courseID)
                analyticsService.logEvent(LectureDetailViewEvent.CourseLoaded)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                crashlyticsService.recordException(e)
            }
        }
    }

    override fun fetchReviews(lecture: Lecture) {
        reviewsJob?.cancel()
        reviewsJob = viewModelScope.launch {
            try {
                _state.value = ViewState.Loading
                _canWriteReview.value = false

                coroutineScope {
                    launch { loadWritingPermission(lecture) }

                    val allReviewsDef = async {
                        reviewUseCase.fetchReviews(
                            lecture.courseID,
                            lecture.professors.firstOrNull()?.id,
                            0,
                            100
                        )
                    }
                    val myWrittenReviewsDef = async { reviewUseCase.getWrittenReviews() }
                    val allReviews = allReviewsDef.await().reviews
                    val myTotalReviews = myWrittenReviewsDef.await()
                    splitMyReviewFromOthers(allReviews, myTotalReviews, lecture.courseID)
                    _state.value = ViewState.Loaded
                    analyticsService.logEvent(LectureDetailViewEvent.ReviewsLoaded)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                crashlyticsService.recordException(e)
                _canWriteReview.value = false
                _state.value = ViewState.Error(e)
            }
        }
    }

    private suspend fun loadWritingPermission(lecture: Lecture) {
        try {
            coroutineScope {
                val semester = async { timetableUseCase.getCurrentSemester() }
                val history = async {
                    ensureUserLoaded()
                    userUseCase.otlUser?.id?.let { reviewUseCase.fetchLectureHistory(it) }
                }
                updateWritingPermission(lecture, history.await(), semester.await())
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            _canWriteReview.value = false
            crashlyticsService.recordException(error)
        }
    }

    private suspend fun ensureUserLoaded() {
        if (userUseCase.otlUser == null) {
            try {
                userUseCase.fetchOTLUser()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "User fetch failed")
            }
        }
    }

    private fun updateWritingPermission(
        currentLecture: Lecture,
        historyList: List<LectureHistory>?,
        currentSemester: Semester?,
    ) {
        if (currentSemester == null) {
            _canWriteReview.value = false
            return
        }

        val targetId = currentLecture.id.toString().trim()

        var matchedHistory: LectureHistory? = null
        historyList?.forEach { history ->
            val hasMatch = history.lectures.any { it.lectureId.toString().trim() == targetId }
            if (hasMatch) {
                matchedHistory = history
                return@forEach
            }
        }

        if (matchedHistory != null) {
            val history = matchedHistory
            val isCurrentSemester =
                history.year.toString().trim() == currentSemester.year.toString().trim() &&
                        history.semester.toString()
                            .trim() == currentSemester.semesterType.toString().trim()

            _canWriteReview.value = if (isCurrentSemester) {
                val dropDeadline = currentSemester.eventDate.dropDeadlineDate
                val now = Date()
                val isAfter = dropDeadline?.before(now) ?: false
                isAfter
            } else {
                true
            }
        } else {
            _canWriteReview.value = false
        }
    }

    private fun splitMyReviewFromOthers(
        allReviews: List<LectureReview>,
        myTotalReviews: List<LectureReview>,
        courseId: Int,
    ) {
        val myReview = myTotalReviews.find { it.courseID == courseId }
        _writtenReview.value = myReview
        _reviews.value =
            if (myReview != null) allReviews.filter { it.id != myReview.id } else allReviews
    }

    override fun toggleReviewLike(review: LectureReview) {
        if (review.id == _writtenReview.value?.id) {
            alertState = AlertState(
                titleResId = R.string.warning,
                messageResId = R.string.review_like_warning
            )
            isAlertPresented = true
            return
        }
        val currentReviews = _reviews.value
        val isCurrentlyLiked = review.likedByUser

        val updatedReviews = currentReviews.map { target ->
            if (target.id == review.id) {
                val nextLikeCount = if (isCurrentlyLiked) target.like - 1 else target.like + 1
                target.copy(
                    likedByUser = !isCurrentlyLiked,
                    like = nextLikeCount
                )
            } else {
                target
            }
        }.toList()

        _reviews.value = updatedReviews

        viewModelScope.launch {
            try {
                reviewUseCase.likeReview(review.id, !isCurrentlyLiked)
                analyticsService.logEvent(LectureDetailViewEvent.ReviewLiked)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _reviews.value = currentReviews
                crashlyticsService.recordException(e)
                alertState = e.toAlertState(R.string.failed_to_like_review)
                isAlertPresented = true
            }
        }
    }

    override fun updateWrittenReview(newReview: LectureReview) {
        _writtenReview.value = newReview
    }

    override fun translateReview(content: String, targetLanguage: String, allowDownload: Boolean) {
        translate(content, targetLanguage, allowDownload, viewModelScope)
    }

    override fun summarizeReview(content: String) {
        summarizeReview(content, viewModelScope)
    }
}
