package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LocalMehrColors
import kotlinx.coroutines.delay

@Stable
class MehrToastState {
  var currentMessage by mutableStateOf<String?>(null)
    private set

  var isError by mutableStateOf(false)
    private set

  var sequenceId by mutableLongStateOf(0L)
    private set

  fun show(message: String, isError: Boolean = false) {
    if (message.isBlank()) return
    this.isError = isError
    this.currentMessage = message
    this.sequenceId += 1L
  }

  fun dismiss() {
    currentMessage = null
  }
}

@Composable
fun rememberMehrToastState(): MehrToastState = remember { MehrToastState() }

/**
 * Custom glassmorphic in-app toast that slides smoothly from the top with a green check icon
 * (or error icon) and Persian message, replacing default system Toast / bottom Snackbar.
 */
@Composable
fun MehrToastHost(
  state: MehrToastState,
  modifier: Modifier = Modifier,
) {
  val mehrColors = LocalMehrColors.current
  val message = state.currentMessage

  LaunchedEffect(state.sequenceId) {
    if (state.currentMessage != null) {
      delay(2_600L)
      state.dismiss()
    }
  }

  Box(
    modifier = modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
    contentAlignment = Alignment.TopCenter,
  ) {
    AnimatedVisibility(
      visible = message != null,
      enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
      exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
    ) {
      val accent = if (state.isError) MaterialTheme.colorScheme.error else EmeraldGreen
      Surface(
        modifier =
          Modifier.fillMaxWidth()
            .widthIn(max = 460.dp)
            .testTag("mehr_in_app_toast"),
        shape = RoundedCornerShape(20.dp),
        color = mehrColors.glassSurface.copy(alpha = 0.95f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
        shadowElevation = 10.dp,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector =
              if (state.isError) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(22.dp),
          )
          Text(
            text = message.orEmpty(),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }
}
