package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AccountKind
import com.example.data.BankPaymentSpec
import com.example.data.EntryType
import com.example.data.LedgerAccount
import com.example.data.LedgerEntry
import com.example.data.LedgerFilter
import com.example.data.LedgerMath
import com.example.ui.components.AccountRowItem
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EntryRowItem
import com.example.ui.components.LedgerCard
import com.example.ui.components.StatTripleRow
import com.example.ui.components.UpiQrPaymentDialog
import com.example.ui.theme.MonoAmountStyle
import com.example.ui.theme.ledgerColors
import com.example.viewmodel.LedgerData

@Composable
fun EntriesScreen(
    data: LedgerData,
    selectedMonth: String,
    activeFilter: LedgerFilter,
    onShiftMonth: (Int) -> Unit,
    onSelectFilter: (LedgerFilter) -> Unit,
    onEntryClick: (LedgerEntry) -> Unit,
    onExportPdf: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accountNameMap = remember(data.accounts) {
        data.accounts.associate { it.id to it.name }
    }
    val resolveAccount: (String) -> String = { id -> accountNameMap[id] ?: "Deleted account" }

    val filtered = remember(data.sortedEntries, selectedMonth, activeFilter) {
        data.sortedEntries.filter { entry ->
            if (!entry.date.startsWith(selectedMonth)) return@filter false
            when (activeFilter) {
                LedgerFilter.ALL -> true
                LedgerFilter.EXPENSE -> entry.parsedType() == EntryType.EXPENSE
                LedgerFilter.INCOME -> entry.parsedType() == EntryType.INCOME
                LedgerFilter.TRANSFER -> entry.parsedType() == EntryType.TRANSFER
                LedgerFilter.UDHAAR -> entry.parsedType().isUdhaar
            }
        }
    }

    val groupedByDate = remember(filtered) {
        filtered.groupBy { it.date }
    }
    val monthStats = remember(data.entries, selectedMonth) {
        LedgerMath.monthStats(data.entries, selectedMonth)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "month_nav") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.ledgerColors.line),
                ) {
                    IconButton(
                        onClick = { onShiftMonth(-1) },
                        modifier = Modifier.testTag("month_prev_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.entries_prev_month),
                        )
                    }
                }
                Text(
                    text = LedgerMath.formatMonthLabel(selectedMonth),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.ledgerColors.line),
                ) {
                    IconButton(
                        onClick = { onShiftMonth(1) },
                        modifier = Modifier.testTag("month_next_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.entries_next_month),
                        )
                    }
                }
            }
        }

        item(key = "month_stats") {
            LedgerCard {
                BoxPadding(14.dp) {
                    StatTripleRow(
                        income = monthStats.income,
                        spent = monthStats.expense,
                        left = monthStats.left,
                    )
                }
            }
        }

        item(key = "export_pdf_button") {
            Button(
                onClick = onExportPdf,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("entries_export_pdf_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PictureAsPdf,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 8.dp),
                )
                Text(stringResource(R.string.action_export_pdf_report))
            }
        }

        item(key = "filter_chips") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LedgerFilter.entries.forEach { filter ->
                    val selected = filter == activeFilter
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectFilter(filter) },
                        label = {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                            )
                        },
                        shape = RoundedCornerShape(999.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.testTag("filter_chip_${filter.wireName}"),
                    )
                }
            }
        }

        if (groupedByDate.isEmpty()) {
            item(key = "empty") {
                EmptyStateCard(
                    title = stringResource(R.string.entries_empty_title),
                    body = stringResource(R.string.entries_empty_body),
                )
            }
        } else {
            groupedByDate.forEach { (date, dayEntries) ->
                item(key = "day_$date") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = LedgerMath.formatDayLabel(date),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 12.sp,
                                letterSpacing = 0.2.sp,
                            ),
                            color = MaterialTheme.ledgerColors.textMuted,
                            modifier = Modifier.padding(start = 2.dp, top = 6.dp),
                        )
                        LedgerCard {
                            Column {
                                dayEntries.forEachIndexed { index, entry ->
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
                }
            }
        }
    }
}

@Composable
fun AccountsScreen(
    data: LedgerData,
    onAddAccount: (AccountKind) -> Unit,
    onAccountClick: (LedgerAccount) -> Unit,
    onSetPrimaryAccount: (LedgerAccount) -> Unit,
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val ledgerColors = MaterialTheme.ledgerColors
    val total = remember(data.accounts, data.balances) {
        LedgerMath.round2(data.accounts.sumOf { data.balances[it.id] ?: 0.0 })
    }
    val primaryAccount = remember(data.accounts, data.primaryAccountId) {
        data.accounts.firstOrNull { it.id == data.primaryAccountId } ?: data.accounts.firstOrNull()
    }
    val paymentAccounts = remember(data.accounts) {
        data.accounts.filter { it.parsedKind() == AccountKind.BANK && it.hasPaymentDetails() }
    }
    val paymentSpec = remember(data.currency) { BankPaymentSpec.forCurrency(data.currency) }
    var qrSelectedAccountId by remember { mutableStateOf<String?>(null) }
    var showQrDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "total_card") {
            LedgerCard {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val countLabel = if (data.accounts.size == 1) {
                        "Total across 1 account"
                    } else {
                        "Total across ${data.accounts.size} accounts"
                    }
                    Text(
                        text = countLabel,
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
                        color = ledgerColors.textMuted,
                    )
                    Text(
                        text = LedgerMath.formatMoney(total, data.currency),
                        style = MonoAmountStyle.copy(
                            fontSize = 24.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                    )
                    if (primaryAccount != null) {
                        Text(
                            text = "Default account: ${primaryAccount.name} \u00B7 Tap star to change",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        if (paymentAccounts.isNotEmpty()) {
            item(key = "upi_qr_banner") {
                Button(
                    onClick = {
                        qrSelectedAccountId = paymentAccounts.firstOrNull { it.hasUpi() }?.id
                            ?: paymentAccounts.first().id
                        showQrDialog = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("accounts_show_upi_qr_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                    Text("Show ${paymentSpec.qrTitle}")
                }
            }
        }

        if (data.accounts.isEmpty()) {
            item(key = "accounts_empty") {
                EmptyStateCard(
                    title = stringResource(R.string.accounts_empty_title),
                    body = stringResource(R.string.accounts_empty_body),
                )
            }
        } else {
            item(key = "accounts_list") {
                LedgerCard {
                    Column {
                        data.accounts.forEachIndexed { index, account ->
                            val isPrimary = account.id == primaryAccount?.id
                            AccountRowItem(
                                account = account,
                                balance = data.balances[account.id] ?: 0.0,
                                currency = data.currency,
                                isPrimary = isPrimary,
                                showDivider = index > 0,
                                onSetPrimary = {
                                    if (!isPrimary) onSetPrimaryAccount(account)
                                },
                                onShowQr = if (account.hasPaymentDetails()) {
                                    {
                                        qrSelectedAccountId = account.id
                                        showQrDialog = true
                                    }
                                } else {
                                    null
                                },
                                onClick = { onAccountClick(account) },
                            )
                        }
                    }
                }
            }
        }

        item(key = "account_buttons") {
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
                        .testTag("accounts_add_cash_button"),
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
                        .testTag("accounts_add_bank_button"),
                ) {
                    Text(stringResource(R.string.action_add_bank))
                }
            }
        }
    }

    if (showQrDialog && paymentAccounts.isNotEmpty()) {
        UpiQrPaymentDialog(
            accounts = paymentAccounts,
            currency = data.currency,
            initialAccountId = qrSelectedAccountId,
            onDismiss = { showQrDialog = false },
            onNotify = onNotify,
        )
    }
}

@Composable
private fun BoxPadding(
    padding: androidx.compose.ui.unit.Dp,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.padding(padding)) {
        content()
    }
}
