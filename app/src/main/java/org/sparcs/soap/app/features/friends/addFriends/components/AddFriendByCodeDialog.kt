package org.sparcs.soap.app.features.friends.addFriends.components

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.sparcs.soap.R
import org.sparcs.soap.app.domain.helpers.FriendCode
import org.sparcs.soap.app.theme.ui.Theme

@Composable
fun AddFriendByCodeDialog(
    isAdding: Boolean,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val input = rememberTextFieldState()
    val focusRequester = remember { FocusRequester() }
    val code = FriendCode.normalized(input.text.toString())
    val submit = { if (code != null && !isAdding) onAdd(code) }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    AlertDialog(
        onDismissRequest = { if (!isAdding) onDismiss() },
        title = { Text(stringResource(R.string.add_friends_code_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(R.string.add_friends_code_dialog_message))
                OutlinedTextField(
                    state = input,
                    // Only what a code can hold ever reaches the field.
                    inputTransformation = FriendCodeInputTransformation,
                    placeholder = { Text(stringResource(R.string.add_friends_code_placeholder)) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    enabled = !isAdding,
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 20.sp, letterSpacing = 4.sp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Done
                    ),
                    onKeyboardAction = { submit() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = submit, enabled = code != null && !isAdding) {
                if (isAdding) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(stringResource(R.string.add_friends_add))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isAdding) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

/**
 * Keeps the field to [FriendCode.sanitized] text. Applied inside the field's own edit pipeline,
 * unlike filtering in `onValueChange`, so fast typing or a paste can't race it and lose characters.
 */
private object FriendCodeInputTransformation : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        val current = asCharSequence().toString()
        val sanitized = FriendCode.sanitized(current)
        if (sanitized != current) replace(0, length, sanitized)
    }
}

@Preview
@Composable
private fun AddFriendByCodeDialogPreview() {
    Theme { AddFriendByCodeDialog(isAdding = false, onAdd = {}, onDismiss = {}) }
}
