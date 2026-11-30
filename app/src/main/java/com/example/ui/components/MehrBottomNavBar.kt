package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.navigation.MehrTopLevelDestination
import com.example.ui.theme.LocalMehrColors

private val PillShape = RoundedCornerShape(100.dp)

@Composable
fun MehrBottomNavBar(
  currentRoute: String?,
  onNavigate: (MehrTopLevelDestination) -> Unit,
  modifier: Modifier = Modifier,
) {
  val mehrColors = LocalMehrColors.current

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .windowInsetsPadding(WindowInsets.navigationBars)
        .padding(horizontal = 12.dp, vertical = 10.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      modifier =
        Modifier.fillMaxWidth()
          .widthIn(max = 620.dp)
          .border(
            width = 1.dp,
            color = mehrColors.glassBorder.copy(alpha = 0.45f),
            shape = RoundedCornerShape(28.dp),
          ),
      shape = RoundedCornerShape(28.dp),
      color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.96f),
      tonalElevation = 8.dp,
      shadowElevation = 12.dp,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        MehrTopLevelDestination.rtlOrderedTabs.forEach { destination ->
          val baseRoute = destination.route.substringBefore("?")
          val selected =
            currentRoute == destination.route ||
              (currentRoute?.substringBefore("?") == baseRoute)
          MehrBottomNavItem(
            destination = destination,
            selected = selected,
            onClick = { onNavigate(destination) },
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }
}

@Composable
private fun MehrBottomNavItem(
  destination: MehrTopLevelDestination,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val accentColor = MaterialTheme.colorScheme.primary
  val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)

  val pillBackground by
    animateColorAsState(
      targetValue = if (selected) accentColor.copy(alpha = 0.20f) else Color.Transparent,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "nav_pill_bg",
    )

  val contentColor by
    animateColorAsState(
      targetValue = if (selected) accentColor else inactiveColor,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "nav_content_color",
    )

  val label = stringResource(destination.labelRes)
  val interactionSource = remember { MutableInteractionSource() }

  Column(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .height(58.dp)
        .clip(PillShape)
        .background(color = pillBackground, shape = PillShape)
        .clickable(
          interactionSource = interactionSource,
          indication = ripple(bounded = true, color = accentColor),
          onClick = onClick,
        )
        .padding(horizontal = 4.dp, vertical = 6.dp)
        .testTag("nav_tab_${destination.route}"),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
  ) {
    Icon(
      imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
      contentDescription = label,
      tint = contentColor,
      modifier = Modifier.size(22.dp),
    )
    Text(
      text = label,
      style =
        MaterialTheme.typography.labelSmall.copy(
          fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        ),
      color = contentColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
