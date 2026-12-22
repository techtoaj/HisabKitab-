package com.example.ui.sheets

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AccountKind
import com.example.data.BankPaymentSpec
import com.example.data.ContactRole
import com.example.data.EntryType
import com.example.data.LedgerAccount
import com.example.data.LedgerConstants
import com.example.data.LedgerEntry
import com.example.data.LedgerMath
import com.example.pdf.ReceiptShareHelper
import com.example.pdf.UdhaarReceiptData
import com.example.ui.components.EntryRowItem
import com.example.ui.components.LedgerCard
import com.example.ui.components.PrivacySupportDialog
import com.example.ui.components.ReceiptShareDialog
import com.example.ui.components.SectionHeader
import com.example.ui.components.UpiQrPaymentDialog
import com.example.ui.components.WhatsAppLogoGlyph
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MonoAmountStyle
import com.example.ui.theme.WhatsAppBrandGreen
import com.example.ui.theme.ledgerColors
import com.example.viewmodel.LedgerData
import androidx.compose.ui.graphics.Color
import kotlin.math.abs

@Composable
fun EntryDetailSheetContent(
    entry: LedgerEntry,
    data: LedgerData,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onDelete: (entryId: String, onError: (String) -> Unit) -> Unit,
) {
    val ledgerColors = MaterialTheme.ledgerColors
    val type = entry.parsedType()
    val accountName: (String) -> String = { id ->
        data.accounts.firstOrNull { it.id == id }?.name ?: "Deleted account"
    }
    var armedDelete by remember(entry.id) { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var showReceipt by remember { mutableStateOf<UdhaarReceiptData?>(null) }

    val rows = buildList {
        add("Type" to type.label)
        add("Amount" to LedgerMath.formatMoney(entry.amount, data.currency))
        add((if (type == EntryType.TRANSFER) "From" else type.accountLabel) to accountName(entry.accountId))
        entry.toAccountId?.takeIf { it.isNotBlank() }?.let { add("To" to accountName(it)) }
        entry.person?.takeIf { it.isNotBlank() }?.let { add("Person" to it) }
        val resolvedPhone = entry.personPhone?.takeIf { it.isNotBlank() }
            ?: entry.person?.trim()?.lowercase()?.let { key ->
                data.people.firstOrNull { it.key == key }?.phone
            }
        resolvedPhone?.takeIf { it.isNotBlank() }?.let { add("Phone" to it) }
        entry.category?.takeIf { it.isNotBlank() }?.let { add("Category" to it) }
        add("Date" to LedgerMath.formatDayLabel(entry.date))
        entry.note?.takeIf { it.isNotBlank() }?.let { add("Note" to it) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SheetHeader(
            title = stringResource(R.string.sheet_entry_details),
            hint = null,
            onClose = onDismiss,
        )

        LedgerCard {
            Column {
                rows.forEachIndexed { idx, (label, value) ->
                    if (idx > 0) {
                        HorizontalDivider(color = ledgerColors.line, thickness = 1.dp)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ledgerColors.textMuted,
                        )
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        errorText?.let { err ->
            Text(
                text = err,
                color = ledgerColors.moneyOut,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            )
        }

        if (type.isUdhaar && !entry.person.isNullOrBlank()) {
            Button(
                onClick = {
                    val personKey = entry.person.trim().lowercase()
                    val personEntries = data.entries.filter {
                        it.parsedType().isUdhaar && it.person?.trim()?.lowercase() == personKey
                    }.sortedWith(
                        compareBy<LedgerEntry> { it.date }
                            .thenBy { it.createdAt?.seconds ?: 0L }
                            .thenBy { it.createdAt?.nanoseconds ?: 0 }
                    )
                    var running = 0.0
                    var closingForThis = 0.0
                    for (e in personEntries) {
                        val t = e.parsedType()
                        val isCr = t == EntryType.GOT_BACK || t == EntryType.BORROWED
                        running = LedgerMath.round2(if (isCr) running + e.amount else running - e.amount)
                        if (e.id == entry.id) {
                            closingForThis = running
                            break
                        }
                    }
                    val resolvedPhone = entry.personPhone?.takeIf { it.isNotBlank() }
                        ?: data.people.firstOrNull { it.key == personKey }?.phone
                    showReceipt = ReceiptShareHelper.forEntry(
                        entry = entry,
                        personName = entry.person.trim(),
                        personPhone = resolvedPhone,
                        currency = data.currency,
                        closingBalance = closingForThis,
                        accountName = accountName(entry.accountId),
                    )
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = WhatsAppBrandGreen,
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("entry_send_whatsapp_receipt_button"),
            ) {
                WhatsAppLogoGlyph(modifier = Modifier.size(19.dp), tint = Color.White)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.receipt_send_whatsapp))
            }
        }

        OutlinedButton(
            onClick = {
                if (!armedDelete) {
                    armedDelete = true
                } else {
                    onDelete(entry.id) { msg -> errorText = msg }
                }
            },
            enabled = !isSaving,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, ledgerColors.moneyOut),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = ledgerColors.moneyOut),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("delete_entry_button"),
        ) {
            Text(
                text = if (armedDelete) {
                    stringResource(R.string.action_tap_again_delete)
                } else {
                    stringResource(R.string.action_delete_entry)
                }
            )
        }
    }

    showReceipt?.let { receipt ->
        ReceiptShareDialog(
            primaryReceipt = receipt,
            onDismiss = { showReceipt = null },
            onNotify = { msg -> errorText = msg },
        )
    }
}

@Composable
fun AccountFormSheetContent(
    existingAccount: LedgerAccount?,
    initialKind: AccountKind,
    currency: String,
    isPrimary: Boolean = false,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSetPrimary: ((LedgerAccount) -> Unit)? = null,
    onSave: (
        accountId: String?,
        name: String,
        kind: AccountKind,
        openingRaw: String,
        upiId: String,
        accountHolder: String,
        accountNumber: String,
        ifscCode: String,
        onValidationError: (String) -> Unit,
    ) -> Unit,
    onDelete: (accountId: String, onError: (String) -> Unit) -> Unit,
) {
    val ledgerColors = MaterialTheme.ledgerColors
    var kind by remember(existingAccount, initialKind) { mutableStateOf(existingAccount?.parsedKind() ?: initialKind) }
    var name by remember(existingAccount) { mutableStateOf(existingAccount?.name.orEmpty()) }
    var opening by remember(existingAccount) {
        val raw = existingAccount?.opening ?: 0.0
        mutableStateOf(
            if (existingAccount == null || raw == 0.0) "" else LedgerMath.formatPlain(raw).replace(",", "")
        )
    }
    var upiId by remember(existingAccount) { mutableStateOf(existingAccount?.upiId.orEmpty()) }
    var accountHolder by remember(existingAccount) { mutableStateOf(existingAccount?.accountHolder.orEmpty()) }
    var accountNumber by remember(existingAccount) { mutableStateOf(existingAccount?.accountNumber.orEmpty()) }
    var ifscCode by remember(existingAccount) { mutableStateOf(existingAccount?.ifscCode.orEmpty()) }
    var showQrDialog by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var armedDelete by remember(existingAccount) { mutableStateOf(false) }
    val paymentSpec = remember(currency) { BankPaymentSpec.forCurrency(currency) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SheetHeader(
            title = stringResource(
                if (existingAccount == null) R.string.sheet_new_account else R.string.sheet_edit_account
            ),
            hint = if (existingAccount == null) stringResource(R.string.sheet_new_account_hint) else null,
            onClose = onDismiss,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = kind == AccountKind.CASH,
                onClick = { kind = AccountKind.CASH },
                label = { Text(stringResource(R.string.account_kind_cash)) },
                shape = RoundedCornerShape(999.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier.testTag("account_kind_cash_chip"),
            )
            FilterChip(
                selected = kind == AccountKind.BANK,
                onClick = { kind = AccountKind.BANK },
                label = { Text(stringResource(R.string.account_kind_bank_long)) },
                shape = RoundedCornerShape(999.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier.testTag("account_kind_bank_chip"),
            )
        }

        OutlinedTextField(
            value = name,
            onValueChange = {
                if (it.length <= LedgerConstants.MAX_ACCOUNT_NAME_LEN) {
                    name = it
                    errorText = null
                }
            },
            label = { Text("Name") },
            placeholder = { Text("e.g. Wallet, Al Rajhi, HBL") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("account_name_input"),
        )

        OutlinedTextField(
            value = opening,
            onValueChange = {
                opening = it
                errorText = null
            },
            label = {
                Text(
                    if (existingAccount == null) "Balance today ($currency)" else "Starting balance ($currency)"
                )
            },
            placeholder = { Text("0") },
            textStyle = MonoAmountStyle.copy(
                fontSize = 24.sp,
                color = MaterialTheme.colorScheme.onSurface,
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("account_opening_input"),
        )

        if (kind == AccountKind.BANK) {
            HorizontalDivider(color = ledgerColors.line, thickness = 1.dp)

            Text(
                text = paymentSpec.sectionTitle,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                color = MaterialTheme.colorScheme.onSurface,
            )

            OutlinedTextField(
                value = upiId,
                onValueChange = {
                    if (it.length <= LedgerConstants.MAX_UPI_ID_LEN) {
                        upiId = it
                        errorText = null
                    }
                },
                label = { Text(paymentSpec.instantPayLabel) },
                placeholder = { Text(paymentSpec.instantPayPlaceholder) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("upi_id_input"),
            )

            OutlinedTextField(
                value = accountHolder,
                onValueChange = {
                    if (it.length <= LedgerConstants.MAX_ACCOUNT_HOLDER_LEN) {
                        accountHolder = it
                        errorText = null
                    }
                },
                label = { Text(stringResource(R.string.field_account_holder)) },
                placeholder = { Text("e.g. Rahul Sharma") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_holder_input"),
            )

            OutlinedTextField(
                value = accountNumber,
                onValueChange = {
                    if (it.length <= LedgerConstants.MAX_ACCOUNT_NUMBER_LEN) {
                        accountNumber = it
                        errorText = null
                    }
                },
                label = { Text(paymentSpec.accountNumberLabel) },
                placeholder = { Text(paymentSpec.accountNumberPlaceholder) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_number_input"),
            )

            OutlinedTextField(
                value = ifscCode,
                onValueChange = {
                    if (it.length <= LedgerConstants.MAX_IFSC_LEN) {
                        ifscCode = it.uppercase()
                        errorText = null
                    }
                },
                label = { Text(paymentSpec.bankCodeLabel) },
                placeholder = { Text(paymentSpec.bankCodePlaceholder) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ifsc_code_input"),
            )

            if (existingAccount != null && (upiId.isNotBlank() || accountNumber.isNotBlank() || ifscCode.isNotBlank())) {
                OutlinedButton(
                    onClick = { showQrDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("account_form_show_qr_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Show ${paymentSpec.qrTitle}")
                }
            }
        }

        errorText?.let { err ->
            Text(
                text = err,
                color = ledgerColors.moneyOut,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            )
        }

        Button(
            onClick = {
                onSave(
                    existingAccount?.id,
                    name,
                    kind,
                    opening,
                    upiId,
                    accountHolder,
                    accountNumber,
                    ifscCode,
                ) { msg -> errorText = msg }
            },
            enabled = !isSaving,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("save_account_button"),
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp),
                )
            } else {
                Text(
                    stringResource(
                        if (existingAccount == null) R.string.action_create_account else R.string.action_save_account
                    )
                )
            }
        }

        if (existingAccount != null && onSetPrimary != null) {
            if (isPrimary) {
                LedgerCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.account_is_default),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            } else {
                OutlinedButton(
                    onClick = { onSetPrimary(existingAccount) },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("set_default_account_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.StarOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.account_set_default))
                }
            }
        }

        if (existingAccount != null) {
            OutlinedButton(
                onClick = {
                    if (!armedDelete) {
                        armedDelete = true
                    } else {
                        onDelete(existingAccount.id) { msg -> errorText = msg }
                    }
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ledgerColors.moneyOut),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ledgerColors.moneyOut),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("delete_account_button"),
            ) {
                Text(
                    text = if (armedDelete) {
                        stringResource(R.string.action_tap_again_delete)
                    } else {
                        stringResource(R.string.action_delete_account)
                    }
                )
            }
        }
    }

    if (showQrDialog && existingAccount != null) {
        val previewAccount = existingAccount.copy(
            name = name.trim().ifBlank { existingAccount.name },
            upiId = upiId.trim().ifBlank { null },
            accountHolder = accountHolder.trim().ifBlank { null },
            accountNumber = accountNumber.trim().ifBlank { null },
            ifscCode = ifscCode.trim().uppercase().ifBlank { null },
        )
        UpiQrPaymentDialog(
            accounts = listOf(previewAccount),
            currency = currency,
            initialAccountId = previewAccount.id,
            onDismiss = { showQrDialog = false },
            onNotify = { msg -> errorText = msg },
        )
    }
}

@Composable
fun PersonDetailSheetContent(
    personKey: String,
    data: LedgerData,
    onDismiss: () -> Unit,
    onEditPerson: (com.example.data.PersonSummary) -> Unit,
    onQuickAction: (type: EntryType, person: String, phone: String, amount: String) -> Unit,
    onEntryClick: (LedgerEntry) -> Unit,
) {
    val context = LocalContext.current
    val ledgerColors = MaterialTheme.ledgerColors
    val person = data.people.firstOrNull { it.key == personKey } ?: return
    val history = remember(data.sortedEntries, personKey) {
        data.sortedEntries.filter { entry ->
            entry.parsedType().isUdhaar &&
                entry.person?.trim()?.lowercase() == personKey
        }
    }
    val accountName: (String) -> String = { id ->
        data.accounts.firstOrNull { it.id == id }?.name ?: "Deleted account"
    }
    val absAmt = abs(person.balance)
    val amtPrefill = if (absAmt > 0.0001) LedgerMath.formatPlain(absAmt).replace(",", "") else ""
    val phoneStr = person.phone.orEmpty()
    var showPersonReceipt by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SheetHeader(
            title = person.name,
            hint = person.role.label + if (!person.address.isNullOrBlank()) " \u00B7 ${person.address}" else "",
            onClose = onDismiss,
        )

        // Cr / Dr totals summary card
        LedgerCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.udhaar_total_credit),
                        style = MaterialTheme.typography.labelSmall,
                        color = ledgerColors.moneyIn,
                    )
                    Text(
                        text = LedgerMath.formatMoney(person.totalCredit, data.currency),
                        style = MonoAmountStyle.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = ledgerColors.moneyIn,
                        ),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End,
                ) {
                    Text(
                        text = stringResource(R.string.udhaar_total_debit),
                        style = MaterialTheme.typography.labelSmall,
                        color = ledgerColors.moneyOwe,
                    )
                    Text(
                        text = LedgerMath.formatMoney(person.totalDebit, data.currency),
                        style = MonoAmountStyle.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = ledgerColors.moneyOwe,
                        ),
                    )
                }
            }
        }

        // Phone card with Call / SMS / Edit details
        LedgerCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Phone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (phoneStr.isNotBlank()) phoneStr else "No phone number saved",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = if (phoneStr.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        color = if (phoneStr.isNotBlank()) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            ledgerColors.textMuted
                        },
                    )
                }
                OutlinedButton(
                    onClick = { onEditPerson(person) },
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, ledgerColors.line),
                    modifier = Modifier.testTag("person_edit_number_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.action_edit_number),
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                    )
                }
            }
        }

        if (phoneStr.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phoneStr"))
                        try {
                            context.startActivity(dialIntent)
                        } catch (_: Exception) {
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ledgerColors.line),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("person_call_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Phone,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_call))
                }
                OutlinedButton(
                    onClick = {
                        val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phoneStr"))
                        try {
                            context.startActivity(smsIntent)
                        } catch (_: Exception) {
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ledgerColors.line),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("person_sms_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sms,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_message))
                }
            }
        }

        Button(
            onClick = { showPersonReceipt = true },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = WhatsAppBrandGreen,
                contentColor = Color.White,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("person_whatsapp_receipt_button"),
        ) {
            WhatsAppLogoGlyph(modifier = Modifier.size(19.dp), tint = Color.White)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.receipt_send_whatsapp))
        }

        Text(
            text = buildAnnotatedString {
                when {
                    person.balance > 0.0001 -> {
                        append("${person.name} owes you ")
                        withStyle(
                            SpanStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                color = ledgerColors.moneyIn,
                            )
                        ) {
                            append(LedgerMath.formatMoney(person.balance, data.currency))
                        }
                    }
                    person.balance < -0.0001 -> {
                        append("You owe ${person.name} ")
                        withStyle(
                            SpanStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                color = ledgerColors.moneyOwe,
                            )
                        ) {
                            append(LedgerMath.formatMoney(-person.balance, data.currency))
                        }
                    }
                    person.entryCount == 0 -> append("No udhaar entries with ${person.name} yet")
                    else -> append("All settled with ${person.name}")
                }
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when {
                person.balance > 0.0001 -> {
                    Button(
                        onClick = { onQuickAction(EntryType.GOT_BACK, person.name, phoneStr, amtPrefill) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("person_got_back_button"),
                    ) { Text(stringResource(R.string.action_got_back)) }
                    Button(
                        onClick = { onQuickAction(EntryType.LENT, person.name, phoneStr, "") },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ledgerColors.surfaceMuted,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) { Text(stringResource(R.string.action_gave_more)) }
                }
                person.balance < -0.0001 -> {
                    Button(
                        onClick = { onQuickAction(EntryType.PAID_BACK, person.name, phoneStr, amtPrefill) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("person_paid_back_button"),
                    ) { Text(stringResource(R.string.action_paid_back)) }
                    Button(
                        onClick = { onQuickAction(EntryType.BORROWED, person.name, phoneStr, "") },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ledgerColors.surfaceMuted,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) { Text(stringResource(R.string.action_took_more)) }
                }
                else -> {
                    Button(
                        onClick = { onQuickAction(EntryType.LENT, person.name, phoneStr, "") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) { Text(stringResource(R.string.action_gave_udhaar)) }
                    Button(
                        onClick = { onQuickAction(EntryType.BORROWED, person.name, phoneStr, "") },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ledgerColors.surfaceMuted,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) { Text(stringResource(R.string.action_took_udhaar)) }
                }
            }
        }

        if (history.isNotEmpty()) {
            SectionHeader(title = stringResource(R.string.udhaar_history))

            LedgerCard {
                Column {
                    history.forEachIndexed { idx, entry ->
                        EntryRowItem(
                            entry = entry,
                            accountNameResolver = accountName,
                            showDivider = idx > 0,
                            onClick = { onEntryClick(entry) },
                        )
                    }
                }
            }
        }
    }

    if (showPersonReceipt) {
        val summaryReceipt = remember(person, data.currency) {
            ReceiptShareHelper.forPersonSummary(person = person, currency = data.currency)
        }
        ReceiptShareDialog(
            primaryReceipt = summaryReceipt,
            onDismiss = { showPersonReceipt = false },
            onNotify = { },
            onRequestPhoneEdit = {
                showPersonReceipt = false
                onEditPerson(person)
            },
        )
    }
}

@Composable
fun PersonFormSheetContent(
    contactId: String?,
    initialName: String,
    initialPhone: String,
    initialAddress: String,
    initialRole: ContactRole,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        contactId: String?,
        name: String,
        phone: String,
        address: String,
        role: ContactRole,
        onValidationError: (String) -> Unit,
    ) -> Unit,
) {
    val ledgerColors = MaterialTheme.ledgerColors
    var name by remember(contactId, initialName) { mutableStateOf(initialName) }
    var phone by remember(contactId, initialPhone) { mutableStateOf(initialPhone) }
    var address by remember(contactId, initialAddress) { mutableStateOf(initialAddress) }
    var role by remember(contactId, initialRole) { mutableStateOf(initialRole) }
    var errorText by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SheetHeader(
            title = stringResource(
                if (contactId == null && initialName.isBlank()) R.string.sheet_add_person else R.string.sheet_edit_person
            ),
            hint = stringResource(R.string.sheet_person_hint),
            onClose = onDismiss,
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.field_person_role),
                style = MaterialTheme.typography.labelMedium,
                color = ledgerColors.textMuted,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ContactRole.entries.forEach { option ->
                    FilterChip(
                        selected = role == option,
                        onClick = { role = option },
                        label = { Text(option.label) },
                        shape = RoundedCornerShape(999.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.testTag("contact_role_chip_${option.wireName}"),
                    )
                }
            }
        }

        OutlinedTextField(
            value = name,
            onValueChange = {
                if (it.length <= LedgerConstants.MAX_PERSON_LEN) {
                    name = it
                    errorText = null
                }
            },
            label = { Text("Person name") },
            placeholder = { Text("e.g. Rahul Sharma") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("contact_name_input"),
        )

        OutlinedTextField(
            value = phone,
            onValueChange = {
                if (it.length <= LedgerConstants.MAX_PHONE_LEN) {
                    phone = it
                    errorText = null
                }
            },
            label = { Text(stringResource(R.string.field_phone_optional)) },
            placeholder = { Text("e.g. +91 98765 43210") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Phone,
                    contentDescription = null,
                    tint = ledgerColors.textMuted,
                )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("contact_phone_input"),
        )

        OutlinedTextField(
            value = address,
            onValueChange = {
                if (it.length <= LedgerConstants.MAX_ADDRESS_LEN) {
                    address = it
                    errorText = null
                }
            },
            label = { Text(stringResource(R.string.field_address_optional)) },
            placeholder = { Text("e.g. Main Market, Near Station") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = ledgerColors.textMuted,
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("contact_address_input"),
        )

        errorText?.let { err ->
            Text(
                text = err,
                color = ledgerColors.moneyOut,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            )
        }

        Button(
            onClick = {
                onSave(contactId, name, phone, address, role) { msg -> errorText = msg }
            },
            enabled = !isSaving,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("save_contact_button"),
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp),
                )
            } else {
                Text(stringResource(R.string.action_save_person))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsSheetContent(
    currentCurrency: String,
    userEmail: String?,
    onSelectCurrency: (String) -> Unit,
    onExportPdf: () -> Unit,
    onSignOut: () -> Unit,
    onNotify: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val ledgerColors = MaterialTheme.ledgerColors
    var showPrivacySupport by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SheetHeader(
            title = stringResource(R.string.sheet_settings),
            hint = null,
            onClose = onDismiss,
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.settings_currency),
                style = MaterialTheme.typography.labelMedium,
                color = ledgerColors.textMuted,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LedgerConstants.CURRENCIES.forEach { cur ->
                    val selected = cur == currentCurrency
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCurrency(cur) },
                        label = {
                            Text(
                                text = cur,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        },
                        shape = RoundedCornerShape(999.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.testTag("currency_chip_$cur"),
                    )
                }
            }
        }

        LedgerCard {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (!userEmail.isNullOrBlank()) {
                    Text(
                        text = userEmail,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = stringResource(R.string.settings_sync_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ledgerColors.textMuted,
                )
            }
        }

        Button(
            onClick = onExportPdf,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("settings_export_pdf_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.PictureAsPdf,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.action_export_pdf_report))
        }

        OutlinedButton(
            onClick = { showPrivacySupport = true },
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("settings_privacy_support_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.PrivacyTip,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.action_privacy_support))
        }

        OutlinedButton(
            onClick = onSignOut,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, ledgerColors.line),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("sign_out_button"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Logout,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.action_sign_out))
        }
    }

    if (showPrivacySupport) {
        PrivacySupportDialog(
            onDismiss = { showPrivacySupport = false },
            onNotify = onNotify,
        )
    }
}
