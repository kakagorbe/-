package com.example.ui.home.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.home.AdultsPasswordDialog as AdultsPasswordMode
import com.example.ui.home.AdultsPasswordError

/**
 * 1.0.17: the adults-section password dialog. CREATE collects a password
 * + repeat; ENTER collects one password and offers "forgot password".
 * A wrong password keeps the dialog open with the error shown; the
 * lists stay hidden (the ViewModel only loads them on success).
 */
@Composable
fun AdultsPasswordDialog(
  mode: AdultsPasswordMode,
  error: AdultsPasswordError?,
  onConfirm: (String, String?) -> Unit,
  onDismiss: () -> Unit,
  onForgotPassword: () -> Unit,
) {
  var password by remember { mutableStateOf("") }
  var repeatPassword by remember { mutableStateOf("") }
  var showResetConfirm by remember { mutableStateOf(false) }
  val isCreate = mode == AdultsPasswordMode.CREATE
  if (showResetConfirm) {
    AlertDialog(
      onDismissRequest = { showResetConfirm = false },
      text = { Text(text = stringResource(R.string.adults_password_reset_confirm)) },
      confirmButton = {
        TextButton(
          onClick = {
            showResetConfirm = false
            onForgotPassword()
          },
        ) {
          Text(text = stringResource(R.string.adults_password_confirm))
        }
      },
      dismissButton = {
        TextButton(onClick = { showResetConfirm = false }) {
          Text(text = stringResource(R.string.action_cancel))
        }
      },
    )
  }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text =
          stringResource(
            if (isCreate) R.string.adults_password_title_create
            else R.string.adults_password_title_enter
          )
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = password,
          onValueChange = { password = it },
          label = { Text(text = stringResource(R.string.adults_password_hint)) },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          modifier = Modifier.fillMaxWidth().testTag("adults_password_field"),
        )
        if (isCreate) {
          OutlinedTextField(
            value = repeatPassword,
            onValueChange = { repeatPassword = it },
            label = { Text(text = stringResource(R.string.adults_password_repeat_hint)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth().testTag("adults_password_repeat_field"),
          )
        }
        if (error != null) {
          Text(
            text =
              stringResource(
                when (error) {
                  AdultsPasswordError.TOO_SHORT -> R.string.adults_password_too_short
                  AdultsPasswordError.MISMATCH -> R.string.adults_password_mismatch
                  AdultsPasswordError.WRONG -> R.string.adults_password_wrong
                }
              ),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
          )
        }
        if (!isCreate) {
          TextButton(
            onClick = { showResetConfirm = true },
            modifier = Modifier.testTag("adults_password_forgot"),
          ) {
            Text(text = stringResource(R.string.adults_password_forgot))
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = { onConfirm(password, repeatPassword.takeIf { isCreate }) },
        modifier = Modifier.testTag("adults_password_confirm"),
      ) {
        Text(text = stringResource(R.string.adults_password_confirm))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("adults_password_cancel"),
      ) {
        Text(text = stringResource(R.string.action_cancel))
      }
    },
  )
}
