package com.example.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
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

enum class ReceiptKind {
    DEBIT,
    CREDIT,
    SUMMARY,
}

data class UdhaarReceiptData(
    val personName: String,
    val personPhone: String?,
    val kind: ReceiptKind,
    val currency: String,
    val amount: Double,
    val dateTimeLabel: String,
    val previousBalance: Double? = null,
    val closingBalance: Double,
    val totalCredit: Double? = null,
    val totalDebit: Double? = null,
    val note: String? = null,
    val accountName: String? = null,
) {
    val title: String
        get() = when (kind) {
            ReceiptKind.DEBIT -> "Debit Receipt"
            ReceiptKind.CREDIT -> "Credit Receipt"
            ReceiptKind.SUMMARY -> "Balance Receipt"
        }

    val amountLabel: String
        get() = when (kind) {
            ReceiptKind.DEBIT -> "Debited"
            ReceiptKind.CREDIT -> "Credited"
            ReceiptKind.SUMMARY -> when {
                closingBalance < -0.0001 -> "You Collect"
                closingBalance > 0.0001 -> "You Pay"
                else -> "Balance"
            }
        }
}

object ReceiptShareHelper {
    private const val WIDTH = 1080
    private const val SIDE_PAD = 42f
    private const val SCALLOP_R = 18f
    private const val SCALLOP_STEP = 44f

    private val COL_OUTER_BG = Color.parseColor("#E9EFF8")
    private val COL_PAPER = Color.WHITE
    private val COL_HEADER_START = Color.parseColor("#EDF4FF")
    private val COL_HEADER_END = Color.parseColor("#E6F7F4")
    private val COL_BRAND_DARK = Color.parseColor("#0B2545")
    private val COL_TAGLINE = Color.parseColor("#3B6EB5")
    private val COL_INK = Color.parseColor("#0F1B2D")
    private val COL_MUTED = Color.parseColor("#5A6B82")
    private val COL_LINE = Color.parseColor("#DCE4F0")
    private val COL_IN = Color.parseColor("#0D8A5B")
    private val COL_OUT = Color.parseColor("#C43D2C")
    private val COL_TIME = Color.parseColor("#5B4FC4")
    private val COL_ACCENT = Color.parseColor("#1355C4")

    fun forEntry(
        entry: LedgerEntry,
        personName: String,
        personPhone: String?,
        currency: String,
        closingBalance: Double,
        accountName: String? = null,
    ): UdhaarReceiptData {
        val type = entry.parsedType()
        val isCredit = type == EntryType.GOT_BACK || type == EntryType.BORROWED
        val prev = LedgerMath.round2(
            if (isCredit) closingBalance - entry.amount else closingBalance + entry.amount
        )
        val tsMillis = (entry.createdAt ?: entry.updatedAt)?.toDate()?.time ?: 0L
        val datePart = LedgerMath.formatKhataDate(entry.date).ifBlank { entry.date }
        val timePart = LedgerMath.formatTimeLabel(tsMillis)
        val dt = if (timePart.isNotEmpty()) "$datePart $timePart" else datePart
        return UdhaarReceiptData(
            personName = personName,
            personPhone = personPhone?.takeIf { it.isNotBlank() },
            kind = if (isCredit) ReceiptKind.CREDIT else ReceiptKind.DEBIT,
            currency = currency,
            amount = entry.amount,
            dateTimeLabel = dt,
            previousBalance = prev,
            closingBalance = closingBalance,
            note = entry.note?.takeIf { it.isNotBlank() },
            accountName = accountName?.takeIf { it.isNotBlank() },
        )
    }

    fun forPersonSummary(
        person: PersonSummary,
        currency: String,
    ): UdhaarReceiptData {
        // PersonSummary.balance: positive = owes you (Dr in Khata bubble convention)
        // Receipt convention: negative = Dr (customer owes you), positive = Cr (you owe customer)
        val khataClosing = LedgerMath.round2(-person.balance)
        val nowLabel = SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.US)
            .format(Date())
            .lowercase(Locale.US)
        return UdhaarReceiptData(
            personName = person.name,
            personPhone = person.phone?.takeIf { it.isNotBlank() },
            kind = ReceiptKind.SUMMARY,
            currency = currency,
            amount = abs(person.balance),
            dateTimeLabel = nowLabel,
            previousBalance = null,
            closingBalance = khataClosing,
            totalCredit = person.totalCredit,
            totalDebit = person.totalDebit,
        )
    }

    fun formatKhataBalance(balance: Double, currency: String): String {
        val rounded = LedgerMath.round2(balance)
        return when {
            rounded < -0.0001 -> "(Dr) : $currency −${LedgerMath.formatPlain(abs(rounded))}"
            rounded > 0.0001 -> "(Cr) : $currency ${LedgerMath.formatPlain(rounded)}"
            else -> ": $currency 0"
        }
    }

    fun buildCaption(receipt: UdhaarReceiptData): String = buildString {
        appendLine("*Hisaab Kitaab — ${receipt.title}*")
        appendLine("Person: ${receipt.personName}")
        appendLine("Date: ${receipt.dateTimeLabel}")
        when (receipt.kind) {
            ReceiptKind.DEBIT -> appendLine("Debited: ${LedgerMath.formatMoney(receipt.amount, receipt.currency)}")
            ReceiptKind.CREDIT -> appendLine("Credited: ${LedgerMath.formatMoney(receipt.amount, receipt.currency)}")
            ReceiptKind.SUMMARY -> {
                receipt.totalCredit?.let {
                    appendLine("Total Credit (Cr): ${LedgerMath.formatMoney(it, receipt.currency)}")
                }
                receipt.totalDebit?.let {
                    appendLine("Total Debit (Dr): ${LedgerMath.formatMoney(it, receipt.currency)}")
                }
            }
        }
        receipt.previousBalance?.let {
            appendLine("Prev Bal ${formatKhataBalance(it, receipt.currency)}")
        }
        appendLine("Cls Bal ${formatKhataBalance(receipt.closingBalance, receipt.currency)}")
        receipt.note?.let {
            appendLine("Note: $it")
        }
        append("Ab aapka hisaab, aapki jeb mein.")
    }

    private fun digitsForWhatsApp(phone: String?): String? {
        if (phone.isNullOrBlank()) return null
        val raw = phone.filter { it.isDigit() }
        return when {
            raw.length == 10 -> "91$raw"
            raw.length >= 11 -> raw
            else -> null
        }
    }

    suspend fun renderToCachePng(context: Context, receipt: UdhaarReceiptData): File =
        withContext(Dispatchers.IO) {
            val safeName = receipt.personName
                .replace(Regex("[^a-zA-Z0-9]+"), "_")
                .trim('_')
                .ifBlank { "Customer" }
            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            val outFile = File(dir, "Receipt_${safeName}_${System.currentTimeMillis()}.png")

            val soraBold = ResourcesCompat.getFont(context, R.font.sora)
                ?.let { Typeface.create(it, Typeface.BOLD) }
                ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            val bodyReg = ResourcesCompat.getFont(context, R.font.plus_jakarta_sans)
                ?: Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            val bodySemi = ResourcesCompat.getFont(context, R.font.plus_jakarta_sans)
                ?.let { Typeface.create(it, Typeface.BOLD) }
                ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            val monoBold = ResourcesCompat.getFont(context, R.font.jetbrains_mono)
                ?.let { Typeface.create(it, Typeface.BOLD) }
                ?: Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)

            val rowCount = buildList {
                add("person")
                add("time")
                if (receipt.kind == ReceiptKind.SUMMARY) {
                    if (receipt.totalCredit != null) add("tcr")
                    if (receipt.totalDebit != null) add("tdr")
                } else {
                    add("amt")
                }
                if (receipt.previousBalance != null) add("prev")
                add("cls")
                if (!receipt.note.isNullOrBlank()) add("note")
            }.size

            val topMargin = 40f
            val bottomMargin = 40f
            val headerHeight = 205f
            val titleBandHeight = 68f
            val rowHeight = 84f
            val ticketBottomPad = 56f
            val ticketHeight = headerHeight + titleBandHeight + 28f + (rowCount * rowHeight) + ticketBottomPad
            val totalHeight = (topMargin + ticketHeight + bottomMargin).toInt()

            val bitmap = Bitmap.createBitmap(WIDTH, totalHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(COL_OUTER_BG)

            val left = SIDE_PAD
            val right = WIDTH - SIDE_PAD
            val top = topMargin
            val bottom = topMargin + ticketHeight

            // Build scalloped ticket path
            val ticketPath = Path().apply {
                moveTo(left, top)
                var x = left + SCALLOP_STEP * 0.5f
                while (x < right - SCALLOP_R) {
                    lineTo(x - SCALLOP_R, top)
                    arcTo(RectF(x - SCALLOP_R, top - SCALLOP_R, x + SCALLOP_R, top + SCALLOP_R), 180f, -180f, false)
                    x += SCALLOP_STEP
                }
                lineTo(right, top)
                lineTo(right, bottom)
                var bx = right - SCALLOP_STEP * 0.5f
                while (bx > left + SCALLOP_R) {
                    lineTo(bx + SCALLOP_R, bottom)
                    arcTo(RectF(bx - SCALLOP_R, bottom - SCALLOP_R, bx + SCALLOP_R, bottom + SCALLOP_R), 0f, -180f, false)
                    bx -= SCALLOP_STEP
                }
                lineTo(left, bottom)
                close()
            }

            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                setShadowLayer(20f, 0f, 8f, Color.argb(38, 11, 37, 69))
            }
            canvas.drawPath(ticketPath, shadowPaint)

            // Clip inner content to ticket
            canvas.save()
            canvas.clipPath(ticketPath)

            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COL_PAPER }
            canvas.drawRect(left, top, right, bottom, fillPaint)

            // Soft gradient header strip
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    left, top, right, top + headerHeight + titleBandHeight,
                    COL_HEADER_START, COL_HEADER_END,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(left, top, right, top + headerHeight + titleBandHeight, headerPaint)

            // Logo
            val logoSize = 112
            val logoLeft = left + 48f
            val logoTop = top + 58f
            val logoBmp = runCatching {
                BitmapFactory.decodeResource(context.resources, R.drawable.app_logo)
            }.getOrNull()
            if (logoBmp != null) {
                val logoBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                val logoRect = RectF(logoLeft, logoTop, logoLeft + logoSize, logoTop + logoSize)
                canvas.drawRoundRect(logoRect, 24f, 24f, logoBg)
                val destRect = RectF(logoLeft + 8f, logoTop + 8f, logoLeft + logoSize - 8f, logoTop + logoSize - 8f)
                canvas.drawBitmap(logoBmp, null, destRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            }

            val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = soraBold
                color = COL_BRAND_DARK
                textSize = 54f
            }
            canvas.drawText("Hisaab Kitaab", logoLeft + logoSize + 30f, logoTop + 56f, brandPaint)

            val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bodyReg
                color = COL_TAGLINE
                textSize = 30f
            }
            canvas.drawText("Ab aapka hisaab, aapki jeb mein.", logoLeft + logoSize + 30f, logoTop + 100f, tagPaint)

            // Receipt Title + decorative dots
            val titleY = top + headerHeight + 38f
            val badgeColor = when (receipt.kind) {
                ReceiptKind.CREDIT -> COL_IN
                ReceiptKind.DEBIT -> COL_OUT
                ReceiptKind.SUMMARY -> COL_ACCENT
            }
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bodySemi
                color = badgeColor
                textSize = 36f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(receipt.title, WIDTH / 2f, titleY, titlePaint)

            val dotColors = intArrayOf(
                Color.parseColor("#F5C891"),
                Color.parseColor("#B5B5F5"),
                Color.parseColor("#92E0B5"),
                Color.parseColor("#F5A598"),
                Color.parseColor("#8CD7F5"),
                Color.parseColor("#F7A6D4"),
            )
            val dotStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
                color = Color.argb(90, 15, 27, 45)
            }
            val dotFill = Paint(Paint.ANTI_ALIAS_FLAG)
            var dotX = right - 210f
            val dotY = titleY + 12f
            dotColors.forEach { dc ->
                dotFill.color = dc
                canvas.drawCircle(dotX, dotY, 10f, dotFill)
                canvas.drawCircle(dotX, dotY, 10f, dotStroke)
                dotX += 30f
            }

            // Divider line below header
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COL_LINE
                strokeWidth = 3f
            }
            val divY = top + headerHeight + titleBandHeight
            canvas.drawLine(left, divY, right, divY, linePaint)

            // Content rows
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bodyReg
                color = COL_MUTED
                textSize = 35f
            }
            val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bodySemi
                color = COL_INK
                textSize = 36f
            }
            val amtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = monoBold
                textSize = 40f
            }
            val iconCirclePaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val iconGlyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bodySemi
                textSize = 28f
                textAlign = Paint.Align.CENTER
                color = Color.WHITE
            }

            var rowY = divY + 68f
            val iconCx = left + 74f
            val textX = left + 132f

            fun drawRowBadge(cy: Float, bg: Int, glyph: String) {
                iconCirclePaint.color = bg
                canvas.drawCircle(iconCx, cy - 11f, 25f, iconCirclePaint)
                canvas.drawText(glyph, iconCx, cy - 1f, iconGlyphPaint)
            }

            // Row 1: Person
            drawRowBadge(rowY, COL_BRAND_DARK, receipt.personName.firstOrNull()?.uppercase() ?: "P")
            valuePaint.color = COL_INK
            val nameToShow = receipt.personName.take(28) +
                if (!receipt.personPhone.isNullOrBlank()) "  ·  ${receipt.personPhone}" else ""
            canvas.drawText(nameToShow.take(40), textX, rowY, valuePaint)
            rowY += rowHeight

            // Row 2: Date & Time
            drawRowBadge(rowY, COL_TIME, "◷")
            valuePaint.color = COL_TIME
            canvas.drawText(receipt.dateTimeLabel, textX, rowY, valuePaint)
            rowY += rowHeight

            // Row 3: Entry Amount OR Summary Totals
            if (receipt.kind == ReceiptKind.SUMMARY) {
                receipt.totalCredit?.let { cr ->
                    drawRowBadge(rowY, COL_IN, "↓")
                    labelPaint.color = COL_MUTED
                    val prefix = "Total Credit (Cr) : "
                    canvas.drawText(prefix, textX, rowY, labelPaint)
                    val px = textX + labelPaint.measureText(prefix)
                    amtPaint.color = COL_IN
                    canvas.drawText(LedgerMath.formatMoney(cr, receipt.currency), px, rowY, amtPaint)
                    rowY += rowHeight
                }
                receipt.totalDebit?.let { dr ->
                    drawRowBadge(rowY, COL_OUT, "↑")
                    labelPaint.color = COL_MUTED
                    val prefix = "Total Debit (Dr) : "
                    canvas.drawText(prefix, textX, rowY, labelPaint)
                    val px = textX + labelPaint.measureText(prefix)
                    amtPaint.color = COL_OUT
                    canvas.drawText(LedgerMath.formatMoney(dr, receipt.currency), px, rowY, amtPaint)
                    rowY += rowHeight
                }
            } else {
                val c = if (receipt.kind == ReceiptKind.CREDIT) COL_IN else COL_OUT
                drawRowBadge(rowY, c, "₹")
                val prefix = "${receipt.amountLabel} : "
                labelPaint.color = COL_MUTED
                canvas.drawText(prefix, textX, rowY, labelPaint)
                val px = textX + labelPaint.measureText(prefix)
                amtPaint.color = c
                amtPaint.textSize = 48f
                canvas.drawText(LedgerMath.formatMoney(receipt.amount, receipt.currency), px, rowY, amtPaint)
                amtPaint.textSize = 40f
                rowY += rowHeight
            }

            // Prev Bal
            receipt.previousBalance?.let { prev ->
                val pCol = when {
                    prev < -0.0001 -> COL_OUT
                    prev > 0.0001 -> COL_IN
                    else -> COL_MUTED
                }
                drawRowBadge(rowY, pCol, if (prev < -0.0001) "↓" else "↑")
                val prefix = "Prev Bal "
                labelPaint.color = COL_MUTED
                canvas.drawText(prefix, textX, rowY, labelPaint)
                val px = textX + labelPaint.measureText(prefix)
                val balTag = when {
                    prev < -0.0001 -> "(Dr) : "
                    prev > 0.0001 -> "(Cr) : "
                    else -> ": "
                }
                canvas.drawText(balTag, px, rowY, labelPaint)
                val ax = px + labelPaint.measureText(balTag)
                amtPaint.color = pCol
                val sign = if (prev < -0.0001) "−" else ""
                canvas.drawText("$sign${receipt.currency} ${LedgerMath.formatPlain(abs(prev))}", ax, rowY, amtPaint)
                rowY += rowHeight
            }

            // Closing Bal
            val clsCol = when {
                receipt.closingBalance < -0.0001 -> COL_OUT
                receipt.closingBalance > 0.0001 -> COL_IN
                else -> COL_MUTED
            }
            drawRowBadge(rowY, clsCol, if (receipt.closingBalance < -0.0001) "↓" else "↑")
            val clsPrefix = "Cls Bal "
            labelPaint.color = COL_MUTED
            canvas.drawText(clsPrefix, textX, rowY, labelPaint)
            val cpx = textX + labelPaint.measureText(clsPrefix)
            val clsTag = when {
                receipt.closingBalance < -0.0001 -> "(Dr) : "
                receipt.closingBalance > 0.0001 -> "(Cr) : "
                else -> ": "
            }
            canvas.drawText(clsTag, cpx, rowY, labelPaint)
            val cax = cpx + labelPaint.measureText(clsTag)
            amtPaint.color = clsCol
            val clsSign = if (receipt.closingBalance < -0.0001) "−" else ""
            canvas.drawText(
                "$clsSign${receipt.currency} ${LedgerMath.formatPlain(abs(receipt.closingBalance))}",
                cax,
                rowY,
                amtPaint,
            )
            rowY += rowHeight

            // Optional Note
            if (!receipt.note.isNullOrBlank()) {
                drawRowBadge(rowY, COL_ACCENT, "✎")
                labelPaint.color = COL_MUTED
                val prefix = "Note : "
                canvas.drawText(prefix, textX, rowY, labelPaint)
                val nx = textX + labelPaint.measureText(prefix)
                valuePaint.color = COL_INK
                canvas.drawText(receipt.note.take(30), nx, rowY, valuePaint)
            }

            canvas.restore()

            outFile.outputStream().use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            }
            bitmap.recycle()
            outFile
        }

    fun getUri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun viewReceiptImage(context: Context, file: File, onError: (String) -> Unit) {
        try {
            val uri = getUri(context, file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "image/png")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "View Receipt"))
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "No image viewer found.")
        }
    }

    fun shareReceiptViaWhatsApp(
        context: Context,
        file: File,
        receipt: UdhaarReceiptData,
        onNotice: (String) -> Unit,
    ) {
        val uri = getUri(context, file)
        val caption = buildCaption(receipt)
        val waDigits = digitsForWhatsApp(receipt.personPhone)
        val packages = listOf("com.whatsapp", "com.whatsapp.w4b")

        for (pkg in packages) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                setPackage(pkg)
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, caption)
                if (!waDigits.isNullOrBlank()) {
                    putExtra("jid", "$waDigits@s.whatsapp.net")
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                try {
                    context.startActivity(intent)
                    return
                } catch (_: Exception) {
                    // try next option
                }
            }
        }

        // Fallback to standard share menu with actual receipt image + caption
        onNotice("WhatsApp not found — choose an app to share the receipt")
        shareReceiptGeneric(context, file, receipt)
    }

    fun shareReceiptGeneric(context: Context, file: File, receipt: UdhaarReceiptData) {
        val uri = getUri(context, file)
        val caption = buildCaption(receipt)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, caption)
            putExtra(Intent.EXTRA_SUBJECT, "${receipt.personName} - ${receipt.title}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(Intent.createChooser(shareIntent, "Share Receipt"))
        } catch (_: Exception) {
        }
    }

    fun sendSmsReceipt(context: Context, receipt: UdhaarReceiptData, onError: (String) -> Unit) {
        val phone = receipt.personPhone
        if (phone.isNullOrBlank()) {
            onError("Add a phone number first to send SMS")
            return
        }
        val body = buildCaption(receipt).replace("*", "")
        val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phone")).apply {
            putExtra("sms_body", body)
        }
        try {
            context.startActivity(smsIntent)
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Could not open SMS app.")
        }
    }
}
