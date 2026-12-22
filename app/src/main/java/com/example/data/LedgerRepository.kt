package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class LedgerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireMatchingUserId(expectedUserId: String): String {
        val current = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to sync your ledger.")
        check(current == expectedUserId) { "Account changed; please retry." }
        return current
    }

    private fun accountsCollection(userId: String) =
        db.collection("users").document(userId).collection("accounts")

    private fun entriesCollection(userId: String) =
        db.collection("users").document(userId).collection("entries")

    private fun contactsCollection(userId: String) =
        db.collection("users").document(userId).collection("contacts")

    private fun notesCollection(userId: String) =
        db.collection("users").document(userId).collection("notes")

    private fun settingsDoc(userId: String) =
        db.collection("users").document(userId).collection("settings").document("preferences")

    fun observeAccounts(userId: String): Flow<List<LedgerAccount>> = flow {
        val path = "users/$userId/accounts"
        emitAll(
            accountsCollection(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LedgerAccount::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeEntries(userId: String): Flow<List<LedgerEntry>> = flow {
        val path = "users/$userId/entries"
        emitAll(
            entriesCollection(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LedgerEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeContacts(userId: String): Flow<List<LedgerContact>> = flow {
        val path = "users/$userId/contacts"
        emitAll(
            contactsCollection(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LedgerContact::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeNotes(userId: String): Flow<List<LedgerNote>> = flow {
        val path = "users/$userId/notes"
        emitAll(
            notesCollection(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LedgerNote::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSettings(userId: String): Flow<UserSettings> = flow {
        val path = "users/$userId/settings/preferences"
        emitAll(
            settingsDoc(userId)
                .snapshots()
                .map { snapshot ->
                    val rawCurrency = snapshot.getString("currency")
                    val currency = if (rawCurrency != null && rawCurrency in LedgerConstants.CURRENCIES) {
                        rawCurrency
                    } else {
                        LedgerConstants.DEFAULT_CURRENCY
                    }
                    val primaryAccountId = snapshot.getString("primaryAccountId")?.takeIf { it.isNotBlank() }
                    UserSettings(
                        id = snapshot.id,
                        userId = userId,
                        currency = currency,
                        primaryAccountId = primaryAccountId,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeCurrency(userId: String): Flow<String> =
        observeSettings(userId).map { it.currency }

    suspend fun ensureDefaultAccount(userId: String): Result<Unit> {
        val path = "users/$userId/accounts/${LedgerConstants.DEFAULT_ACCOUNT_ID}"
        return try {
            val uid = requireMatchingUserId(userId)
            val existing = accountsCollection(uid).limit(1).get().await()
            if (!existing.isEmpty) {
                return Result.success(Unit)
            }
            val docRef = accountsCollection(uid).document(LedgerConstants.DEFAULT_ACCOUNT_ID)
            db.runTransaction { txn ->
                val snap = txn.get(docRef)
                if (!snap.exists()) {
                    txn.set(
                        docRef,
                        mapOf(
                            "userId" to uid,
                            "name" to LedgerConstants.DEFAULT_ACCOUNT_NAME,
                            "kind" to AccountKind.CASH.wireName,
                            "opening" to 0.0,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveAccount(
        userId: String,
        accountId: String?,
        name: String,
        kind: AccountKind,
        opening: Double,
        upiId: String? = null,
        accountHolder: String? = null,
        accountNumber: String? = null,
        ifscCode: String? = null,
    ): Result<Unit> {
        val trimmedName = name.trim()
        val cleanUpi = if (kind == AccountKind.BANK) upiId?.trim()?.takeIf { it.isNotEmpty() } else null
        val cleanHolder = if (kind == AccountKind.BANK) accountHolder?.trim()?.takeIf { it.isNotEmpty() } else null
        val cleanAccNo = if (kind == AccountKind.BANK) accountNumber?.trim()?.takeIf { it.isNotEmpty() } else null
        val cleanIfsc = if (kind == AccountKind.BANK) ifscCode?.trim()?.uppercase()?.takeIf { it.isNotEmpty() } else null

        val isCreate = accountId.isNullOrBlank()
        val op = if (isCreate) OperationType.CREATE else OperationType.UPDATE
        var path = "users/$userId/accounts"
        return try {
            val uid = requireMatchingUserId(userId)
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

            if (isCreate) {
                val docRef = accountsCollection(uid).document()
                path = docRef.path
                val payload = linkedMapOf<String, Any?>(
                    "userId" to uid,
                    "name" to trimmedName,
                    "kind" to kind.wireName,
                    "opening" to LedgerMath.round2(opening),
                    "upiId" to cleanUpi,
                    "accountHolder" to cleanHolder,
                    "accountNumber" to cleanAccNo,
                    "ifscCode" to cleanIfsc,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val docRef = accountsCollection(uid).document(accountId)
                path = docRef.path
                val updates = linkedMapOf<String, Any>(
                    "name" to trimmedName,
                    "kind" to kind.wireName,
                    "opening" to LedgerMath.round2(opening),
                    "upiId" to (cleanUpi ?: FieldValue.delete()),
                    "accountHolder" to (cleanHolder ?: FieldValue.delete()),
                    "accountNumber" to (cleanAccNo ?: FieldValue.delete()),
                    "ifscCode" to (cleanIfsc ?: FieldValue.delete()),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAccount(userId: String, accountId: String): Result<Unit> {
        val path = "users/$userId/accounts/$accountId"
        return try {
            val uid = requireMatchingUserId(userId)
            require(accountId.isNotBlank()) { "Account ID missing." }
            accountsCollection(uid).document(accountId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertContact(
        userId: String,
        contactId: String?,
        name: String,
        phone: String?,
        address: String? = null,
        role: ContactRole = ContactRole.CUSTOMER,
        preserveExistingDetails: Boolean = false,
    ): Result<Unit> {
        val trimmedName = name.trim().replace(Regex("\\s+"), " ")
        val trimmedPhone = phone?.trim()?.takeIf { it.isNotEmpty() }
        val trimmedAddress = address?.trim()?.takeIf { it.isNotEmpty() }
        val isCreate = contactId.isNullOrBlank()
        val op = if (isCreate) OperationType.CREATE else OperationType.UPDATE
        var path = "users/$userId/contacts"
        return try {
            val uid = requireMatchingUserId(userId)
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
            val nameKey = trimmedName.lowercase()
            if (isCreate) {
                val docRef = contactsCollection(uid).document()
                path = docRef.path
                val payload = linkedMapOf<String, Any?>(
                    "userId" to uid,
                    "name" to trimmedName,
                    "nameKey" to nameKey,
                    "phone" to trimmedPhone,
                    "address" to trimmedAddress,
                    "role" to role.wireName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val docRef = contactsCollection(uid).document(contactId)
                path = docRef.path
                val updates = linkedMapOf<String, Any>(
                    "name" to trimmedName,
                    "nameKey" to nameKey,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (trimmedPhone != null) {
                    updates["phone"] = trimmedPhone
                } else if (!preserveExistingDetails) {
                    updates["phone"] = FieldValue.delete()
                }
                if (!preserveExistingDetails) {
                    if (trimmedAddress != null) {
                        updates["address"] = trimmedAddress
                    } else {
                        updates["address"] = FieldValue.delete()
                    }
                    updates["role"] = role.wireName
                }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }

    suspend fun saveCollectionReminder(
        userId: String,
        contactId: String?,
        name: String,
        phone: String?,
        address: String?,
        role: ContactRole,
        reminderDate: String?,
        reminderTime: String?,
        reminderNote: String?,
    ): Result<Unit> {
        val trimmedName = name.trim().replace(Regex("\\s+"), " ")
        val cleanDate = reminderDate?.trim()?.takeIf { it.isNotEmpty() }
        val cleanTime = reminderTime?.trim()?.takeIf { it.isNotEmpty() }
        val cleanNote = reminderNote?.trim()?.takeIf { it.isNotEmpty() }?.take(LedgerConstants.MAX_REMINDER_NOTE_LEN)
        val isCreate = contactId.isNullOrBlank()
        val op = if (isCreate) OperationType.CREATE else OperationType.UPDATE
        var path = "users/$userId/contacts"
        return try {
            val uid = requireMatchingUserId(userId)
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
            val nameKey = trimmedName.lowercase()
            if (isCreate) {
                val docRef = contactsCollection(uid).document()
                path = docRef.path
                val payload = linkedMapOf<String, Any?>(
                    "userId" to uid,
                    "name" to trimmedName,
                    "nameKey" to nameKey,
                    "phone" to phone?.trim()?.takeIf { it.isNotEmpty() },
                    "address" to address?.trim()?.takeIf { it.isNotEmpty() },
                    "role" to role.wireName,
                    "reminderDate" to cleanDate,
                    "reminderTime" to if (cleanDate != null) cleanTime else null,
                    "reminderNote" to if (cleanDate != null) cleanNote else null,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val docRef = contactsCollection(uid).document(contactId)
                path = docRef.path
                val updates = linkedMapOf<String, Any>(
                    "reminderDate" to (cleanDate ?: FieldValue.delete()),
                    "reminderTime" to (if (cleanDate != null && cleanTime != null) cleanTime else FieldValue.delete()),
                    "reminderNote" to (if (cleanDate != null && cleanNote != null) cleanNote else FieldValue.delete()),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }

    suspend fun addEntry(
        userId: String,
        type: EntryType,
        amount: Double,
        accountId: String,
        toAccountId: String?,
        person: String?,
        personPhone: String? = null,
        category: String?,
        date: String,
        note: String?,
    ): Result<Unit> {
        var path = "users/$userId/entries"
        return try {
            val uid = requireMatchingUserId(userId)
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

            val docRef = entriesCollection(uid).document()
            path = docRef.path
            val payload = linkedMapOf<String, Any?>(
                "userId" to uid,
                "type" to type.wireName,
                "amount" to roundedAmount,
                "accountId" to accountId,
                "toAccountId" to if (type.needsToAccount) normalizedToAccount else null,
                "person" to if (type.needsPerson) normalizedPerson else null,
                "personPhone" to if (type.needsPerson) normalizedPhone else null,
                "category" to if (type.categoryGroup != null) normalizedCategory else null,
                "date" to date,
                "note" to normalizedNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteEntry(userId: String, entryId: String): Result<Unit> {
        val path = "users/$userId/entries/$entryId"
        return try {
            val uid = requireMatchingUserId(userId)
            require(entryId.isNotBlank()) { "Entry ID missing." }
            entriesCollection(uid).document(entryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCurrency(userId: String, currency: String): Result<Unit> {
        val path = "users/$userId/settings/preferences"
        return try {
            val uid = requireMatchingUserId(userId)
            require(currency in LedgerConstants.CURRENCIES) { "Unsupported currency." }
            val ref = settingsDoc(uid)
            db.runTransaction { txn ->
                val snap = txn.get(ref)
                if (snap.exists()) {
                    txn.update(
                        ref,
                        mapOf(
                            "currency" to currency,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                } else {
                    txn.set(
                        ref,
                        mapOf(
                            "userId" to uid,
                            "currency" to currency,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun savePrimaryAccount(userId: String, accountId: String): Result<Unit> {
        val path = "users/$userId/settings/preferences"
        return try {
            val uid = requireMatchingUserId(userId)
            require(accountId.isNotBlank()) { "Choose a valid account." }
            val ref = settingsDoc(uid)
            db.runTransaction { txn ->
                val snap = txn.get(ref)
                if (snap.exists()) {
                    txn.update(
                        ref,
                        mapOf(
                            "primaryAccountId" to accountId,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                } else {
                    txn.set(
                        ref,
                        mapOf(
                            "userId" to uid,
                            "currency" to LedgerConstants.DEFAULT_CURRENCY,
                            "primaryAccountId" to accountId,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveNote(
        userId: String,
        noteId: String?,
        title: String?,
        body: String,
        pinned: Boolean = false,
    ): Result<Unit> {
        val cleanTitle = title?.trim()?.takeIf { it.isNotEmpty() }
        val cleanBody = body.trim()
        val isCreate = noteId.isNullOrBlank()
        val op = if (isCreate) OperationType.CREATE else OperationType.UPDATE
        var path = "users/$userId/notes"
        return try {
            val uid = requireMatchingUserId(userId)
            require(cleanBody.isNotEmpty() && cleanBody.length <= LedgerConstants.MAX_SCRATCH_NOTE_LEN) {
                "Note cannot be empty (max ${LedgerConstants.MAX_SCRATCH_NOTE_LEN} chars)."
            }
            if (cleanTitle != null) {
                require(cleanTitle.length <= LedgerConstants.MAX_NOTE_TITLE_LEN) {
                    "Title must be ${LedgerConstants.MAX_NOTE_TITLE_LEN} characters or fewer."
                }
            }
            if (isCreate) {
                val docRef = notesCollection(uid).document()
                path = docRef.path
                val payload = linkedMapOf<String, Any?>(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "body" to cleanBody,
                    "pinned" to pinned,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val docRef = notesCollection(uid).document(noteId)
                path = docRef.path
                val updates = linkedMapOf<String, Any>(
                    "title" to (cleanTitle ?: FieldValue.delete()),
                    "body" to cleanBody,
                    "pinned" to pinned,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }

    suspend fun toggleNotePin(userId: String, noteId: String, pinned: Boolean): Result<Unit> {
        val path = "users/$userId/notes/$noteId"
        return try {
            val uid = requireMatchingUserId(userId)
            require(noteId.isNotBlank()) { "Note ID missing." }
            notesCollection(uid).document(noteId).update(
                mapOf(
                    "pinned" to pinned,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(userId: String, noteId: String): Result<Unit> {
        val path = "users/$userId/notes/$noteId"
        return try {
            val uid = requireMatchingUserId(userId)
            require(noteId.isNotBlank()) { "Note ID missing." }
            notesCollection(uid).document(noteId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
