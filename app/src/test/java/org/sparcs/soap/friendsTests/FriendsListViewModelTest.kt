package org.sparcs.soap.friendsTests

import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.sparcs.soap.R
import org.sparcs.soap.app.domain.error.otl.AddFriendError
import org.sparcs.soap.app.domain.helpers.AlertState
import org.sparcs.soap.app.domain.models.otl.Friend
import org.sparcs.soap.app.domain.models.otl.FriendList
import org.sparcs.soap.app.features.friends.FriendsListViewModel
import org.sparcs.soap.app.features.friends.event.FriendsListViewEvent
import org.sparcs.soap.app.domain.enums.Event
import org.sparcs.soap.app.domain.services.AnalyticsServiceProtocol
import org.sparcs.soap.app.shared.mocks.otl.mockList
import org.sparcs.soap.buddyTestSupport.MockCrashlyticsService
import org.sparcs.soap.buddyTestSupport.useCase.MockFriendUseCase
import org.sparcs.soap.testSupport.MainDispatcherRule

class FriendsListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var useCase: MockFriendUseCase
    private lateinit var analytics: RecordingAnalyticsService
    private lateinit var viewModel: FriendsListViewModel

    @Before
    fun setup() {
        useCase = MockFriendUseCase()
        analytics = RecordingAnalyticsService()
        viewModel = FriendsListViewModel(useCase, MockCrashlyticsService(), analytics)
    }

    @Test
    fun `initial state is loading`() {
        assertEquals(FriendsListViewModel.ViewState.Loading, viewModel.state.value)
    }

    @Test
    fun `load sorts favorites first then by name`() {
        useCase.fetchFriendsResult = Result.success(
            FriendList(
                checkedAt = null,
                friends = listOf(
                    Friend(1, "minho", isFavorite = false, hasScheduleNow = false),
                    Friend(2, "Zoe", isFavorite = true, hasScheduleNow = false),
                    Friend(3, "Ari", isFavorite = false, hasScheduleNow = true),
                    Friend(4, "Bora", isFavorite = true, hasScheduleNow = false)
                )
            )
        )

        viewModel.load()

        val state = viewModel.state.value as FriendsListViewModel.ViewState.Loaded
        assertEquals(listOf("Bora", "Zoe", "Ari", "minho"), state.friends.map { it.name })
    }

    @Test
    fun `load with no friends is empty`() {
        useCase.fetchFriendsResult = Result.success(FriendList(checkedAt = null, friends = emptyList()))
        viewModel.load()
        assertEquals(FriendsListViewModel.ViewState.Empty, viewModel.state.value)
    }

    @Test
    fun `load failure shows the error state`() {
        useCase.fetchFriendsResult = Result.failure(Exception("offline"))
        viewModel.load()
        assertTrue(viewModel.state.value is FriendsListViewModel.ViewState.Error)
    }

    @Test
    fun `a refresh that answers after a delete's reload can't bring the friend back`() {
        val before = FriendList(checkedAt = null, friends = listOf(
            Friend(1, "Ari", isFavorite = false, hasScheduleNow = false),
            Friend(2, "Bora", isFavorite = false, hasScheduleNow = false),
        ))
        val after = FriendList(checkedAt = null, friends = before.friends.take(1))
        useCase.fetchFriendsResult = Result.success(before)
        val gate = CompletableDeferred<Unit>()
        useCase.fetchFriendsGate = gate
        viewModel.refresh()

        useCase.fetchFriendsGate = null
        useCase.fetchFriendsResult = Result.success(after)
        viewModel.delete(before.friends[1])
        gate.complete(Unit)

        val state = viewModel.state.value as FriendsListViewModel.ViewState.Loaded
        assertEquals(listOf("Ari"), state.friends.map { it.name })
        assertFalse(viewModel.isRefreshing.value)
    }

    @Test
    fun `a refresh that fails after a delete's reload keeps the newer list`() {
        val gate = CompletableDeferred<Unit>()
        useCase.fetchFriendsResult = Result.failure(Exception("offline"))
        useCase.fetchFriendsGate = gate
        viewModel.refresh()

        useCase.fetchFriendsGate = null
        useCase.fetchFriendsResult = Result.success(FriendList(checkedAt = null, friends = Friend.mockList()))
        viewModel.delete(Friend.mockList().first())
        gate.complete(Unit)

        assertTrue(viewModel.state.value is FriendsListViewModel.ViewState.Loaded)
    }

    @Test
    fun `my code failure falls back quietly`() {
        useCase.fetchMyCodeResult = Result.failure(Exception("404"))
        viewModel.loadMyCode()
        assertNull(viewModel.myCode.value)
        assertTrue(viewModel.isMyCodeUnavailable.value)
        assertNull(viewModel.alertState.value)
    }

    @Test
    fun `my code loads`() {
        viewModel.loadMyCode()
        assertEquals("ACD347", viewModel.myCode.value)
        assertFalse(viewModel.isMyCodeUnavailable.value)
    }

    @Test
    fun `add friend normalizes the code, reloads, and completes`() {
        var completed = false
        viewModel.addFriend(" acd347 ") { completed = true }

        assertEquals("ACD347", useCase.lastAddedCode)
        assertEquals(1, useCase.fetchFriendsCallCount)
        assertTrue(completed)
        assertFalse(viewModel.isAddingFriend.value)
        assertTrue(analytics.loggedEvents.contains(FriendsListViewEvent.FriendAdded))
    }

    @Test
    fun `add friend ignores invalid codes`() {
        var completed = false
        viewModel.addFriend("ABC") { completed = true }
        assertNull(useCase.lastAddedCode)
        assertFalse(completed)
    }

    @Test
    fun `resetting the code shows the new one and says so`() {
        viewModel.loadMyCode()
        var reset = false

        viewModel.resetMyCode { reset = true }

        assertEquals("TUVW79", viewModel.myCode.value)
        assertTrue(reset)
        assertFalse(viewModel.isResettingCode.value)
        assertTrue(FriendsListViewEvent.CodeReset in analytics.loggedEvents)
        assertNull(viewModel.codeResetError.value)
    }

    @Test
    fun `a failed reset says why and shows what the server holds`() {
        useCase.regenerateMyCodeResult = Result.failure(Exception("boom"))
        useCase.fetchMyCodeResult = Result.success("NEWC77")
        var reset = false

        viewModel.resetMyCode { reset = true }

        assertFalse(reset)
        assertEquals(R.string.add_friends_reset_code_error, viewModel.codeResetError.value?.titleResId)
        // The reset may have gone through with only its answer lost.
        assertEquals("NEWC77", viewModel.myCode.value)
        viewModel.dismissCodeResetError()
        assertNull(viewModel.codeResetError.value)
    }

    @Test
    fun `refused codes say why, without reporting a crash`() {
        val crashlytics = MockCrashlyticsService()
        val viewModel = FriendsListViewModel(useCase, crashlytics, analytics)
        fun alertFor(refusal: AddFriendError): AlertState? {
            useCase.addFriendResult = Result.failure(refusal)
            viewModel.addFriend("ACD347")
            return viewModel.alertState.value.also { viewModel.dismissAlert() }
        }

        assertEquals(R.string.add_friend_error_invalid_code, alertFor(AddFriendError.InvalidCode)?.messageResId)
        assertEquals(R.string.add_friend_error_own_code, alertFor(AddFriendError.OwnCode)?.messageResId)
        assertEquals(R.string.add_friend_error_unavailable, alertFor(AddFriendError.Unavailable)?.messageResId)
        assertEquals(R.string.add_friend_error_too_many_later, alertFor(AddFriendError.TooManyAttempts(null))?.messageResId)
        assertEquals(R.string.add_friend_error_title, alertFor(AddFriendError.InvalidCode)?.titleResId)

        // Rounded up: to the minute under an hour, to the hour from then on.
        val seconds = alertFor(AddFriendError.TooManyAttempts(61))
        assertEquals(R.plurals.add_friend_error_too_many_minutes, seconds?.messageResId)
        assertEquals(2, seconds?.messageQuantity)
        val hourAndChange = alertFor(AddFriendError.TooManyAttempts(3_700))
        assertEquals(R.plurals.add_friend_error_too_many_hours, hourAndChange?.messageResId)
        assertEquals(2, hourAndChange?.messageQuantity)
        assertEquals(24, alertFor(AddFriendError.TooManyAttempts(86_400))?.messageQuantity)

        assertNull(crashlytics.lastRecordedError)
    }

    @Test
    fun `add friend failure shows an alert and still completes`() {
        useCase.addFriendResult = Result.failure(Exception("invalid code"))
        var completed = false
        viewModel.addFriend("ACD347") { completed = true }

        assertNotNull(viewModel.alertState.value)
        assertTrue(completed)
        assertEquals(0, useCase.fetchFriendsCallCount)

        viewModel.dismissAlert()
        assertNull(viewModel.alertState.value)
    }

    @Test
    fun `toggle favorite flips the flag`() {
        viewModel.toggleFavorite(Friend(9, "Sujin", isFavorite = true, hasScheduleNow = false))
        assertEquals(9 to false, useCase.lastFavorite)
    }

    @Test
    fun `delete removes by id and reloads`() {
        viewModel.delete(Friend(5, "Jiwoo", isFavorite = false, hasScheduleNow = false))
        assertEquals(5, useCase.lastDeletedID)
        assertEquals(1, useCase.fetchFriendsCallCount)
    }

    @Test
    fun `refresh settles once the reload lands`() {
        viewModel.refresh()
        assertFalse(viewModel.isRefreshing.value)
        assertTrue(viewModel.state.value is FriendsListViewModel.ViewState.Loaded)
    }
}

private class RecordingAnalyticsService : AnalyticsServiceProtocol {
    val loggedEvents = mutableListOf<Event>()
    override fun logEvent(event: Event) {
        loggedEvents += event
    }
}
