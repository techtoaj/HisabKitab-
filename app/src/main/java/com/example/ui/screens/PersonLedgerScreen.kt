package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.NotificationAdd
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.AccountKind
import com.example.data.EntryType
import com.example.data.LedgerEntry
import com.example.data.LedgerMath
import com.example.data.PersonSummary
import com.example.pdf.PersonStatementPdf
import com.example.pdf.ReceiptShareHelper
import com.example.pdf.UdhaarReceiptData
import com.example.reminder.PaymentReminderHelper
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PaymentReminderDialog
import com.example.ui.components.ReceiptShareDialog
import com.example.ui.components.UpiQrPaymentDialog
import com.example.ui.components.WhatsAppLogoGlyph
import com.example.ui.theme.MonoAmountStyle
import com.example.ui.theme.WhatsAppBrandGreen
import com.example.ui.theme.ledgerColors
import com.example.viewmodel.LedgerData
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

private enum class PersonEntryFilter(val label: String) {
    ALL("All"),
    RECEIVED("Received (Cr)"),
    GIVEN("Given (Dr)"),
}

private data class KhataLedgerItem(
    val entry: LedgerEntry,
    val isCredit: Boolean,
    val closingBalance: Double,
)

private sealed interface PersonTimelineRow {
    val key: String
    data class DayHeader(val dateIso: String, override val key: String) : PersonTimelineRow
    data class EntryBubble(val item: KhataLedgerItem, override val key: String) : PersonTimelineRow
}

@Composable
fun PersonLedgerScreen(
    personKey: String,
    data: LedgerData,
    onBack: () -> Unit,
    onEditPerson: (PersonSummary) -> Unit,
    onQuickEntry: (type: EntryType, person: String, phone: String, amount: String) -> Unit,
    onEntryClick: (LedgerEntry) -> Unit,
    onNotify: (String) -> Unit,
    isSaving: Boolean = false,
    onSaveReminder: (
        person: PersonSummary,
        reminderDate: String?,
        reminderTime: String?,
        reminderNote: String?,
        onComplete: (Boolean, String?) -> Unit,
    ) -> Unit = { _, _, _, _, cb -> cb(false, "Unable to save reminder.") },
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ledgerColors = MaterialTheme.ledgerColors

    val person = data.people.firstOrNull { it.key == personKey }
    if (person == null) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filterName by rememberSaveable { mutableStateOf(PersonEntryFilter.ALL.name) }
    var showFilterMenu by remember { mutableStateOf(false) }
    var isExportingPdf by remember { mutableStateOf(false) }
    var activeReceipt by remember { mutableStateOf<Pair<UdhaarReceiptData, UdhaarReceiptData?>?>(null) }
    var showUpiQr by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    val upiBankAccounts = remember(data.accounts) {
        data.accounts.filter { it.parsedKind() == AccountKind.BANK && it.hasPaymentDetails() }
    }

    val entryFilter = remember(filterName) {
        PersonEntryFilter.entries.firstOrNull { it.name == filterName } ?: PersonEntryFilter.ALL
    }

    val accountNameMap = remember(data.accounts) {
        data.accounts.associate { it.id to it.name }
    }
    val resolveAccount: (String) -> String = { id -> accountNameMap[id] ?: "Deleted account" }

    // All entries for this person in chronological order for accurate running closing balance
    val chronologicalItems = remember(data.entries, personKey) {
        val raw = data.entries.filter { entry ->
            entry.parsedType().isUdhaar && entry.person?.trim()?.lowercase() == personKey
        }.sortedWith(
            compareBy<LedgerEntry> { it.date }
                .thenBy { it.createdAt?.seconds ?: 0L }
                .thenBy { it.createdAt?.nanoseconds ?: 0 }
        )
        var running = 0.0
        raw.map { entry ->
            val type = entry.parsedType()
            val isCredit = type == EntryType.GOT_BACK || type == EntryType.BORROWED
            running = LedgerMath.round2(if (isCredit) running + entry.amount else running - entry.amount)
            KhataLedgerItem(entry = entry, isCredit = isCredit, closingBalance = running)
        }
    }

    val visibleItems = remember(chronologicalItems, searchQuery, entryFilter) {
        val q = searchQuery.trim().lowercase()
        chronologicalItems.filter { item ->
            val filterOk = when (entryFilter) {
                PersonEntryFilter.ALL -> true
                PersonEntryFilter.RECEIVED -> item.isCredit
                PersonEntryFilter.GIVEN -> !item.isCredit
            }
            if (!filterOk) return@filter false
            if (q.isEmpty()) return@filter true
            val entry = item.entry
            entry.note.orEmpty().lowercase().contains(q) ||
                entry.parsedType().label.lowercase().contains(q) ||
                resolveAccount(entry.accountId).lowercase().contains(q) ||
                entry.date.lowercase().contains(q) ||
                LedgerMath.formatKhataDate(entry.date).lowercase().contains(q) ||
                LedgerMath.formatPlain(entry.amount).lowercase().contains(q)
        }
    }

    val timelineRows = remember(visibleItems) {
        buildList {
            var lastDate = ""
            visibleItems.forEach { item ->
                if (item.entry.date != lastDate) {
                    lastDate = item.entry.date
                    add(PersonTimelineRow.DayHeader(dateIso = lastDate, key = "day_$lastDate"))
                }
                add(PersonTimelineRow.EntryBubble(item = item, key = "entry_${item.entry.id}"))
            }
        }
    }

    val phoneStr = person.phone.orEmpty()
    val initial = person.name.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val hasFilter = entryFilter != PersonEntryFilter.ALL

    val receiveType = if (person.balance > 0.0001) EntryType.GOT_BACK else EntryType.BORROWED
    val giveType = if (person.balance < -0.0001) EntryType.PAID_BACK else EntryType.LENT

    val totalVolume = (person.totalCredit + person.totalDebit).coerceAtLeast(1.0)
    val creditFraction = (person.totalCredit / totalVolume).toFloat().coerceIn(0f, 1f)

    Column(modifier = modifier.fillMaxSize()) {
        // Top Header Bar
        Surface(
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("person_ledger_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }

                    Spacer(Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = person.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val subtitle = buildList {
                            if (phoneStr.isNotBlank()) add(phoneStr)
                            add(person.role.label)
                            person.address?.takeIf { it.isNotBlank() }?.let { add(it) }
                        }.joinToString(" \u00B7 ")
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    IconButton(
                        onClick = {
                            if (phoneStr.isNotBlank()) {
                                val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phoneStr"))
                                try {
                                    context.startActivity(dialIntent)
                                } catch (_: Exception) {
                                }
                            } else {
                                onEditPerson(person)
                            }
                        },
                        modifier = Modifier.testTag("person_ledger_call_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Phone,
                            contentDescription = stringResource(R.string.cd_call_person),
                            tint = MaterialTheme.colorScheme.onPrimary,
                        )
                    }

                    IconButton(
                        onClick = { showReminderDialog = true },
                        modifier = Modifier.testTag("person_ledger_reminder_button"),
                    ) {
                        Icon(
                            imageVector = if (person.hasReminder()) {
                                Icons.Rounded.NotificationsActive
                            } else {
                                Icons.Outlined.NotificationAdd
                            },
                            contentDescription = stringResource(R.string.cd_set_reminder),
                            tint = if (person.hasReminder()) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimary
                            },
                        )
                    }

                    IconButton(
                        onClick = { onEditPerson(person) },
                        modifier = Modifier.testTag("person_ledger_edit_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.sheet_edit_person),
                            tint = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }

                // Search + Filter + Message + PDF strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 8.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.person_search_entries),
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.action_close),
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.10f),
                            focusedBorderColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.55f),
                            unfocusedBorderColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f),
                            cursorColor = MaterialTheme.colorScheme.onPrimary,
                            focusedTextColor = MaterialTheme.colorScheme.onPrimary,
                            unfocusedTextColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontSize = 13.sp,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("person_ledger_search_input"),
                    )

                    Box {
                        IconButton(
                            onClick = { showFilterMenu = true },
                            modifier = Modifier.testTag("person_ledger_filter_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FilterList,
                                contentDescription = stringResource(R.string.udhaar_filter_sort),
                                tint = if (hasFilter) Color(0xFFFFE082) else MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                        DropdownMenu(
                            expanded = showFilterMenu,
                            onDismissRequest = { showFilterMenu = false },
                        ) {
                            PersonEntryFilter.entries.forEach { opt ->
                                DropdownMenuItem(
                                    text = { Text(opt.label) },
                                    trailingIcon = {
                                        if (entryFilter == opt) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    },
                                    onClick = {
                                        filterName = opt.name
                                        showFilterMenu = false
                                    },
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            val summaryReceipt = ReceiptShareHelper.forPersonSummary(
                                person = person,
                                currency = data.currency,
                            )
                            val latestItem = chronologicalItems.lastOrNull()
                            if (latestItem != null) {
                                val entryReceipt = ReceiptShareHelper.forEntry(
                                    entry = latestItem.entry,
                                    personName = person.name,
                                    personPhone = phoneStr,
                                    currency = data.currency,
                                    closingBalance = latestItem.closingBalance,
                                    accountName = resolveAccount(latestItem.entry.accountId),
                                )
                                activeReceipt = entryReceipt to summaryReceipt
                            } else {
                                activeReceipt = summaryReceipt to null
                            }
                        },
                        modifier = Modifier.testTag("person_ledger_whatsapp_button"),
                    ) {
                        WhatsAppLogoGlyph(
                            modifier = Modifier.size(22.dp),
                            tint = MaterialTheme.colorScheme.onPrimary,
                        )
                    }

                    if (upiBankAccounts.isNotEmpty()) {
                        IconButton(
                            onClick = { showUpiQr = true },
                            modifier = Modifier.testTag("person_ledger_upi_qr_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCode2,
                                contentDescription = stringResource(R.string.cd_upi_qr_code),
                                tint = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            if (isExportingPdf) return@IconButton
                            isExportingPdf = true
                            scope.launch {
                                try {
                                    val pdfFile = PersonStatementPdf.generateToCache(
                                        context = context,
                                        person = person,
                                        entries = chronologicalItems.map { it.entry },
                                        currency = data.currency,
                                        accountNameResolver = resolveAccount,
                                    )
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        pdfFile,
                                    )
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/pdf"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        putExtra(Intent.EXTRA_SUBJECT, "${person.name} - Khata Statement")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Khata PDF"))
                                } catch (e: Exception) {
                                    onNotify(e.localizedMessage ?: "Could not export PDF statement.")
                                } finally {
                                    isExportingPdf = false
                                }
                            }
                        },
                        modifier = Modifier.testTag("person_ledger_pdf_button"),
                    ) {
                        if (isExportingPdf) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = stringResource(R.string.person_statement_pdf),
                                tint = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }
            }
        }

        if (person.hasReminder() && person.reminderDate != null) {
            val overdue = PaymentReminderHelper.isOverdue(person.reminderDate)
            val dueToday = PaymentReminderHelper.isDueToday(person.reminderDate)
            val bannerBg = when {
                overdue -> ledgerColors.moneyOut.copy(alpha = 0.12f)
                dueToday -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.secondaryContainer
            }
            val bannerTint = when {
                overdue -> ledgerColors.moneyOut
                dueToday -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSecondaryContainer
            }
            Surface(
                onClick = { showReminderDialog = true },
                color = bannerBg,
                border = BorderStroke(1.dp, bannerTint.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("person_active_reminder_banner"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = bannerTint,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = (if (overdue) "Overdue · " else "Reminder · ") +
                                PaymentReminderHelper.formatFullLabel(person.reminderDate, person.reminderTime),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = bannerTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        person.reminderNote?.takeIf { it.isNotBlank() }?.let { note ->
                            Text(
                                text = note,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp),
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            val msg = PaymentReminderHelper.buildCollectionMessage(
                                personName = person.name,
                                balance = person.balance,
                                currency = data.currency,
                                reminderDate = person.reminderDate,
                                note = person.reminderNote,
                            )
                            PaymentReminderHelper.sendWhatsAppReminder(
                                context = context,
                                phone = phoneStr,
                                message = msg,
                                currency = data.currency,
                                onNotice = onNotify,
                            )
                        },
                        modifier = Modifier.testTag("person_reminder_quick_whatsapp"),
                    ) {
                        WhatsAppLogoGlyph(
                            modifier = Modifier.size(20.dp),
                            tint = WhatsAppBrandGreen,
                        )
                    }
                }
            }
        }

        // Scrollable Two-Sided Khata Timeline
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (timelineRows.isEmpty()) {
                item(key = "empty_ledger") {
                    EmptyStateCard(
                        title = if (chronologicalItems.isEmpty()) {
                            stringResource(R.string.udhaar_no_entries)
                        } else {
                            stringResource(R.string.udhaar_no_match_title)
                        },
                        body = if (chronologicalItems.isEmpty()) {
                            "Use Receive (In) or Give (Out) below to add the first entry for ${person.name}."
                        } else {
                            stringResource(R.string.udhaar_no_match_body)
                        },
                    )
                }
            } else {
                items(items = timelineRows, key = { it.key }) { row ->
                    when (row) {
                        is PersonTimelineRow.DayHeader -> KhataDateHeader(dateIso = row.dateIso)
                        is PersonTimelineRow.EntryBubble -> KhataEntryBubbleRow(
                            item = row.item,
                            currency = data.currency,
                            accountName = resolveAccount(row.item.entry.accountId),
                            onClick = { onEntryClick(row.item.entry) },
                            onReceiptClick = {
                                val entryReceipt = ReceiptShareHelper.forEntry(
                                    entry = row.item.entry,
                                    personName = person.name,
                                    personPhone = phoneStr,
                                    currency = data.currency,
                                    closingBalance = row.item.closingBalance,
                                    accountName = resolveAccount(row.item.entry.accountId),
                                )
                                activeReceipt = entryReceipt to null
                            },
                        )
                    }
                }
            }
        }

        // Bottom Sticky Summary & Receive / Give Buttons
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Cr vs Dr ratio progress bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(ledgerColors.surfaceMuted),
                ) {
                    if (person.totalCredit > 0.0) {
                        Box(
                            modifier = Modifier
                                .weight(creditFraction.coerceAtLeast(0.01f))
                                .height(4.dp)
                                .background(ledgerColors.moneyIn),
                        )
                    }
                    if (person.totalDebit > 0.0) {
                        Box(
                            modifier = Modifier
                                .weight((1f - creditFraction).coerceAtLeast(0.01f))
                                .height(4.dp)
                                .background(ledgerColors.moneyOwe),
                        )
                    }
                }

                // Cr / Dr summary line
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Cr ${LedgerMath.formatMoney(person.totalCredit, data.currency)}",
                        style = MonoAmountStyle.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = ledgerColors.moneyIn,
                        ),
                    )
                    Text(
                        text = "Dr ${LedgerMath.formatMoney(person.totalDebit, data.currency)}",
                        style = MonoAmountStyle.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = ledgerColors.moneyOwe,
                        ),
                    )
                }

                HorizontalDivider(color = ledgerColors.line, thickness = 1.dp)

                // Receive (In) | You Collect / You Pay | Give (Out)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = { onQuickEntry(receiveType, person.name, phoneStr, "") },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ledgerColors.moneyIn,
                            contentColor = Color.White,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("person_ledger_receive_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowDownward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.person_receive_in),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ledgerColors.surfaceMuted,
                        border = BorderStroke(1.dp, ledgerColors.line),
                        modifier = Modifier.weight(1.05f),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = when {
                                    person.balance > 0.0001 -> stringResource(R.string.person_you_collect)
                                    person.balance < -0.0001 -> stringResource(R.string.person_you_pay)
                                    else -> stringResource(R.string.udhaar_settled_short)
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = ledgerColors.textMuted,
                                maxLines = 1,
                            )
                            Text(
                                text = if (abs(person.balance) < 0.0001) {
                                    "${data.currency} 0"
                                } else {
                                    LedgerMath.formatMoney(abs(person.balance), data.currency)
                                },
                                style = MonoAmountStyle.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        person.balance > 0.0001 -> ledgerColors.moneyOwe
                                        person.balance < -0.0001 -> ledgerColors.moneyIn
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Button(
                        onClick = { onQuickEntry(giveType, person.name, phoneStr, "") },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ledgerColors.moneyOwe,
                            contentColor = Color.White,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("person_ledger_give_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.person_give_out),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }

    activeReceipt?.let { (primary, alternateSummary) ->
        ReceiptShareDialog(
            primaryReceipt = primary,
            alternateSummaryReceipt = alternateSummary,
            onDismiss = { activeReceipt = null },
            onNotify = onNotify,
            onRequestPhoneEdit = {
                activeReceipt = null
                onEditPerson(person)
            },
        )
    }

    if (showUpiQr && upiBankAccounts.isNotEmpty()) {
        val prefillAmt = if (person.balance > 0.0001) {
            LedgerMath.formatPlain(person.balance).replace(",", "")
        } else {
            ""
        }
        UpiQrPaymentDialog(
            accounts = upiBankAccounts,
            currency = data.currency,
            initialAmount = prefillAmt,
            initialNote = "Udhaar - ${person.name}",
            targetPhone = phoneStr.ifBlank { null },
            onDismiss = { showUpiQr = false },
            onNotify = onNotify,
        )
    }

    if (showReminderDialog) {
        PaymentReminderDialog(
            person = person,
            currency = data.currency,
            isSaving = isSaving,
            onSaveReminder = { dateIso, timeHm, note, onDone ->
                onSaveReminder(person, dateIso, timeHm, note, onDone)
            },
            onDismiss = { showReminderDialog = false },
            onNotify = onNotify,
        )
    }
}

@Composable
private fun KhataDateHeader(dateIso: String) {
    val ledgerColors = MaterialTheme.ledgerColors
    val formattedDay = remember(dateIso) {
        try {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateIso)
            if (parsed != null) {
                SimpleDateFormat("dd-MM-yyyy  EEEE", Locale.UK).format(parsed)
            } else {
                dateIso
            }
        } catch (_: Exception) {
            dateIso
        }
    }
    val relativeLabel = remember(dateIso) {
        try {
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(LedgerMath.todayIso())
            val entryDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateIso)
            if (today != null && entryDate != null) {
                val days = TimeUnit.MILLISECONDS.toDays(today.time - entryDate.time)
                when {
                    days == 0L -> "Today"
                    days == 1L -> "Yesterday"
                    days > 1L -> "$days Days Passed"
                    else -> ""
                }
            } else {
                ""
            }
        } catch (_: Exception) {
            ""
        }
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ledgerColors.line),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = formattedDay,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (relativeLabel.isNotEmpty()) {
                Text(
                    text = relativeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = ledgerColors.moneyOwe,
                )
            }
        }
    }
}

@Composable
private fun KhataEntryBubbleRow(
    item: KhataLedgerItem,
    currency: String,
    accountName: String,
    onClick: () -> Unit,
    onReceiptClick: () -> Unit,
) {
    val ledgerColors = MaterialTheme.ledgerColors
    val entry = item.entry
    val type = entry.parsedType()
    val accent = if (item.isCredit) ledgerColors.moneyIn else ledgerColors.moneyOwe
    val balColor = when {
        item.closingBalance < -0.0001 -> ledgerColors.moneyOwe
        item.closingBalance > 0.0001 -> ledgerColors.moneyIn
        else -> ledgerColors.textMuted
    }
    val timeMillis = (entry.createdAt ?: entry.updatedAt)?.toDate()?.time ?: 0L
    val timeLabel = LedgerMath.formatTimeLabel(timeMillis)
    val dateLabel = LedgerMath.formatKhataDate(entry.date).replace('/', '-')
    val titleText = entry.note?.takeIf { it.isNotBlank() } ?: type.label

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (item.isCredit) Arrangement.Start else Arrangement.End,
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ledgerColors.line),
            modifier = Modifier
                .widthIn(min = 210.dp, max = 300.dp)
                .fillMaxWidth(0.80f)
                .clickable(onClick = onClick)
                .testTag("khata_entry_${entry.id}"),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(top = 6.dp),
                    )
                    IconButton(
                        onClick = onReceiptClick,
                        modifier = Modifier.testTag("khata_entry_receipt_${entry.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ReceiptLong,
                            contentDescription = stringResource(R.string.cd_send_receipt),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = LedgerMath.formatMoney(entry.amount, currency),
                        style = MonoAmountStyle.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                        ),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = ledgerColors.moneyIn,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = stringResource(
                                if (item.isCredit) R.string.person_received_tag else R.string.person_paid_tag
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = ledgerColors.moneyIn,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${stringResource(R.string.person_closing_bal)} : ",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = ledgerColors.textMuted,
                    )
                    val balSign = if (item.closingBalance < -0.0001) "\u2212" else ""
                    Text(
                        text = "$balSign$currency ${LedgerMath.formatPlain(abs(item.closingBalance))}",
                        style = MonoAmountStyle.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = balColor,
                        ),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = ledgerColors.surfaceMuted,
                    ) {
                        Text(
                            text = accountName,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = ledgerColors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (timeLabel.isNotEmpty()) {
                            Text(
                                text = timeLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = ledgerColors.textMuted,
                            )
                        }
                    }
                }
            }
        }
    }
}
