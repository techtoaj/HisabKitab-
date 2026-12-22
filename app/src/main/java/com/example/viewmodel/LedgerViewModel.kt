package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountKind
import com.example.data.ContactRole
import com.example.data.EntryType
import com.example.data.LedgerAccount
import com.example.data.LedgerConstants
import com.example.data.LedgerContact
import com.example.data.LedgerEntry
import com.example.data.LedgerFilter
import com.example.data.LedgerMath
import com.example.data.LedgerNote
import com.example.data.LedgerRepository
import com.example.data.LedgerTab
import com.example.data.PersonSummary
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LedgerData(
    val accounts: List<LedgerAccount> = emptyList(),
    val entries: List<LedgerEntry> = emptyList(),
    val contacts: List<LedgerContact> = emptyList(),
    val currency: String = LedgerConstants.DEFAULT_CURRENCY,
    val primaryAccountId: String? = null,
    val balances: Map<String, Double> = emptyMap(),
    val people: List<PersonSummary> = emptyList(),
    val sortedEntries: List<LedgerEntry> = emptyList(),
    val notes: List<LedgerNote> = emptyList(),
)

sealed interface LedgerUiState {
    data object Loading : LedgerUiState
    data class Success(val data: LedgerData) : LedgerUiState
    data class Error(val message: String) : LedgerUiState
}

sealed interface LedgerSheetState {
    data object None : LedgerSheetState
    data class NewEntry(
        val initialType: EntryType = EntryType.EXPENSE,
        val initialPerson: String = "",
        val initialPhone: String = "",
        val initialAmount: String = "",
    ) : LedgerSheetState

    data class EntryDetail(val entry: LedgerEntry) : LedgerSheetState

    data class AccountForm(
        val account: LedgerAccount? = null,
        val initialKind: AccountKind = AccountKind.CASH,
    ) : LedgerSheetState

    data class PersonDetail(val personKey: String) : LedgerSheetState

    data class PersonForm(
        val contactId: String? = null,
        val initialName: String = "",
        val initialPhone: String = "",
        val initialAddress: String = "",
        val initialRole: ContactRole = ContactRole.CUSTOMER,
    ) : LedgerSheetState

    data object Settings : LedgerSheetState
    data object ExportReport : LedgerSheetState
    data class NotesAndCalc(val initialTab: Int = 0) : LedgerSheetState
}

class LedgerViewModel(
    private val repository: LedgerRepository,
    private val currentUserId: String,
) : ViewModel() {

    private val _activeTab = MutableStateFlow(LedgerTab.HOME)
    val activeTab: StateFlow<LedgerTab> = _activeTab.asStateFlow()

    private val _selectedMonth = MutableStateFlow(LedgerMath.currentYearMonth())
    val selectedMonth: StateFlow<String> = _selectedMonth.asStateFlow()

    private val _entryFilter = MutableStateFlow(LedgerFilter.ALL)
    val entryFilter: StateFlow<LedgerFilter> = _entryFilter.asStateFlow()

    private val _selectedPersonKey = MutableStateFlow<String?>(null)
    val selectedPersonKey: StateFlow<String?> = _selectedPersonKey.asStateFlow()

    private val _sheetState = MutableStateFlow<LedgerSheetState>(LedgerSheetState.None)
    val sheetState: StateFlow<LedgerSheetState> = _sheetState.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureDefaultAccount(currentUserId)
        }
    }

    val uiState: StateFlow<LedgerUiState> = combine(
        repository.observeAccounts(currentUserId),
        repository.observeEntries(currentUserId),
        repository.observeContacts(currentUserId),
        repository.observeSettings(currentUserId),
        repository.observeNotes(currentUserId),
    ) { accounts, entries, contacts, settings, notes ->
        val balances = accounts.associate { acc ->
            acc.id to LedgerMath.balanceOf(acc, entries)
        }
        val people = LedgerMath.personSummaries(entries, contacts)
        val sorted = LedgerMath.sortEntriesDescending(entries)
        val sortedNotes = notes.sortedWith(
            compareByDescending<LedgerNote> { it.pinned }
                .thenByDescending { (it.updatedAt ?: it.createdAt)?.toDate()?.time ?: 0L }
        )
        val resolvedPrimaryId = settings.primaryAccountId?.takeIf { id -> accounts.any { it.id == id } }
            ?: accounts.firstOrNull { it.id == LedgerConstants.DEFAULT_ACCOUNT_ID }?.id
            ?: accounts.sortedWith(
                compareBy<LedgerAccount> { if (it.parsedKind() == AccountKind.BANK) 1 else 0 }
                    .thenBy { it.name.lowercase() }
            ).firstOrNull()?.id
        val sortedAccounts = accounts.sortedWith(
            compareBy<LedgerAccount> { if (it.id == resolvedPrimaryId) 0 else 1 }
                .thenBy { if (it.parsedKind() == AccountKind.BANK) 1 else 0 }
                .thenBy { it.name.lowercase() }
        )
        LedgerUiState.Success(
            LedgerData(
                accounts = sortedAccounts,
                entries = entries,
                contacts = contacts,
                currency = settings.currency,
                primaryAccountId = resolvedPrimaryId,
                balances = balances,
                people = people,
                sortedEntries = sorted,
                notes = sortedNotes,
            )
        ) as LedgerUiState
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(LedgerUiState.Error(rootError.message ?: "Unable to sync your ledger."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = LedgerUiState.Loading,
        )

    fun selectTab(tab: LedgerTab) {
        _activeTab.value = tab
    }

    fun shiftMonth(delta: Int) {
        _selectedMonth.value = LedgerMath.shiftYearMonth(_selectedMonth.value, delta)
    }

    fun selectFilter(filter: LedgerFilter) {
        _entryFilter.value = filter
    }

    fun openNewEntry(
        type: EntryType = EntryType.EXPENSE,
        person: String = "",
        phone: String = "",
        amount: String = "",
    ) {
        val currentData = (uiState.value as? LedgerUiState.Success)?.data
        if (currentData != null && currentData.accounts.isEmpty()) {
            _toastMessages.tryEmit("Add an account first")
            _sheetState.value = LedgerSheetState.AccountForm(initialKind = AccountKind.CASH)
            return
        }
        _sheetState.value = LedgerSheetState.NewEntry(
            initialType = type,
            initialPerson = person,
            initialPhone = phone,
            initialAmount = amount,
        )
    }

    fun openEntryDetail(entry: LedgerEntry) {
        _sheetState.value = LedgerSheetState.EntryDetail(entry)
    }

    fun openNewAccount(kind: AccountKind) {
        _sheetState.value = LedgerSheetState.AccountForm(account = null, initialKind = kind)
    }

    fun openEditAccount(account: LedgerAccount) {
        _sheetState.value = LedgerSheetState.AccountForm(account = account, initialKind = account.parsedKind())
    }

    fun openPersonDetail(personKey: String) {
        _selectedPersonKey.value = personKey
    }

    fun closePersonDetail() {
        _selectedPersonKey.value = null
    }

    fun openAddPerson() {
        _sheetState.value = LedgerSheetState.PersonForm()
    }

    fun openEditPerson(person: PersonSummary) {
        _sheetState.value = LedgerSheetState.PersonForm(
            contactId = person.contactId,
            initialName = person.name,
            initialPhone = person.phone.orEmpty(),
            initialAddress = person.address.orEmpty(),
            initialRole = person.role,
        )
    }

    fun openSettings() {
        _sheetState.value = LedgerSheetState.Settings
    }

    fun openExportReport() {
        _sheetState.value = LedgerSheetState.ExportReport
    }

    fun openNotesAndCalc(initialTab: Int = 0) {
        _sheetState.value = LedgerSheetState.NotesAndCalc(initialTab = initialTab)
    }

    fun notifyMessage(message: String) {
        _toastMessages.tryEmit(message)
    }

    fun closeSheet() {
        _sheetState.value = LedgerSheetState.None
    }

    fun saveAccount(
        accountId: String?,
        name: String,
        kind: AccountKind,
        openingRaw: String,
        upiId: String = "",
        accountHolder: String = "",
        accountNumber: String = "",
        ifscCode: String = "",
        onValidationError: (String) -> Unit,
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            onValidationError("Give the account a name.")
            return
        }
        if (trimmed.length > LedgerConstants.MAX_ACCOUNT_NAME_LEN) {
            onValidationError("Account name must be ${LedgerConstants.MAX_ACCOUNT_NAME_LEN} characters or fewer.")
            return
        }
        val accounts = (uiState.value as? LedgerUiState.Success)?.data?.accounts.orEmpty()
        if (accounts.any { it.name.equals(trimmed, ignoreCase = true) && it.id != accountId }) {
            onValidationError("You already have an account with this name.")
            return
        }
        val cleanNum = openingRaw.replace(",", "").trim()
        val opening = if (cleanNum.isEmpty()) 0.0 else cleanNum.toDoubleOrNull()
        if (opening == null || !opening.isFinite() || opening !in -LedgerConstants.MAX_AMOUNT..LedgerConstants.MAX_AMOUNT) {
            onValidationError("Enter a valid balance.")
            return
        }
        val activeCurrency = (uiState.value as? LedgerUiState.Success)?.data?.currency ?: LedgerConstants.DEFAULT_CURRENCY
        val paymentSpec = com.example.data.BankPaymentSpec.forCurrency(activeCurrency)
        val cleanUpi = upiId.trim()
        if (kind == AccountKind.BANK && cleanUpi.isNotEmpty()) {
            if (cleanUpi.length > LedgerConstants.MAX_UPI_ID_LEN) {
                onValidationError("${paymentSpec.shortInstantLabel()} must be ${LedgerConstants.MAX_UPI_ID_LEN} characters or fewer.")
                return
            }
            if (paymentSpec.requiresAtInInstantId && (!cleanUpi.contains("@") || cleanUpi.contains(" "))) {
                onValidationError("Enter a valid UPI ID (e.g. name@okaxis).")
                return
            }
        }
        val cleanHolder = accountHolder.trim()
        if (kind == AccountKind.BANK && cleanHolder.length > LedgerConstants.MAX_ACCOUNT_HOLDER_LEN) {
            onValidationError("Account holder name must be ${LedgerConstants.MAX_ACCOUNT_HOLDER_LEN} characters or fewer.")
            return
        }
        val cleanAccNo = accountNumber.trim()
        if (kind == AccountKind.BANK && cleanAccNo.length > LedgerConstants.MAX_ACCOUNT_NUMBER_LEN) {
            onValidationError("Account number must be ${LedgerConstants.MAX_ACCOUNT_NUMBER_LEN} characters or fewer.")
            return
        }
        val cleanIfsc = ifscCode.trim().uppercase()
        if (kind == AccountKind.BANK && cleanIfsc.length > LedgerConstants.MAX_IFSC_LEN) {
            onValidationError("IFSC / routing code must be ${LedgerConstants.MAX_IFSC_LEN} characters or fewer.")
            return
        }

        _isSaving.value = true
        viewModelScope.launch {
            val result = repository.saveAccount(
                userId = currentUserId,
                accountId = accountId,
                name = trimmed,
                kind = kind,
                opening = opening,
                upiId = cleanUpi,
                accountHolder = cleanHolder,
                accountNumber = cleanAccNo,
                ifscCode = cleanIfsc,
            )
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    closeSheet()
                    _toastMessages.tryEmit("Account saved")
                },
                onFailure = { err ->
                    onValidationError(err.localizedMessage ?: "Could not save account.")
                },
            )
        }
    }

    fun deleteAccount(accountId: String, onError: (String) -> Unit) {
        val entries = (uiState.value as? LedgerUiState.Success)?.data?.entries.orEmpty()
        val isUsed = entries.any { it.accountId == accountId || it.toAccountId == accountId }
        if (isUsed) {
            onError("This account has entries. Delete those entries first.")
            return
        }
        _isSaving.value = true
        viewModelScope.launch {
            val result = repository.deleteAccount(currentUserId, accountId)
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    closeSheet()
                    _toastMessages.tryEmit("Account deleted")
                },
                onFailure = { err ->
                    onError(err.localizedMessage ?: "Could not delete account.")
                },
            )
        }
    }

    fun savePersonContact(
        contactId: String?,
        name: String,
        phone: String,
        address: String,
        role: ContactRole,
        onValidationError: (String) -> Unit,
    ) {
        val cleanName = name.trim().replace(Regex("\\s+"), " ")
        val cleanPhone = phone.trim()
        val cleanAddress = address.trim()
        if (cleanName.isEmpty()) {
            onValidationError("Enter the person\u2019s name.")
            return
        }
        if (cleanName.length > LedgerConstants.MAX_PERSON_LEN) {
            onValidationError("Name must be ${LedgerConstants.MAX_PERSON_LEN} characters or fewer.")
            return
        }
        if (cleanPhone.length > LedgerConstants.MAX_PHONE_LEN) {
            onValidationError("Phone number must be ${LedgerConstants.MAX_PHONE_LEN} characters or fewer.")
            return
        }
        if (cleanAddress.length > LedgerConstants.MAX_ADDRESS_LEN) {
            onValidationError("Address must be ${LedgerConstants.MAX_ADDRESS_LEN} characters or fewer.")
            return
        }
        val existingContacts = (uiState.value as? LedgerUiState.Success)?.data?.contacts.orEmpty()
        val resolvedId = contactId ?: existingContacts.firstOrNull {
            it.nameKey.equals(cleanName, ignoreCase = true) || it.name.equals(cleanName, ignoreCase = true)
        }?.id

        _isSaving.value = true
        viewModelScope.launch {
            val result = repository.upsertContact(
                userId = currentUserId,
                contactId = resolvedId,
                name = cleanName,
                phone = cleanPhone.ifEmpty { null },
                address = cleanAddress.ifEmpty { null },
                role = role,
                preserveExistingDetails = false,
            )
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    closeSheet()
                    if (resolvedId == null) {
                        _selectedPersonKey.value = cleanName.lowercase()
                        _toastMessages.tryEmit("Customer added — tap Receive or Give to add entry")
                    } else {
                        if (_selectedPersonKey.value != null) {
                            _selectedPersonKey.value = cleanName.lowercase()
                        }
                        _toastMessages.tryEmit("Person saved")
                    }
                },
                onFailure = { err ->
                    onValidationError(err.localizedMessage ?: "Could not save person.")
                },
            )
        }
    }

    fun saveCollectionReminder(
        person: PersonSummary,
        reminderDate: String?,
        reminderTime: String?,
        reminderNote: String?,
        onComplete: (success: Boolean, errorMsg: String?) -> Unit,
    ) {
        val cleanDate = reminderDate?.trim()?.takeIf { it.isNotEmpty() }
        val cleanTime = reminderTime?.trim()?.takeIf { it.isNotEmpty() }
        val cleanNote = reminderNote?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanDate != null && !cleanDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) {
            onComplete(false, "Pick a valid reminder date.")
            return
        }
        if (cleanTime != null && !cleanTime.matches(Regex("^\\d{2}:\\d{2}$"))) {
            onComplete(false, "Pick a valid reminder time.")
            return
        }
        if (cleanNote != null && cleanNote.length > LedgerConstants.MAX_REMINDER_NOTE_LEN) {
            onComplete(false, "Reminder note must be ${LedgerConstants.MAX_REMINDER_NOTE_LEN} characters or fewer.")
            return
        }

        val existingContacts = (uiState.value as? LedgerUiState.Success)?.data?.contacts.orEmpty()
        val resolvedId = person.contactId ?: existingContacts.firstOrNull {
            it.nameKey.equals(person.key, ignoreCase = true) ||
                it.name.equals(person.name, ignoreCase = true)
        }?.id

        _isSaving.value = true
        viewModelScope.launch {
            val result = repository.saveCollectionReminder(
                userId = currentUserId,
                contactId = resolvedId,
                name = person.name,
                phone = person.phone,
                address = person.address,
                role = person.role,
                reminderDate = cleanDate,
                reminderTime = cleanTime,
                reminderNote = cleanNote,
            )
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    val toast = if (cleanDate == null) {
                        "Reminder cleared"
                    } else {
                        "Payment reminder saved for ${person.name}"
                    }
                    _toastMessages.tryEmit(toast)
                    onComplete(true, null)
                },
                onFailure = { err ->
                    onComplete(false, err.localizedMessage ?: "Could not save reminder.")
                },
            )
        }
    }

    fun saveEntry(
        type: EntryType,
        amountRaw: String,
        accountId: String,
        toAccountId: String?,
        person: String,
        personPhone: String,
        category: String?,
        date: String,
        note: String,
        onValidationError: (String) -> Unit,
    ) {
        val amount = amountRaw.replace(",", "").trim().toDoubleOrNull()
        if (amount == null || !amount.isFinite() || amount <= 0.0 || amount > LedgerConstants.MAX_AMOUNT) {
            onValidationError("Enter an amount greater than zero.")
            return
        }
        if (accountId.isBlank()) {
            onValidationError("Choose an account.")
            return
        }
        if (type.needsToAccount && (toAccountId.isNullOrBlank() || toAccountId == accountId)) {
            onValidationError("Choose two different accounts.")
            return
        }
        val cleanPerson = person.trim().replace(Regex("\\s+"), " ")
        val cleanPhone = personPhone.trim()
        if (type.needsPerson && cleanPerson.isEmpty()) {
            onValidationError("Enter the person\u2019s name.")
            return
        }
        if (type.needsPerson && cleanPerson.length > LedgerConstants.MAX_PERSON_LEN) {
            onValidationError("Name must be ${LedgerConstants.MAX_PERSON_LEN} characters or fewer.")
            return
        }
        if (type.needsPerson && cleanPhone.length > LedgerConstants.MAX_PHONE_LEN) {
            onValidationError("Phone number must be ${LedgerConstants.MAX_PHONE_LEN} characters or fewer.")
            return
        }
        if (!date.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) {
            onValidationError("Pick a date.")
            return
        }

        _isSaving.value = true
        viewModelScope.launch {
            val result = repository.addEntry(
                userId = currentUserId,
                type = type,
                amount = amount,
                accountId = accountId,
                toAccountId = toAccountId,
                person = cleanPerson,
                personPhone = cleanPhone.ifEmpty { null },
                category = category,
                date = date,
                note = note.trim().take(LedgerConstants.MAX_NOTE_LEN),
            )
            if (result.isSuccess && type.needsPerson && cleanPhone.isNotEmpty()) {
                val contacts = (uiState.value as? LedgerUiState.Success)?.data?.contacts.orEmpty()
                val existingContact = contacts.firstOrNull {
                    it.nameKey.equals(cleanPerson, ignoreCase = true) ||
                        it.name.equals(cleanPerson, ignoreCase = true)
                }
                repository.upsertContact(
                    userId = currentUserId,
                    contactId = existingContact?.id,
                    name = cleanPerson,
                    phone = cleanPhone,
                    address = existingContact?.address,
                    role = existingContact?.parsedRole() ?: ContactRole.CUSTOMER,
                    preserveExistingDetails = existingContact != null,
                )
            }
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    closeSheet()
                    _toastMessages.tryEmit("Entry saved")
                },
                onFailure = { err ->
                    onValidationError(err.localizedMessage ?: "Could not save entry.")
                },
            )
        }
    }

    fun deleteEntry(entryId: String, onError: (String) -> Unit) {
        _isSaving.value = true
        viewModelScope.launch {
            val result = repository.deleteEntry(currentUserId, entryId)
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    closeSheet()
                    _toastMessages.tryEmit("Entry deleted")
                },
                onFailure = { err ->
                    onError(err.localizedMessage ?: "Could not delete entry.")
                },
            )
        }
    }

    fun updateCurrency(currency: String) {
        viewModelScope.launch {
            val result = repository.saveCurrency(currentUserId, currency)
            result.fold(
                onSuccess = { _toastMessages.tryEmit("Currency set to $currency") },
                onFailure = { _toastMessages.tryEmit("Could not update currency") },
            )
        }
    }

    fun setPrimaryAccount(accountId: String, accountName: String) {
        viewModelScope.launch {
            val result = repository.savePrimaryAccount(currentUserId, accountId)
            result.fold(
                onSuccess = { _toastMessages.tryEmit("$accountName set as default account") },
                onFailure = { _toastMessages.tryEmit("Could not update default account") },
            )
        }
    }

    fun saveNote(
        noteId: String?,
        title: String,
        body: String,
        pinned: Boolean = false,
        onComplete: (success: Boolean, errorMsg: String?) -> Unit = { _, _ -> },
    ) {
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        if (cleanBody.isEmpty()) {
            onComplete(false, "Write something in your note first.")
            return
        }
        if (cleanBody.length > LedgerConstants.MAX_SCRATCH_NOTE_LEN) {
            onComplete(false, "Note must be ${LedgerConstants.MAX_SCRATCH_NOTE_LEN} characters or fewer.")
            return
        }
        if (cleanTitle.length > LedgerConstants.MAX_NOTE_TITLE_LEN) {
            onComplete(false, "Title must be ${LedgerConstants.MAX_NOTE_TITLE_LEN} characters or fewer.")
            return
        }
        _isSaving.value = true
        viewModelScope.launch {
            val result = repository.saveNote(
                userId = currentUserId,
                noteId = noteId,
                title = cleanTitle.ifEmpty { null },
                body = cleanBody,
                pinned = pinned,
            )
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _toastMessages.tryEmit("Note saved")
                    onComplete(true, null)
                },
                onFailure = { err ->
                    onComplete(false, err.localizedMessage ?: "Could not save note.")
                },
            )
        }
    }

    fun toggleNotePin(note: LedgerNote) {
        viewModelScope.launch {
            repository.toggleNotePin(currentUserId, note.id, !note.pinned)
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            val result = repository.deleteNote(currentUserId, noteId)
            result.fold(
                onSuccess = { _toastMessages.tryEmit("Note deleted") },
                onFailure = { _toastMessages.tryEmit("Could not delete note") },
            )
        }
    }
}
