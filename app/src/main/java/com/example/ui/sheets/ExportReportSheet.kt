package com.example.ui.sheets

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.LedgerFilter
import com.example.data.LedgerMath
import com.example.pdf.PdfReportGenerator
import com.example.pdf.ReportConfig
import com.example.pdf.ReportScope
import com.example.ui.components.LedgerCard
import com.example.ui.components.StatTripleRow
import com.example.ui.theme.ledgerColors
import com.example.viewmodel.LedgerData
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExportReportSheetContent(
    data: LedgerData,
    initialMonth: String,
    userEmail: String?,
    onNotify: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ledgerColors = MaterialTheme.ledgerColors

    var reportScope by remember { mutableStateOf(ReportScope.FULL) }
    var reportMonth by remember(initialMonth) { mutableStateOf(initialMonth) }
    var fromDate by remember { mutableStateOf("${initialMonth}-01") }
    var toDate by remember { mutableStateOf(LedgerMath.todayIso()) }
    var filter by remember { mutableStateOf(LedgerFilter.ALL) }
    var includeAccounts by remember { mutableStateOf(true) }
    var includeUdhaar by remember { mutableStateOf(true) }
    var includeCategories by remember { mutableStateOf(true) }
    var isExporting by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    var showFromPicker by remember { mutableStateOf(false) }
    var showToPicker by remember { mutableStateOf(false) }

    val config = remember(
        reportScope, reportMonth, fromDate, toDate, filter,
        includeAccounts, includeUdhaar, includeCategories, userEmail,
    ) {
        val safeFrom = if (fromDate <= toDate) fromDate else toDate
        val safeTo = if (fromDate <= toDate) toDate else fromDate
        ReportConfig(
            scope = reportScope,
            selectedMonth = reportMonth,
            fromDate = safeFrom,
            toDate = safeTo,
            filter = filter,
            includeAccounts = includeAccounts,
            includeUdhaar = includeUdhaar,
            includeCategories = includeCategories,
            userEmail = userEmail,
        )
    }

    val preview = remember(data, config) {
        PdfReportGenerator.computePreview(data, config)
    }

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isExporting = true
        errorText = null
        scope.launch {
            try {
                val stream = context.contentResolver.openOutputStream(uri)
                    ?: error("Could not open selected location.")
                stream.use { out ->
                    PdfReportGenerator.writeToStream(data, config, out)
                }
                isExporting = false
                onNotify("PDF report saved")
                onDismiss()
            } catch (e: Exception) {
                isExporting = false
                errorText = e.localizedMessage ?: "Failed to save PDF report."
            }
        }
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
            title = stringResource(R.string.sheet_export_pdf),
            hint = stringResource(R.string.sheet_export_pdf_hint),
            onClose = onDismiss,
        )

        // Scope selector: Full / Month / Custom dates
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ReportScope.entries.forEach { item ->
                val selected = item == reportScope
                val label = when (item) {
                    ReportScope.FULL -> stringResource(R.string.report_scope_full)
                    ReportScope.MONTH -> stringResource(R.string.report_scope_month)
                    ReportScope.CUSTOM -> stringResource(R.string.report_scope_custom)
                }
                FilterChip(
                    selected = selected,
                    onClick = {
                        reportScope = item
                        errorText = null
                    },
                    label = {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        )
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.testTag("report_scope_${item.name.lowercase()}"),
                )
            }
        }

        // Month picker when Month scope is chosen
        if (reportScope == ReportScope.MONTH) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ledgerColors.line),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = { reportMonth = LedgerMath.shiftYearMonth(reportMonth, -1) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.entries_prev_month),
                        )
                    }
                    Text(
                        text = LedgerMath.formatMonthLabel(reportMonth),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    IconButton(onClick = { reportMonth = LedgerMath.shiftYearMonth(reportMonth, 1) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.entries_next_month),
                        )
                    }
                }
            }
        }

        // Custom From / To Date pickers
        if (reportScope == ReportScope.CUSTOM) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DatePickerTile(
                    label = stringResource(R.string.report_from_date),
                    isoDate = fromDate,
                    onClick = { showFromPicker = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("report_from_date_button"),
                )
                DatePickerTile(
                    label = stringResource(R.string.report_to_date),
                    isoDate = toDate,
                    onClick = { showToPicker = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("report_to_date_button"),
                )
            }
            if (fromDate > toDate) {
                Text(
                    text = "Dates swapped automatically in report (${toDate} to ${fromDate}).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ledgerColors.textMuted,
                )
            }
        }

        // Entry type filter
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Entries to include",
                style = MaterialTheme.typography.labelMedium,
                color = ledgerColors.textMuted,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                LedgerFilter.entries.forEach { f ->
                    FilterChip(
                        selected = f == filter,
                        onClick = { filter = f },
                        label = {
                            Text(
                                text = f.label,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                            )
                        },
                        shape = RoundedCornerShape(999.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        modifier = Modifier.testTag("report_filter_${f.wireName}"),
                    )
                }
            }
        }

        // Optional report sections
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.report_include_sections),
                style = MaterialTheme.typography.labelMedium,
                color = ledgerColors.textMuted,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilterChip(
                    selected = includeAccounts,
                    onClick = { includeAccounts = !includeAccounts },
                    label = { Text(stringResource(R.string.report_include_accounts)) },
                    shape = RoundedCornerShape(999.dp),
                )
                FilterChip(
                    selected = includeUdhaar,
                    onClick = { includeUdhaar = !includeUdhaar },
                    label = { Text(stringResource(R.string.report_include_udhaar)) },
                    shape = RoundedCornerShape(999.dp),
                )
                FilterChip(
                    selected = includeCategories,
                    onClick = { includeCategories = !includeCategories },
                    label = { Text(stringResource(R.string.report_include_categories)) },
                    shape = RoundedCornerShape(999.dp),
                )
            }
        }

        // Live preview card
        LedgerCard {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val countLabel = if (preview.entries.size == 1) "1 entry matched" else "${preview.entries.size} entries matched"
                Text(
                    text = countLabel.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = ledgerColors.textMuted,
                )
                StatTripleRow(
                    income = preview.income,
                    spent = preview.expense,
                    left = preview.net,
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

        // Actions: Save PDF & Share PDF
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = {
                    errorText = null
                    saveLauncher.launch(PdfReportGenerator.suggestedFileName(config))
                },
                enabled = !isExporting,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("save_pdf_button"),
            ) {
                if (isExporting) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_save_pdf))
                }
            }

            OutlinedButton(
                onClick = {
                    isExporting = true
                    errorText = null
                    scope.launch {
                        try {
                            val pdfFile = PdfReportGenerator.writeToCacheFile(context, data, config)
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                pdfFile,
                            )
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/pdf"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_SUBJECT, "Hisaab Kitaab Report")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            isExporting = false
                            context.startActivity(Intent.createChooser(shareIntent, "Share PDF Report"))
                        } catch (e: Exception) {
                            isExporting = false
                            errorText = e.localizedMessage ?: "Failed to share PDF report."
                        }
                    }
                },
                enabled = !isExporting,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("share_pdf_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_share_pdf))
            }
        }
    }

    if (showFromPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = LedgerMath.isoToUtcMillis(fromDate))
        DatePickerDialog(
            onDismissRequest = { showFromPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            fromDate = LedgerMath.millisToIso(millis)
                        }
                        showFromPicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showFromPicker = false }) { Text("Cancel") }
            },
        ) { DatePicker(state = state) }
    }

    if (showToPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = LedgerMath.isoToUtcMillis(toDate))
        DatePickerDialog(
            onDismissRequest = { showToPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            toDate = LedgerMath.millisToIso(millis)
                        }
                        showToPicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showToPicker = false }) { Text("Cancel") }
            },
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun DatePickerTile(
    label: String,
    isoDate: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ledgerColors = MaterialTheme.ledgerColors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ledgerColors.line),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = ledgerColors.textMuted,
                )
                Text(
                    text = LedgerMath.formatDayLabel(isoDate),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Icon(
                imageVector = Icons.Rounded.CalendarToday,
                contentDescription = label,
                tint = ledgerColors.textMuted,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
