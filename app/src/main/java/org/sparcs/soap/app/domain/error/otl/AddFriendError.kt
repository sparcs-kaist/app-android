package org.sparcs.soap.app.domain.error.otl

import org.sparcs.soap.app.domain.error.ErrorSource
import org.sparcs.soap.app.domain.error.SourcedError

/** Why the server refused a friend code: each a different thing for the user to do. */
sealed class AddFriendError : Exception(), SourcedError {
    override val source: ErrorSource = ErrorSource.Repository

    /** No one has this code. */
    data object InvalidCode : AddFriendError()

    /** The code is the user's own. */
    data object OwnCode : AddFriendError()

    /** Too many codes tried; [retryAfterSeconds] is how long to wait, when the server says. */
    data class TooManyAttempts(val retryAfterSeconds: Long?) : AddFriendError()

    /** Codes can't be checked right now. */
    data object Unavailable : AddFriendError()
}
