package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.EntryType
import com.example.data.LedgerConstants
import com.example.data.LedgerMath
import com.example.ui.theme.MonoAmountStyle
import com.example.ui.theme.ledgerColors
import com.example.viewmodel.LedgerData

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NewEntrySheetContent(
    data: LedgerData,
    initialType: EntryType,
    initialPerson: String,
    initialPhone: String,
    initialAmount: String,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onAddAccount: (() -> Unit)? = null,
    onSave: (
        type: EntryType,
        amountRaw: String,
        accountId: String,
        toAccountId: String?,
        person: String,
        personPhone: String,
        category: String?,
        date: String,
        note: String,
        onValidationError: (String) -> Unit,
    ) -> Unit,
) {
    var selectedType by remember(initialType) { mutableStateOf(initialType) }
    var amount by remember(initialAmount) { mutableStateOf(initialAmount) }
    var person by remember(initialPerson) { mutableStateOf(initialPerson) }
    var personPhone by remember(initialPhone) { mutableStateOf(initialPhone) }
    var selectedAccountId by remember(data.accounts, data.primaryAccountId) {
        mutableStateOf(data.primaryAccountId ?: data.accounts.firstOrNull()?.id.orEmpty())
    }
    var selectedToAccountId by remember(data.accounts, data.primaryAccountId) {
        val primary = data.primaryAccountId ?: data.accounts.firstOrNull()?.id.orEmpty()
        mutableStateOf(data.accounts.firstOrNull { it.id != primary }?.id ?: primary)
    }
    var selectedExpenseCat by remember { mutableStateOf(LedgerConstants.EXPENSE_CATEGORIES.first()) }
    var selectedIncomeCat by remember { mutableStateOf(LedgerConstants.INCOME_CATEGORIES.first()) }
    var dateIso by remember { mutableStateOf(LedgerMath.todayIso()) }
    var note by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    var showAccountMenu by remember { mutableStateOf(false) }
    var showToAccountMenu by remember { mutableStateOf(false) }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val ledgerColors = MaterialTheme.ledgerColors
    val existingPeople = remember(data.people) { data.people.take(6) }
    val selectedAccount = data.accounts.firstOrNull { it.id == selectedAccountId }
    val selectedToAccount = data.accounts.firstOrNull { it.id == selectedToAccountId }

    val categories = if (selectedType.categoryGroup == "income") {
        LedgerConstants.INCOME_CATEGORIES
    } else {
        LedgerConstants.EXPENSE_CATEGORIES
    }
    val activeCategory = if (selectedType.categoryGroup == "income") selectedIncomeCat else selectedExpenseCat

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SheetHeader(
            title = stringResource(R.string.sheet_new_entry),
            hint = null,
            onClose = onDismiss,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            EntryType.entries.forEach { type ->
                val selected = type == selectedType
                FilterChip(
                    selected = selected,
                    onClick = {
                        selectedType = type
                        errorText = null
                    },
                    label = {
                        Text(
                            text = type.label,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        )
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.testTag("entry_type_chip_${type.wireName}"),
                )
            }
        }

        OutlinedTextField(
            value = amount,
            onValueChange = {
                amount = it
                errorText = null
            },
            label = { Text("Amount (${data.currency})") },
            placeholder = { Text("0") },
            textStyle = MonoAmountStyle.copy(
                fontSize = 26.sp,
                color = MaterialTheme.colorScheme.onSurface,
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("entry_amount_input"),
        )

        if (selectedType.needsPerson) {
            OutlinedTextField(
                value = person,
                onValueChange = {
                    if (it.length <= LedgerConstants.MAX_PERSON_LEN) {
                        person = it
                        errorText = null
                    }
                },
                label = { Text(selectedType.personPrompt) },
                placeholder = { Text("Name") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("entry_person_input"),
            )
            OutlinedTextField(
                value = personPhone,
                onValueChange = {
                    if (it.length <= LedgerConstants.MAX_PHONE_LEN) {
                        personPhone = it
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
                    .testTag("entry_person_phone_input"),
            )
            if (existingPeople.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    existingPeople.forEach { summary ->
                        SuggestionChip(
                            onClick = {
                                person = summary.name
                                personPhone = summary.phone.orEmpty()
                                errorText = null
                            },
                            label = { Text(summary.name) },
                        )
                    }
                }
            }
        }

        ExposedDropdownMenuBox(
            expanded = showAccountMenu,
            onExpandedChange = { showAccountMenu = !showAccountMenu },
        ) {
            OutlinedTextField(
                value = selectedAccount?.let {
                    "${it.name} \u00B7 ${LedgerMath.formatMoney(data.balances[it.id] ?: 0.0, data.currency)}"
                }.orEmpty(),
                onValueChange = {},
                readOnly = true,
                label = { Text(selectedType.accountLabel) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = showAccountMenu) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .testTag("entry_account_dropdown"),
            )
            ExposedDropdownMenu(
                expanded = showAccountMenu,
                onDismissRequest = { showAccountMenu = false },
            ) {
                data.accounts.forEach { account ->
                    val defaultTag = if (account.id == data.primaryAccountId) " (Default)" else ""
                    DropdownMenuItem(
                        text = {
                            Text("${account.name}$defaultTag \u00B7 ${LedgerMath.formatMoney(data.balances[account.id] ?: 0.0, data.currency)}")
                        },
                        onClick = {
                            selectedAccountId = account.id
                            showAccountMenu = false
                            errorText = null
                        },
                    )
                }
                if (onAddAccount != null) {
                    HorizontalDivider(color = ledgerColors.line, thickness = 1.dp)
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.action_new_account_short),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = {
                            showAccountMenu = false
                            onAddAccount()
                        },
                    )
                }
            }
        }

        if (selectedType.needsToAccount) {
            ExposedDropdownMenuBox(
                expanded = showToAccountMenu,
                onExpandedChange = { showToAccountMenu = !showToAccountMenu },
            ) {
                OutlinedTextField(
                    value = selectedToAccount?.let {
                        "${it.name} \u00B7 ${LedgerMath.formatMoney(data.balances[it.id] ?: 0.0, data.currency)}"
                    }.orEmpty(),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("To account") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = showToAccountMenu) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                        .testTag("entry_to_account_dropdown"),
                )
                ExposedDropdownMenu(
                    expanded = showToAccountMenu,
                    onDismissRequest = { showToAccountMenu = false },
                ) {
                    data.accounts.forEach { account ->
                        DropdownMenuItem(
                            text = {
                                Text("${account.name} \u00B7 ${LedgerMath.formatMoney(data.balances[account.id] ?: 0.0, data.currency)}")
                            },
                            onClick = {
                                selectedToAccountId = account.id
                                showToAccountMenu = false
                                errorText = null
                            },
                        )
                    }
                }
            }
        }

        if (selectedType.categoryGroup != null) {
            ExposedDropdownMenuBox(
                expanded = showCategoryMenu,
                onExpandedChange = { showCategoryMenu = !showCategoryMenu },
            ) {
                OutlinedTextField(
                    value = activeCategory,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Category") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = showCategoryMenu) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                        .testTag("entry_category_dropdown"),
                )
                ExposedDropdownMenu(
                    expanded = showCategoryMenu,
                    onDismissRequest = { showCategoryMenu = false },
                ) {
                    categories.forEach { cat ->
                        DropdownMenuItem(
                            text = { Text(cat) },
                            onClick = {
                                if (selectedType.categoryGroup == "income") {
                                    selectedIncomeCat = cat
                                } else {
                                    selectedExpenseCat = cat
                                }
                                showCategoryMenu = false
                            },
                        )
                    }
                }
            }
        }

        Surface(
            onClick = { showDatePicker = true },
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("entry_date_button"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = "Date",
                        style = MaterialTheme.typography.labelSmall,
                        color = ledgerColors.textMuted,
                    )
                    Text(
                        text = "${LedgerMath.formatDayLabel(dateIso)} ($dateIso)",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.CalendarToday,
                    contentDescription = "Pick date",
                    tint = ledgerColors.textMuted,
                )
            }
        }

        OutlinedTextField(
            value = note,
            onValueChange = {
                if (it.length <= LedgerConstants.MAX_NOTE_LEN) {
                    note = it
                }
            },
            label = { Text("Note (optional)") },
            placeholder = { Text("e.g. groceries, rent for December") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("entry_note_input"),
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
                onSave(
                    selectedType,
                    amount,
                    selectedAccountId,
                    if (selectedType.needsToAccount) selectedToAccountId else null,
                    person,
                    if (selectedType.needsPerson) personPhone else "",
                    if (selectedType.categoryGroup != null) activeCategory else null,
                    dateIso,
                    note,
                    { msg -> errorText = msg },
                )
            },
            enabled = !isSaving,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("save_entry_button"),
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp),
                )
            } else {
                Text(stringResource(R.string.action_save_entry))
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = LedgerMath.isoToUtcMillis(dateIso),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            dateIso = LedgerMath.millisToIso(millis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
internal fun SheetHeader(
    title: String,
    hint: String?,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!hint.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.ledgerColors.textMuted,
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.ledgerColors.surfaceMuted,
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("sheet_close_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.action_close),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
