package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ContactRole
import com.example.data.EntryType
import com.example.data.LedgerMath
import com.example.data.PersonSummary
import com.example.data.UdhaarBalanceFilter
import com.example.data.UdhaarSort
import com.example.reminder.PaymentReminderHelper
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LedgerCard
import com.example.ui.theme.MonoAmountStyle
import com.example.ui.theme.ledgerColors
import com.example.viewmodel.LedgerData
import kotlin.math.abs

private const val MASKED_AMOUNT = "\u2022\u2022\u2022\u2022"

@Composable
fun PeopleScreen(
    data: LedgerData,
    onPersonClick: (String) -> Unit,
    onAddPerson: () -> Unit,
    onEditPerson: (PersonSummary) -> Unit,
    onQuickUdhaar: (EntryType) -> Unit,
    onExportPdf: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val ledgerColors = MaterialTheme.ledgerColors

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var hideTotals by rememberSaveable { mutableStateOf(false) }
    var selectedRoleWire by rememberSaveable { mutableStateOf("all") }
    var balanceFilterName by rememberSaveable { mutableStateOf(UdhaarBalanceFilter.ALL.name) }
    var sortOptionName by rememberSaveable { mutableStateOf(UdhaarSort.LATEST_ACTIVITY.name) }
    var showFilterMenu by remember { mutableStateOf(false) }

    val balanceFilter = remember(balanceFilterName) {
        UdhaarBalanceFilter.entries.firstOrNull { it.name == balanceFilterName } ?: UdhaarBalanceFilter.ALL
    }
    val sortOption = remember(sortOptionName) {
        UdhaarSort.entries.firstOrNull { it.name == sortOptionName } ?: UdhaarSort.LATEST_ACTIVITY
    }

    val filteredPeople = remember(data.people, searchQuery, selectedRoleWire, balanceFilter, sortOption) {
        val q = searchQuery.trim().lowercase()
        val matched = data.people.filter { person ->
            val roleOk = selectedRoleWire == "all" || person.role.wireName == selectedRoleWire
            if (!roleOk) return@filter false

            val balanceOk = when (balanceFilter) {
                UdhaarBalanceFilter.ALL -> true
                UdhaarBalanceFilter.COLLECT -> person.balance > 0.0001
                UdhaarBalanceFilter.PAY -> person.balance < -0.0001
                UdhaarBalanceFilter.REMINDERS -> person.hasReminder()
                UdhaarBalanceFilter.SETTLED -> abs(person.balance) <= 0.0001
            }
            if (!balanceOk) return@filter false

            if (q.isEmpty()) return@filter true
            person.name.lowercase().contains(q) ||
                person.phone.orEmpty().lowercase().contains(q) ||
                person.address.orEmpty().lowercase().contains(q) ||
                person.role.label.lowercase().contains(q)
        }

        when (sortOption) {
            UdhaarSort.LATEST_ACTIVITY -> matched.sortedWith(
                compareByDescending<PersonSummary> { it.lastDate }
                    .thenByDescending { it.lastTimestampMillis }
                    .thenBy { it.name.lowercase() }
            )
            UdhaarSort.HIGHEST_BALANCE -> matched.sortedWith(
                compareByDescending<PersonSummary> { abs(it.balance) }
                    .thenBy { it.name.lowercase() }
            )
            UdhaarSort.NAME_ASC -> matched.sortedBy { it.name.lowercase() }
        }
    }

    val totalCredit = remember(filteredPeople) {
        LedgerMath.round2(filteredPeople.sumOf { it.totalCredit })
    }
    val totalDebit = remember(filteredPeople) {
        LedgerMath.round2(filteredPeople.sumOf { it.totalDebit })
    }
    val netCollect = remember(totalDebit, totalCredit) {
        LedgerMath.round2(totalDebit - totalCredit)
    }

    val reminderPeople = remember(data.people) {
        data.people
            .filter { it.hasReminder() }
            .sortedWith(compareBy<PersonSummary> { it.reminderDate.orEmpty() }.thenBy { it.reminderTime.orEmpty() })
    }
    val overdueCount = remember(reminderPeople) {
        reminderPeople.count { PaymentReminderHelper.isOverdue(it.reminderDate) }
    }
    val todayCount = remember(reminderPeople) {
        reminderPeople.count { PaymentReminderHelper.isDueToday(it.reminderDate) }
    }

    val hasActiveFilter = balanceFilter != UdhaarBalanceFilter.ALL || sortOption != UdhaarSort.LATEST_ACTIVITY

    Column(modifier = modifier.fillMaxSize()) {
        // Top Khata search + utility controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = stringResource(R.string.udhaar_search_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = ledgerColors.textMuted,
                        modifier = Modifier.size(20.dp),
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.testTag("udhaar_search_clear"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_close),
                                tint = ledgerColors.textMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = ledgerColors.line,
                ),
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                modifier = Modifier
                    .weight(1f)
                    .testTag("udhaar_search_input"),
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (hideTotals) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (hideTotals) MaterialTheme.colorScheme.primary else ledgerColors.line),
            ) {
                IconButton(
                    onClick = { hideTotals = !hideTotals },
                    modifier = Modifier.testTag("udhaar_hide_totals_button"),
                ) {
                    Icon(
                        imageVector = if (hideTotals) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = stringResource(
                            if (hideTotals) R.string.udhaar_show_totals else R.string.udhaar_hide_totals
                        ),
                        tint = if (hideTotals) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Box {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (hasActiveFilter) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (hasActiveFilter) MaterialTheme.colorScheme.primary else ledgerColors.line),
                ) {
                    IconButton(
                        onClick = { showFilterMenu = true },
                        modifier = Modifier.testTag("udhaar_filter_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FilterList,
                            contentDescription = stringResource(R.string.udhaar_filter_sort),
                            tint = if (hasActiveFilter) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                DropdownMenu(
                    expanded = showFilterMenu,
                    onDismissRequest = { showFilterMenu = false },
                ) {
                    Text(
                        text = "FILTER BY BALANCE",
                        style = MaterialTheme.typography.labelSmall,
                        color = ledgerColors.textMuted,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                    UdhaarBalanceFilter.entries.forEach { opt ->
                        DropdownMenuItem(
                            text = { Text(opt.label) },
                            trailingIcon = {
                                if (balanceFilter == opt) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            },
                            onClick = {
                                balanceFilterName = opt.name
                                showFilterMenu = false
                            },
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = ledgerColors.line)
                    Text(
                        text = "SORT BY",
                        style = MaterialTheme.typography.labelSmall,
                        color = ledgerColors.textMuted,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                    UdhaarSort.entries.forEach { opt ->
                        DropdownMenuItem(
                            text = { Text(opt.label) },
                            trailingIcon = {
                                if (sortOption == opt) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            },
                            onClick = {
                                sortOptionName = opt.name
                                showFilterMenu = false
                            },
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ledgerColors.line),
            ) {
                IconButton(
                    onClick = onExportPdf,
                    modifier = Modifier.testTag("udhaar_pdf_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = stringResource(R.string.cd_export_pdf),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        // Scrollable list
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (reminderPeople.isNotEmpty() && searchQuery.isBlank()) {
                item(key = "collection_reminders_banner") {
                    val hasUrgent = overdueCount > 0 || todayCount > 0
                    val bannerColor = when {
                        overdueCount > 0 -> ledgerColors.moneyOut.copy(alpha = 0.11f)
                        todayCount > 0 -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.secondaryContainer
                    }
                    val bannerTint = when {
                        overdueCount > 0 -> ledgerColors.moneyOut
                        todayCount > 0 -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSecondaryContainer
                    }
                    val isFilteringReminders = balanceFilter == UdhaarBalanceFilter.REMINDERS
                    Surface(
                        onClick = {
                            balanceFilterName = if (isFilteringReminders) {
                                UdhaarBalanceFilter.ALL.name
                            } else {
                                UdhaarBalanceFilter.REMINDERS.name
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = bannerColor,
                        border = BorderStroke(1.dp, bannerTint.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("udhaar_reminders_banner"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(bannerTint.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = bannerTint,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.reminders_due_title) + " (${reminderPeople.size})",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = bannerTint,
                                )
                                val subtitleText = when {
                                    overdueCount > 0 -> "$overdueCount overdue" +
                                        if (todayCount > 0) " · $todayCount due today" else ""
                                    todayCount > 0 -> "$todayCount due today"
                                    else -> "Next: ${reminderPeople.first().name} · " +
                                        PaymentReminderHelper.formatShortBadge(
                                            reminderPeople.first().reminderDate.orEmpty(),
                                            reminderPeople.first().reminderTime,
                                        )
                                }
                                Text(
                                    text = subtitleText,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                    color = if (hasUrgent) {
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                                    } else {
                                        bannerTint.copy(alpha = 0.85f)
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = if (isFilteringReminders) "Show all" else stringResource(R.string.reminders_view_all),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = bannerTint,
                            )
                        }
                    }
                }
            }

            if (data.people.isEmpty()) {
                item(key = "people_empty") {
                    EmptyStateCard(
                        title = stringResource(R.string.udhaar_empty_title),
                        body = stringResource(R.string.udhaar_empty_body),
                    )
                }
                item(key = "people_empty_actions") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { onQuickUdhaar(EntryType.LENT) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("udhaar_gave_button"),
                        ) {
                            Text(stringResource(R.string.action_gave_udhaar))
                        }
                        Button(
                            onClick = { onQuickUdhaar(EntryType.BORROWED) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ledgerColors.surfaceMuted,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("udhaar_took_button"),
                        ) {
                            Text(stringResource(R.string.action_took_udhaar))
                        }
                    }
                }
            } else if (filteredPeople.isEmpty()) {
                item(key = "people_no_match") {
                    EmptyStateCard(
                        title = stringResource(R.string.udhaar_no_match_title),
                        body = stringResource(R.string.udhaar_no_match_body),
                    )
                }
            } else {
                item(key = "people_khata_list") {
                    LedgerCard {
                        Column {
                            filteredPeople.forEachIndexed { index, person ->
                                KhataPersonRow(
                                    person = person,
                                    hideTotals = hideTotals,
                                    showDivider = index > 0,
                                    onClick = { onPersonClick(person.key) },
                                    onCallClick = {
                                        val phone = person.phone?.trim().orEmpty()
                                        if (phone.isNotEmpty()) {
                                            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                                            try {
                                                context.startActivity(dialIntent)
                                            } catch (_: Exception) {
                                            }
                                        } else {
                                            onEditPerson(person)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom pinned Role tabs + Summary + Add Person bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = ledgerColors.line, thickness = 1.dp)

                // Segmented Role Filter: All | Customer | Supplier | Other
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val roleTabs = listOf(
                        "all" to stringResource(R.string.udhaar_filter_all_roles),
                        ContactRole.CUSTOMER.wireName to ContactRole.CUSTOMER.label,
                        ContactRole.SUPPLIER.wireName to ContactRole.SUPPLIER.label,
                        ContactRole.OTHER.wireName to ContactRole.OTHER.label,
                    )
                    roleTabs.forEach { (wire, label) ->
                        val selected = selectedRoleWire == wire
                        Surface(
                            onClick = { selectedRoleWire = wire },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else ledgerColors.line,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("udhaar_role_tab_$wire"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    ),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = ledgerColors.line, thickness = 1.dp)

                // Bottom totals + Add Person button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .height(IntrinsicSize.Min),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val headlineLabel = when {
                            netCollect > 0.0001 -> stringResource(R.string.udhaar_collect)
                            netCollect < -0.0001 -> stringResource(R.string.udhaar_to_pay)
                            else -> stringResource(R.string.udhaar_settled_short)
                        }
                        val netColor = when {
                            netCollect > 0.0001 -> ledgerColors.moneyOwe
                            netCollect < -0.0001 -> ledgerColors.moneyIn
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        val netText = if (hideTotals) {
                            MASKED_AMOUNT
                        } else {
                            "${data.currency} ${LedgerMath.formatPlain(abs(netCollect))}"
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = headlineLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                                color = ledgerColors.textMuted,
                            )
                            Text(
                                text = netText,
                                style = MonoAmountStyle.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = netColor,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        HorizontalDivider(color = ledgerColors.line, thickness = 1.dp)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.Start,
                            ) {
                                Text(
                                    text = stringResource(R.string.udhaar_total_credit),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = ledgerColors.moneyIn,
                                    maxLines = 1,
                                )
                                Text(
                                    text = if (hideTotals) MASKED_AMOUNT else LedgerMath.formatPlain(totalCredit),
                                    style = MonoAmountStyle.copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ledgerColors.moneyIn,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            VerticalDivider(
                                modifier = Modifier
                                    .height(26.dp)
                                    .padding(horizontal = 6.dp),
                                color = ledgerColors.line,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.Start,
                            ) {
                                Text(
                                    text = stringResource(R.string.udhaar_total_debit),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = ledgerColors.moneyOwe,
                                    maxLines = 1,
                                )
                                Text(
                                    text = if (hideTotals) MASKED_AMOUNT else LedgerMath.formatPlain(totalDebit),
                                    style = MonoAmountStyle.copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ledgerColors.moneyOwe,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onAddPerson,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxHeight()
                            .testTag("udhaar_add_person_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_add_person),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KhataPersonRow(
    person: PersonSummary,
    hideTotals: Boolean,
    showDivider: Boolean,
    onClick: () -> Unit,
    onCallClick: () -> Unit,
) {
    val ledgerColors = MaterialTheme.ledgerColors
    val hasPhone = !person.phone.isNullOrBlank()
    val balanceColor = when {
        person.balance > 0.0001 -> ledgerColors.moneyOwe
        person.balance < -0.0001 -> ledgerColors.moneyIn
        else -> ledgerColors.textMuted
    }
    val roleColor = when (person.role) {
        ContactRole.CUSTOMER -> ledgerColors.moneyOwe.copy(alpha = 0.85f)
        ContactRole.SUPPLIER -> MaterialTheme.colorScheme.primary
        ContactRole.OTHER -> ledgerColors.textMuted
    }
    val avatarColor: Color = when (person.role) {
        ContactRole.CUSTOMER -> MaterialTheme.colorScheme.primaryContainer
        ContactRole.SUPPLIER -> MaterialTheme.colorScheme.secondaryContainer
        ContactRole.OTHER -> ledgerColors.surfaceMuted
    }
    val avatarTextColor: Color = when (person.role) {
        ContactRole.CUSTOMER -> MaterialTheme.colorScheme.onPrimaryContainer
        ContactRole.SUPPLIER -> MaterialTheme.colorScheme.onSecondaryContainer
        ContactRole.OTHER -> MaterialTheme.colorScheme.onSurface
    }
    val initial = person.name.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val dateLabel = LedgerMath.formatKhataDate(person.lastDate)
    val timeLabel = LedgerMath.formatTimeLabel(person.lastTimestampMillis)

    Column {
        if (showDivider) {
            HorizontalDivider(color = ledgerColors.line, thickness = 1.dp)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
                .testTag("person_row_${person.key}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(avatarColor),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = avatarTextColor,
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = person.name,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (person.hasReminder() && person.reminderDate != null) {
                        val overdue = PaymentReminderHelper.isOverdue(person.reminderDate)
                        val dueToday = PaymentReminderHelper.isDueToday(person.reminderDate)
                        val chipBg = when {
                            overdue -> ledgerColors.moneyOut.copy(alpha = 0.14f)
                            dueToday -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.secondaryContainer
                        }
                        val chipTint = when {
                            overdue -> ledgerColors.moneyOut
                            dueToday -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSecondaryContainer
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = chipBg,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = chipTint,
                                    modifier = Modifier.size(10.dp),
                                )
                                Text(
                                    text = PaymentReminderHelper.formatShortBadge(
                                        person.reminderDate,
                                        person.reminderTime,
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = chipTint,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (hideTotals) "Cr $MASKED_AMOUNT" else "Cr ${LedgerMath.formatPlain(person.totalCredit)}",
                            style = MonoAmountStyle.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ledgerColors.moneyIn,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (hideTotals) "Dr $MASKED_AMOUNT" else "Dr ${LedgerMath.formatPlain(person.totalDebit)}",
                            style = MonoAmountStyle.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ledgerColors.moneyOwe,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (dateLabel.isNotEmpty()) {
                        VerticalDivider(
                            modifier = Modifier
                                .height(26.dp)
                                .padding(horizontal = 6.dp),
                            color = ledgerColors.line,
                        )
                        Column(modifier = Modifier.weight(0.95f)) {
                            Text(
                                text = dateLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                color = ledgerColors.textMuted,
                                maxLines = 1,
                            )
                            if (timeLabel.isNotEmpty()) {
                                Text(
                                    text = timeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                    color = ledgerColors.textMuted,
                                    maxLines = 1,
                                )
                            }
                        }
                    } else if (person.entryCount == 0) {
                        VerticalDivider(
                            modifier = Modifier
                                .height(22.dp)
                                .padding(horizontal = 6.dp),
                            color = ledgerColors.line,
                        )
                        Text(
                            text = stringResource(R.string.udhaar_no_entries),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            color = ledgerColors.textMuted,
                            maxLines = 1,
                            modifier = Modifier.weight(0.95f),
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                IconButton(
                    onClick = onCallClick,
                    modifier = Modifier.testTag("person_call_icon_${person.key}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Phone,
                        contentDescription = stringResource(R.string.cd_call_person),
                        tint = if (hasPhone) MaterialTheme.colorScheme.primary else ledgerColors.textMuted.copy(alpha = 0.45f),
                        modifier = Modifier.size(19.dp),
                    )
                }
                Text(
                    text = when {
                        hideTotals -> MASKED_AMOUNT
                        abs(person.balance) < 0.0001 -> "0"
                        else -> LedgerMath.formatPlain(abs(person.balance))
                    },
                    style = MonoAmountStyle.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = balanceColor,
                    ),
                    maxLines = 1,
                    modifier = Modifier.padding(end = 8.dp),
                )
                Text(
                    text = person.role.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = roleColor,
                    maxLines = 1,
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
        }
    }
}
