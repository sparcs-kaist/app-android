package org.sparcs.soap.app.features.signIn

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import org.sparcs.soap.app.domain.services.AuthenticationCallbackHandler
import org.sparcs.soap.app.features.main.MainActivity

/**
 * Receives the SSO redirect from browsers without Auth Tab support, which fall back to a Custom Tab.
 * That tab sits above [MainActivity] in this task, so returning with CLEAR_TOP is what closes it.
 */
class AuthRedirectActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        intent.data?.let(AuthenticationCallbackHandler::handleUri)
        startActivity(
            Intent(this, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        )
        finish()
    }
}
