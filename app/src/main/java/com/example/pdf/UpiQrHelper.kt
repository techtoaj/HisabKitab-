package com.example.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.BankPaymentSpec
import com.example.data.LedgerAccount
import com.example.data.LedgerMath
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object UpiQrHelper {
    private const val STANDEE_W = 1080
    private val COL_BG = Color.parseColor("#E9EFF8")
    private val COL_HERO_START = Color.parseColor("#0B2545")
    private val COL_HERO_END = Color.parseColor("#0E5E6F")
    private val COL_INK = Color.parseColor("#0F1B2D")
    private val COL_MUTED = Color.parseColor("#5A6B82")
    private val COL_ACCENT = Color.parseColor("#1355C4")
    private val COL_SOFT_BG = Color.parseColor("#F3F6FB")
    private val COL_LINE = Color.parseColor("#DCE4F0")

    fun buildQrPayload(
        account: LedgerAccount,
        currency: String,
        amount: Double? = null,
        note: String? = null,
    ): String {
        if (!account.hasPaymentDetails()) return ""
        return BankPaymentSpec.forCurrency(currency).buildQrPayload(account, amount, note)
    }

    fun generateQrBitmap(content: String, sizePx: Int = 720): Bitmap? {
        if (content.isBlank()) return null
        return runCatching {
            val hints = mapOf(
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.MARGIN to 1,
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val pixels = IntArray(sizePx * sizePx)
            val dark = Color.parseColor("#0B2545")
            val light = Color.WHITE
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix.get(x, y)) dark else light
                }
            }
            Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            }
        }.getOrNull()
    }

    fun formatBankDetailsText(
        account: LedgerAccount,
        currency: String,
        amount: Double? = null,
        note: String? = null,
    ): String = BankPaymentSpec.forCurrency(currency).formatPaymentText(account, amount, note)

    suspend fun renderStandeeToCachePng(
        context: Context,
        account: LedgerAccount,
        currency: String,
        amount: Double? = null,
        note: String? = null,
    ): File = withContext(Dispatchers.IO) {
        val spec = BankPaymentSpec.forCurrency(currency)
        val safeName = account.name.replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_').ifBlank { "Bank" }
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val outFile = File(dir, "PaymentQR_${safeName}_${System.currentTimeMillis()}.png")

        val soraBold = ResourcesCompat.getFont(context, R.font.sora)
            ?.let { Typeface.create(it, Typeface.BOLD) }
            ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        val bodyReg = ResourcesCompat.getFont(context, R.font.plus_jakarta_sans)
            ?: Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        val bodyBold = ResourcesCompat.getFont(context, R.font.plus_jakarta_sans)
            ?.let { Typeface.create(it, Typeface.BOLD) }
            ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        val monoBold = ResourcesCompat.getFont(context, R.font.jetbrains_mono)
            ?.let { Typeface.create(it, Typeface.BOLD) }
            ?: Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)

        val hasAmount = amount != null && amount > 0.0
        val hasQr = account.hasPaymentDetails()
        val hasInstant = !account.upiId.isNullOrBlank()
        val hasBankNums = !account.accountNumber.isNullOrBlank() || !account.ifscCode.isNullOrBlank()
        val cardHeight = 250f +
            (if (hasQr) 660f else 100f) +
            (if (hasInstant) 96f else 0f) +
            (if (hasAmount) 88f else 0f) +
            (if (hasBankNums) 150f else 0f) +
            110f
        val totalHeight = (cardHeight + 96f).toInt()

        val bitmap = Bitmap.createBitmap(STANDEE_W, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(COL_BG)

        val cardRect = RectF(48f, 48f, STANDEE_W - 48f, 48f + cardHeight)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            setShadowLayer(22f, 0f, 10f, Color.argb(40, 11, 37, 69))
        }
        canvas.drawRoundRect(cardRect, 40f, 40f, cardPaint)

        // Header gradient band
        val headerRect = RectF(48f, 48f, STANDEE_W - 48f, 268f)
        val headerPath = android.graphics.Path().apply {
            addRoundRect(
                headerRect,
                floatArrayOf(40f, 40f, 40f, 40f, 0f, 0f, 0f, 0f),
                android.graphics.Path.Direction.CW,
            )
        }
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                48f, 48f, STANDEE_W - 48f, 268f,
                COL_HERO_START, COL_HERO_END, Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(headerPath, headerPaint)

        val logoBmp = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.app_logo)
        }.getOrNull()
        val logoSize = 96
        if (logoBmp != null) {
            val lRect = RectF(96f, 88f, 96f + logoSize, 88f + logoSize)
            canvas.drawRoundRect(lRect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            val dest = RectF(104f, 96f, 96f + logoSize - 8f, 88f + logoSize - 8f)
            canvas.drawBitmap(logoBmp, null, dest, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        }

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = soraBold
            color = Color.WHITE
            textSize = 46f
        }
        canvas.drawText("Hisaab Kitaab", 220f, 134f, brandPaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bodyReg
            color = Color.parseColor("#B8D4E8")
            textSize = 27f
        }
        val holder = account.accountHolder?.takeIf { it.isNotBlank() } ?: account.name
        canvas.drawText(
            "${holder.take(26)} · ${account.name.take(18)} (${spec.countryName})",
            220f,
            174f,
            subPaint,
        )

        var y = 310f
        if (hasAmount) {
            val badgeRect = RectF(220f, y - 22f, STANDEE_W - 220f, y + 52f)
            canvas.drawRoundRect(badgeRect, 36f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#DDEAFF") })
            val amtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = monoBold
                color = COL_ACCENT
                textSize = 38f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("Pay ${spec.currency} ${LedgerMath.formatPlain(amount!!)}", STANDEE_W / 2f, y + 28f, amtPaint)
            y += 90f
        }

        if (hasQr) {
            val payload = buildQrPayload(account, spec.currency, amount, note)
            val qrBmp = generateQrBitmap(payload, 600)
            if (qrBmp != null) {
                val qrBox = RectF(230f, y, STANDEE_W - 230f, y + 620f)
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 4f
                    color = COL_LINE
                }
                canvas.drawRoundRect(qrBox, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                canvas.drawRoundRect(qrBox, 28f, 28f, borderPaint)
                canvas.drawBitmap(qrBmp, null, RectF(250f, y + 20f, STANDEE_W - 250f, y + 600f), null)
                qrBmp.recycle()
            }
            y += 660f
        }

        if (hasInstant) {
            val upiBg = RectF(110f, y, STANDEE_W - 110f, y + 72f)
            canvas.drawRoundRect(upiBg, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COL_SOFT_BG })
            val upiTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = monoBold
                color = COL_INK
                textSize = 30f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(
                "${spec.shortInstantLabel()}: ${account.upiId}",
                STANDEE_W / 2f,
                y + 47f,
                upiTextPaint,
            )
            y += 96f
        }

        if (hasBankNums) {
            val bankBox = RectF(110f, y, STANDEE_W - 110f, y + 126f)
            canvas.drawRoundRect(bankBox, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COL_SOFT_BG })
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bodyBold
                color = COL_MUTED
                textSize = 24f
            }
            val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = monoBold
                color = COL_INK
                textSize = 28f
            }
            var by = y + 48f
            account.accountNumber?.takeIf { it.isNotBlank() }?.let { accNo ->
                val lbl = "${spec.shortAccountLabel()}: "
                canvas.drawText(lbl, 146f, by, labelPaint)
                val lx = 146f + labelPaint.measureText(lbl)
                canvas.drawText(accNo.take(30), lx, by, valPaint)
                by += 48f
            }
            account.ifscCode?.takeIf { it.isNotBlank() }?.let { code ->
                val lbl = "${spec.shortCodeLabel()}: "
                canvas.drawText(lbl, 146f, by, labelPaint)
                val lx = 146f + labelPaint.measureText(lbl)
                canvas.drawText(code, lx, by, valPaint)
            }
            y += 150f
        }

        val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bodyReg
            color = COL_MUTED
            textSize = 25f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(spec.standeeFooter, STANDEE_W / 2f, cardRect.bottom - 42f, footPaint)

        outFile.outputStream().use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
        bitmap.recycle()
        outFile
    }

    fun launchUpiPaymentApp(
        context: Context,
        upiUri: String,
        onError: (String) -> Unit,
    ) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(upiUri))
        try {
            context.startActivity(Intent.createChooser(intent, "Pay via UPI app"))
        } catch (_: Exception) {
            onError("No UPI payment app found on this device.")
        }
    }

    fun shareStandeeViaWhatsApp(
        context: Context,
        file: File,
        account: LedgerAccount,
        currency: String,
        amount: Double?,
        note: String?,
        targetPhone: String? = null,
        onNotice: (String) -> Unit,
    ) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val caption = formatBankDetailsText(account, currency, amount, note)
        val waDigits = targetPhone?.filter { it.isDigit() }?.let {
            when {
                it.length == 10 && currency.equals("INR", ignoreCase = true) -> "91$it"
                it.length >= 10 -> it
                else -> null
            }
        }
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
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
                }
            }
        }
        onNotice("WhatsApp not found — choose an app to share the QR card")
        shareStandeeGeneric(context, file, account, currency, amount, note)
    }

    fun shareStandeeGeneric(
        context: Context,
        file: File,
        account: LedgerAccount,
        currency: String,
        amount: Double?,
        note: String?,
    ) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val caption = formatBankDetailsText(account, currency, amount, note)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, caption)
            putExtra(Intent.EXTRA_SUBJECT, "${account.name} - Payment QR")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(Intent.createChooser(shareIntent, "Share Payment QR"))
        } catch (_: Exception) {
        }
    }
}
