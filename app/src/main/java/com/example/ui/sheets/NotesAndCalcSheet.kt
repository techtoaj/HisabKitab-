package com.example.ui.sheets

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.LedgerConstants
import com.example.data.LedgerNote
import com.example.data.QuickCalculator
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LedgerCard
import com.example.ui.theme.MonoAmountStyle
import com.example.ui.theme.ledgerColors
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun NotesAndCalcSheetContent(
    notes: List<LedgerNote>,
    isSaving: Boolean,
    initialTab: Int = 0,
    onSaveNote: (
        noteId: String?,
        title: String,
        body: String,
        pinned: Boolean,
        onComplete: (Boolean, String?) -> Unit,
    ) -> Unit,
    onTogglePin: (LedgerNote) -> Unit,
    onDeleteNote: (String) -> Unit,
    onNotify: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val ledgerColors = MaterialTheme.ledgerColors
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }

    // Calculator state (persists while switching tabs in sheet)
    var expression by remember { mutableStateOf("") }
    val history = remember { mutableStateListOf<QuickCalculator.CalcHistoryItem>() }
    val liveResult = remember(expression) {
        if (expression.isBlank()) null else QuickCalculator.evaluate(expression)?.let { QuickCalculator.formatResult(it) }
    }

    // Rough note editor state
    var editingNoteId by remember { mutableStateOf<String?>(null) }
    var editingPinned by remember { mutableStateOf(false) }
    var noteTitle by remember { mutableStateOf("") }
    var noteBody by remember { mutableStateOf("") }
    var noteError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SheetHeader(
            title = stringResource(R.string.notes_calc_title),
            hint = null,
            onClose = onDismiss,
        )

        // Segmented tab switcher
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = ledgerColors.surfaceMuted,
            border = BorderStroke(1.dp, ledgerColors.line),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val tabs = listOf(
                    Triple(0, stringResource(R.string.tab_calculator), Icons.Rounded.Calculate),
                    Triple(
                        1,
                        if (notes.isEmpty()) stringResource(R.string.tab_rough_notes)
                        else "${stringResource(R.string.tab_rough_notes)} (${notes.size})",
                        Icons.Rounded.EditNote,
                    ),
                )
                tabs.forEach { (idx, label, icon) ->
                    val active = selectedTab == idx
                    Surface(
                        onClick = { selectedTab = idx },
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0f),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("notes_calc_tab_$idx"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (active) MaterialTheme.colorScheme.onPrimary else ledgerColors.textMuted,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 13.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                                ),
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        if (selectedTab == 0) {
            CalculatorTabContent(
                expression = expression,
                liveResult = liveResult,
                history = history,
                onExpressionChange = { expression = it },
                onEvaluate = {
                    val res = QuickCalculator.evaluate(expression)
                    if (res == null) {
                        onNotify("Enter a valid calculation")
                    } else {
                        val formatted = QuickCalculator.formatResult(res)
                        val cleanExpr = expression.trim()
                        history.add(0, QuickCalculator.CalcHistoryItem(cleanExpr, formatted))
                        if (history.size > 15) history.removeAt(history.lastIndex)
                        expression = formatted.replace(",", "")
                    }
                },
                onCopy = {
                    val value = liveResult ?: expression.trim()
                    if (value.isNotBlank()) {
                        copyText(context, "Calculation", value)
                        onNotify("Copied $value")
                    }
                },
                onSaveToNote = {
                    val snippet = when {
                        history.isNotEmpty() && expression.isBlank() -> {
                            history.take(10).reversed().joinToString("\n") { "${it.expression} = ${it.result}" }
                        }
                        expression.isNotBlank() && liveResult != null -> {
                            if (expression.any { it in "+-×÷*/%" }) "$expression = $liveResult" else liveResult
                        }
                        history.isNotEmpty() -> {
                            history.take(5).reversed().joinToString("\n") { "${it.expression} = ${it.result}" }
                        }
                        else -> ""
                    }
                    if (snippet.isBlank()) {
                        onNotify("Calculate something first")
                    } else {
                        noteBody = if (noteBody.isBlank()) snippet else "$noteBody\n$snippet"
                        selectedTab = 1
                        onNotify("Added to rough note — tap Save note")
                    }
                },
                onClearHistory = { history.clear() },
            )
        } else {
            RoughNotesTabContent(
                notes = notes,
                isSaving = isSaving,
                isEditing = editingNoteId != null,
                title = noteTitle,
                body = noteBody,
                errorText = noteError,
                onTitleChange = {
                    if (it.length <= LedgerConstants.MAX_NOTE_TITLE_LEN) {
                        noteTitle = it
                        noteError = null
                    }
                },
                onBodyChange = {
                    if (it.length <= LedgerConstants.MAX_SCRATCH_NOTE_LEN) {
                        noteBody = it
                        noteError = null
                    }
                },
                onCalcLastLine = {
                    val result = QuickCalculator.calculateLastLine(noteBody)
                    if (result == null) {
                        onNotify("Write math on the last line (e.g. 250+180+90)")
                    } else {
                        val (expr, ans) = result
                        val updatedLines = noteBody.trimEnd().lines().toMutableList()
                        val lastIdx = updatedLines.indexOfLast { it.isNotBlank() }
                        if (lastIdx >= 0) {
                            updatedLines[lastIdx] = "$expr = $ans"
                            noteBody = updatedLines.joinToString("\n")
                        }
                    }
                },
                onSave = {
                    onSaveNote(editingNoteId, noteTitle, noteBody, editingPinned) { ok, err ->
                        if (ok) {
                            editingNoteId = null
                            editingPinned = false
                            noteTitle = ""
                            noteBody = ""
                            noteError = null
                        } else {
                            noteError = err
                        }
                    }
                },
                onCancelEdit = {
                    editingNoteId = null
                    editingPinned = false
                    noteTitle = ""
                    noteBody = ""
                    noteError = null
                },
                onEditNote = { note ->
                    editingNoteId = note.id
                    editingPinned = note.pinned
                    noteTitle = note.title.orEmpty()
                    noteBody = note.body
                    noteError = null
                },
                onTogglePin = onTogglePin,
                onCopyNote = { note ->
                    val text = buildString {
                        note.title?.takeIf { it.isNotBlank() }?.let { appendLine(it) }
                        append(note.body)
                    }
                    copyText(context, note.title ?: "Note", text)
                    onNotify("Note copied")
                },
                onShareNote = { note ->
                    val text = buildString {
                        note.title?.takeIf { it.isNotBlank() }?.let { appendLine(it) }
                        append(note.body)
                    }
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    try {
                        context.startActivity(Intent.createChooser(shareIntent, "Share note"))
                    } catch (_: Exception) {
                    }
                },
                onDeleteNote = { noteId ->
                    if (editingNoteId == noteId) {
                        editingNoteId = null
                        editingPinned = false
                        noteTitle = ""
                        noteBody = ""
                    }
                    onDeleteNote(noteId)
                },
            )
        }
    }
}

@Composable
private fun CalculatorTabContent(
    expression: String,
    liveResult: String?,
    history: List<QuickCalculator.CalcHistoryItem>,
    onExpressionChange: (String) -> Unit,
    onEvaluate: () -> Unit,
    onCopy: () -> Unit,
    onSaveToNote: () -> Unit,
    onClearHistory: () -> Unit,
) {
    val ledgerColors = MaterialTheme.ledgerColors

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Tape history strip (recent rough calculations)
        if (history.isNotEmpty()) {
            LedgerCard {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "RECENT CALCULATIONS",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = ledgerColors.textMuted,
                        )
                        Text(
                            text = stringResource(R.string.calc_clear_tape),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = ledgerColors.moneyOut,
                            modifier = Modifier
                                .clickable(onClick = onClearHistory)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        history.take(6).forEach { item ->
                            Surface(
                                onClick = {
                                    val numeric = item.result.replace(",", "")
                                    onExpressionChange(
                                        if (expression.isBlank()) numeric else "$expression$numeric"
                                    )
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = ledgerColors.surfaceMuted,
                                border = BorderStroke(1.dp, ledgerColors.line),
                            ) {
                                Text(
                                    text = "${item.expression} = ${item.result}",
                                    style = MonoAmountStyle.copy(
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Display box
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = ledgerColors.surfaceMuted,
            border = BorderStroke(1.dp, ledgerColors.line),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = expression.ifBlank { "0" },
                    style = MonoAmountStyle.copy(
                        fontSize = 26.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calc_expression_display"),
                )
                Text(
                    text = if (liveResult != null && expression.any { it in "+-×÷*/%" }) {
                        "= $liveResult"
                    } else {
                        " "
                    },
                    style = MonoAmountStyle.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    ),
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calc_result_display"),
                )
            }
        }

        // Action row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onCopy,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ledgerColors.line),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("calc_copy_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.calc_copy_result))
            }
            Button(
                onClick = onSaveToNote,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
                modifier = Modifier
                    .weight(1.3f)
                    .height(48.dp)
                    .testTag("calc_save_to_note_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.EditNote,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.calc_save_to_notes))
            }
        }

        // Keypad (4 x 5)
        val appendToken: (String) -> Unit = { token ->
            val ops = setOf("+", "−", "×", "÷")
            val next = if (token in ops && expression.isNotEmpty() && expression.last().toString() in ops) {
                expression.dropLast(1) + token
            } else {
                expression + token
            }
            onExpressionChange(next)
        }
        val toggleParen: () -> Unit = {
            val openCount = expression.count { it == '(' }
            val closeCount = expression.count { it == ')' }
            val last = expression.lastOrNull()
            if (openCount > closeCount && last != null && (last.isDigit() || last == ')' || last == '%')) {
                onExpressionChange("$expression)")
            } else {
                onExpressionChange("$expression(")
            }
        }

        val rows = listOf(
            listOf("AC", "()", "%", "÷"),
            listOf("7", "8", "9", "×"),
            listOf("4", "5", "6", "−"),
            listOf("1", "2", "3", "+"),
            listOf("0", ".", "DEL", "="),
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { rowKeys ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowKeys.forEach { key ->
                        val isEquals = key == "="
                        val isClear = key == "AC"
                        val isOp = key in listOf("÷", "×", "−", "+", "%", "()")
                        val bg = when {
                            isEquals -> MaterialTheme.colorScheme.primary
                            isClear -> ledgerColors.moneyOut.copy(alpha = 0.14f)
                            isOp -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.surface
                        }
                        val fg = when {
                            isEquals -> MaterialTheme.colorScheme.onPrimary
                            isClear -> ledgerColors.moneyOut
                            isOp -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        Surface(
                            onClick = {
                                when (key) {
                                    "AC" -> onExpressionChange("")
                                    "DEL" -> if (expression.isNotEmpty()) onExpressionChange(expression.dropLast(1))
                                    "()" -> toggleParen()
                                    "=" -> onEvaluate()
                                    else -> appendToken(key)
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = bg,
                            border = if (isEquals || isClear) null else BorderStroke(1.dp, ledgerColors.line),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("calc_key_$key"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (key == "DEL") {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                        contentDescription = "Backspace",
                                        tint = fg,
                                        modifier = Modifier.size(20.dp),
                                    )
                                } else {
                                    Text(
                                        text = key,
                                        style = MonoAmountStyle.copy(
                                            fontSize = if (isOp || isEquals) 20.sp else 19.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = fg,
                                        ),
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
private fun RoughNotesTabContent(
    notes: List<LedgerNote>,
    isSaving: Boolean,
    isEditing: Boolean,
    title: String,
    body: String,
    errorText: String?,
    onTitleChange: (String) -> Unit,
    onBodyChange: (String) -> Unit,
    onCalcLastLine: () -> Unit,
    onSave: () -> Unit,
    onCancelEdit: () -> Unit,
    onEditNote: (LedgerNote) -> Unit,
    onTogglePin: (LedgerNote) -> Unit,
    onCopyNote: (LedgerNote) -> Unit,
    onShareNote: (LedgerNote) -> Unit,
    onDeleteNote: (String) -> Unit,
) {
    val ledgerColors = MaterialTheme.ledgerColors
    var armedDeleteId by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Editor card
        LedgerCard {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = onTitleChange,
                    label = { Text(stringResource(R.string.note_title_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rough_note_title_input"),
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = onBodyChange,
                    label = { Text(stringResource(R.string.note_body_hint)) },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 104.dp)
                        .testTag("rough_note_body_input"),
                )
                errorText?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = ledgerColors.moneyOut,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onCalcLastLine,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("rough_note_calc_line_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Calculate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.note_calc_last_line), maxLines = 1)
                    }
                    Button(
                        onClick = onSave,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("rough_note_save_button"),
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Save,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                stringResource(if (isEditing) R.string.note_update else R.string.note_save),
                                maxLines = 1,
                            )
                        }
                    }
                }
                if (isEditing) {
                    OutlinedButton(
                        onClick = onCancelEdit,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) {
                        Text("Cancel editing")
                    }
                }
            }
        }

        if (notes.isEmpty()) {
            EmptyStateCard(
                title = stringResource(R.string.notes_empty_title),
                body = stringResource(R.string.notes_empty_body),
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                notes.forEach { note ->
                    val timeLabel = remember(note.updatedAt, note.createdAt) {
                        val millis = note.updatedAt ?: note.createdAt
                        if (millis != null && millis > 0L) {
                            SimpleDateFormat("d MMM · h:mm a", Locale.US).format(java.util.Date(millis))
                        } else {
                            ""
                        }
                    }
                    val isArmed = armedDeleteId == note.id
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (note.pinned) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            1.dp,
                            if (note.pinned) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else ledgerColors.line,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rough_note_card_${note.id}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (note.pinned) {
                                    Icon(
                                        imageVector = Icons.Rounded.PushPin,
                                        contentDescription = "Pinned",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                                Text(
                                    text = note.title?.takeIf { it.isNotBlank() } ?: "Rough note",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (timeLabel.isNotEmpty()) {
                                    Text(
                                        text = timeLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                        color = ledgerColors.textMuted,
                                    )
                                }
                            }
                            Text(
                                text = note.body,
                                style = MonoAmountStyle.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Normal,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                                ),
                                lineHeight = 19.sp,
                            )
                            HorizontalDivider(color = ledgerColors.line, thickness = 1.dp)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row {
                                    IconButton(onClick = { onTogglePin(note) }) {
                                        Icon(
                                            imageVector = if (note.pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                            contentDescription = if (note.pinned) "Unpin note" else "Pin note",
                                            tint = if (note.pinned) MaterialTheme.colorScheme.primary else ledgerColors.textMuted,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                    IconButton(onClick = { onCopyNote(note) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = "Copy note",
                                            tint = ledgerColors.textMuted,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(onClick = { onShareNote(note) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Share,
                                            contentDescription = "Share note",
                                            tint = ledgerColors.textMuted,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                Row {
                                    IconButton(onClick = { onEditNote(note) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Edit note",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (isArmed) {
                                                armedDeleteId = null
                                                onDeleteNote(note.id)
                                            } else {
                                                armedDeleteId = note.id
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = if (isArmed) "Tap again to delete" else "Delete note",
                                            tint = ledgerColors.moneyOut,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                            if (isArmed) {
                                Text(
                                    text = "Tap trash icon again to delete",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = ledgerColors.moneyOut,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun copyText(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}
