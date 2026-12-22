package com.example.ui.components

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.LedgerConstants
import com.example.data.LedgerMath
import com.example.data.PersonSummary
import com.example.reminder.PaymentReminderHelper
import com.example.ui.theme.MonoAmountStyle
import com.example.ui.theme.WhatsAppBrandGreen
import com.example.ui.theme.ledgerColors
import java.util.Calendar
import java.util.Locale

@Composable
fun PaymentReminderDialog(
    person: PersonSummary,
    currency: String,
    isSaving: Boolean,
    onSaveReminder: (
        dateIso: String?,
        timeHm: String?,
        note: String?,
        onDone: (success: Boolean, errorMsg: String?) -> Unit,
    ) -> Unit,
    onDismiss: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    val ledgerColors = MaterialTheme.ledgerColors

    var selectedDate by remember(person.key, person.reminderDate) {
        mutableStateOf(
            person.reminderDate?.takeIf { it.isNotBlank() } ?: PaymentReminderHelper.addDaysToToday(1)
        )
    }
    var selectedTime by remember(person.key, person.reminderTime) {
        mutableStateOf(person.reminderTime?.takeIf { it.isNotBlank() } ?: "10:00")
    }
    var noteText by remember(person.key, person.reminderNote) {
        mutableStateOf(person.reminderNote.orEmpty())
    }
    var errorText by remember { mutableStateOf<String?>(null) }
    var hasNotifPerm by remember { mutableStateOf(PaymentReminderHelper.hasNotificationPermission(context)) }

    val performSaveAndSchedule: () -> Unit = {
        errorText = null
        onSaveReminder(
            selectedDate,
            selectedTime,
            noteText.trim().ifBlank { null },
        ) { success, err ->
            if (success) {
                val scheduled = PaymentReminderHelper.schedule(
                    context = context,
                    personKey = person.key,
                    personName = person.name,
                    pendingAmount = person.balance.coerceAtLeast(0.0),
                    currency = currency,
                    dateIso = selectedDate,
                    timeHm = selectedTime,
                    note = noteText.trim().ifBlank { null },
                )
                if (!scheduled && PaymentReminderHelper.computeTriggerMillis(selectedDate, selectedTime)?.let { it <= System.currentTimeMillis() } == true) {
                    onNotify("Reminder saved — pick a future time for a phone alert")
                } else if (!PaymentReminderHelper.hasNotificationPermission(context)) {
                    onNotify("Reminder saved — enable notifications in Settings for alerts")
                }
                onDismiss()
            } else {
                errorText = err ?: "Could not save reminder."
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotifPerm = granted
        performSaveAndSchedule()
    }

    val quickDates = remember {
        listOf(
            "Today" to PaymentReminderHelper.addDaysToToday(0),
            "Tomorrow" to PaymentReminderHelper.addDaysToToday(1),
            "+3 days" to PaymentReminderHelper.addDaysToToday(3),
            "+1 week" to PaymentReminderHelper.addDaysToToday(7),
            "+1 month" to PaymentReminderHelper.addDaysToToday(30),
        )
    }

    val quickTimes = remember {
        listOf(
            "9:00 AM" to "09:00",
            "10:00 AM" to "10:00",
            "2:00 PM" to "14:00",
            "6:00 PM" to "18:00",
        )
    }

    val openDatePicker = {
        val parts = selectedDate.split("-")
        val initYear = parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
        val initMonth = (parts.getOrNull(1)?.toIntOrNull() ?: (Calendar.getInstance().get(Calendar.MONTH) + 1)) - 1
        val initDay = parts.getOrNull(2)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                selectedDate = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
                errorText = null
            },
            initYear,
            initMonth,
            initDay,
        ).apply {
            datePicker.minDate = System.currentTimeMillis() - 1000L
        }.show()
    }

    val openTimePicker = {
        val (h, m) = PaymentReminderHelper.parseHourMinute(selectedTime)
        TimePickerDialog(
            context,
            { _, hourOfDay, minute ->
                selectedTime = PaymentReminderHelper.formatTime24(hourOfDay, minute)
                errorText = null
            },
            h,
            m,
            false,
        ).show()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ledgerColors.line),
            tonalElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.reminder_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (person.balance > 0.0001) {
                                "${person.name} · Collect ${LedgerMath.formatMoney(person.balance, currency)}"
                            } else {
                                person.name
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                            color = ledgerColors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("reminder_dialog_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = ledgerColors.textMuted,
                        )
                    }
                }

                // Current reminder status pill
                if (person.hasReminder() && person.reminderDate != null) {
                    val overdue = PaymentReminderHelper.isOverdue(person.reminderDate)
                    val dueToday = PaymentReminderHelper.isDueToday(person.reminderDate)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = when {
                            overdue -> ledgerColors.moneyOut.copy(alpha = 0.12f)
                            dueToday -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.secondaryContainer
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Currently set: ${PaymentReminderHelper.formatFullLabel(person.reminderDate, person.reminderTime)}" +
                                (person.reminderNote?.let { " · $it" } ?: ""),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = when {
                                overdue -> ledgerColors.moneyOut
                                dueToday -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }

                HorizontalDivider(color = ledgerColors.line, thickness = 1.dp)

                // Due date selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.reminder_date_label),
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        quickDates.forEach { (label, iso) ->
                            val selected = selectedDate == iso
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedDate = iso
                                    errorText = null
                                },
                                label = { Text(label) },
                                shape = RoundedCornerShape(999.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier.testTag("reminder_date_chip_${label.lowercase().replace(" ", "_")}"),
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = openDatePicker,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ledgerColors.line),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("reminder_pick_date_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = LedgerMath.formatDayLabel(selectedDate),
                            style = MonoAmountStyle.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                        )
                    }
                }

                // Reminder time selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.reminder_time_label),
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        quickTimes.forEach { (label, hm) ->
                            val selected = selectedTime == hm
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedTime = hm
                                    errorText = null
                                },
                                label = { Text(label) },
                                shape = RoundedCornerShape(999.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier.testTag("reminder_time_chip_$hm"),
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = openTimePicker,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ledgerColors.line),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("reminder_pick_time_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = PaymentReminderHelper.formatTime12(selectedTime),
                            style = MonoAmountStyle.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                        )
                    }
                }

                // Optional note
                OutlinedTextField(
                    value = noteText,
                    onValueChange = {
                        if (it.length <= LedgerConstants.MAX_REMINDER_NOTE_LEN) {
                            noteText = it
                            errorText = null
                        }
                    },
                    label = { Text(stringResource(R.string.reminder_note_label)) },
                    placeholder = { Text("e.g. Call regarding shop balance") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reminder_note_input"),
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPerm) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.reminder_permission_note),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }

                errorText?.let { err ->
                    Text(
                        text = err,
                        color = ledgerColors.moneyOut,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                }

                // Primary Save Button
                Button(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPerm) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            performSaveAndSchedule()
                        }
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_reminder_button"),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.reminder_save))
                    }
                }

                // Instant WhatsApp / SMS reminder section
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.reminder_quick_send_label),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                        color = ledgerColors.textMuted,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val message = remember(person.name, person.balance, currency, selectedDate, noteText) {
                            PaymentReminderHelper.buildCollectionMessage(
                                personName = person.name,
                                balance = person.balance,
                                currency = currency,
                                reminderDate = selectedDate,
                                note = noteText,
                            )
                        }
                        Button(
                            onClick = {
                                PaymentReminderHelper.sendWhatsAppReminder(
                                    context = context,
                                    phone = person.phone,
                                    message = message,
                                    currency = currency,
                                    onNotice = onNotify,
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = WhatsAppBrandGreen,
                                contentColor = Color.White,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("reminder_send_whatsapp_button"),
                        ) {
                            WhatsAppLogoGlyph(modifier = Modifier.size(18.dp), tint = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.reminder_send_whatsapp))
                        }
                        OutlinedButton(
                            onClick = {
                                PaymentReminderHelper.sendSmsReminder(
                                    context = context,
                                    phone = person.phone,
                                    message = message,
                                    onError = { msg -> errorText = msg },
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ledgerColors.line),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("reminder_send_sms_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sms,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.reminder_send_sms))
                        }
                    }
                }

                // Clear existing reminder
                if (person.hasReminder()) {
                    OutlinedButton(
                        onClick = {
                            onSaveReminder(null, null, null) { success, err ->
                                if (success) {
                                    PaymentReminderHelper.cancel(context, person.key)
                                    onDismiss()
                                } else {
                                    errorText = err ?: "Could not clear reminder."
                                }
                            }
                        },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ledgerColors.moneyOut),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ledgerColors.moneyOut),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("clear_reminder_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.reminder_clear))
                    }
                }
            }
        }
    }
}
