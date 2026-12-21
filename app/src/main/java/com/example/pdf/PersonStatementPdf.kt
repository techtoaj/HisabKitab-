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
import com.example.data.LedgerMath
import com.example.data.PersonSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object PersonStatementPdf {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 32f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN * 2f)
    private const val FOOTER_Y = PAGE_HEIGHT - 22f
    private const val MAX_Y = PAGE_HEIGHT - 44f

    private val COL_HERO = Color.parseColor("#0A3B32")
    private val COL_HERO_MUTED = Color.parseColor("#9FC4B7")
    private val COL_HERO_INK = Color.parseColor("#E9F6F0")
    private val COL_SURFACE_ALT = Color.parseColor("#E8EDEA")
    private val COL_LINE = Color.parseColor("#D7DFDA")
    private val COL_INK = Color.parseColor("#14201B")
    private val COL_MUTED = Color.parseColor("#5B6862")
    private val COL_IN = Color.parseColor("#16794A")
    private val COL_OUT = Color.parseColor("#B13A25")

    suspend fun generateToCache(
        context: Context,
        person: PersonSummary,
        entries: List<LedgerEntry>,
        currency: String,
        accountNameResolver: (String) -> String,
    ): File = withContext(Dispatchers.IO) {
        val safeName = person.name.replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_').ifBlank { "Customer" }
        val fileName = "Khata_${safeName}_${LedgerMath.todayIso()}.pdf"
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val outFile = File(dir, fileName)

        // Chronological order for accurate running closing balance
        val ordered = entries.sortedWith(
            compareBy<LedgerEntry> { it.date }
                .thenBy { it.createdAt?.seconds ?: 0L }
                .thenBy { it.createdAt?.nanoseconds ?: 0 }
        )

        val doc = PdfDocument()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
            color = COL_LINE
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            color = COL_HERO_INK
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

        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas: Canvas = page.canvas

        fun drawFooter() {
            textPaint.color = COL_MUTED
            textPaint.textSize = 8f
            val ts = SimpleDateFormat("d MMM yyyy, hh:mm a", Locale.US).format(Date())
            canvas.drawText("Hisaab Kitaab · Statement generated $ts", MARGIN, FOOTER_Y, textPaint)
            textPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText("Page $pageNumber", PAGE_WIDTH - MARGIN, FOOTER_Y, textPaint)
            textPaint.textAlign = Paint.Align.LEFT
        }

        fun drawTableHeader(yTop: Float): Float {
            paint.color = COL_SURFACE_ALT
            canvas.drawRect(MARGIN, yTop, PAGE_WIDTH - MARGIN, yTop + 22f, paint)
            boldPaint.color = COL_MUTED
            boldPaint.textSize = 8f
            canvas.drawText("DATE", MARGIN + 6f, yTop + 14f, boldPaint)
            canvas.drawText("DETAILS / ACCOUNT", MARGIN + 82f, yTop + 14f, boldPaint)
            boldPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText("CREDIT (CR)", MARGIN + 345f, yTop + 14f, boldPaint)
            canvas.drawText("DEBIT (DR)", MARGIN + 435f, yTop + 14f, boldPaint)
            canvas.drawText("CLOSING BAL", PAGE_WIDTH - MARGIN - 6f, yTop + 14f, boldPaint)
            boldPaint.textAlign = Paint.Align.LEFT
            return yTop + 22f
        }

        // Hero header
        paint.color = COL_HERO
        canvas.drawRoundRect(RectF(MARGIN, MARGIN, PAGE_WIDTH - MARGIN, MARGIN + 88f), 12f, 12f, paint)
        titlePaint.textSize = 20f
        canvas.drawText(person.name.take(36), MARGIN + 18f, MARGIN + 30f, titlePaint)
        textPaint.color = COL_HERO_MUTED
        textPaint.textSize = 9.5f
        val metaLine = buildList {
            add(person.role.label)
            person.phone?.takeIf { it.isNotBlank() }?.let { add(it) }
            person.address?.takeIf { it.isNotBlank() }?.let { add(it) }
        }.joinToString(" · ")
        canvas.drawText(metaLine.take(72), MARGIN + 18f, MARGIN + 48f, textPaint)

        val statusLabel = when {
            person.balance > 0.0001 -> "TO COLLECT: ${LedgerMath.formatMoney(person.balance, currency)}"
            person.balance < -0.0001 -> "TO PAY: ${LedgerMath.formatMoney(-person.balance, currency)}"
            else -> "SETTLED: ${LedgerMath.formatMoney(0.0, currency)}"
        }
        monoPaint.color = COL_HERO_INK
        monoPaint.textSize = 11f
        canvas.drawText(statusLabel, MARGIN + 18f, MARGIN + 70f, monoPaint)

        var y = MARGIN + 102f

        // Totals strip
        val boxW = (CONTENT_WIDTH - 16f) / 3f
        val cards = listOf(
            Triple("TOTAL CREDIT (CR)", LedgerMath.formatMoney(person.totalCredit, currency), COL_IN),
            Triple("TOTAL DEBIT (DR)", LedgerMath.formatMoney(person.totalDebit, currency), COL_OUT),
            Triple(
                if (person.balance >= 0.0) "YOU COLLECT" else "YOU PAY",
                LedgerMath.formatMoney(abs(person.balance), currency),
                if (person.balance > 0.0001) COL_OUT else if (person.balance < -0.0001) COL_IN else COL_INK,
            ),
        )
        cards.forEachIndexed { idx, (label, value, col) ->
            val left = MARGIN + idx * (boxW + 8f)
            paint.color = Color.WHITE
            canvas.drawRoundRect(RectF(left, y, left + boxW, y + 48f), 8f, 8f, paint)
            canvas.drawRoundRect(RectF(left, y, left + boxW, y + 48f), 8f, 8f, strokePaint)
            boldPaint.color = COL_MUTED
            boldPaint.textSize = 7.5f
            canvas.drawText(label, left + 10f, y + 17f, boldPaint)
            monoPaint.color = col
            monoPaint.textSize = 11f
            canvas.drawText(value, left + 10f, y + 36f, monoPaint)
        }

        y += 64f
        y = drawTableHeader(y)

        if (ordered.isEmpty()) {
            textPaint.color = COL_MUTED
            textPaint.textSize = 9.5f
            canvas.drawText("No udhaar entries recorded yet.", MARGIN + 8f, y + 20f, textPaint)
        } else {
            var running = 0.0
            ordered.forEach { entry ->
                if (y + 24f > MAX_Y) {
                    drawFooter()
                    doc.finishPage(page)
                    pageNumber++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                    canvas = page.canvas
                    y = drawTableHeader(MARGIN)
                }

                val type = entry.parsedType()
                val isCredit = type == EntryType.GOT_BACK || type == EntryType.BORROWED
                if (isCredit) running += entry.amount else running -= entry.amount
                running = LedgerMath.round2(running)

                val detail = buildString {
                    append(entry.note?.takeIf { it.isNotBlank() } ?: type.label)
                    append(" (")
                    append(accountNameResolver(entry.accountId))
                    append(")")
                }.take(34)

                textPaint.color = COL_MUTED
                textPaint.textSize = 8.2f
                canvas.drawText(LedgerMath.formatKhataDate(entry.date), MARGIN + 6f, y + 15f, textPaint)

                textPaint.color = COL_INK
                textPaint.textSize = 8.5f
                canvas.drawText(detail, MARGIN + 82f, y + 15f, textPaint)

                monoPaint.textAlign = Paint.Align.RIGHT
                monoPaint.textSize = 8.5f
                if (isCredit) {
                    monoPaint.color = COL_IN
                    canvas.drawText(LedgerMath.formatPlain(entry.amount), MARGIN + 345f, y + 15f, monoPaint)
                } else {
                    monoPaint.color = COL_OUT
                    canvas.drawText(LedgerMath.formatPlain(entry.amount), MARGIN + 435f, y + 15f, monoPaint)
                }
                monoPaint.color = if (running < -0.0001) COL_OUT else if (running > 0.0001) COL_IN else COL_MUTED
                val balText = if (running < -0.0001) "−${LedgerMath.formatPlain(abs(running))}" else LedgerMath.formatPlain(running)
                canvas.drawText(balText, PAGE_WIDTH - MARGIN - 6f, y + 15f, monoPaint)
                monoPaint.textAlign = Paint.Align.LEFT

                y += 22f
                strokePaint.color = COL_LINE
                canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, strokePaint)
            }
        }

        drawFooter()
        doc.finishPage(page)

        outFile.outputStream().use { doc.writeTo(it) }
        doc.close()
        outFile
    }
}
