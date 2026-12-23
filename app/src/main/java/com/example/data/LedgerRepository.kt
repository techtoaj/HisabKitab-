package com.example.data

import android.content.Context
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LedgerRepository(
    private val dao: LedgerDao,
) {
    constructor(context: Context) : this(LedgerDatabase.getInstance(context).ledgerDao())

    private fun newId(): String = UUID.randomUUID().toString()

    private fun nowMillis(): Long = System.currentTimeMillis()

    fun observeAccounts(): Flow<List<LedgerAccount>> = dao.observeAccounts()

    fun observeEntries(): Flow<List<LedgerEntry>> = dao.observeEntries()

    fun observeContacts(): Flow<List<LedgerContact>> = dao.observeContacts()

    fun observeNotes(): Flow<List<LedgerNote>> = dao.observeNotes()

    fun observeSettings(): Flow<UserSettings> =
        dao.observeSettings(LedgerConstants.SETTINGS_ID).map { stored ->
            val rawCurrency = stored?.currency
            val currency = if (rawCurrency != null && rawCurrency in LedgerConstants.CURRENCIES) {
                rawCurrency
            } else {
                LedgerConstants.DEFAULT_CURRENCY
            }
            UserSettings(
                id = LedgerConstants.SETTINGS_ID,
                userId = LedgerConstants.LOCAL_USER_ID,
                currency = currency,
                primaryAccountId = stored?.primaryAccountId?.takeIf { it.isNotBlank() },
                createdAt = stored?.createdAt,
                updatedAt = stored?.updatedAt,
            )
        }

    suspend fun ensureDefaultAccount(): Result<Unit> = runCatching {
        if (dao.countAccounts() > 0) return@runCatching
        val now = nowMillis()
        dao.upsertAccount(
            LedgerAccount(
                id = LedgerConstants.DEFAULT_ACCOUNT_ID,
                userId = LedgerConstants.LOCAL_USER_ID,
                name = LedgerConstants.DEFAULT_ACCOUNT_NAME,
                kind = AccountKind.CASH.wireName,
                opening = 0.0,
                createdAt = now,
                updatedAt = now,
            )
        )
    }.rethrowCancellation()

    suspend fun saveAccount(
        accountId: String?,
        name: String,
        kind: AccountKind,
        opening: Double,
        upiId: String? = null,
        accountHolder: String? = null,
        accountNumber: String? = null,
        ifscCode: String? = null,
    ): Result<Unit> = runCatching {
        val trimmedName = name.trim()
        val cleanUpi = if (kind == AccountKind.BANK) upiId?.trim()?.takeIf { it.isNotEmpty() } else null
        val cleanHolder = if (kind == AccountKind.BANK) accountHolder?.trim()?.takeIf { it.isNotEmpty() } else null
        val cleanAccNo = if (kind == AccountKind.BANK) accountNumber?.trim()?.takeIf { it.isNotEmpty() } else null
        val cleanIfsc = if (kind == AccountKind.BANK) ifscCode?.trim()?.uppercase()?.takeIf { it.isNotEmpty() } else null

        require(trimmedName.isNotEmpty() && trimmedName.length <= LedgerConstants.MAX_ACCOUNT_NAME_LEN) {
            "Account name must be 1 to ${LedgerConstants.MAX_ACCOUNT_NAME_LEN} characters."
        }
        require(opening.isFinite() && opening in -LedgerConstants.MAX_AMOUNT..LedgerConstants.MAX_AMOUNT) {
            "Enter a valid starting balance."
        }
        if (cleanUpi != null) {
            require(cleanUpi.length <= LedgerConstants.MAX_UPI_ID_LEN) {
                "UPI ID must be ${LedgerConstants.MAX_UPI_ID_LEN} characters or fewer."
            }
        }
        if (cleanHolder != null) {
            require(cleanHolder.length <= LedgerConstants.MAX_ACCOUNT_HOLDER_LEN) {
                "Account holder name must be ${LedgerConstants.MAX_ACCOUNT_HOLDER_LEN} characters or fewer."
            }
        }
        if (cleanAccNo != null) {
            require(cleanAccNo.length <= LedgerConstants.MAX_ACCOUNT_NUMBER_LEN) {
                "Account number must be ${LedgerConstants.MAX_ACCOUNT_NUMBER_LEN} characters or fewer."
            }
        }
        if (cleanIfsc != null) {
            require(cleanIfsc.length <= LedgerConstants.MAX_IFSC_LEN) {
                "IFSC / routing code must be ${LedgerConstants.MAX_IFSC_LEN} characters or fewer."
            }
        }

        val now = nowMillis()
        val existing = if (!accountId.isNullOrBlank()) dao.getAccountById(accountId) else null
        dao.upsertAccount(
            LedgerAccount(
                id = existing?.id ?: accountId?.takeIf { it.isNotBlank() } ?: newId(),
                userId = LedgerConstants.LOCAL_USER_ID,
                name = trimmedName,
                kind = kind.wireName,
                opening = LedgerMath.round2(opening),
                upiId = cleanUpi,
                accountHolder = cleanHolder,
                accountNumber = cleanAccNo,
                ifscCode = cleanIfsc,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
            )
        )
    }.rethrowCancellation()

    suspend fun deleteAccount(accountId: String): Result<Unit> = runCatching {
        require(accountId.isNotBlank()) { "Account ID missing." }
        dao.deleteAccount(accountId)
    }.rethrowCancellation()

    suspend fun upsertContact(
        contactId: String?,
        name: String,
        phone: String?,
        address: String? = null,
        role: ContactRole = ContactRole.CUSTOMER,
        preserveExistingDetails: Boolean = false,
    ): Result<Unit> = runCatching {
        val trimmedName = name.trim().replace(Regex("\\s+"), " ")
        val trimmedPhone = phone?.trim()?.takeIf { it.isNotEmpty() }
        val trimmedAddress = address?.trim()?.takeIf { it.isNotEmpty() }
        require(trimmedName.isNotEmpty() && trimmedName.length <= LedgerConstants.MAX_PERSON_LEN) {
            "Enter the person\u2019s name."
        }
        if (trimmedPhone != null) {
            require(trimmedPhone.length <= LedgerConstants.MAX_PHONE_LEN) {
                "Phone number must be ${LedgerConstants.MAX_PHONE_LEN} characters or fewer."
            }
        }
        if (trimmedAddress != null) {
            require(trimmedAddress.length <= LedgerConstants.MAX_ADDRESS_LEN) {
                "Address must be ${LedgerConstants.MAX_ADDRESS_LEN} characters or fewer."
            }
        }
        val now = nowMillis()
        val existing = if (!contactId.isNullOrBlank()) dao.getContactById(contactId) else null
        dao.upsertContact(
            LedgerContact(
                id = existing?.id ?: contactId?.takeIf { it.isNotBlank() } ?: newId(),
                userId = LedgerConstants.LOCAL_USER_ID,
                name = trimmedName,
                nameKey = trimmedName.lowercase(),
                phone = trimmedPhone ?: if (preserveExistingDetails) existing?.phone else null,
                address = if (preserveExistingDetails) existing?.address else trimmedAddress,
                role = if (preserveExistingDetails && existing != null) existing.role else role.wireName,
                reminderDate = existing?.reminderDate,
                reminderTime = existing?.reminderTime,
                reminderNote = existing?.reminderNote,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
            )
        )
    }.rethrowCancellation()

    suspend fun saveCollectionReminder(
        contactId: String?,
        name: String,
        phone: String?,
        address: String?,
        role: ContactRole,
        reminderDate: String?,
        reminderTime: String?,
        reminderNote: String?,
    ): Result<Unit> = runCatching {
        val trimmedName = name.trim().replace(Regex("\\s+"), " ")
        val cleanDate = reminderDate?.trim()?.takeIf { it.isNotEmpty() }
        val cleanTime = reminderTime?.trim()?.takeIf { it.isNotEmpty() }
        val cleanNote = reminderNote?.trim()?.takeIf { it.isNotEmpty() }?.take(LedgerConstants.MAX_REMINDER_NOTE_LEN)
        require(trimmedName.isNotEmpty() && trimmedName.length <= LedgerConstants.MAX_PERSON_LEN) {
            "Enter the person\u2019s name."
        }
        if (cleanDate != null) {
            require(cleanDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) {
                "Pick a valid reminder date."
            }
        }
        if (cleanTime != null) {
            require(cleanTime.matches(Regex("^\\d{2}:\\d{2}$"))) {
                "Pick a valid reminder time."
            }
        }
        val now = nowMillis()
        val existing = if (!contactId.isNullOrBlank()) dao.getContactById(contactId) else null
        dao.upsertContact(
            LedgerContact(
                id = existing?.id ?: contactId?.takeIf { it.isNotBlank() } ?: newId(),
                userId = LedgerConstants.LOCAL_USER_ID,
                name = existing?.name ?: trimmedName,
                nameKey = existing?.nameKey ?: trimmedName.lowercase(),
                phone = existing?.phone ?: phone?.trim()?.takeIf { it.isNotEmpty() },
                address = existing?.address ?: address?.trim()?.takeIf { it.isNotEmpty() },
                role = existing?.role ?: role.wireName,
                reminderDate = cleanDate,
                reminderTime = if (cleanDate != null) cleanTime else null,
                reminderNote = if (cleanDate != null) cleanNote else null,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
            )
        )
    }.rethrowCancellation()

    suspend fun addEntry(
        type: EntryType,
        amount: Double,
        accountId: String,
        toAccountId: String?,
        person: String?,
        personPhone: String? = null,
        category: String?,
        date: String,
        note: String?,
    ): Result<Unit> = runCatching {
        val roundedAmount = LedgerMath.round2(amount)
        require(roundedAmount > 0.0 && roundedAmount <= LedgerConstants.MAX_AMOUNT) {
            "Enter an amount greater than zero."
        }
        require(accountId.isNotBlank()) { "Choose an account." }
        require(date.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) { "Pick a valid date." }

        val normalizedPerson = person?.trim()?.replace(Regex("\\s+"), " ")?.takeIf { it.isNotEmpty() }
        val normalizedPhone = personPhone?.trim()?.takeIf { it.isNotEmpty() }
        val normalizedNote = note?.trim()?.takeIf { it.isNotEmpty() }?.take(LedgerConstants.MAX_NOTE_LEN)
        val normalizedCategory = category?.trim()?.takeIf { it.isNotEmpty() }
        val normalizedToAccount = toAccountId?.takeIf { it.isNotBlank() }

        if (type.needsToAccount) {
            require(normalizedToAccount != null && normalizedToAccount != accountId) {
                "Choose two different accounts."
            }
        }
        if (type.needsPerson) {
            require(normalizedPerson != null && normalizedPerson.length <= LedgerConstants.MAX_PERSON_LEN) {
                "Enter the person\u2019s name."
            }
            if (normalizedPhone != null) {
                require(normalizedPhone.length <= LedgerConstants.MAX_PHONE_LEN) {
                    "Phone number must be ${LedgerConstants.MAX_PHONE_LEN} characters or fewer."
                }
            }
        }

        val now = nowMillis()
        dao.insertEntry(
            LedgerEntry(
                id = newId(),
                userId = LedgerConstants.LOCAL_USER_ID,
                type = type.wireName,
                amount = roundedAmount,
                accountId = accountId,
                toAccountId = if (type.needsToAccount) normalizedToAccount else null,
                person = if (type.needsPerson) normalizedPerson else null,
                personPhone = if (type.needsPerson) normalizedPhone else null,
                category = if (type.categoryGroup != null) normalizedCategory else null,
                date = date,
                note = normalizedNote,
                createdAt = now,
                updatedAt = now,
            )
        )
    }.rethrowCancellation()

    suspend fun deleteEntry(entryId: String): Result<Unit> = runCatching {
        require(entryId.isNotBlank()) { "Entry ID missing." }
        dao.deleteEntry(entryId)
    }.rethrowCancellation()

    suspend fun saveCurrency(currency: String): Result<Unit> = runCatching {
        require(currency in LedgerConstants.CURRENCIES) { "Unsupported currency." }
        val now = nowMillis()
        val existing = dao.getSettings(LedgerConstants.SETTINGS_ID)
        dao.upsertSettings(
            UserSettings(
                id = LedgerConstants.SETTINGS_ID,
                userId = LedgerConstants.LOCAL_USER_ID,
                currency = currency,
                primaryAccountId = existing?.primaryAccountId,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
            )
        )
    }.rethrowCancellation()

    suspend fun savePrimaryAccount(accountId: String): Result<Unit> = runCatching {
        require(accountId.isNotBlank()) { "Choose a valid account." }
        val now = nowMillis()
        val existing = dao.getSettings(LedgerConstants.SETTINGS_ID)
        dao.upsertSettings(
            UserSettings(
                id = LedgerConstants.SETTINGS_ID,
                userId = LedgerConstants.LOCAL_USER_ID,
                currency = existing?.currency ?: LedgerConstants.DEFAULT_CURRENCY,
                primaryAccountId = accountId,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
            )
        )
    }.rethrowCancellation()

    suspend fun saveNote(
        noteId: String?,
        title: String?,
        body: String,
        pinned: Boolean = false,
    ): Result<Unit> = runCatching {
        val cleanTitle = title?.trim()?.takeIf { it.isNotEmpty() }
        val cleanBody = body.trim()
        require(cleanBody.isNotEmpty() && cleanBody.length <= LedgerConstants.MAX_SCRATCH_NOTE_LEN) {
            "Note cannot be empty (max ${LedgerConstants.MAX_SCRATCH_NOTE_LEN} chars)."
        }
        if (cleanTitle != null) {
            require(cleanTitle.length <= LedgerConstants.MAX_NOTE_TITLE_LEN) {
                "Title must be ${LedgerConstants.MAX_NOTE_TITLE_LEN} characters or fewer."
            }
        }
        val now = nowMillis()
        val existing = if (!noteId.isNullOrBlank()) dao.getNoteById(noteId) else null
        dao.upsertNote(
            LedgerNote(
                id = existing?.id ?: noteId?.takeIf { it.isNotBlank() } ?: newId(),
                userId = LedgerConstants.LOCAL_USER_ID,
                title = cleanTitle,
                body = cleanBody,
                pinned = pinned,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
            )
        )
    }.rethrowCancellation()

    suspend fun toggleNotePin(noteId: String, pinned: Boolean): Result<Unit> = runCatching {
        require(noteId.isNotBlank()) { "Note ID missing." }
        dao.updateNotePin(noteId, pinned, nowMillis())
    }.rethrowCancellation()

    suspend fun deleteNote(noteId: String): Result<Unit> = runCatching {
        require(noteId.isNotBlank()) { "Note ID missing." }
        dao.deleteNote(noteId)
    }.rethrowCancellation()

    private fun <T> Result<T>.rethrowCancellation(): Result<T> {
        val ex = exceptionOrNull()
        if (ex is CancellationException) throw ex
        return this
    }
}
