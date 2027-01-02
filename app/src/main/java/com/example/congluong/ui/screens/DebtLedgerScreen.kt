package com.example.congluong.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.congluong.domain.debt.DebtCalculator
import com.example.congluong.domain.debt.DebtDirection
import com.example.congluong.domain.debt.DebtFilter
import com.example.congluong.domain.debt.DebtGroupingMode
import com.example.congluong.domain.debt.DebtItemUi
import com.example.congluong.domain.debt.DebtPersonGroupUi
import com.example.congluong.domain.debt.DebtStatus
import com.example.congluong.domain.debt.DebtSummary
import com.example.congluong.domain.payroll.Formatters
import com.example.congluong.ui.CongLuongUiState
import com.example.congluong.ui.components.FrostedScreenHeader
import com.example.congluong.ui.components.GlassCard
import com.example.congluong.ui.components.GlassTokens
import com.example.congluong.ui.components.StatusBadge
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MonoTabularStyle

@Composable
fun DebtLedgerScreen(
  uiState: CongLuongUiState,
  onAddDebtClick: (DebtDirection) -> Unit,
  onItemClick: (DebtItemUi) -> Unit,
  onQuickSettle: (String) -> Unit,
  bottomContentPadding: Dp,
) {
  val sem = LocalSemanticColors.current
  var selectedDirection by rememberSaveable { mutableStateOf(DebtDirection.LEND) }
  var selectedFilter by rememberSaveable { mutableStateOf(DebtFilter.ALL) }
  var groupingMode by rememberSaveable { mutableStateOf(DebtGroupingMode.BY_ITEM) }
  var searchQuery by rememberSaveable { mutableStateOf("") }

  val normalizedQuery = remember(searchQuery) { searchQuery.trim().lowercase() }

  val filteredItems =
    remember(uiState.debtItems, selectedDirection, selectedFilter, normalizedQuery, groupingMode) {
      uiState.debtItems.filter { item ->
        val matchesDirection =
          if (groupingMode == DebtGroupingMode.BY_PERSON) true
          else item.record.direction == selectedDirection
        val matchesFilter =
          when (selectedFilter) {
            DebtFilter.ALL -> true
            DebtFilter.ACTIVE -> !item.isSettled
            DebtFilter.DUE_OR_OVERDUE ->
              !item.isSettled && (item.status == DebtStatus.OVERDUE || item.status == DebtStatus.DUE_SOON)
            DebtFilter.SETTLED -> item.isSettled
          }
        val matchesQuery =
          normalizedQuery.isEmpty() ||
            item.record.counterpartyName.lowercase().contains(normalizedQuery) ||
            item.record.note.lowercase().contains(normalizedQuery)
        matchesDirection && matchesFilter && matchesQuery
      }
    }

  val personGroups =
    remember(filteredItems, groupingMode) {
      if (groupingMode == DebtGroupingMode.BY_PERSON) {
        DebtCalculator.groupByPerson(filteredItems)
      } else {
        emptyList()
      }
    }

  Box(modifier = Modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize()) {
      FrostedScreenHeader(
        title = "Sổ ghi nợ",
        subtitle = "Cho vay (phải thu) & Đi vay (phải trả)",
        actions = {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)),
            modifier =
              Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                  groupingMode =
                    if (groupingMode == DebtGroupingMode.BY_ITEM) DebtGroupingMode.BY_PERSON
                    else DebtGroupingMode.BY_ITEM
                }
                .testTag("debt_grouping_toggle"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector =
                  if (groupingMode == DebtGroupingMode.BY_PERSON) Icons.Outlined.ViewList
                  else Icons.Outlined.Group,
                contentDescription = "Đổi chế độ hiển thị",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = groupingMode.label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        },
      )

      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding =
          PaddingValues(
            start = GlassTokens.ScreenHorizontalPadding,
            end = GlassTokens.ScreenHorizontalPadding,
            top = 4.dp,
            bottom = bottomContentPadding + 92.dp,
          ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item(key = "summary_hero") {
          DebtSummaryHeroCard(
            summary = uiState.debtSummary,
            currentMonthNumber = uiState.selectedMonth.month,
            currentMonthNetPay = uiState.payslip.netPay,
          )
        }

        if (groupingMode == DebtGroupingMode.BY_ITEM) {
          item(key = "direction_switch") {
            SingleChoiceSegmentedButtonRow(
              modifier = Modifier.fillMaxWidth().testTag("debt_direction_switch"),
            ) {
              DebtDirection.entries.forEachIndexed { idx, dir ->
                val activeCount =
                  if (dir == DebtDirection.LEND) uiState.debtSummary.lendActiveCount
                  else uiState.debtSummary.borrowActiveCount
                val labelText =
                  if (activeCount > 0) "${dir.label} ($activeCount)" else dir.label
                SegmentedButton(
                  selected = selectedDirection == dir,
                  onClick = { selectedDirection = dir },
                  shape = SegmentedButtonDefaults.itemShape(index = idx, count = DebtDirection.entries.size),
                  modifier = Modifier.testTag("debt_dir_${dir.name.lowercase()}"),
                ) {
                  Text(
                    text = labelText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 12.sp,
                    fontWeight = if (selectedDirection == dir) FontWeight.Bold else FontWeight.Medium,
                  )
                }
              }
            }
          }
        }

        item(key = "search_and_filters") {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = searchQuery,
              onValueChange = { searchQuery = it },
              placeholder = { Text("Tìm theo tên người hoặc ghi chú...") },
              leadingIcon = {
                Icon(imageVector = Icons.Filled.Search, contentDescription = null)
              },
              trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                  IconButton(
                    onClick = { searchQuery = "" },
                    modifier = Modifier.testTag("debt_search_clear"),
                  ) {
                    Icon(imageVector = Icons.Filled.Clear, contentDescription = "Xóa tìm kiếm")
                  }
                }
              },
              singleLine = true,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().testTag("debt_search_input"),
            )

            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              DebtFilter.entries.forEach { filter ->
                val selected = selectedFilter == filter
                FilterChip(
                  selected = selected,
                  onClick = { selectedFilter = filter },
                  label = {
                    Text(
                      text = filter.label,
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    )
                  },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                      selectedLabelColor = MaterialTheme.colorScheme.primary,
                    ),
                  modifier = Modifier.testTag("debt_filter_${filter.name.lowercase()}"),
                )
              }
            }
          }
        }

        if (groupingMode == DebtGroupingMode.BY_ITEM) {
          if (filteredItems.isEmpty()) {
            item(key = "empty_items") {
              DebtEmptyStateCard(
                direction = selectedDirection,
                hasSearchOrFilter = normalizedQuery.isNotEmpty() || selectedFilter != DebtFilter.ALL,
                onResetFilter = {
                  searchQuery = ""
                  selectedFilter = DebtFilter.ALL
                },
                onAddClick = { onAddDebtClick(selectedDirection) },
              )
            }
          } else {
            items(filteredItems, key = { it.record.id }) { item ->
              DebtItemCard(
                item = item,
                onClick = { onItemClick(item) },
                onQuickPartialClick = { onItemClick(item) },
                onQuickSettleClick = { onQuickSettle(item.record.id) },
              )
            }
          }
        } else {
          if (personGroups.isEmpty()) {
            item(key = "empty_groups") {
              DebtEmptyStateCard(
                direction = selectedDirection,
                hasSearchOrFilter = normalizedQuery.isNotEmpty() || selectedFilter != DebtFilter.ALL,
                onResetFilter = {
                  searchQuery = ""
                  selectedFilter = DebtFilter.ALL
                },
                onAddClick = { onAddDebtClick(selectedDirection) },
              )
            }
          } else {
            items(personGroups, key = { it.normalizedKey }) { group ->
              DebtPersonGroupCard(
                group = group,
                onItemClick = onItemClick,
              )
            }
          }
        }
      }
    }

    ExtendedFloatingActionButton(
      onClick = { onAddDebtClick(selectedDirection) },
      icon = { Icon(imageVector = Icons.Filled.Add, contentDescription = null) },
      text = { Text("Ghi khoản nợ", fontWeight = FontWeight.Bold) },
      containerColor = MaterialTheme.colorScheme.primary,
      contentColor = MaterialTheme.colorScheme.onPrimary,
      modifier =
        Modifier
          .align(Alignment.BottomEnd)
          .padding(end = 16.dp, bottom = bottomContentPadding + 16.dp)
          .testTag("fab_add_debt"),
    )
  }
}

@Composable
private fun DebtSummaryHeroCard(
  summary: DebtSummary,
  currentMonthNumber: Int,
  currentMonthNetPay: Long,
) {
  val sem = LocalSemanticColors.current
  GlassCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Column(
          modifier =
            Modifier
              .weight(1f)
              .clip(RoundedCornerShape(12.dp))
              .background(sem.incomePositive.copy(alpha = 0.08f))
              .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = "Cho vay (Phải thu)",
            style = MaterialTheme.typography.labelMedium,
            color = sem.subtleText,
          )
          Text(
            text = Formatters.formatVnd(summary.totalLendRemaining),
            style = MonoTabularStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
            color = sem.incomePositive,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${summary.lendActiveCount} khoản đang mở",
            style = MaterialTheme.typography.labelSmall,
            color = sem.subtleText,
          )
        }

        Column(
          modifier =
            Modifier
              .weight(1f)
              .clip(RoundedCornerShape(12.dp))
              .background(sem.deductionNegative.copy(alpha = 0.08f))
              .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = "Đi vay (Phải trả)",
            style = MaterialTheme.typography.labelMedium,
            color = sem.subtleText,
          )
          Text(
            text = Formatters.formatVnd(summary.totalBorrowRemaining),
            style = MonoTabularStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
            color = sem.deductionNegative,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${summary.borrowActiveCount} khoản đang mở",
            style = MaterialTheme.typography.labelSmall,
            color = sem.subtleText,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.AccountBalanceWallet,
            contentDescription = null,
            tint = sem.subtleText,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "Cán cân ròng:",
            style = MaterialTheme.typography.bodyMedium,
            color = sem.subtleText,
          )
          val netPrefix = if (summary.netBalance > 0L) "+" else ""
          Text(
            text = "$netPrefix${Formatters.formatVnd(summary.netBalance)}",
            style = MonoTabularStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
            color = if (summary.netBalance >= 0L) sem.incomePositive else sem.deductionNegative,
          )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          if (summary.overdueCount > 0) {
            StatusBadge(
              text = "${summary.overdueCount} quá hạn",
              backgroundColor = sem.holidaySurface,
              contentColor = sem.deductionNegative,
            )
          }
          if (summary.dueSoonCount > 0) {
            StatusBadge(
              text = "${summary.dueSoonCount} sắp hạn",
              backgroundColor = sem.warningSurface,
              contentColor = sem.warningText,
            )
          }
        }
      }

      if (summary.borrowDueCurrentMonthRemaining > 0L && currentMonthNetPay > 0L) {
        HorizontalDivider(color = sem.dividerLine)
        val afterBorrow = currentMonthNetPay - summary.borrowDueCurrentMonthRemaining
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = sem.canvasMiddle,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text(
              text = "Đối chiếu nhanh với lương T$currentMonthNumber",
              style = MaterialTheme.typography.labelSmall,
              color = sem.subtleText,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text =
                "Thực lãnh ${Formatters.formatVnd(currentMonthNetPay)} − Đi vay đến hạn tháng này (${Formatters.formatVnd(summary.borrowDueCurrentMonthRemaining)}) ≈ ${Formatters.formatVnd(afterBorrow)}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun DebtItemCard(
  item: DebtItemUi,
  onClick: () -> Unit,
  onQuickPartialClick: () -> Unit,
  onQuickSettleClick: () -> Unit,
) {
  val sem = LocalSemanticColors.current
  val rec = item.record
  val accentColor =
    if (rec.direction == DebtDirection.LEND) sem.incomePositive else sem.deductionNegative
  val (statusLabel, badgeBg, badgeFg) = rememberStatusBadgeStyle(item)

  GlassCard(
    modifier = Modifier.fillMaxWidth().testTag("debt_card_${rec.id}"),
    onClick = onClick,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = rec.counterpartyName,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            if (rec.reminderEnabled && !item.isSettled && !rec.dueDate.isNullOrBlank()) {
              Icon(
                imageVector = Icons.Outlined.NotificationsActive,
                contentDescription = "Có nhắc lịch",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
            }
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "${rec.direction.shortLabel} · Ghi ${DebtCalculator.formatShortDateVi(rec.createdDate)}",
              style = MaterialTheme.typography.labelSmall,
              color = sem.subtleText,
            )
          }
        }

        StatusBadge(
          text = statusLabel,
          backgroundColor = badgeBg,
          contentColor = badgeFg,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
      ) {
        Column {
          Text(
            text = if (item.isSettled) "Tổng giá trị" else "Còn lại",
            style = MaterialTheme.typography.labelSmall,
            color = sem.subtleText,
          )
          Text(
            text = Formatters.formatVnd(if (item.isSettled) rec.principalAmount else item.remainingAmount),
            style = MonoTabularStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
            color = if (item.isSettled) sem.subtleText else accentColor,
          )
        }

        if (item.paidAmount > 0L && !item.isSettled) {
          Column(horizontalAlignment = Alignment.End) {
            Text(
              text = "Gốc ${Formatters.formatVnd(rec.principalAmount)}",
              style = MonoTabularStyle.copy(fontSize = 12.sp),
              color = sem.subtleText,
            )
            Text(
              text =
                "Đã ${if (rec.direction == DebtDirection.LEND) "thu" else "trả"} ${Formatters.formatVnd(item.paidAmount)}",
              style = MonoTabularStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
              color = sem.incomePositive,
            )
          }
        }
      }

      if (item.paidAmount > 0L || item.isSettled) {
        LinearProgressIndicator(
          progress = { item.progressFraction },
          color = if (item.isSettled) sem.incomePositive else MaterialTheme.colorScheme.primary,
          trackColor = sem.dividerLine,
          modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Outlined.Schedule,
            contentDescription = null,
            tint = if (item.status == DebtStatus.OVERDUE) sem.deductionNegative else sem.subtleText,
            modifier = Modifier.size(15.dp),
          )
          Text(
            text =
              if (rec.dueDate.isNullOrBlank()) "Không đặt hạn trả"
              else "Hạn: ${DebtCalculator.formatShortDateVi(rec.dueDate)}",
            style = MaterialTheme.typography.labelSmall,
            color = if (item.status == DebtStatus.OVERDUE) sem.deductionNegative else sem.subtleText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        if (rec.note.isNotBlank()) {
          Text(
            text = rec.note,
            style = MaterialTheme.typography.labelSmall,
            color = sem.subtleText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 8.dp),
          )
        }
      }

      if (!item.isSettled) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = onQuickPartialClick,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_partial_${rec.id}"),
          ) {
            Text(
              text = "${rec.direction.actionVerb} từng phần",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              fontSize = 12.sp,
            )
          }
          Button(
            onClick = onQuickSettleClick,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = accentColor.copy(alpha = 0.14f),
                contentColor = accentColor,
              ),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_settle_${rec.id}"),
          ) {
            Icon(
              imageVector = Icons.Filled.CheckCircle,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = if (rec.direction == DebtDirection.LEND) "Đã thu đủ" else "Đã trả đủ",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun DebtPersonGroupCard(
  group: DebtPersonGroupUi,
  onItemClick: (DebtItemUi) -> Unit,
) {
  val sem = LocalSemanticColors.current
  GlassCard(modifier = Modifier.fillMaxWidth()) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = group.displayName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "${group.totalItemsCount} khoản (${group.activeItemsCount} còn mở)",
            style = MaterialTheme.typography.labelSmall,
            color = sem.subtleText,
          )
        }
        if (group.overdueCount > 0) {
          StatusBadge(
            text = "${group.overdueCount} quá hạn",
            backgroundColor = sem.holidaySurface,
            contentColor = sem.deductionNegative,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (group.lendRemaining > 0L) {
          Text(
            text = "Phải thu: ${Formatters.formatVnd(group.lendRemaining)}",
            style = MonoTabularStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = sem.incomePositive,
          )
        }
        if (group.borrowRemaining > 0L) {
          Text(
            text = "Phải trả: ${Formatters.formatVnd(group.borrowRemaining)}",
            style = MonoTabularStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = sem.deductionNegative,
          )
        }
      }

      HorizontalDivider(color = sem.dividerLine)

      group.items.forEach { subItem ->
        val subColor =
          if (subItem.record.direction == DebtDirection.LEND) sem.incomePositive
          else sem.deductionNegative
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .clickable { onItemClick(subItem) }
              .padding(horizontal = 6.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text =
                "${subItem.record.direction.shortLabel} · ${DebtCalculator.formatShortDateVi(subItem.record.createdDate)}",
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.Medium,
            )
            if (subItem.record.note.isNotBlank() || !subItem.record.dueDate.isNullOrBlank()) {
              Text(
                text =
                  listOfNotNull(
                    subItem.record.dueDate?.let { "Hạn ${DebtCalculator.formatShortDateVi(it)}" },
                    subItem.record.note.takeIf { it.isNotBlank() },
                  ).joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = sem.subtleText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          Column(horizontalAlignment = Alignment.End) {
            Text(
              text =
                Formatters.formatVnd(
                  if (subItem.isSettled) subItem.record.principalAmount else subItem.remainingAmount
                ),
              style = MonoTabularStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
              color = if (subItem.isSettled) sem.subtleText else subColor,
            )
            Text(
              text = subItem.status.label,
              style = MaterialTheme.typography.labelSmall,
              color = sem.subtleText,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun DebtEmptyStateCard(
  direction: DebtDirection,
  hasSearchOrFilter: Boolean,
  onResetFilter: () -> Unit,
  onAddClick: () -> Unit,
) {
  val sem = LocalSemanticColors.current
  GlassCard(modifier = Modifier.fillMaxWidth()) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.AccountBalanceWallet,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(40.dp),
      )
      Text(
        text =
          if (hasSearchOrFilter) "Không tìm thấy khoản nợ phù hợp"
          else "Chưa có khoản ${direction.shortLabel.lowercase()} nào",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text =
          if (hasSearchOrFilter) {
            "Thử xóa từ khóa tìm kiếm hoặc chọn bộ lọc Tất cả."
          } else {
            "Ghi chép từng khoản cho vay hoặc đi vay, theo dõi trả góp nhiều đợt và đặt nhắc lịch đến hạn."
          },
        style = MaterialTheme.typography.bodySmall,
        color = sem.subtleText,
      )
      if (hasSearchOrFilter) {
        OutlinedButton(
          onClick = onResetFilter,
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text("Hiện tất cả")
        }
      } else {
        Button(
          onClick = onAddClick,
          modifier = Modifier.heightIn(min = 48.dp).testTag("empty_add_debt_btn"),
        ) {
          Icon(imageVector = Icons.Filled.Add, contentDescription = null)
          Spacer(modifier = Modifier.width(6.dp))
          Text("Thêm khoản ${direction.shortLabel.lowercase()}")
        }
      }
    }
  }
}

@Composable
internal fun rememberStatusBadgeStyle(item: DebtItemUi): Triple<String, androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color> {
  val sem = LocalSemanticColors.current
  return when (item.status) {
    DebtStatus.SETTLED ->
      Triple("Đã tất toán", sem.todaySurface, sem.todayText)
    DebtStatus.OVERDUE -> {
      val overdueDays = -(item.daysUntilDue ?: -1)
      Triple("Quá hạn $overdueDays ngày", sem.holidaySurface, sem.deductionNegative)
    }
    DebtStatus.DUE_SOON -> {
      val days = item.daysUntilDue ?: 0
      val text = if (days == 0) "Đến hạn hôm nay" else "Còn $days ngày"
      Triple(text, sem.warningSurface, sem.warningText)
    }
    DebtStatus.PARTIAL ->
      Triple("Trả từng phần", MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), MaterialTheme.colorScheme.primary)
    DebtStatus.OPEN ->
      Triple("Đang mở", sem.canvasMiddle, sem.subtleText)
  }
}
