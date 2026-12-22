package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AccountKind
import com.example.data.LedgerEntry
import com.example.data.LedgerMath
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EntryRowItem
import com.example.ui.components.HeroBalanceCard
import com.example.ui.components.LedgerCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SpendingBarChart
import com.example.ui.components.StatTripleRow
import com.example.ui.theme.MonoAmountStyle
import com.example.ui.theme.ledgerColors
import com.example.viewmodel.LedgerData

@Composable
fun HomeScreen(
    data: LedgerData,
    onAddAccount: (AccountKind) -> Unit,
    onOpenPeople: () -> Unit,
    onOpenEntries: () -> Unit,
    onEntryClick: (LedgerEntry) -> Unit,
    onOpenNotesAndCalc: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val ledgerColors = MaterialTheme.ledgerColors
    val currentYm = remember { LedgerMath.currentYearMonth() }
    val accountNameMap = remember(data.accounts) {
        data.accounts.associate { it.id to it.name }
    }
    val resolveAccount: (String) -> String = { id -> accountNameMap[id] ?: "Deleted account" }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (data.accounts.isEmpty()) {
            item(key = "start_here") {
                LedgerCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.home_start_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.home_start_body),
                            style = MaterialTheme.typography.bodyLarge,
                            color = ledgerColors.textMuted,
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { onAddAccount(AccountKind.CASH) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("start_add_cash_button"),
                            ) {
                                Text(stringResource(R.string.action_add_cash))
                            }
                            Button(
                                onClick = { onAddAccount(AccountKind.BANK) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ledgerColors.surfaceMuted,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("start_add_bank_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.action_add_bank),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            return@LazyColumn
        }

        val cashTotal = LedgerMath.round2(
            data.accounts.filter { it.parsedKind() == AccountKind.CASH }
                .sumOf { data.balances[it.id] ?: 0.0 }
        )
        val bankTotal = LedgerMath.round2(
            data.accounts.filter { it.parsedKind() == AccountKind.BANK }
                .sumOf { data.balances[it.id] ?: 0.0 }
        )
        val grandTotal = LedgerMath.round2(cashTotal + bankTotal)

        var willGet = 0.0
        var willPay = 0.0
        var getCount = 0
        var payCount = 0
        data.people.forEach { person ->
            when {
                person.balance > 0.0001 -> {
                    willGet += person.balance
                    getCount++
                }
                person.balance < -0.0001 -> {
                    willPay += -person.balance
                    payCount++
                }
            }
        }
        val monthStats = LedgerMath.monthStats(data.entries, currentYm)
        val recent = data.sortedEntries.take(5)

        item(key = "hero") {
            HeroBalanceCard(
                total = grandTotal,
                cash = cashTotal,
                bank = bankTotal,
                currency = data.currency,
            )
        }

        item(key = "udhaar_tiles") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                UdhaarSummaryTile(
                    label = stringResource(R.string.home_will_get),
                    amount = LedgerMath.formatMoney(LedgerMath.round2(willGet), data.currency),
                    count = getCount,
                    amountColor = ledgerColors.moneyIn,
                    onClick = onOpenPeople,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tile_will_get"),
                )
                UdhaarSummaryTile(
                    label = stringResource(R.string.home_have_to_pay),
                    amount = LedgerMath.formatMoney(LedgerMath.round2(willPay), data.currency),
                    count = payCount,
                    amountColor = ledgerColors.moneyOwe,
                    onClick = onOpenPeople,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tile_have_to_pay"),
                )
            }
        }

        item(key = "notes_calc_tiles") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickToolTile(
                    icon = Icons.Rounded.Calculate,
                    title = stringResource(R.string.tab_calculator),
                    subtitle = "Quick rough math",
                    onClick = { onOpenNotesAndCalc(0) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_open_calc_tile"),
                )
                val noteSubtitle = when {
                    data.notes.isEmpty() -> "Save bills & lists"
                    data.notes.size == 1 -> "1 saved note"
                    else -> "${data.notes.size} saved notes"
                }
                QuickToolTile(
                    icon = Icons.Rounded.EditNote,
                    title = stringResource(R.string.tab_rough_notes),
                    subtitle = noteSubtitle,
                    onClick = { onOpenNotesAndCalc(1) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_open_notes_tile"),
                )
            }
        }

        item(key = "month_header") {
            SectionHeader(title = LedgerMath.formatMonthLabel(currentYm))
        }

        item(key = "month_card") {
            LedgerCard {
                Column(modifier = Modifier.padding(14.dp)) {
                    StatTripleRow(
                        income = monthStats.income,
                        spent = monthStats.expense,
                        left = monthStats.left,
                    )
                    SpendingBarChart(categories = monthStats.categories)
                }
            }
        }

        item(key = "recent_header") {
            SectionHeader(title = stringResource(R.string.home_recent_entries))
        }

        if (recent.isEmpty()) {
            item(key = "recent_empty") {
                EmptyStateCard(
                    title = stringResource(R.string.home_no_entries_title),
                    body = stringResource(R.string.home_no_entries_body),
                )
            }
        } else {
            item(key = "recent_list") {
                LedgerCard {
                    Column {
                        recent.forEachIndexed { index, entry ->
                            EntryRowItem(
                                entry = entry,
                                accountNameResolver = resolveAccount,
                                showDivider = index > 0,
                                onClick = { onEntryClick(entry) },
                            )
                        }
                    }
                }
            }

            item(key = "see_all") {
                Button(
                    onClick = onOpenEntries,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ledgerColors.surfaceMuted,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("see_all_entries_button"),
                ) {
                    Text(stringResource(R.string.action_see_all_entries))
                }
            }
        }
    }
}

@Composable
private fun UdhaarSummaryTile(
    label: String,
    amount: String,
    count: Int,
    amountColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ledgerColors = MaterialTheme.ledgerColors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ledgerColors.line),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
                color = ledgerColors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = amount,
                style = MonoAmountStyle.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = amountColor,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (count == 1) "1 person" else "$count people",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                color = ledgerColors.textMuted,
            )
        }
    }
}

@Composable
private fun QuickToolTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ledgerColors = MaterialTheme.ledgerColors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ledgerColors.line),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(7.dp)
                        .size(20.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp),
                    color = ledgerColors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
