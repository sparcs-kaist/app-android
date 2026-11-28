package org.sparcs.soap.app.domain.error.auth

import org.sparcs.soap.R

/** The service sign-in was talking to when it failed, so the error can name it. */
enum class SignInStep {
    SSO, ARA, OTL, TAXI;

    val failureMessageRes: Int
        get() = when (this) {
            SSO -> R.string.error_sign_in_failed_sso
            ARA -> R.string.error_sign_in_failed_ara
            OTL -> R.string.error_sign_in_failed_otl
            TAXI -> R.string.error_sign_in_failed_taxi
        }
}

sealed class AuthUseCaseError : Exception() {
    data class SignInFailed(val step: SignInStep, val error: Throwable) : AuthUseCaseError()

    class SignOutFailed : AuthUseCaseError()

    data class RefreshFailed(val error: Throwable) : AuthUseCaseError()

    class NoAccessToken : AuthUseCaseError()

    /** True when the user closed the SSO page themselves, which is not worth reporting. */
    val isUserCancellation: Boolean
        get() = this is SignInFailed && step == SignInStep.SSO &&
            error is AuthenticationServiceError.UserCancelled

    val messageRes: Int
        get() = when (this) {
            is SignInFailed -> step.failureMessageRes
            is RefreshFailed -> (error as? AuthenticationServiceError)?.messageRes ?: R.string.error_token_refresh_failed
            is SignOutFailed -> R.string.error_sign_out_failed
            is NoAccessToken -> R.string.error_no_access_token
        }

    override val message: String?
        get() = when (this) {
            is SignInFailed -> error.localizedMessage
            is RefreshFailed -> error.localizedMessage
            else -> super.message
    }
}
