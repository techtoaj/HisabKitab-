package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.AuthScreen
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.LedgerRepository
import com.example.data.LedgerTab
import com.example.ui.components.CurrencyPillButton
import com.example.ui.components.EmptyStateCard
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PeopleScreen
import com.example.ui.screens.PersonLedgerScreen
import com.example.ui.screens.EntriesScreen
import com.example.ui.sheets.AccountFormSheetContent
import com.example.ui.sheets.EntryDetailSheetContent
import com.example.ui.sheets.ExportReportSheetContent
import com.example.ui.sheets.NewEntrySheetContent
import com.example.ui.sheets.NotesAndCalcSheetContent
import com.example.ui.sheets.PersonDetailSheetContent
import com.example.ui.sheets.PersonFormSheetContent
import com.example.ui.sheets.SettingsSheetContent
import com.example.ui.theme.ledgerColors
import com.example.viewmodel.LedgerSheetState
import com.example.viewmodel.LedgerUiState
import com.example.viewmodel.LedgerViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope,
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            MainLedgerApp(
                currentUserId = user.uid,
                userEmail = user.email,
                onSignOut = {
                    signOut(credentialManager = credentialManager, scope = scope)
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainLedgerApp(
    currentUserId: String,
    userEmail: String?,
    onSignOut: () -> Unit,
) {
    val viewModel: LedgerViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                LedgerViewModel(LedgerRepository(db), currentUserId)
            }
        },
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val selectedMonth by viewModel.selectedMonth.collectAsStateWithLifecycle()
    val entryFilter by viewModel.entryFilter.collectAsStateWithLifecycle()
    val selectedPersonKey by viewModel.selectedPersonKey.collectAsStateWithLifecycle()
    val sheetState by viewModel.sheetState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.toastMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val isViewingPerson = selectedPersonKey != null && uiState is LedgerUiState.Success

    BackHandler(enabled = sheetState != LedgerSheetState.None || isViewingPerson || activeTab != LedgerTab.HOME) {
        when {
            sheetState != LedgerSheetState.None -> viewModel.closeSheet()
            isViewingPerson -> viewModel.closePersonDetail()
            activeTab != LedgerTab.HOME -> viewModel.selectTab(LedgerTab.HOME)
        }
    }

    val currentCurrency = (uiState as? LedgerUiState.Success)?.data?.currency ?: "SAR"
    val ledgerColors = MaterialTheme.ledgerColors

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        ledgerColors.bgWashTop,
                        MaterialTheme.colorScheme.background,
                        ledgerColors.bgWashBottom,
                    ),
                )
            ),
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (uiState is LedgerUiState.Success && activeTab != LedgerTab.PEOPLE && !isViewingPerson) {
                    ExtendedFloatingActionButton(
                        onClick = { viewModel.openNewEntry() },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text(stringResource(R.string.action_add_entry)) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("fab_add_entry"),
                    )
                }
            },
            bottomBar = {
                if (!useRail && !isViewingPerson) {
                    LedgerBottomBar(
                        activeTab = activeTab,
                        onSelectTab = viewModel::selectTab,
                    )
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail && !isViewingPerson) {
                    LedgerNavigationRail(
                        activeTab = activeTab,
                        onSelectTab = viewModel::selectTab,
                    )
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxSize(),
                    ) {
                        if (!isViewingPerson) {
                            LedgerHeader(
                                currency = currentCurrency,
                                showExport = uiState is LedgerUiState.Success,
                                onOpenNotesAndCalc = { viewModel.openNotesAndCalc(0) },
                                onExportPdf = viewModel::openExportReport,
                                onOpenSettings = viewModel::openSettings,
                            )
                        }

                        when (val state = uiState) {
                            LedgerUiState.Loading -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            is LedgerUiState.Error -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    EmptyStateCard(
                                        title = "Sync issue",
                                        body = state.message,
                                    )
                                }
                            }
                            is LedgerUiState.Success -> {
                                val activePersonKey = selectedPersonKey
                                if (activePersonKey != null) {
                                    PersonLedgerScreen(
                                        personKey = activePersonKey,
                                        data = state.data,
                                        onBack = viewModel::closePersonDetail,
                                        onEditPerson = viewModel::openEditPerson,
                                        onQuickEntry = { type, name, phone, amt ->
                                            viewModel.openNewEntry(
                                                type = type,
                                                person = name,
                                                phone = phone,
                                                amount = amt,
                                            )
                                        },
                                        onEntryClick = viewModel::openEntryDetail,
                                        onNotify = viewModel::notifyMessage,
                                        isSaving = isSaving,
                                        onSaveReminder = viewModel::saveCollectionReminder,
                                    )
                                } else {
                                    when (activeTab) {
                                        LedgerTab.HOME -> HomeScreen(
                                            data = state.data,
                                            onAddAccount = viewModel::openNewAccount,
                                            onOpenPeople = { viewModel.selectTab(LedgerTab.PEOPLE) },
                                            onOpenEntries = { viewModel.selectTab(LedgerTab.ENTRIES) },
                                            onEntryClick = viewModel::openEntryDetail,
                                            onOpenNotesAndCalc = viewModel::openNotesAndCalc,
                                        )
                                        LedgerTab.ENTRIES -> EntriesScreen(
                                            data = state.data,
                                            selectedMonth = selectedMonth,
                                            activeFilter = entryFilter,
                                            onShiftMonth = viewModel::shiftMonth,
                                            onSelectFilter = viewModel::selectFilter,
                                            onEntryClick = viewModel::openEntryDetail,
                                            onExportPdf = viewModel::openExportReport,
                                        )
                                        LedgerTab.ACCOUNTS -> AccountsScreen(
                                            data = state.data,
                                            onAddAccount = viewModel::openNewAccount,
                                            onAccountClick = viewModel::openEditAccount,
                                            onSetPrimaryAccount = { acc ->
                                                viewModel.setPrimaryAccount(acc.id, acc.name)
                                            },
                                            onNotify = viewModel::notifyMessage,
                                        )
                                        LedgerTab.PEOPLE -> PeopleScreen(
                                            data = state.data,
                                            onPersonClick = viewModel::openPersonDetail,
                                            onAddPerson = viewModel::openAddPerson,
                                            onEditPerson = viewModel::openEditPerson,
                                            onQuickUdhaar = { type -> viewModel.openNewEntry(type = type) },
                                            onExportPdf = viewModel::openExportReport,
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

    val successData = (uiState as? LedgerUiState.Success)?.data
    if (sheetState != LedgerSheetState.None) {
        val modalSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = viewModel::closeSheet,
            sheetState = modalSheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        ) {
            when (val activeSheet = sheetState) {
                is LedgerSheetState.NewEntry -> if (successData != null) {
                    NewEntrySheetContent(
                        data = successData,
                        initialType = activeSheet.initialType,
                        initialPerson = activeSheet.initialPerson,
                        initialPhone = activeSheet.initialPhone,
                        initialAmount = activeSheet.initialAmount,
                        isSaving = isSaving,
                        onDismiss = viewModel::closeSheet,
                        onAddAccount = {
                            viewModel.openNewAccount(com.example.data.AccountKind.CASH)
                        },
                        onSave = viewModel::saveEntry,
                    )
                }
                is LedgerSheetState.EntryDetail -> if (successData != null) {
                    EntryDetailSheetContent(
                        entry = activeSheet.entry,
                        data = successData,
                        isSaving = isSaving,
                        onDismiss = viewModel::closeSheet,
                        onDelete = viewModel::deleteEntry,
                    )
                }
                is LedgerSheetState.AccountForm -> {
                    AccountFormSheetContent(
                        existingAccount = activeSheet.account,
                        initialKind = activeSheet.initialKind,
                        currency = currentCurrency,
                        isPrimary = activeSheet.account?.id != null &&
                            activeSheet.account.id == successData?.primaryAccountId,
                        isSaving = isSaving,
                        onDismiss = viewModel::closeSheet,
                        onSetPrimary = { acc ->
                            viewModel.setPrimaryAccount(acc.id, acc.name)
                        },
                        onSave = viewModel::saveAccount,
                        onDelete = viewModel::deleteAccount,
                    )
                }
                is LedgerSheetState.PersonDetail -> if (successData != null) {
                    PersonDetailSheetContent(
                        personKey = activeSheet.personKey,
                        data = successData,
                        onDismiss = viewModel::closeSheet,
                        onEditPerson = viewModel::openEditPerson,
                        onQuickAction = { type, personName, phone, amt ->
                            viewModel.openNewEntry(type = type, person = personName, phone = phone, amount = amt)
                        },
                        onEntryClick = viewModel::openEntryDetail,
                    )
                }
                is LedgerSheetState.PersonForm -> {
                    PersonFormSheetContent(
                        contactId = activeSheet.contactId,
                        initialName = activeSheet.initialName,
                        initialPhone = activeSheet.initialPhone,
                        initialAddress = activeSheet.initialAddress,
                        initialRole = activeSheet.initialRole,
                        isSaving = isSaving,
                        onDismiss = viewModel::closeSheet,
                        onSave = viewModel::savePersonContact,
                    )
                }
                LedgerSheetState.Settings -> {
                    SettingsSheetContent(
                        currentCurrency = currentCurrency,
                        userEmail = userEmail,
                        onSelectCurrency = viewModel::updateCurrency,
                        onExportPdf = viewModel::openExportReport,
                        onSignOut = {
                            viewModel.closeSheet()
                            onSignOut()
                        },
                        onNotify = viewModel::notifyMessage,
                        onDismiss = viewModel::closeSheet,
                    )
                }
                LedgerSheetState.ExportReport -> if (successData != null) {
                    ExportReportSheetContent(
                        data = successData,
                        initialMonth = selectedMonth,
                        userEmail = userEmail,
                        onNotify = viewModel::notifyMessage,
                        onDismiss = viewModel::closeSheet,
                    )
                }
                is LedgerSheetState.NotesAndCalc -> if (successData != null) {
                    NotesAndCalcSheetContent(
                        notes = successData.notes,
                        isSaving = isSaving,
                        initialTab = activeSheet.initialTab,
                        onSaveNote = viewModel::saveNote,
                        onTogglePin = viewModel::toggleNotePin,
                        onDeleteNote = viewModel::deleteNote,
                        onNotify = viewModel::notifyMessage,
                        onDismiss = viewModel::closeSheet,
                    )
                }
                LedgerSheetState.None -> Unit
            }
        }
    }
}

@Composable
private fun LedgerHeader(
    currency: String,
    showExport: Boolean,
    onOpenNotesAndCalc: () -> Unit,
    onExportPdf: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val ledgerColors = MaterialTheme.ledgerColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White,
                border = BorderStroke(1.dp, ledgerColors.line),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.app_logo),
                    contentDescription = stringResource(R.string.cd_brand_logo),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(40.dp)
                        .padding(3.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 20.sp),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.subtitle_synced).uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = ledgerColors.textMuted,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (showExport) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ledgerColors.line),
                ) {
                    IconButton(
                        onClick = onOpenNotesAndCalc,
                        modifier = Modifier.testTag("header_notes_calc_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Calculate,
                            contentDescription = stringResource(R.string.cd_open_notes_calc),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ledgerColors.line),
                ) {
                    IconButton(
                        onClick = onExportPdf,
                        modifier = Modifier.testTag("header_export_pdf_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = stringResource(R.string.cd_export_pdf),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            CurrencyPillButton(currency = currency, onClick = onOpenSettings)
        }
    }
}

@Composable
private fun LedgerBottomBar(
    activeTab: LedgerTab,
    onSelectTab: (LedgerTab) -> Unit,
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        LedgerTab.entries.forEach { tab ->
            val selected = tab == activeTab
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = tabIcon(tab, selected),
                        contentDescription = tab.label,
                    )
                },
                label = {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.ledgerColors.textMuted,
                    unselectedTextColor = MaterialTheme.ledgerColors.textMuted,
                ),
                modifier = Modifier.testTag("tab_${tab.name.lowercase()}"),
            )
        }
    }
}

@Composable
private fun LedgerNavigationRail(
    activeTab: LedgerTab,
    onSelectTab: (LedgerTab) -> Unit,
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        LedgerTab.entries.forEach { tab ->
            val selected = tab == activeTab
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = tabIcon(tab, selected),
                        contentDescription = tab.label,
                    )
                },
                label = { Text(tab.label) },
                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}"),
            )
        }
    }
}

private fun tabIcon(tab: LedgerTab, selected: Boolean) = when (tab) {
    LedgerTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
    LedgerTab.ENTRIES -> if (selected) Icons.AutoMirrored.Rounded.FormatListBulleted else Icons.AutoMirrored.Outlined.FormatListBulleted
    LedgerTab.ACCOUNTS -> if (selected) Icons.Rounded.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet
    LedgerTab.PEOPLE -> if (selected) Icons.Rounded.Group else Icons.Outlined.Group
}
