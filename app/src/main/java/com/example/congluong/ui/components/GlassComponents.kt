package com.example.congluong.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MonoTabularStyle

object GlassTokens {
  val ScreenHorizontalPadding = 16.dp
  val CardRadius = 20.dp
  val RowRadius = 14.dp
  val SectionGap = 12.dp
}

enum class AppTab(
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
) {
  TIMESHEET("Bảng công", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_timesheet"),
  PAYSLIP("Phiếu lương", Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_payslip"),
  STATS("Thống kê", Icons.Filled.PieChart, Icons.Outlined.PieChart, "nav_stats"),
  SETTINGS("Cài đặt", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings"),
}

@Composable
fun GlassAtmosphereBackground(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  val sem = LocalSemanticColors.current
  val gradient =
    Brush.verticalGradient(
      colors = listOf(sem.canvasTop, sem.canvasMiddle, sem.canvasBottom)
    )
  Box(
    modifier = modifier.fillMaxSize().background(gradient),
    content = content,
  )
}

@Composable
fun GlassCard(
  modifier: Modifier = Modifier,
  shape: Shape = RoundedCornerShape(GlassTokens.CardRadius),
  elevated: Boolean = false,
  containerColor: Color? = null,
  borderColor: Color? = null,
  onClick: (() -> Unit)? = null,
  content: @Composable () -> Unit,
) {
  val sem = LocalSemanticColors.current
  val bg = containerColor ?: if (elevated) sem.glassSurfaceElevated else sem.glassSurface
  val border = borderColor ?: sem.glassBorder

  Surface(
    modifier =
      modifier
        .clip(shape)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    shape = shape,
    color = bg,
    border = BorderStroke(1.dp, border),
    shadowElevation = if (elevated) 6.dp else 1.dp,
    tonalElevation = 0.dp,
  ) {
    content()
  }
}

/**
 * Unified frosted header used consistently across all 4 tabs so typography, height,
 * horizontal padding, and action controls match identically.
 */
@Composable
fun FrostedScreenHeader(
  title: String,
  subtitle: String,
  modifier: Modifier = Modifier,
  monthLabel: String? = null,
  onPreviousMonth: (() -> Unit)? = null,
  onNextMonth: (() -> Unit)? = null,
  metricLabel: String? = null,
  actions: @Composable RowScope.() -> Unit = {},
) {
  val sem = LocalSemanticColors.current
  GlassCard(
    modifier =
      modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .padding(horizontal = GlassTokens.ScreenHorizontalPadding, vertical = 8.dp),
    shape = RoundedCornerShape(GlassTokens.CardRadius),
    elevated = true,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = sem.subtleText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          content = actions,
        )
      }

      if (monthLabel != null && onPreviousMonth != null && onNextMonth != null) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(
                onClick = onPreviousMonth,
                modifier = Modifier.size(40.dp).testTag("prev_month_btn"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                  contentDescription = "Tháng trước",
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
              Text(
                text = monthLabel,
                style = MonoTabularStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 4.dp),
              )
              IconButton(
                onClick = onNextMonth,
                modifier = Modifier.size(40.dp).testTag("next_month_btn"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                  contentDescription = "Tháng sau",
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }

          if (!metricLabel.isNullOrBlank()) {
            Text(
              text = metricLabel,
              style = MonoTabularStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
fun FloatingGlassBottomNav(
  selectedTab: AppTab,
  onSelectTab: (AppTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  val sem = LocalSemanticColors.current
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = GlassTokens.ScreenHorizontalPadding, vertical = 10.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      modifier =
        Modifier
          .fillMaxWidth()
          .shadow(
            elevation = 14.dp,
            shape = RoundedCornerShape(26.dp),
            ambientColor = Color.Black.copy(alpha = 0.14f),
            spotColor = Color.Black.copy(alpha = 0.16f),
          ),
      shape = RoundedCornerShape(26.dp),
      color = sem.glassSurfaceElevated,
      border = BorderStroke(1.dp, sem.glassBorder),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        AppTab.entries.forEach { tab ->
          val selected = tab == selectedTab
          val pillColor by
            animateColorAsState(
              targetValue =
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                else Color.Transparent,
              animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
              label = "pillColor",
            )
          val contentColor by
            animateColorAsState(
              targetValue =
                if (selected) MaterialTheme.colorScheme.primary
                else sem.subtleText,
              animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
              label = "tabColor",
            )

          Column(
            modifier =
              Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(20.dp))
                .background(pillColor)
                .clickable { onSelectTab(tab) }
                .padding(vertical = 6.dp, horizontal = 4.dp)
                .testTag(tab.testTag),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
          ) {
            Icon(
              imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
              contentDescription = tab.label,
              tint = contentColor,
              modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = tab.label,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              color = contentColor,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              fontSize = 11.sp,
            )
          }
        }
      }
    }
  }
}

@Composable
fun GlassNavigationRail(
  selectedTab: AppTab,
  onSelectTab: (AppTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  val sem = LocalSemanticColors.current
  NavigationRail(
    modifier = modifier.border(width = 1.dp, color = sem.glassBorder),
    containerColor = sem.glassSurfaceElevated,
  ) {
    Spacer(modifier = Modifier.height(16.dp))
    AppTab.entries.forEach { tab ->
      val selected = tab == selectedTab
      NavigationRailItem(
        selected = selected,
        onClick = { onSelectTab(tab) },
        icon = {
          Icon(
            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
            contentDescription = tab.label,
          )
        },
        label = { Text(tab.label, maxLines = 1) },
        modifier = Modifier.testTag(tab.testTag),
      )
    }
  }
}

@Composable
fun StatusBadge(
  text: String,
  backgroundColor: Color,
  contentColor: Color,
  modifier: Modifier = Modifier,
  horizontalPadding: Dp = 8.dp,
) {
  Box(
    modifier =
      modifier
        .clip(CircleShape)
        .background(backgroundColor)
        .padding(horizontal = horizontalPadding, vertical = 3.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = contentColor,
      fontWeight = FontWeight.Bold,
      maxLines = 1,
    )
  }
}
