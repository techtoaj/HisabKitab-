package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

@Keep
@IgnoreExtraProperties
data class LedgerAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val kind: String = AccountKind.CASH.wireName,
    val opening: Double = 0.0,
    val upiId: String? = null,
    val accountHolder: String? = null,
    val accountNumber: String? = null,
    val ifscCode: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun parsedKind(): AccountKind = AccountKind.fromWireName(kind)
    fun hasUpi(): Boolean = !upiId.isNullOrBlank()
    fun hasPaymentDetails(): Boolean =
        !upiId.isNullOrBlank() ||
            !accountHolder.isNullOrBlank() ||
            !accountNumber.isNullOrBlank() ||
            !ifscCode.isNullOrBlank()
}

@Keep
@IgnoreExtraProperties
data class LedgerEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = EntryType.EXPENSE.wireName,
    val amount: Double = 0.0,
    val accountId: String = "",
    val toAccountId: String? = null,
    val person: String? = null,
    val personPhone: String? = null,
    val category: String? = null,
    val date: String = "",
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun parsedType(): EntryType = EntryType.fromWireName(type)
}

@Keep
@IgnoreExtraProperties
data class LedgerContact(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val nameKey: String = "",
    val phone: String? = null,
    val address: String? = null,
    val role: String? = null,
    val reminderDate: String? = null,
    val reminderTime: String? = null,
    val reminderNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun parsedRole(): ContactRole = ContactRole.fromWireName(role)
}

enum class ContactRole(val wireName: String, val label: String) {
    CUSTOMER("customer", "Customer"),
    SUPPLIER("supplier", "Supplier"),
    OTHER("other", "Other");

    companion object {
        fun fromWireName(raw: String?): ContactRole =
            entries.firstOrNull { it.wireName.equals(raw, ignoreCase = true) } ?: CUSTOMER
    }
}

enum class UdhaarSort(val label: String) {
    LATEST_ACTIVITY("Latest activity"),
    HIGHEST_BALANCE("Highest balance"),
    NAME_ASC("Name A\u2013Z"),
}

enum class UdhaarBalanceFilter(val label: String) {
    ALL("All"),
    COLLECT("To collect"),
    PAY("To pay"),
    REMINDERS("Reminders"),
    SETTLED("Settled"),
}

@Keep
@IgnoreExtraProperties
data class UserSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val currency: String = LedgerConstants.DEFAULT_CURRENCY,
    val primaryAccountId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LedgerNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String? = null,
    val body: String = "",
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class AccountKind(val wireName: String, val label: String) {
    CASH("cash", "Cash"),
    BANK("bank", "Bank");

    companion object {
        fun fromWireName(raw: String?): AccountKind =
            entries.firstOrNull { it.wireName == raw } ?: CASH
    }
}

enum class MoneyDirection {
    IN, OUT, FLAT
}

enum class EntryType(
    val wireName: String,
    val label: String,
    val direction: MoneyDirection,
    val accountLabel: String,
    val needsToAccount: Boolean = false,
    val needsPerson: Boolean = false,
    val personPrompt: String = "",
    val categoryGroup: String? = null,
) {
    EXPENSE(
        wireName = "expense",
        label = "Expense",
        direction = MoneyDirection.OUT,
        accountLabel = "Paid from",
        categoryGroup = "expense",
    ),
    INCOME(
        wireName = "income",
        label = "Income",
        direction = MoneyDirection.IN,
        accountLabel = "Received in",
        categoryGroup = "income",
    ),
    TRANSFER(
        wireName = "transfer",
        label = "Transfer",
        direction = MoneyDirection.FLAT,
        accountLabel = "From account",
        needsToAccount = true,
    ),
    LENT(
        wireName = "lent",
        label = "Gave udhaar",
        direction = MoneyDirection.OUT,
        accountLabel = "Paid from",
        needsPerson = true,
        personPrompt = "Who did you lend to?",
    ),
    BORROWED(
        wireName = "borrowed",
        label = "Took udhaar",
        direction = MoneyDirection.IN,
        accountLabel = "Received in",
        needsPerson = true,
        personPrompt = "Who did you borrow from?",
    ),
    GOT_BACK(
        wireName = "got_back",
        label = "Got back",
        direction = MoneyDirection.IN,
        accountLabel = "Received in",
        needsPerson = true,
        personPrompt = "Who paid you back?",
    ),
    PAID_BACK(
        wireName = "paid_back",
        label = "Paid back",
        direction = MoneyDirection.OUT,
        accountLabel = "Paid from",
        needsPerson = true,
        personPrompt = "Who did you pay back?",
    );

    val isUdhaar: Boolean
        get() = needsPerson

    companion object {
        fun fromWireName(raw: String?): EntryType =
            entries.firstOrNull { it.wireName == raw } ?: EXPENSE
    }
}

enum class LedgerTab(val label: String) {
    HOME("Home"),
    ENTRIES("Entries"),
    ACCOUNTS("Accounts"),
    PEOPLE("Udhaar"),
}

enum class LedgerFilter(val wireName: String, val label: String) {
    ALL("all", "All entries"),
    EXPENSE("expense", "Expenses"),
    INCOME("income", "Income"),
    TRANSFER("transfer", "Transfers"),
    UDHAAR("udhaar", "Udhaar"),
}

data class PersonSummary(
    val key: String,
    val name: String,
    val phone: String? = null,
    val address: String? = null,
    val role: ContactRole = ContactRole.CUSTOMER,
    val contactId: String? = null,
    val totalCredit: Double = 0.0,
    val totalDebit: Double = 0.0,
    val balance: Double,
    val lastDate: String,
    val lastTimestampMillis: Long = 0L,
    val entryCount: Int = 0,
    val reminderDate: String? = null,
    val reminderTime: String? = null,
    val reminderNote: String? = null,
) {
    fun hasReminder(): Boolean = !reminderDate.isNullOrBlank()
}

data class MonthStats(
    val income: Double,
    val expense: Double,
    val categories: List<Pair<String, Double>>,
) {
    val left: Double get() = LedgerMath.round2(income - expense)
}

object LedgerConstants {
    const val DEFAULT_CURRENCY = "SAR"
    const val DEFAULT_ACCOUNT_ID = "default_cash"
    const val DEFAULT_ACCOUNT_NAME = "Cash"
    const val MAX_AMOUNT = 1_000_000_000.0
    const val MAX_ACCOUNT_NAME_LEN = 40
    const val MAX_UPI_ID_LEN = 80
    const val MAX_ACCOUNT_HOLDER_LEN = 80
    const val MAX_ACCOUNT_NUMBER_LEN = 34
    const val MAX_IFSC_LEN = 20
    const val MAX_PERSON_LEN = 80
    const val MAX_PHONE_LEN = 25
    const val MAX_ADDRESS_LEN = 120
    const val MAX_NOTE_LEN = 120
    const val MAX_REMINDER_NOTE_LEN = 120
    const val MAX_NOTE_TITLE_LEN = 80
    const val MAX_SCRATCH_NOTE_LEN = 2000

    val CURRENCIES = listOf("SAR", "AED", "PKR", "INR", "USD", "GBP", "EUR")
    val EXPENSE_CATEGORIES = listOf(
        "Food", "Rent", "Bills", "Transport", "Shopping",
        "Health", "Education", "Family", "Other",
    )
    val INCOME_CATEGORIES = listOf("Salary", "Business", "Gift", "Other")
}

object LedgerMath {
    fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0

    fun effectOnAccount(entry: LedgerEntry, accountId: String): Double {
        val amt = entry.amount
        return when (entry.parsedType()) {
            EntryType.INCOME, EntryType.BORROWED, EntryType.GOT_BACK ->
                if (entry.accountId == accountId) amt else 0.0
            EntryType.EXPENSE, EntryType.LENT, EntryType.PAID_BACK ->
                if (entry.accountId == accountId) -amt else 0.0
            EntryType.TRANSFER -> {
                val outDelta = if (entry.accountId == accountId) -amt else 0.0
                val inDelta = if (entry.toAccountId == accountId) amt else 0.0
                outDelta + inDelta
            }
        }
    }

    fun balanceOf(account: LedgerAccount, entries: List<LedgerEntry>): Double {
        var total = account.opening
        for (entry in entries) {
            total += effectOnAccount(entry, account.id)
        }
        return round2(total)
    }

    private fun personDelta(entry: LedgerEntry): Double = when (entry.parsedType()) {
        EntryType.LENT, EntryType.PAID_BACK -> entry.amount
        EntryType.GOT_BACK, EntryType.BORROWED -> -entry.amount
        else -> 0.0
    }

    fun personSummaries(
        entries: List<LedgerEntry>,
        contacts: List<LedgerContact> = emptyList(),
    ): List<PersonSummary> {
        val map = mutableMapOf<String, PersonSummary>()
        for (contact in contacts) {
            val rawName = contact.name.trim()
            if (rawName.isEmpty()) continue
            val key = contact.nameKey.ifBlank { rawName.lowercase(Locale.ROOT) }
            val contactMillis = (contact.updatedAt ?: contact.createdAt)?.toDate()?.time ?: 0L
            map[key] = PersonSummary(
                key = key,
                name = rawName,
                phone = contact.phone?.trim()?.takeIf { it.isNotEmpty() },
                address = contact.address?.trim()?.takeIf { it.isNotEmpty() },
                role = contact.parsedRole(),
                contactId = contact.id.takeIf { it.isNotBlank() },
                totalCredit = 0.0,
                totalDebit = 0.0,
                balance = 0.0,
                lastDate = "",
                lastTimestampMillis = contactMillis,
                entryCount = 0,
                reminderDate = contact.reminderDate?.trim()?.takeIf { it.isNotEmpty() },
                reminderTime = contact.reminderTime?.trim()?.takeIf { it.isNotEmpty() },
                reminderNote = contact.reminderNote?.trim()?.takeIf { it.isNotEmpty() },
            )
        }
        for (entry in entries) {
            val type = entry.parsedType()
            val rawName = entry.person?.trim().orEmpty()
            if (!type.isUdhaar || rawName.isEmpty()) continue
            val key = rawName.lowercase(Locale.ROOT)
            val prev = map[key]
            val delta = personDelta(entry)
            val creditDelta = if (type == EntryType.GOT_BACK || type == EntryType.BORROWED) entry.amount else 0.0
            val debitDelta = if (type == EntryType.LENT || type == EntryType.PAID_BACK) entry.amount else 0.0
            val entryPhone = entry.personPhone?.trim()?.takeIf { it.isNotEmpty() }
            val entryMillis = (entry.createdAt ?: entry.updatedAt)?.toDate()?.time ?: 0L
            if (prev == null) {
                map[key] = PersonSummary(
                    key = key,
                    name = rawName,
                    phone = entryPhone,
                    address = null,
                    role = ContactRole.CUSTOMER,
                    contactId = null,
                    totalCredit = creditDelta,
                    totalDebit = debitDelta,
                    balance = delta,
                    lastDate = entry.date,
                    lastTimestampMillis = entryMillis,
                    entryCount = 1,
                )
            } else {
                val isNewer = entry.date > prev.lastDate ||
                    (entry.date == prev.lastDate && entryMillis >= prev.lastTimestampMillis)
                val newerName = if (isNewer && prev.contactId == null) rawName else prev.name
                val newerDate = if (entry.date >= prev.lastDate) entry.date else prev.lastDate
                val newerMillis = when {
                    entry.date > prev.lastDate -> entryMillis
                    entry.date == prev.lastDate -> maxOf(prev.lastTimestampMillis, entryMillis)
                    else -> prev.lastTimestampMillis
                }
                val bestPhone = prev.phone ?: entryPhone
                map[key] = prev.copy(
                    name = newerName,
                    phone = bestPhone,
                    totalCredit = prev.totalCredit + creditDelta,
                    totalDebit = prev.totalDebit + debitDelta,
                    balance = prev.balance + delta,
                    lastDate = newerDate,
                    lastTimestampMillis = newerMillis,
                    entryCount = prev.entryCount + 1,
                )
            }
        }
        return map.values
            .map {
                it.copy(
                    totalCredit = round2(it.totalCredit),
                    totalDebit = round2(it.totalDebit),
                    balance = round2(it.balance),
                )
            }
            .sortedWith(
                compareByDescending<PersonSummary> { it.lastDate }
                    .thenByDescending { it.lastTimestampMillis }
                    .thenByDescending { abs(it.balance) }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
            )
    }

    fun sortEntriesDescending(entries: List<LedgerEntry>): List<LedgerEntry> =
        entries.sortedWith(
            compareByDescending<LedgerEntry> { it.date }
                .thenByDescending { it.createdAt?.seconds ?: 0L }
                .thenByDescending { it.createdAt?.nanoseconds ?: 0 }
        )

    fun monthStats(entries: List<LedgerEntry>, yearMonth: String): MonthStats {
        var inc = 0.0
        var exp = 0.0
        val catMap = mutableMapOf<String, Double>()
        for (entry in entries) {
            if (!entry.date.startsWith(yearMonth)) continue
            when (entry.parsedType()) {
                EntryType.INCOME -> inc += entry.amount
                EntryType.EXPENSE -> {
                    exp += entry.amount
                    val cat = entry.category?.takeIf { it.isNotBlank() } ?: "Other"
                    catMap[cat] = (catMap[cat] ?: 0.0) + entry.amount
                }
                else -> Unit
            }
        }
        val sortedCats = catMap.entries
            .map { it.key to round2(it.value) }
            .sortedByDescending { it.second }
        return MonthStats(
            income = round2(inc),
            expense = round2(exp),
            categories = sortedCats,
        )
    }

    fun formatPlain(value: Double): String {
        val absValue = abs(value)
        val hasCents = ((absValue * 100.0).roundToLong() % 100L) != 0L
        val fmt = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = if (hasCents) 2 else 0
            maximumFractionDigits = 2
            isGroupingUsed = true
        }
        return fmt.format(absValue)
    }

    fun formatMoney(value: Double, currency: String): String {
        val prefix = if (value < -0.0001) "\u2212" else ""
        return "$prefix$currency ${formatPlain(value)}"
    }

    fun formatSignedPlain(value: Double): String {
        val prefix = if (value < -0.0001) "\u2212" else ""
        return "$prefix${formatPlain(value)}"
    }

    fun todayIso(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun currentYearMonth(): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    fun shiftYearMonth(ym: String, deltaMonths: Int): String {
        val parts = ym.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return currentYearMonth()
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun formatMonthLabel(ym: String): String {
        val parts = ym.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return ym
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month, 1)
        }
        return SimpleDateFormat("MMMM yyyy", Locale.UK).format(cal.time)
    }

    fun formatDayLabel(isoDate: String): String {
        return try {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(isoDate) ?: return isoDate
            SimpleDateFormat("EEE, d MMM", Locale.UK).format(parsed)
        } catch (_: Exception) {
            isoDate
        }
    }

    fun formatKhataDate(isoDate: String): String {
        if (isoDate.isBlank()) return ""
        return try {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(isoDate) ?: return isoDate
            SimpleDateFormat("dd/MM/yyyy", Locale.US).format(parsed)
        } catch (_: Exception) {
            isoDate
        }
    }

    fun formatTimeLabel(millis: Long): String {
        if (millis <= 0L) return ""
        return try {
            SimpleDateFormat("hh:mm a", Locale.US).format(Date(millis)).lowercase(Locale.US)
        } catch (_: Exception) {
            ""
        }
    }

    fun millisToIso(millis: Long): String {
        val cal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = millis
        }
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun isoToUtcMillis(isoDate: String): Long? {
        return try {
            val parts = isoDate.split("-")
            if (parts.size != 3) return null
            val cal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
            }
            cal.timeInMillis
        } catch (_: Exception) {
            null
        }
    }
}
