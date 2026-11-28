package org.sparcs.soap.signInTests

import android.app.Activity
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.sparcs.soap.R
import org.sparcs.soap.app.domain.error.auth.AuthUseCaseError
import org.sparcs.soap.app.domain.error.auth.AuthenticationServiceError
import org.sparcs.soap.app.domain.error.auth.SignInStep
import org.sparcs.soap.app.features.signIn.SignInViewModel
import org.sparcs.soap.buddyTestSupport.useCase.MockAuthUseCase
import org.sparcs.soap.buddyTestSupport.useCase.MockUserUseCase
import org.sparcs.soap.testSupport.MainDispatcherRule

@RunWith(RobolectricTestRunner::class)
class SignInViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var mockAuthUseCase: MockAuthUseCase
    private lateinit var mockUserUseCase: MockUserUseCase
    private lateinit var viewModel: SignInViewModel
    private lateinit var activity: Activity

    @Before
    fun setup() {
        mockAuthUseCase = MockAuthUseCase()
        mockUserUseCase = MockUserUseCase()
        viewModel = SignInViewModel(mockAuthUseCase, mockUserUseCase)
        activity = Robolectric.buildActivity(Activity::class.java).get()
    }

    @Test
    fun `initial state is not loading and no alert`() {
        assertFalse(viewModel.isLoading)
        assertFalse(viewModel.isAlertPresented)
        assertNull(viewModel.alertState)
    }

    @Test
    fun `signIn failure presents alert and stops loading`() = runTest {
        mockAuthUseCase.signInResult = Result.failure(Exception("Test failure"))

        viewModel.signIn(activity)

        assertEquals(1, mockAuthUseCase.signInCallCount)
        assertTrue(viewModel.isAlertPresented)
        assertNotNull(viewModel.alertState)
        assertFalse(viewModel.isLoading)
    }

    @Test
    fun `closing the SSO page does not present an alert`() = runTest {
        mockAuthUseCase.signInResult = Result.failure(
            AuthUseCaseError.SignInFailed(SignInStep.SSO, AuthenticationServiceError.UserCancelled())
        )

        viewModel.signIn(activity)

        assertFalse(viewModel.isAlertPresented)
        assertNull(viewModel.alertState)
        assertFalse(viewModel.isLoading)
    }

    @Test
    fun `failed Taxi sign-up names Taxi in the alert`() = runTest {
        mockAuthUseCase.signInResult = Result.failure(
            AuthUseCaseError.SignInFailed(SignInStep.TAXI, Exception("Taxi bootstrap failed"))
        )

        viewModel.signIn(activity)

        assertTrue(viewModel.isAlertPresented)
        assertEquals(R.string.error_sign_in_failed_taxi, viewModel.alertState?.messageResId)
    }
}
