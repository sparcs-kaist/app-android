package org.sparcs.soap.app.domain.helpers

import java.util.Locale

/**
 * Friend invite codes: six characters from the server's alphabet, which leaves out look-alikes
 * such as 0/O, 1/I and 8/B. Matches otlplus-server's `FRIEND_CODE_ALPHABET`, the web's
 * `FriendCodeSchema` and iOS.
 */
object FriendCode {
    const val LENGTH = 6
    const val ALPHABET = "ACDEFHJKLMNPQRTUVWXY3479"

    /** The code as the server expects it, or `null` when it can't be one. */
    fun normalized(input: String): String? = input.trim().uppercase(Locale.ROOT)
        .takeIf { code -> code.length == LENGTH && code.all { it in ALPHABET } }

    /**
     * What a code field keeps while the user types: upper-cased, only characters a code can hold,
     * and no more than six, so an invalid code never reaches the field.
     */
    fun sanitized(input: String): String = input.uppercase(Locale.ROOT)
        .filter { it in ALPHABET }
        .take(LENGTH)
}
