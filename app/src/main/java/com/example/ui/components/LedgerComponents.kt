package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AccountKind
import com.example.data.BankPaymentSpec
import com.example.data.EntryType
import com.example.data.LedgerAccount
import com.example.data.LedgerEntry
import com.example.data.LedgerMath
import com.example.data.MoneyDirection
import com.example.data.PersonSummary
import com.example.ui.theme.MonoAmountStyle
import com.example.ui.theme.ledgerColors

@Composable
fun CurrencyPillButton(
    currency: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ledgerColors = MaterialTheme.ledgerColors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ledgerColors.line),
        modifier = modifier
            .height(48.dp)
            .testTag("settings_currency_button"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = currency,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = stringResource(R.string.cd_settings),
                tint = ledgerColors.textMuted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun HeroBalanceCard(
    total: Double,
    cash: Double,
    bank: Double,
    currency: String,
    modifier: Modifier = Modifier,
) {
    val ledgerColors = MaterialTheme.ledgerColors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(ledgerColors.heroStart, ledgerColors.heroEnd),
                )
            )
            .padding(horizontal = 18.dp, vertical = 18.dp),
    ) {
        Column {
            Text(
                text = stringResource(R.string.home_total_balance).uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = ledgerColors.heroMuted,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = LedgerMath.formatMoney(total, currency),
                style = MaterialTheme.typography.displaySmall.copy(color = ledgerColors.heroInk),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HeroSplitTile(
                    label = stringResource(R.string.home_cash_in_hand),
                    amount = LedgerMath.formatMoney(cash, currency),
                    modifier = Modifier.weight(1f),
                )
                HeroSplitTile(
                    label = stringResource(R.string.home_in_banks),
                    amount = LedgerMath.formatMoney(bank, currency),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun HeroSplitTile(
    label: String,
    amount: String,
    modifier: Modifier = Modifier,
) {
    val ledgerColors = MaterialTheme.ledgerColors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.09f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.sp,
            ),
            color = ledgerColors.heroMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = amount,
            style = MonoAmountStyle.copy(fontSize = 15.sp, color = ledgerColors.heroInk),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.ledgerColors.textMuted,
        modifier = modifier.padding(top = 8.dp, bottom = 2.dp),
    )
}

@Composable
fun LedgerCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.ledgerColors.line),
        modifier = modifier.fillMaxWidth(),
    ) {
        content()
    }
}

@Composable
fun StatTripleRow(
    income: Double,
    spent: Double,
    left: Double,
    modifier: Modifier = Modifier,
) {
    val ledgerColors = MaterialTheme.ledgerColors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StatCell(
            label = stringResource(R.string.home_income),
            value = LedgerMath.formatPlain(income),
            valueColor = ledgerColors.moneyIn,
            modifier = Modifier.weight(1f),
        )
        StatCell(
            label = stringResource(R.string.home_spent),
            value = LedgerMath.formatPlain(spent),
            valueColor = ledgerColors.moneyOut,
            modifier = Modifier.weight(1f),
        )
        StatCell(
            label = stringResource(R.string.home_left),
            value = LedgerMath.formatSignedPlain(left),
            valueColor = if (left < -0.0001) ledgerColors.moneyOut else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun StatCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
            color = MaterialTheme.ledgerColors.textMuted,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MonoAmountStyle.copy(fontSize = 15.sp, color = valueColor),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SpendingBarChart(
    categories: List<Pair<String, Double>>,
    modifier: Modifier = Modifier,
) {
    val ledgerColors = MaterialTheme.ledgerColors
    if (categories.isEmpty()) {
        Text(
            text = stringResource(R.string.home_no_spending),
            style = MaterialTheme.typography.bodyMedium,
            color = ledgerColors.textMuted,
            modifier = modifier.padding(top = 10.dp),
        )
        return
    }
    val top = categories.take(6)
    val maxVal = top.firstOrNull()?.second?.coerceAtLeast(1.0) ?: 1.0

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        top.forEach { (category, amount) ->
            val ratio = (amount / maxVal).toFloat().coerceIn(0.04f, 1f)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = category,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(86.dp),
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(ledgerColors.surfaceMuted),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(ratio)
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
                Text(
                    text = LedgerMath.formatPlain(amount),
                    style = MonoAmountStyle.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
fun EntryRowItem(
    entry: LedgerEntry,
    accountNameResolver: (String) -> String,
    showDivider: Boolean,
    onClick: () -> Unit,
) {
    val ledgerColors = MaterialTheme.ledgerColors
    val type = entry.parsedType()
    val title: String
    val subtitle: String
    when {
        type == EntryType.TRANSFER -> {
            val dest = entry.toAccountId?.let(accountNameResolver) ?: "Deleted account"
            title = "${accountNameResolver(entry.accountId)} \u2192 $dest"
            subtitle = entry.note?.takeIf { it.isNotBlank() } ?: "Transfer"
        }
        type.needsPerson -> {
            title = "${type.label} \u00B7 ${entry.person.orEmpty()}"
            subtitle = buildString {
                append(accountNameResolver(entry.accountId))
                if (!entry.note.isNullOrBlank()) {
                    append(" \u00B7 ")
                    append(entry.note)
                }
            }
        }
        else -> {
            title = entry.category?.takeIf { it.isNotBlank() } ?: type.label
            subtitle = buildString {
                append(accountNameResolver(entry.accountId))
                if (!entry.note.isNullOrBlank()) {
                    append(" \u00B7 ")
                    append(entry.note)
                }
            }
        }
    }

    val amountColor = when (type.direction) {
        MoneyDirection.IN -> ledgerColors.moneyIn
        MoneyDirection.OUT -> ledgerColors.moneyOut
        MoneyDirection.FLAT -> MaterialTheme.colorScheme.onSurface
    }
    val sign = when (type.direction) {
        MoneyDirection.IN -> "+"
        MoneyDirection.OUT -> "\u2212"
        MoneyDirection.FLAT -> ""
    }
    val badgeIcon = when (type.direction) {
        MoneyDirection.IN -> Icons.Rounded.ArrowDownward
        MoneyDirection.OUT -> Icons.Rounded.ArrowUpward
        MoneyDirection.FLAT -> Icons.Rounded.SwapHoriz
    }

    Column {
        if (showDivider) {
            HorizontalDivider(color = ledgerColors.line, thickness = 1.dp)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .testTag("entry_row_${entry.id}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = when (type.direction) {
                    MoneyDirection.IN -> ledgerColors.moneyIn.copy(alpha = 0.12f)
                    MoneyDirection.OUT -> ledgerColors.moneyOut.copy(alpha = 0.12f)
                    MoneyDirection.FLAT -> ledgerColors.surfaceMuted
                },
            ) {
                Icon(
                    imageVector = badgeIcon,
                    contentDescription = type.label,
                    tint = amountColor,
                    modifier = Modifier
                        .padding(7.dp)
                        .size(16.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                    color = ledgerColors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = "$sign${LedgerMath.formatPlain(entry.amount)}",
                style = MonoAmountStyle.copy(fontSize = 15.sp, color = amountColor),
            )
        }
    }
}

@Composable
fun AccountRowItem(
    account: LedgerAccount,
    balance: Double,
    currency: String,
    isPrimary: Boolean = false,
    showDivider: Boolean,
    onSetPrimary: (() -> Unit)? = null,
    onShowQr: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val ledgerColors = MaterialTheme.ledgerColors
    val kind = account.parsedKind()
    Column {
        if (showDivider) {
            HorizontalDivider(color = ledgerColors.line, thickness = 1.dp)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(start = 14.dp, end = if (onSetPrimary != null) 4.dp else 14.dp, top = 12.dp, bottom = 12.dp)
                .testTag("account_row_${account.id}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Icon(
                    imageVector = if (kind == AccountKind.BANK) {
                        Icons.Rounded.AccountBalance
                    } else {
                        Icons.Rounded.AccountBalanceWallet
                    },
                    contentDescription = kind.label,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(8.dp)
                        .size(18.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = account.name,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = ledgerColors.surfaceMuted,
                    ) {
                        Text(
                            text = kind.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = ledgerColors.textMuted,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    if (kind == AccountKind.BANK && account.hasPaymentDetails()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = BankPaymentSpec.forCurrency(currency).badgeLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (isPrimary) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.account_default_badge),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
            Text(
                text = LedgerMath.formatMoney(balance, currency),
                style = MonoAmountStyle.copy(
                    fontSize = 14.5.sp,
                    color = if (balance < -0.0001) ledgerColors.moneyOut else MaterialTheme.colorScheme.onSurface,
                ),
            )
            if (onShowQr != null && account.hasPaymentDetails()) {
                IconButton(
                    onClick = onShowQr,
                    modifier = Modifier.testTag("account_qr_button_${account.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = stringResource(R.string.cd_upi_qr_code),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
            if (onSetPrimary != null) {
                IconButton(
                    onClick = onSetPrimary,
                    modifier = Modifier.testTag("account_primary_toggle_${account.id}"),
                ) {
                    Icon(
                        imageVector = if (isPrimary) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                        contentDescription = stringResource(R.string.cd_set_default_account),
                        tint = if (isPrimary) MaterialTheme.colorScheme.primary else ledgerColors.textMuted,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun PersonRowItem(
    person: PersonSummary,
    currency: String,
    showDivider: Boolean,
    onClick: () -> Unit,
) {
    val ledgerColors = MaterialTheme.ledgerColors
    val statusText = when {
        person.balance > 0.0001 -> stringResource(R.string.udhaar_owes_you)
        person.balance < -0.0001 -> stringResource(R.string.udhaar_you_owe)
        person.entryCount == 0 -> stringResource(R.string.udhaar_no_entries)
        else -> stringResource(R.string.udhaar_settled)
    }
    val subLine = if (!person.phone.isNullOrBlank()) {
        "${person.phone} \u00B7 $statusText"
    } else {
        statusText
    }
    val amountColor = when {
        person.balance > 0.0001 -> ledgerColors.moneyIn
        person.balance < -0.0001 -> ledgerColors.moneyOwe
        else -> ledgerColors.textMuted
    }
    val initial = person.name.firstOrNull()?.uppercaseChar()?.toString() ?: "?"

    Column {
        if (showDivider) {
            HorizontalDivider(color = ledgerColors.line, thickness = 1.dp)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 13.dp)
                .testTag("person_row_${person.key}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = amountColor.copy(alpha = 0.14f),
            ) {
                Box(
                    modifier = Modifier.size(38.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleMedium,
                        color = amountColor,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = person.name,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subLine,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                    color = ledgerColors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = if (kotlin.math.abs(person.balance) < 0.0001) {
                    "\u2014"
                } else {
                    LedgerMath.formatMoney(kotlin.math.abs(person.balance), currency)
                },
                style = MonoAmountStyle.copy(fontSize = 15.sp, color = amountColor),
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    LedgerCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.ledgerColors.textMuted,
                textAlign = TextAlign.Center,
            )
        }
    }
}
