package org.sparcs.soap.app.features.feed

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.sparcs.soap.R
import org.sparcs.soap.app.domain.enums.feed.FeedVoteType
import org.sparcs.soap.app.domain.error.feed.FeedPostUseCaseError
import org.sparcs.soap.app.domain.helpers.AlertState
import org.sparcs.soap.app.domain.models.feed.FeedPost
import org.sparcs.soap.app.domain.services.AnalyticsServiceProtocol
import org.sparcs.soap.app.domain.services.CrashlyticsServiceProtocol
import org.sparcs.soap.app.domain.services.NotificationInboxStoreProtocol
import org.sparcs.soap.app.domain.usecases.feed.FeedPostUseCaseProtocol
import org.sparcs.soap.app.features.feed.event.FeedPostRowEvent
import org.sparcs.soap.app.features.feed.event.FeedViewEvent
import org.sparcs.soap.app.shared.extensions.toAlertState
import timber.log.Timber
import javax.inject.Inject

interface FeedViewModelProtocol {
    val state: StateFlow<FeedViewModel.ViewState>
    var posts: List<FeedPost>
    val alertState: AlertState?
    var isAlertPresented: Boolean
    var isLoadingMore: Boolean
    /** Notifications in the list behind the ••• menu that you haven't read. */
    val unreadNotificationCount: StateFlow<Int>

    fun fetchInitialData()
    suspend fun loadNextPage()
    suspend fun deletePost(postID: String): Boolean
    fun upVote(postId: String)
    fun downVote(postId: String)
    fun refreshFeed()

    fun openSettingsTapped()
    fun openNotificationsTapped()
    fun writeFeedButtonTapped()
}

@HiltViewModel
class FeedViewModel @Inject constructor(
    private val feedPostUseCase: FeedPostUseCaseProtocol,
    private val crashlyticsService: CrashlyticsServiceProtocol,
    private val analyticsService: AnalyticsServiceProtocol,
    notificationInboxStore: NotificationInboxStoreProtocol,
) : ViewModel(), FeedViewModelProtocol {

    override val unreadNotificationCount: StateFlow<Int> = notificationInboxStore.unreadCount

    sealed interface ViewState {
        data object Loading : ViewState
        data class Loaded(val posts: List<FeedPost>) : ViewState
        data class Error(val error: Exception) : ViewState
    }

    // MARK: - Properties
    private var _state = MutableStateFlow<ViewState>(ViewState.Loading)
    override val state: StateFlow<ViewState> = _state.asStateFlow()

    override var posts: List<FeedPost> by mutableStateOf(emptyList())
    override var alertState: AlertState? by mutableStateOf(null)
    override var isAlertPresented: Boolean by mutableStateOf(false)

    //Infinite Scroll Properties
    private var nextCursor: String? = null
    override var isLoadingMore by mutableStateOf(false)

    private var hasNext: Boolean = false
    private var pageSize: Int = 20

    // MARK: - Functions
    override fun fetchInitialData() {
        _state.value = ViewState.Loading
        viewModelScope.launch {
            try {
                val page = feedPostUseCase.fetchPosts(cursor = null, page = pageSize)
                posts = page.items
                nextCursor = page.nextCursor
                hasNext = page.hasNext
                _state.value = ViewState.Loaded(posts)
            } catch (e: Exception) {
                Timber.e(e, "failed to fetch data")
                _state.value = ViewState.Error(e)
            }
        }
    }

    override suspend fun loadNextPage() {
        if (isLoadingMore || !hasNext) return
        isLoadingMore = true
        try {
            val page = feedPostUseCase.fetchPosts(cursor = nextCursor, page = pageSize)
            posts = posts + page.items
            nextCursor = page.nextCursor
            hasNext = page.hasNext
            _state.value = ViewState.Loaded(posts)
        } catch (e: Exception) {
            alertState = e.toAlertState(R.string.unable_to_load_more_posts)
            isAlertPresented = true
        } finally {
            isLoadingMore = false
        }
    }

    override suspend fun deletePost(postID: String): Boolean {
        return try {
            feedPostUseCase.deletePost(postID = postID)
            posts = posts.filterNot { it.id == postID }
            true
        } catch (e: Exception) {
            val useCaseError = e as? FeedPostUseCaseError
            alertState = e.toAlertState(
                useCaseError?.messageRes ?: R.string.unexpected_error_deleting_post
            )
            isAlertPresented = true
            false
        }
    }

    // MARK: - Functions
    override fun upVote(postId: String) {
        val prevPosts = this.posts
        val current = prevPosts.firstOrNull { it.id == postId } ?: return

        val updatedPost = when (current.myVote) {
            FeedVoteType.UP ->
                current.copy(myVote = null, upVotes = current.upVotes - 1)

            FeedVoteType.DOWN ->
                current.copy(
                    myVote = FeedVoteType.UP,
                    upVotes = current.upVotes + 1,
                    downVotes = current.downVotes - 1
                )

            null ->
                current.copy(myVote = FeedVoteType.UP, upVotes = current.upVotes + 1)
        }

        this.posts = prevPosts.map {
            if (it.id == postId) updatedPost else it
        }

        viewModelScope.launch {
            try {
                if (current.myVote == FeedVoteType.UP) {
                    feedPostUseCase.deleteVote(postID = postId)
                } else {
                    feedPostUseCase.vote(postID = postId, type = FeedVoteType.UP)
                }
                analyticsService.logEvent(FeedPostRowEvent.PostUpVoted)
            } catch (e: Exception) {
                posts = prevPosts
                alertState = e.toAlertState(R.string.error_failed_to_upvote)
                isAlertPresented = true
                crashlyticsService.recordException(e)
            }
        }
    }

    override fun downVote(postId: String) {
        val prevPosts = this.posts
        val current = prevPosts.firstOrNull { it.id == postId } ?: return

        val updatedPost = when (current.myVote) {
            FeedVoteType.DOWN ->
                current.copy(myVote = null, downVotes = current.downVotes - 1)

            FeedVoteType.UP ->
                current.copy(
                    myVote = FeedVoteType.DOWN,
                    upVotes = current.upVotes - 1,
                    downVotes = current.downVotes + 1
                )

            null ->
                current.copy(myVote = FeedVoteType.DOWN, downVotes = current.downVotes + 1)
        }

        this.posts = prevPosts.map {
            if (it.id == postId) updatedPost else it
        }
        viewModelScope.launch {
            try {
                if (current.myVote == FeedVoteType.DOWN) {
                    feedPostUseCase.deleteVote(postID = postId)
                } else {
                    feedPostUseCase.vote(postID = postId, type = FeedVoteType.DOWN)
                }
                analyticsService.logEvent(FeedPostRowEvent.PostDownVoted)
            } catch (e: Exception) {
                posts = prevPosts
                alertState = e.toAlertState(R.string.error_failed_to_downvote)
                isAlertPresented = true
                crashlyticsService.recordException(e)
            }
        }
    }

    override fun openSettingsTapped() {
        analyticsService.logEvent(FeedViewEvent.OpenSettingsButtonTapped)
    }

    override fun openNotificationsTapped() {
        analyticsService.logEvent(FeedViewEvent.OpenNotificationsButtonTapped)
    }

    override fun refreshFeed() {
        viewModelScope.launch { fetchInitialData() }
        analyticsService.logEvent(FeedViewEvent.FeedRefreshed)
    }

    override fun writeFeedButtonTapped() {
        analyticsService.logEvent(FeedViewEvent.WriteFeedButtonTapped)
    }

}