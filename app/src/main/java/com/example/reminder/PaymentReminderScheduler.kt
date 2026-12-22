package com.example.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.LedgerMath
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

object PaymentReminderHelper {
    const val CHANNEL_ID = "payment_collection_reminders"
    private const val CHANNEL_NAME = "Payment Collection Reminders"
    private const val EXTRA_PERSON_KEY = "extra_person_key"
    private const val EXTRA_PERSON_NAME = "extra_person_name"
    private const val EXTRA_AMOUNT_LABEL = "extra_amount_label"
    private const val EXTRA_NOTE = "extra_note"
    private const val DEFAULT_HOUR = 10
    private const val DEFAULT_MINUTE = 0

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "Alerts you when an udhaar payment collection is due."
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun reminderIdFor(personKey: String): Int {
        val raw = personKey.trim().lowercase(Locale.ROOT).hashCode()
        return if (raw == Int.MIN_VALUE) 1001 else (abs(raw) % 1_000_000) + 1000
    }

    fun parseHourMinute(timeHm: String?): Pair<Int, Int> {
        val parts = timeHm?.trim()?.split(":")
        val h = parts?.getOrNull(0)?.toIntOrNull()?.takeIf { it in 0..23 } ?: DEFAULT_HOUR
        val m = parts?.getOrNull(1)?.toIntOrNull()?.takeIf { it in 0..59 } ?: DEFAULT_MINUTE
        return h to m
    }

    fun formatTime24(hour: Int, minute: Int): String =
        String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    fun formatTime12(timeHm: String?): String {
        val (h, m) = parseHourMinute(timeHm)
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, h)
            set(Calendar.MINUTE, m)
        }
        return SimpleDateFormat("h:mm a", Locale.US).format(cal.time)
    }

    fun addDaysToToday(days: Int): String {
        val cal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, days)
        }
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun daysFromToday(dateIso: String?): Int? {
        if (dateIso.isNullOrBlank()) return null
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val target = fmt.parse(dateIso) ?: return null
            val today = fmt.parse(LedgerMath.todayIso()) ?: return null
            val diffMs = target.time - today.time
            TimeUnit.MILLISECONDS.toDays(diffMs).toInt()
        } catch (_: Exception) {
            null
        }
    }

    fun isOverdue(dateIso: String?): Boolean {
        val days = daysFromToday(dateIso) ?: return false
        return days < 0
    }

    fun isDueToday(dateIso: String?): Boolean = daysFromToday(dateIso) == 0

    fun formatShortBadge(dateIso: String, timeHm: String? = null): String {
        val days = daysFromToday(dateIso)
        return when {
            days == null -> dateIso
            days < 0 -> "Overdue · ${LedgerMath.formatDayLabel(dateIso).substringAfter(", ")}"
            days == 0 -> "Today · ${formatTime12(timeHm)}"
            days == 1 -> "Tomorrow"
            else -> LedgerMath.formatDayLabel(dateIso).substringAfter(", ")
        }
    }

    fun formatFullLabel(dateIso: String, timeHm: String?): String {
        val timePart = formatTime12(timeHm)
        val days = daysFromToday(dateIso)
        val datePart = when (days) {
            0 -> "Today"
            1 -> "Tomorrow"
            -1 -> "Yesterday"
            else -> LedgerMath.formatDayLabel(dateIso)
        }
        return "$datePart · $timePart"
    }

    fun computeTriggerMillis(dateIso: String, timeHm: String?): Long? {
        val parts = dateIso.trim().split("-")
        if (parts.size != 3) return null
        val year = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        val day = parts[2].toIntOrNull() ?: return null
        val (hour, minute) = parseHourMinute(timeHm)
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun schedule(
        context: Context,
        personKey: String,
        personName: String,
        pendingAmount: Double,
        currency: String,
        dateIso: String,
        timeHm: String?,
        note: String?,
    ): Boolean {
        ensureChannel(context)
        val triggerMs = computeTriggerMillis(dateIso, timeHm) ?: return false
        val now = System.currentTimeMillis()
        // If user selected today with a slightly past time, don't fail silently — fire soon (not in past)
        if (triggerMs <= now - 60_000L) {
            return false
        }
        val effectiveTrigger = maxOf(triggerMs, now + 5_000L)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val amountLabel = if (pendingAmount > 0.0001) {
            LedgerMath.formatMoney(pendingAmount, currency)
        } else {
            ""
        }
        val intent = Intent(context, PaymentReminderReceiver::class.java).apply {
            putExtra(EXTRA_PERSON_KEY, personKey)
            putExtra(EXTRA_PERSON_NAME, personName)
            putExtra(EXTRA_AMOUNT_LABEL, amountLabel)
            putExtra(EXTRA_NOTE, note?.trim().orEmpty())
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            reminderIdFor(personKey),
            intent,
            flags,
        )
        return try {
            // Inexact allow-while-idle alarm avoids restricted exact-alarm permissions on Play Store
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                effectiveTrigger,
                pendingIntent,
            )
            true
        } catch (_: SecurityException) {
            alarmManager.set(AlarmManager.RTC_WAKEUP, effectiveTrigger, pendingIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun cancel(context: Context, personKey: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, PaymentReminderReceiver::class.java)
        val flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        val existing = PendingIntent.getBroadcast(
            context,
            reminderIdFor(personKey),
            intent,
            flags,
        )
        if (existing != null) {
            alarmManager.cancel(existing)
            existing.cancel()
        }
    }

    fun buildCollectionMessage(
        personName: String,
        balance: Double,
        currency: String,
        reminderDate: String?,
        note: String?,
    ): String = buildString {
        appendLine("Assalamu Alaikum / Namaste $personName,")
        appendLine()
        if (balance > 0.0001) {
            append("Friendly payment reminder: your pending balance is ")
            append(LedgerMath.formatMoney(balance, currency))
            if (!reminderDate.isNullOrBlank()) {
                append(" (due ${LedgerMath.formatDayLabel(reminderDate)})")
            }
            appendLine(".")
        } else {
            append("Friendly reminder regarding our account")
            if (!reminderDate.isNullOrBlank()) {
                append(" for ${LedgerMath.formatDayLabel(reminderDate)}")
            }
            appendLine(".")
        }
        note?.trim()?.takeIf { it.isNotEmpty() }?.let {
            appendLine("Note: $it")
        }
        appendLine()
        append("Please share payment confirmation once done. Thank you!")
    }.trim()

    private fun normalizeDigitsForWhatsApp(phone: String?, currency: String): String? {
        if (phone.isNullOrBlank()) return null
        val digits = phone.filter { it.isDigit() }
        return when {
            digits.length == 10 && currency.equals("INR", ignoreCase = true) -> "91$digits"
            digits.length >= 10 -> digits
            else -> null
        }
    }

    fun sendWhatsAppReminder(
        context: Context,
        phone: String?,
        message: String,
        currency: String,
        onNotice: (String) -> Unit,
    ) {
        val waDigits = normalizeDigitsForWhatsApp(phone, currency)
        val encoded = Uri.encode(message)
        if (!waDigits.isNullOrBlank()) {
            val waUrlIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$waDigits?text=$encoded"))
            for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
                val pkgIntent = Intent(waUrlIntent).setPackage(pkg)
                if (pkgIntent.resolveActivity(context.packageManager) != null) {
                    try {
                        context.startActivity(pkgIntent)
                        return
                    } catch (_: Exception) {
                    }
                }
            }
        }
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                setPackage(pkg)
                putExtra(Intent.EXTRA_TEXT, message)
                if (!waDigits.isNullOrBlank()) {
                    putExtra("jid", "$waDigits@s.whatsapp.net")
                }
            }
            if (sendIntent.resolveActivity(context.packageManager) != null) {
                try {
                    context.startActivity(sendIntent)
                    return
                } catch (_: Exception) {
                }
            }
        }
        onNotice("WhatsApp not found — choose an app to send the reminder")
        val fallback = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        try {
            context.startActivity(Intent.createChooser(fallback, "Send payment reminder"))
        } catch (_: Exception) {
        }
    }

    fun sendSmsReminder(
        context: Context,
        phone: String?,
        message: String,
        onError: (String) -> Unit,
    ) {
        if (phone.isNullOrBlank()) {
            onError("Add a phone number first to send SMS")
            return
        }
        val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${phone.trim()}")).apply {
            putExtra("sms_body", message)
        }
        try {
            context.startActivity(smsIntent)
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Could not open SMS app.")
        }
    }

    internal fun showNotificationNow(
        context: Context,
        personKey: String,
        personName: String,
        amountLabel: String,
        note: String,
    ) {
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            reminderIdFor(personKey),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val body = buildString {
            if (amountLabel.isNotBlank()) {
                append("Collect $amountLabel from $personName")
            } else {
                append("Follow up with $personName for payment")
            }
            if (note.isNotBlank()) {
                append(" · $note")
            }
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Payment Collection Reminder")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(reminderIdFor(personKey), notification)
        }
    }
}

class PaymentReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val personKey = intent.getStringExtra("extra_person_key") ?: return
        val personName = intent.getStringExtra("extra_person_name")?.takeIf { it.isNotBlank() } ?: "Customer"
        val amountLabel = intent.getStringExtra("extra_amount_label").orEmpty()
        val note = intent.getStringExtra("extra_note").orEmpty()
        PaymentReminderHelper.showNotificationNow(
            context = context,
            personKey = personKey,
            personName = personName,
            amountLabel = amountLabel,
            note = note,
        )
    }
}
