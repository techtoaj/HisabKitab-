package com.example.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.EntryType
import com.example.data.LedgerEntry
import com.example.data.LedgerFilter
import com.example.data.LedgerMath
import com.example.data.MoneyDirection
import com.example.viewmodel.LedgerData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

enum class ReportScope(val label: String) {
    FULL("Full report"),
    MONTH("Month"),
    CUSTOM("Custom dates"),
}

data class ReportConfig(
    val scope: ReportScope = ReportScope.FULL,
    val selectedMonth: String = LedgerMath.currentYearMonth(),
    val fromDate: String = LedgerMath.todayIso(),
    val toDate: String = LedgerMath.todayIso(),
    val filter: LedgerFilter = LedgerFilter.ALL,
    val includeAccounts: Boolean = true,
    val includeUdhaar: Boolean = true,
    val includeCategories: Boolean = true,
    val userEmail: String? = null,
)

data class ReportPreviewStats(
    val entries: List<LedgerEntry>,
    val income: Double,
    val expense: Double,
    val net: Double,
)

object PdfReportGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 32f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN * 2f)
    private const val FOOTER_Y = PAGE_HEIGHT - 22f
    private const val MAX_Y = PAGE_HEIGHT - 44f

    // Emerald ledger palette
    private val COL_HERO = Color.parseColor("#0A3B32")
    private val COL_HERO_MUTED = Color.parseColor("#9FC4B7")
    private val COL_HERO_INK = Color.parseColor("#E9F6F0")
    private val COL_ACCENT = Color.parseColor("#0B6E5A")
    private val COL_BG_SOFT = Color.parseColor("#F1F4F2")
    private val COL_SURFACE_ALT = Color.parseColor("#E8EDEA")
    private val COL_LINE = Color.parseColor("#D7DFDA")
    private val COL_INK = Color.parseColor("#14201B")
    private val COL_MUTED = Color.parseColor("#5B6862")
    private val COL_IN = Color.parseColor("#16794A")
    private val COL_OUT = Color.parseColor("#B13A25")
    private val COL_OWE = Color.parseColor("#946400")

    fun filterEntries(data: LedgerData, config: ReportConfig): List<LedgerEntry> {
        return data.sortedEntries.filter { entry ->
            val inDateRange = when (config.scope) {
                ReportScope.FULL -> true
                ReportScope.MONTH -> entry.date.startsWith(config.selectedMonth)
                ReportScope.CUSTOM -> entry.date >= config.fromDate && entry.date <= config.toDate
            }
            if (!inDateRange) return@filter false
            when (config.filter) {
                LedgerFilter.ALL -> true
                LedgerFilter.EXPENSE -> entry.parsedType() == EntryType.EXPENSE
                LedgerFilter.INCOME -> entry.parsedType() == EntryType.INCOME
                LedgerFilter.TRANSFER -> entry.parsedType() == EntryType.TRANSFER
                LedgerFilter.UDHAAR -> entry.parsedType().isUdhaar
            }
        }
    }

    fun computePreview(data: LedgerData, config: ReportConfig): ReportPreviewStats {
        val entries = filterEntries(data, config)
        var inc = 0.0
        var exp = 0.0
        entries.forEach { entry ->
            when (entry.parsedType()) {
                EntryType.INCOME -> inc += entry.amount
                EntryType.EXPENSE -> exp += entry.amount
                else -> Unit
            }
        }
        val rInc = LedgerMath.round2(inc)
        val rExp = LedgerMath.round2(exp)
        return ReportPreviewStats(
            entries = entries,
            income = rInc,
            expense = rExp,
            net = LedgerMath.round2(rInc - rExp),
        )
    }

    fun suggestedFileName(config: ReportConfig): String {
        val suffix = when (config.scope) {
            ReportScope.FULL -> "Full_${LedgerMath.todayIso()}"
            ReportScope.MONTH -> "Month_${config.selectedMonth}"
            ReportScope.CUSTOM -> "${config.fromDate}_to_${config.toDate}"
        }
        val filterPart = if (config.filter == LedgerFilter.ALL) "" else "_${config.filter.wireName}"
        return "HisaabKitaab_${suffix}${filterPart}.pdf"
    }

    suspend fun writeToCacheFile(
        context: Context,
        data: LedgerData,
        config: ReportConfig,
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        // Clean up older cached reports so cache stays lean
        dir.listFiles()?.forEach { old ->
            if (old.isFile && old.name.endsWith(".pdf")) old.delete()
        }
        val file = File(dir, suggestedFileName(config))
        file.outputStream().use { out ->
            generatePdf(data, config, out)
        }
        file
    }

    suspend fun writeToStream(
        data: LedgerData,
        config: ReportConfig,
        outputStream: OutputStream,
    ) = withContext(Dispatchers.IO) {
        generatePdf(data, config, outputStream)
    }

    private fun generatePdf(
        data: LedgerData,
        config: ReportConfig,
        outputStream: OutputStream,
    ) {
        val preview = computePreview(data, config)
        val filteredEntries = preview.entries
        val accountMap = data.accounts.associate { it.id to it.name }
        val resolveAccount: (String) -> String = { id -> accountMap[id] ?: "Deleted account" }
        val currency = data.currency
        val totalBalance = LedgerMath.round2(data.accounts.sumOf { data.balances[it.id] ?: 0.0 })

        val doc = PdfDocument()
        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        var page = doc.startPage(pageInfo)
        var canvas = page.canvas
        var y = MARGIN

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
            color = COL_LINE
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            color = COL_INK
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            color = COL_INK
        }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            color = COL_INK
        }

        fun drawFooter(c: Canvas, num: Int) {
            strokePaint.color = COL_LINE
            c.drawLine(MARGIN, FOOTER_Y - 12f, PAGE_WIDTH - MARGIN, FOOTER_Y - 12f, strokePaint)
            textPaint.color = COL_MUTED
            textPaint.textSize = 8f
            textPaint.textAlign = Paint.Align.LEFT
            c.drawText("Hisaab Kitaab · Personal Money Ledger", MARGIN, FOOTER_Y, textPaint)
            textPaint.textAlign = Paint.Align.RIGHT
            c.drawText("Page $num", PAGE_WIDTH - MARGIN, FOOTER_Y, textPaint)
            textPaint.textAlign = Paint.Align.LEFT
        }

        fun newPage() {
            drawFooter(canvas, pageNumber)
            doc.finishPage(page)
            pageNumber++
            pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            page = doc.startPage(pageInfo)
            canvas = page.canvas
            y = MARGIN
            // Compact running header on subsequent pages
            boldPaint.color = COL_HERO
            boldPaint.textSize = 9.5f
            canvas.drawText("HISAAB KITAAB REPORT", MARGIN, y + 10f, boldPaint)
            textPaint.color = COL_MUTED
            textPaint.textSize = 8.5f
            textPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(scopeSubtitle(config), PAGE_WIDTH - MARGIN, y + 10f, textPaint)
            textPaint.textAlign = Paint.Align.LEFT
            y += 18f
            strokePaint.color = COL_LINE
            canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, strokePaint)
            y += 14f
        }

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > MAX_Y) newPage()
        }

        fun drawSectionTitle(title: String) {
            ensureSpace(34f)
            boldPaint.color = COL_MUTED
            boldPaint.textSize = 8.5f
            canvas.drawText(title.uppercase(Locale.ROOT), MARGIN, y + 10f, boldPaint)
            y += 16f
        }

        // ---------- 1. Header Banner ----------
        val bannerRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 76f)
        fillPaint.color = COL_HERO
        canvas.drawRoundRect(bannerRect, 12f, 12f, fillPaint)

        boldPaint.color = COL_HERO_INK
        boldPaint.textSize = 20f
        canvas.drawText("Hisaab Kitaab", MARGIN + 18f, y + 30f, boldPaint)

        textPaint.color = COL_HERO_MUTED
        textPaint.textSize = 10f
        canvas.drawText(scopeSubtitle(config), MARGIN + 18f, y + 48f, textPaint)

        val filterText = "Filter: ${config.filter.label}"
        textPaint.textSize = 8.5f
        canvas.drawText(filterText, MARGIN + 18f, y + 63f, textPaint)

        val generatedOn = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.UK).format(Date())
        textPaint.textAlign = Paint.Align.RIGHT
        textPaint.color = COL_HERO_MUTED
        textPaint.textSize = 8.5f
        canvas.drawText("Generated: $generatedOn", PAGE_WIDTH - MARGIN - 16f, y + 30f, textPaint)
        if (!config.userEmail.isNullOrBlank()) {
            canvas.drawText(config.userEmail, PAGE_WIDTH - MARGIN - 16f, y + 45f, textPaint)
        }
        textPaint.textAlign = Paint.Align.LEFT
        y += 90f

        // ---------- 2. KPI Summary Cards ----------
        val gap = 8f
        val cardW = (CONTENT_WIDTH - gap * 3f) / 4f
        val cardH = 48f
        val kpis = listOf(
            Triple("CURRENT BALANCE", LedgerMath.formatMoney(totalBalance, currency), COL_HERO),
            Triple("INCOME", LedgerMath.formatMoney(preview.income, currency), COL_IN),
            Triple("SPENT", LedgerMath.formatMoney(preview.expense, currency), COL_OUT),
            Triple("NET (IN − OUT)", LedgerMath.formatMoney(preview.net, currency), if (preview.net < 0) COL_OUT else COL_ACCENT),
        )
        kpis.forEachIndexed { idx, (label, value, color) ->
            val left = MARGIN + idx * (cardW + gap)
            val rect = RectF(left, y, left + cardW, y + cardH)
            fillPaint.color = COL_BG_SOFT
            canvas.drawRoundRect(rect, 8f, 8f, fillPaint)
            strokePaint.color = COL_LINE
            canvas.drawRoundRect(rect, 8f, 8f, strokePaint)

            boldPaint.color = COL_MUTED
            boldPaint.textSize = 7.2f
            canvas.drawText(label, left + 9f, y + 16f, boldPaint)

            monoPaint.color = color
            monoPaint.textSize = fitTextSize(value, monoPaint, cardW - 16f, 11.5f)
            canvas.drawText(value, left + 9f, y + 35f, monoPaint)
        }
        y += cardH + 18f

        // ---------- 3. Account Balances ----------
        if (config.includeAccounts && data.accounts.isNotEmpty()) {
            drawSectionTitle("Account Balances")
            val headerRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f)
            fillPaint.color = COL_SURFACE_ALT
            canvas.drawRect(headerRect, fillPaint)
            boldPaint.color = COL_MUTED
            boldPaint.textSize = 8f
            canvas.drawText("ACCOUNT", MARGIN + 8f, y + 13f, boldPaint)
            canvas.drawText("TYPE", MARGIN + 230f, y + 13f, boldPaint)
            boldPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText("STARTING", MARGIN + 390f, y + 13f, boldPaint)
            canvas.drawText("CURRENT", PAGE_WIDTH - MARGIN - 8f, y + 13f, boldPaint)
            boldPaint.textAlign = Paint.Align.LEFT
            y += 20f

            data.accounts.forEach { acc ->
                ensureSpace(22f)
                val bal = data.balances[acc.id] ?: 0.0
                textPaint.color = COL_INK
                textPaint.textSize = 9.5f
                canvas.drawText(truncate(acc.name, 34), MARGIN + 8f, y + 14f, textPaint)
                textPaint.color = COL_MUTED
                canvas.drawText(acc.parsedKind().label, MARGIN + 230f, y + 14f, textPaint)

                monoPaint.textSize = 9f
                monoPaint.textAlign = Paint.Align.RIGHT
                monoPaint.color = COL_MUTED
                canvas.drawText(LedgerMath.formatMoney(acc.opening, currency), MARGIN + 390f, y + 14f, monoPaint)
                monoPaint.color = if (bal < -0.0001) COL_OUT else COL_INK
                canvas.drawText(LedgerMath.formatMoney(bal, currency), PAGE_WIDTH - MARGIN - 8f, y + 14f, monoPaint)
                monoPaint.textAlign = Paint.Align.LEFT
                y += 20f
                strokePaint.color = COL_LINE
                canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, strokePaint)
            }
            // Total row
            fillPaint.color = COL_BG_SOFT
            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 22f, fillPaint)
            boldPaint.color = COL_INK
            boldPaint.textSize = 9f
            canvas.drawText("Total across ${data.accounts.size} accounts", MARGIN + 8f, y + 14f, boldPaint)
            monoPaint.textSize = 9.5f
            monoPaint.textAlign = Paint.Align.RIGHT
            monoPaint.color = COL_HERO
            canvas.drawText(LedgerMath.formatMoney(totalBalance, currency), PAGE_WIDTH - MARGIN - 8f, y + 14f, monoPaint)
            monoPaint.textAlign = Paint.Align.LEFT
            y += 34f
        }

        // ---------- 4. Udhaar Summary ----------
        if (config.includeUdhaar && data.people.isNotEmpty()) {
            drawSectionTitle("Udhaar Summary (Current Pending)")
            var totalGet = 0.0
            var totalPay = 0.0
            data.people.forEach {
                if (it.balance > 0.0001) totalGet += it.balance
                else if (it.balance < -0.0001) totalPay += -it.balance
            }

            val headerRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f)
            fillPaint.color = COL_SURFACE_ALT
            canvas.drawRect(headerRect, fillPaint)
            boldPaint.color = COL_MUTED
            boldPaint.textSize = 8f
            canvas.drawText("PERSON", MARGIN + 8f, y + 13f, boldPaint)
            canvas.drawText("PHONE", MARGIN + 185f, y + 13f, boldPaint)
            canvas.drawText("STATUS", MARGIN + 320f, y + 13f, boldPaint)
            boldPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText("PENDING", PAGE_WIDTH - MARGIN - 8f, y + 13f, boldPaint)
            boldPaint.textAlign = Paint.Align.LEFT
            y += 20f

            data.people.forEach { person ->
                ensureSpace(22f)
                val status = when {
                    person.balance > 0.0001 -> "Owes you"
                    person.balance < -0.0001 -> "You owe"
                    person.entryCount == 0 -> "Saved"
                    else -> "Settled"
                }
                val color = when {
                    person.balance > 0.0001 -> COL_IN
                    person.balance < -0.0001 -> COL_OWE
                    else -> COL_MUTED
                }
                textPaint.color = COL_INK
                textPaint.textSize = 9.5f
                canvas.drawText(truncate(person.name, 28), MARGIN + 8f, y + 14f, textPaint)
                textPaint.color = COL_MUTED
                textPaint.textSize = 8.8f
                canvas.drawText(truncate(person.phone ?: "—", 20), MARGIN + 185f, y + 14f, textPaint)
                textPaint.color = color
                textPaint.textSize = 9f
                canvas.drawText(status, MARGIN + 320f, y + 14f, textPaint)
                monoPaint.textSize = 9f
                monoPaint.textAlign = Paint.Align.RIGHT
                monoPaint.color = color
                val amtStr = if (abs(person.balance) < 0.0001) "—" else LedgerMath.formatMoney(abs(person.balance), currency)
                canvas.drawText(amtStr, PAGE_WIDTH - MARGIN - 8f, y + 14f, monoPaint)
                monoPaint.textAlign = Paint.Align.LEFT
                y += 20f
                strokePaint.color = COL_LINE
                canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, strokePaint)
            }
            fillPaint.color = COL_BG_SOFT
            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 22f, fillPaint)
            boldPaint.color = COL_IN
            boldPaint.textSize = 8.5f
            canvas.drawText("You will get: ${LedgerMath.formatMoney(LedgerMath.round2(totalGet), currency)}", MARGIN + 8f, y + 14f, boldPaint)
            boldPaint.color = COL_OWE
            boldPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText("You have to pay: ${LedgerMath.formatMoney(LedgerMath.round2(totalPay), currency)}", PAGE_WIDTH - MARGIN - 8f, y + 14f, boldPaint)
            boldPaint.textAlign = Paint.Align.LEFT
            y += 34f
        }

        // ---------- 5. Expense Categories Breakdown ----------
        if (config.includeCategories) {
            val catTotals = mutableMapOf<String, Double>()
            filteredEntries.forEach { e ->
                if (e.parsedType() == EntryType.EXPENSE) {
                    val cat = e.category?.takeIf { it.isNotBlank() } ?: "Other"
                    catTotals[cat] = (catTotals[cat] ?: 0.0) + e.amount
                }
            }
            val sortedCats = catTotals.entries
                .map { it.key to LedgerMath.round2(it.value) }
                .sortedByDescending { it.second }
            if (sortedCats.isNotEmpty()) {
                drawSectionTitle("Spending by Category")
                val totalExp = sortedCats.sumOf { it.second }.coerceAtLeast(1.0)
                val maxCat = sortedCats.first().second.coerceAtLeast(1.0)
                sortedCats.forEach { (cat, amt) ->
                    ensureSpace(20f)
                    val pct = ((amt / totalExp) * 100.0).toInt()
                    textPaint.color = COL_INK
                    textPaint.textSize = 9f
                    canvas.drawText(truncate(cat, 18), MARGIN + 4f, y + 11f, textPaint)

                    val barX = MARGIN + 100f
                    val barW = 270f
                    fillPaint.color = COL_SURFACE_ALT
                    canvas.drawRoundRect(RectF(barX, y + 4f, barX + barW, y + 11f), 3.5f, 3.5f, fillPaint)
                    val filledW = ((amt / maxCat) * barW).toFloat().coerceAtLeast(6f)
                    fillPaint.color = COL_ACCENT
                    canvas.drawRoundRect(RectF(barX, y + 4f, barX + filledW, y + 11f), 3.5f, 3.5f, fillPaint)

                    monoPaint.color = COL_INK
                    monoPaint.textSize = 8.8f
                    monoPaint.textAlign = Paint.Align.RIGHT
                    canvas.drawText("${LedgerMath.formatMoney(amt, currency)} ($pct%)", PAGE_WIDTH - MARGIN - 4f, y + 11f, monoPaint)
                    monoPaint.textAlign = Paint.Align.LEFT
                    y += 18f
                }
                y += 14f
            }
        }

        // ---------- 6. Date-Wise Transaction Ledger ----------
        drawSectionTitle("Transactions (${filteredEntries.size})")

        fun drawEntriesTableHeader() {
            ensureSpace(24f)
            fillPaint.color = COL_HERO
            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f, fillPaint)
            boldPaint.color = COL_HERO_INK
            boldPaint.textSize = 8f
            canvas.drawText("DETAILS", MARGIN + 8f, y + 13f, boldPaint)
            canvas.drawText("ACCOUNT", MARGIN + 245f, y + 13f, boldPaint)
            canvas.drawText("TYPE", MARGIN + 355f, y + 13f, boldPaint)
            boldPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText("AMOUNT ($currency)", PAGE_WIDTH - MARGIN - 8f, y + 13f, boldPaint)
            boldPaint.textAlign = Paint.Align.LEFT
            y += 20f
        }

        if (filteredEntries.isEmpty()) {
            ensureSpace(32f)
            fillPaint.color = COL_BG_SOFT
            canvas.drawRoundRect(RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 30f), 8f, 8f, fillPaint)
            textPaint.color = COL_MUTED
            textPaint.textSize = 9.5f
            canvas.drawText("No transactions match the selected date range and filter.", MARGIN + 12f, y + 19f, textPaint)
            y += 38f
        } else {
            drawEntriesTableHeader()
            val grouped = filteredEntries.groupBy { it.date }
            grouped.forEach { (date, dayEntries) ->
                if (y + 42f > MAX_Y) {
                    newPage()
                    drawEntriesTableHeader()
                }
                // Day header band
                fillPaint.color = COL_SURFACE_ALT
                canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 18f, fillPaint)
                boldPaint.color = COL_HERO
                boldPaint.textSize = 8.2f
                canvas.drawText("${LedgerMath.formatDayLabel(date)}  ($date)", MARGIN + 8f, y + 12f, boldPaint)
                y += 18f

                dayEntries.forEach { entry ->
                    if (y + 24f > MAX_Y) {
                        newPage()
                        drawEntriesTableHeader()
                    }
                    val type = entry.parsedType()
                    val details = when {
                        type == EntryType.TRANSFER -> {
                            val toName = entry.toAccountId?.let(resolveAccount) ?: "Deleted account"
                            val base = "${resolveAccount(entry.accountId)} → $toName"
                            if (!entry.note.isNullOrBlank()) "$base · ${entry.note}" else base
                        }
                        type.needsPerson -> {
                            val base = entry.person.orEmpty()
                            if (!entry.note.isNullOrBlank()) "$base · ${entry.note}" else base
                        }
                        else -> {
                            val base = entry.category?.takeIf { it.isNotBlank() } ?: type.label
                            if (!entry.note.isNullOrBlank()) "$base · ${entry.note}" else base
                        }
                    }

                    val amountColor = when (type.direction) {
                        MoneyDirection.IN -> COL_IN
                        MoneyDirection.OUT -> COL_OUT
                        MoneyDirection.FLAT -> COL_INK
                    }
                    val sign = when (type.direction) {
                        MoneyDirection.IN -> "+"
                        MoneyDirection.OUT -> "−"
                        MoneyDirection.FLAT -> ""
                    }

                    textPaint.color = COL_INK
                    textPaint.textSize = 8.8f
                    canvas.drawText(truncate(details, 42), MARGIN + 8f, y + 14f, textPaint)

                    textPaint.color = COL_MUTED
                    canvas.drawText(truncate(resolveAccount(entry.accountId), 18), MARGIN + 245f, y + 14f, textPaint)
                    canvas.drawText(type.label, MARGIN + 355f, y + 14f, textPaint)

                    monoPaint.color = amountColor
                    monoPaint.textSize = 8.8f
                    monoPaint.textAlign = Paint.Align.RIGHT
                    canvas.drawText("$sign${LedgerMath.formatPlain(entry.amount)}", PAGE_WIDTH - MARGIN - 8f, y + 14f, monoPaint)
                    monoPaint.textAlign = Paint.Align.LEFT

                    y += 20f
                    strokePaint.color = COL_LINE
                    canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, strokePaint)
                }
            }
        }

        drawFooter(canvas, pageNumber)
        doc.finishPage(page)

        try {
            doc.writeTo(outputStream)
        } finally {
            doc.close()
        }
    }

    private fun scopeSubtitle(config: ReportConfig): String = when (config.scope) {
        ReportScope.FULL -> "Full Ledger Report (All Dates)"
        ReportScope.MONTH -> "Monthly Report · ${LedgerMath.formatMonthLabel(config.selectedMonth)}"
        ReportScope.CUSTOM -> "Custom Date Report · ${LedgerMath.formatDayLabel(config.fromDate)} to ${LedgerMath.formatDayLabel(config.toDate)}"
    }

    private fun truncate(text: String, maxChars: Int): String {
        val clean = text.replace('\n', ' ').trim()
        return if (clean.length > maxChars) clean.take(maxChars - 1) + "…" else clean
    }

    private fun fitTextSize(text: String, paint: Paint, maxWidth: Float, startSize: Float): Float {
        var size = startSize
        paint.textSize = size
        while (size > 7f && paint.measureText(text) > maxWidth) {
            size -= 0.5f
            paint.textSize = size
        }
        return size
    }
}
