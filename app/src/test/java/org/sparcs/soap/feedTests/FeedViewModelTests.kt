package org.sparcs.soap.feedTests

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.sparcs.soap.app.domain.services.MockNotificationInboxStore
import org.sparcs.soap.app.features.feed.FeedViewModel
import org.sparcs.soap.buddyTestSupport.error.TestError
import org.sparcs.soap.buddyTestSupport.helper.FeedTestFixtures

class FeedViewModelTests : FeedTestBase() {

    private lateinit var viewModel: FeedViewModel

    @Before
    override fun setup() {
        super.setup()
        viewModel = FeedViewModel(
            feedPostUseCase = mockFeedPostUseCase,
            analyticsService = mockAnalyticsService,
            crashlyticsService = mockCrashlyticsService,
            notificationInboxStore = MockNotificationInboxStore(),
        )
    }

    @Test
    fun `Initial state is loading`() {
        assertEquals(FeedViewModel.ViewState.Loading, viewModel.state.value)
        assertTrue(viewModel.posts.isEmpty())
    }

    @Test
    fun `fetchInitialData loads posts and sets state to loaded`() = runTest {
        val posts = listOf(
            FeedTestFixtures.makePost(id = "1"),
            FeedTestFixtures.makePost(id = "2")
        )
        mockFeedPostUseCase.fetchPostsResult = Result.success(
            FeedTestFixtures.makePostPage(
                posts = posts,
                nextCursor = "cursor-1",
                hasNext = true
            )
        )

        viewModel.fetchInitialData()

        assertTrue(viewModel.state.value is FeedViewModel.ViewState.Loaded)
        assertEquals(2, viewModel.posts.size)
        assertEquals("1", viewModel.posts[0].id)
        assertEquals("2", viewModel.posts[1].id)
        assertEquals(1, mockFeedPostUseCase.fetchPostsCallCount)
    }

    @Test
    fun `fetchInitialData error sets state to error`() = runTest {
        mockFeedPostUseCase.fetchPostsResult = Result.failure(TestError.TestFailure())

        viewModel.fetchInitialData()

        val currentState = viewModel.state.value
        if (currentState is FeedViewModel.ViewState.Error) {
            val message = currentState.error.message.orEmpty()
            assertTrue(message.contains("Test failure") || message.isNotEmpty())
        } else {
            throw AssertionError("Expected error state but was $currentState")
        }
    }

    @Test
    fun `deletePost removes post from list on success`() = runTest {
        viewModel.posts = mutableListOf(
            FeedTestFixtures.makePost(id = "1"),
            FeedTestFixtures.makePost(id = "2"),
            FeedTestFixtures.makePost(id = "3")
        )

        viewModel.deletePost(postID = "2")

        assertEquals(2, viewModel.posts.size)
        assertTrue(viewModel.posts.none { it.id == "2" })
        assertEquals(1, mockFeedPostUseCase.deletePostCallCount)
        assertEquals("2", mockFeedPostUseCase.lastDeletePostID)
    }

    @Test
    fun `deletePost shows alert on error`() = runTest {
        mockFeedPostUseCase.deletePostResult = Result.failure(TestError.TestFailure())
        viewModel.posts = mutableListOf(
            FeedTestFixtures.makePost(id = "1")
        )

        viewModel.deletePost(postID = "1")

        assertEquals(1, viewModel.posts.size)
        assertTrue(viewModel.isAlertPresented)
        assertTrue(viewModel.alertState != null)
    }
}