package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.ai.VoiceErpAiEngine
import com.example.ai.VoiceNavTarget
import com.example.ai.WorkspaceLiveContext
import com.example.auth.signOut
import com.example.data.BarcodeRecord
import com.example.data.BusinessSettings
import com.example.data.CommerceRepository
import com.example.data.CreditDebitNote
import com.example.data.CrmActivity
import com.example.data.CrmCustomer
import com.example.data.CrmDeal
import com.example.data.CrmDealStage
import com.example.data.EmploymentStatus
import com.example.data.ErpBusinessRepository
import com.example.data.Godown
import com.example.data.HrmsFormatters
import com.example.data.HrmsRepository
import com.example.data.InventoryItem
import com.example.data.InventoryStatus
import com.example.data.Invoice
import com.example.data.LeadStatus
import com.example.data.LeaveStatus
import com.example.data.LedgerAccount
import com.example.data.LedgerVoucher
import com.example.data.MastersRepository
import com.example.data.OpsCrmRepository
import com.example.data.PendingRegistration
import com.example.data.PurchaseBill
import com.example.data.Quotation
import com.example.data.SalesOrder
import com.example.data.ScanLog
import com.example.data.StockGroup
import com.example.data.StockUnit
import com.example.data.WorkspaceProfile
import com.example.ui.components.LoadingPanel
import com.example.ui.viewmodel.CashBookViewModel
import com.example.ui.viewmodel.CommerceViewModel
import com.example.ui.viewmodel.DigitalPaymentReconViewModel
import com.example.ui.viewmodel.ErpSuiteViewModel
import com.example.ui.viewmodel.HrmsViewModel
import com.example.ui.viewmodel.MastersViewModel
import com.example.ui.viewmodel.OpsCrmViewModel
import com.example.ui.viewmodel.UiState
import com.example.ui.viewmodel.VoiceAiViewModel
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class HrmsDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    OVERVIEW(
        route = "overview",
        labelRes = R.string.nav_overview,
        selectedIcon = Icons.Rounded.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTag = "nav_overview"
    ),
    VOICE_AI(
        route = "voice_ai",
        labelRes = R.string.nav_voice_ai,
        selectedIcon = Icons.Rounded.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_voice_ai"
    ),
    PEOPLE(
        route = "people",
        labelRes = R.string.nav_people,
        selectedIcon = Icons.Rounded.Groups,
        unselectedIcon = Icons.Outlined.Groups,
        testTag = "nav_people"
    ),
    CHECK_IN(
        route = "check_in",
        labelRes = R.string.nav_check_in,
        selectedIcon = Icons.Rounded.HowToReg,
        unselectedIcon = Icons.Outlined.HowToReg,
        testTag = "nav_check_in"
    ),
    LEADS(
        route = "leads",
        labelRes = R.string.nav_leads,
        selectedIcon = Icons.Rounded.TrendingUp,
        unselectedIcon = Icons.Outlined.TrendingUp,
        testTag = "nav_leads"
    ),
    COMMERCE(
        route = "commerce",
        labelRes = R.string.nav_commerce,
        selectedIcon = Icons.Rounded.Storefront,
        unselectedIcon = Icons.Outlined.Storefront,
        testTag = "nav_commerce"
    ),
    MASTERS(
        route = "masters",
        labelRes = R.string.nav_masters,
        selectedIcon = Icons.Rounded.AccountTree,
        unselectedIcon = Icons.Outlined.AccountTree,
        testTag = "nav_masters"
    ),
    CASH_BOOK(
        route = "cash_book",
        labelRes = R.string.nav_cash_book,
        selectedIcon = Icons.Rounded.MenuBook,
        unselectedIcon = Icons.Outlined.MenuBook,
        testTag = "nav_cash_book"
    ),
    UPI_BANK_RECON(
        route = "upi_bank_recon",
        labelRes = R.string.nav_upi_recon,
        selectedIcon = Icons.Rounded.AccountBalance,
        unselectedIcon = Icons.Outlined.AccountBalance,
        testTag = "nav_upi_recon"
    ),
    BARCODES(
        route = "barcodes",
        labelRes = R.string.nav_barcodes,
        selectedIcon = Icons.Rounded.QrCodeScanner,
        unselectedIcon = Icons.Outlined.QrCodeScanner,
        testTag = "nav_barcodes"
    ),
    CALCULATOR(
        route = "calculator",
        labelRes = R.string.nav_calculator,
        selectedIcon = Icons.Rounded.Calculate,
        unselectedIcon = Icons.Outlined.Calculate,
        testTag = "nav_calculator"
    ),
    TIME_LEAVE(
        route = "time_leave",
        labelRes = R.string.nav_time_leave,
        selectedIcon = Icons.Rounded.EventAvailable,
        unselectedIcon = Icons.Outlined.EventAvailable,
        testTag = "nav_time_leave"
    ),
    PAYROLL(
        route = "payroll",
        labelRes = R.string.nav_payroll,
        selectedIcon = Icons.Rounded.AccountBalanceWallet,
        unselectedIcon = Icons.Outlined.AccountBalanceWallet,
        testTag = "nav_payroll"
    ),
    REPORTS(
        route = "reports",
        labelRes = R.string.nav_reports,
        selectedIcon = Icons.Rounded.Assessment,
        unselectedIcon = Icons.Outlined.Assessment,
        testTag = "nav_reports"
    ),
    PURCHASES(
        route = "purchases",
        labelRes = R.string.nav_purchases,
        selectedIcon = Icons.Rounded.ShoppingCart,
        unselectedIcon = Icons.Outlined.ShoppingCart,
        testTag = "nav_purchases"
    ),
    SETTINGS(
        route = "settings",
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
}

private val CompactPrimaryDestinations = listOf(
    HrmsDestination.OVERVIEW,
    HrmsDestination.VOICE_AI,
    HrmsDestination.LEADS,
    HrmsDestination.COMMERCE
)

private val CompactMoreDestinations = listOf(
    HrmsDestination.REPORTS,
    HrmsDestination.PURCHASES,
    HrmsDestination.UPI_BANK_RECON,
    HrmsDestination.CASH_BOOK,
    HrmsDestination.MASTERS,
    HrmsDestination.SETTINGS,
    HrmsDestination.PEOPLE,
    HrmsDestination.BARCODES,
    HrmsDestination.CALCULATOR,
    HrmsDestination.CHECK_IN,
    HrmsDestination.TIME_LEAVE,
    HrmsDestination.PAYROLL
)

@Composable
fun HrmsAppShell(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
    pendingRegistration: PendingRegistration?,
    onRegistrationConsumed: () -> Unit,
    onSignedOut: () -> Unit
) {
    val viewModel: HrmsViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                HrmsViewModel(
                    repository = HrmsRepository(db),
                    currentUserId = currentUserId,
                    initialDisplayName = userDisplayName,
                    initialEmail = userEmail,
                    initialRegistration = pendingRegistration
                )
            }
        }
    )

    val commerceViewModel: CommerceViewModel = viewModel(
        key = "commerce_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CommerceViewModel(
                    repository = CommerceRepository(db),
                    currentUserId = currentUserId,
                    mastersRepository = MastersRepository(db)
                )
            }
        }
    )

    val opsCrmViewModel: OpsCrmViewModel = viewModel(
        key = "ops_crm_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                OpsCrmViewModel(
                    repository = OpsCrmRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val mastersViewModel: MastersViewModel = viewModel(
        key = "masters_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MastersViewModel(
                    repository = MastersRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val voiceAiViewModel: VoiceAiViewModel = viewModel(
        key = "voice_ai_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                VoiceAiViewModel(
                    aiEngine = VoiceErpAiEngine(),
                    commerceRepository = CommerceRepository(db),
                    hrmsRepository = HrmsRepository(db),
                    opsCrmRepository = OpsCrmRepository(db),
                    mastersRepository = MastersRepository(db)
                )
            }
        }
    )

    val cashBookViewModel: CashBookViewModel = viewModel(
        key = "cashbook_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CashBookViewModel(repository = MastersRepository(db))
            }
        }
    )

    val digitalReconViewModel: DigitalPaymentReconViewModel = viewModel(
        key = "digital_recon_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                DigitalPaymentReconViewModel(
                    mastersRepository = MastersRepository(db),
                    commerceRepository = CommerceRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val erpSuiteViewModel: ErpSuiteViewModel = viewModel(
        key = "erp_suite_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ErpSuiteViewModel(
                    erpRepository = ErpBusinessRepository(db),
                    mastersRepository = MastersRepository(db),
                    commerceRepository = CommerceRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val profileState by viewModel.workspaceProfile.collectAsStateWithLifecycle()
    val isRegisteringWorkspace by viewModel.isRegisteringWorkspace.collectAsStateWithLifecycle()
    val employeesState by viewModel.employees.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendance.collectAsStateWithLifecycle()
    val leaveState by viewModel.leaveRequests.collectAsStateWithLifecycle()
    val payrollState by viewModel.payrollRecords.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcements.collectAsStateWithLifecycle()
    val checkInsState by viewModel.checkIns.collectAsStateWithLifecycle()
    val leadsState by viewModel.leads.collectAsStateWithLifecycle()

    val inventoryState by commerceViewModel.inventory.collectAsStateWithLifecycle()
    val quotationsState by commerceViewModel.quotations.collectAsStateWithLifecycle()
    val ordersState by commerceViewModel.orders.collectAsStateWithLifecycle()
    val invoicesState by commerceViewModel.invoices.collectAsStateWithLifecycle()

    val barcodesState by opsCrmViewModel.barcodes.collectAsStateWithLifecycle()
    val scanLogsState by opsCrmViewModel.scanLogs.collectAsStateWithLifecycle()
    val crmCustomersState by opsCrmViewModel.crmCustomers.collectAsStateWithLifecycle()
    val crmDealsState by opsCrmViewModel.crmDeals.collectAsStateWithLifecycle()
    val crmActivitiesState by opsCrmViewModel.crmActivities.collectAsStateWithLifecycle()

    val stockGroupsState by mastersViewModel.stockGroups.collectAsStateWithLifecycle()
    val stockUnitsState by mastersViewModel.stockUnits.collectAsStateWithLifecycle()
    val godownsState by mastersViewModel.godowns.collectAsStateWithLifecycle()
    val ledgersState by mastersViewModel.ledgers.collectAsStateWithLifecycle()
    val vouchersState by mastersViewModel.vouchers.collectAsStateWithLifecycle()

    val businessSettings by erpSuiteViewModel.businessSettings.collectAsStateWithLifecycle()
    val purchaseBillsState by erpSuiteViewModel.purchaseBills.collectAsStateWithLifecycle()
    val creditDebitNotesState by erpSuiteViewModel.creditDebitNotes.collectAsStateWithLifecycle()

    var currentDestination by rememberSaveable { mutableStateOf(HrmsDestination.OVERVIEW) }
    var selectedCommerceTab by rememberSaveable { mutableStateOf(CommerceTab.ORDERS) }
    var selectedMastersTab by rememberSaveable { mutableStateOf(MastersTab.STOCK_MASTERS) }
    var selectedBarcodeTab by rememberSaveable { mutableStateOf(BarcodeHubTab.SCANNER) }
    var selectedCrmTab by rememberSaveable { mutableStateOf(CrmTab.LEADS) }
    var openGstUploadOnMasters by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(pendingRegistration) {
        if (pendingRegistration != null) {
            onRegistrationConsumed()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(commerceViewModel) {
        commerceViewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(opsCrmViewModel) {
        opsCrmViewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(mastersViewModel) {
        mastersViewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(voiceAiViewModel) {
        voiceAiViewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(cashBookViewModel) {
        cashBookViewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(digitalReconViewModel) {
        digitalReconViewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(erpSuiteViewModel) {
        erpSuiteViewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val handleVoiceNavTarget: (VoiceNavTarget) -> Unit = { target ->
        when (target) {
            VoiceNavTarget.NONE -> Unit
            VoiceNavTarget.DASHBOARD -> currentDestination = HrmsDestination.OVERVIEW
            VoiceNavTarget.ORDERS -> {
                selectedCommerceTab = CommerceTab.ORDERS
                currentDestination = HrmsDestination.COMMERCE
            }
            VoiceNavTarget.QUOTES -> {
                selectedCommerceTab = CommerceTab.QUOTES
                currentDestination = HrmsDestination.COMMERCE
            }
            VoiceNavTarget.INVENTORY -> {
                selectedCommerceTab = CommerceTab.INVENTORY
                currentDestination = HrmsDestination.COMMERCE
            }
            VoiceNavTarget.INVOICES -> {
                selectedCommerceTab = CommerceTab.INVOICES
                currentDestination = HrmsDestination.COMMERCE
            }
            VoiceNavTarget.STOCK_MASTERS -> {
                selectedMastersTab = MastersTab.STOCK_MASTERS
                currentDestination = HrmsDestination.MASTERS
            }
            VoiceNavTarget.LEDGERS -> {
                selectedMastersTab = MastersTab.LEDGERS
                currentDestination = HrmsDestination.MASTERS
            }
            VoiceNavTarget.VOUCHERS -> {
                selectedMastersTab = MastersTab.VOUCHERS
                currentDestination = HrmsDestination.MASTERS
            }
            VoiceNavTarget.CRM_LEADS -> {
                selectedCrmTab = CrmTab.LEADS
                currentDestination = HrmsDestination.LEADS
            }
            VoiceNavTarget.CRM_CUSTOMERS -> {
                selectedCrmTab = CrmTab.CUSTOMERS
                currentDestination = HrmsDestination.LEADS
            }
            VoiceNavTarget.CRM_DEALS -> {
                selectedCrmTab = CrmTab.DEALS
                currentDestination = HrmsDestination.LEADS
            }
            VoiceNavTarget.CRM_ACTIVITIES -> {
                selectedCrmTab = CrmTab.ACTIVITIES
                currentDestination = HrmsDestination.LEADS
            }
            VoiceNavTarget.SCANNER -> {
                selectedBarcodeTab = BarcodeHubTab.SCANNER
                currentDestination = HrmsDestination.BARCODES
            }
            VoiceNavTarget.BARCODES -> {
                selectedBarcodeTab = BarcodeHubTab.CATALOG
                currentDestination = HrmsDestination.BARCODES
            }
            VoiceNavTarget.CALCULATOR -> currentDestination = HrmsDestination.CALCULATOR
            VoiceNavTarget.PEOPLE -> currentDestination = HrmsDestination.PEOPLE
            VoiceNavTarget.CHECK_IN -> currentDestination = HrmsDestination.CHECK_IN
            VoiceNavTarget.LEAVE -> currentDestination = HrmsDestination.TIME_LEAVE
            VoiceNavTarget.PAYROLL -> currentDestination = HrmsDestination.PAYROLL
        }
    }

    LaunchedEffect(voiceAiViewModel) {
        voiceAiViewModel.navigationEvents.collect { target ->
            handleVoiceNavTarget(target)
        }
    }

    // If user authenticated via Google Sign-In but has not registered a workspace yet,
    // present the workspace registration step before entering the HRMS dashboard.
    when (val pState = profileState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                LoadingPanel()
            }
            return
        }
        is UiState.Success -> {
            if (pState.data == null) {
                if (isRegisteringWorkspace) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        LoadingPanel()
                    }
                } else {
                    CompleteRegistrationScreen(
                        userDisplayName = userDisplayName,
                        userEmail = userEmail,
                        isSubmitting = isRegisteringWorkspace,
                        onCompleteRegistration = { name, org, title ->
                            viewModel.completeWorkspaceRegistration(name, org, title)
                        },
                        onSignOut = {
                            signOut(
                                credentialManager = credentialManager,
                                scope = scope,
                                onSignOutComplete = onSignedOut
                            )
                        }
                    )
                }
                return
            }
        }
        is UiState.Error -> { /* Allow entering shell so inline error banner is visible */ }
    }

    // Navigate back to Overview when pressing Back on secondary tabs
    BackHandler(enabled = currentDestination != HrmsDestination.OVERVIEW) {
        currentDestination = HrmsDestination.OVERVIEW
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        if (useNavRail) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        Spacer(Modifier.height(12.dp))
                        HrmsDestination.entries.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .widthIn(max = 860.dp)
                        ) {
                            HrmsDestinationContent(
                                destination = currentDestination,
                                selectedCommerceTab = selectedCommerceTab,
                                onSelectCommerceTab = { selectedCommerceTab = it },
                                selectedMastersTab = selectedMastersTab,
                                onSelectMastersTab = { selectedMastersTab = it },
                                openGstUploadOnMasters = openGstUploadOnMasters,
                                onGstUploadConsumed = { openGstUploadOnMasters = false },
                                onOpenGstCertificateUpload = {
                                    selectedMastersTab = MastersTab.LEDGERS
                                    openGstUploadOnMasters = true
                                    currentDestination = HrmsDestination.MASTERS
                                },
                                selectedBarcodeTab = selectedBarcodeTab,
                                onSelectBarcodeTab = { selectedBarcodeTab = it },
                                selectedCrmTab = selectedCrmTab,
                                onSelectCrmTab = { selectedCrmTab = it },
                                profileState = profileState,
                                employeesState = employeesState,
                                attendanceState = attendanceState,
                                leaveState = leaveState,
                                payrollState = payrollState,
                                announcementsState = announcementsState,
                                checkInsState = checkInsState,
                                leadsState = leadsState,
                                inventoryState = inventoryState,
                                quotationsState = quotationsState,
                                ordersState = ordersState,
                                invoicesState = invoicesState,
                                barcodesState = barcodesState,
                                scanLogsState = scanLogsState,
                                crmCustomersState = crmCustomersState,
                                crmDealsState = crmDealsState,
                                crmActivitiesState = crmActivitiesState,
                                stockGroupsState = stockGroupsState,
                                stockUnitsState = stockUnitsState,
                                godownsState = godownsState,
                                ledgersState = ledgersState,
                                vouchersState = vouchersState,
                                fallbackUserName = userDisplayName,
                                viewModel = viewModel,
                                commerceViewModel = commerceViewModel,
                                opsCrmViewModel = opsCrmViewModel,
                                mastersViewModel = mastersViewModel,
                                voiceAiViewModel = voiceAiViewModel,
                                cashBookViewModel = cashBookViewModel,
                                digitalReconViewModel = digitalReconViewModel,
                                erpSuiteViewModel = erpSuiteViewModel,
                                businessSettings = businessSettings,
                                purchaseBillsState = purchaseBillsState,
                                creditDebitNotesState = creditDebitNotesState,
                                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                                onNavigate = { currentDestination = it },
                                onNavigateVoiceTarget = handleVoiceNavTarget,
                                onNavigateToCommerce = { tab ->
                                    selectedCommerceTab = tab
                                    currentDestination = HrmsDestination.COMMERCE
                                },
                                onNavigateToMasters = { tab ->
                                    selectedMastersTab = tab
                                    currentDestination = HrmsDestination.MASTERS
                                },
                                onNavigateToBarcodes = { tab ->
                                    selectedBarcodeTab = tab
                                    currentDestination = HrmsDestination.BARCODES
                                },
                                onNavigateToCrm = { tab ->
                                    selectedCrmTab = tab
                                    currentDestination = HrmsDestination.LEADS
                                },
                                onOpenProfile = { showProfileDialog = true }
                            )
                        }
                    }
                }
            }
        } else {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        CompactPrimaryDestinations.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                        val isMoreSelected = currentDestination in CompactMoreDestinations
                        NavigationBarItem(
                            selected = isMoreSelected,
                            onClick = { showMoreSheet = true },
                            icon = {
                                Icon(
                                    imageVector = if (isMoreSelected) Icons.Rounded.MoreHoriz else Icons.Outlined.MoreHoriz,
                                    contentDescription = stringResource(R.string.nav_more)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_more)) },
                            modifier = Modifier.testTag("nav_more")
                        )
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(bottom = innerPadding.calculateBottomPadding())
                ) {
                    HrmsDestinationContent(
                        destination = currentDestination,
                        selectedCommerceTab = selectedCommerceTab,
                        onSelectCommerceTab = { selectedCommerceTab = it },
                        selectedMastersTab = selectedMastersTab,
                        onSelectMastersTab = { selectedMastersTab = it },
                        selectedBarcodeTab = selectedBarcodeTab,
                        onSelectBarcodeTab = { selectedBarcodeTab = it },
                        selectedCrmTab = selectedCrmTab,
                        onSelectCrmTab = { selectedCrmTab = it },
                        profileState = profileState,
                        employeesState = employeesState,
                        attendanceState = attendanceState,
                        leaveState = leaveState,
                        payrollState = payrollState,
                        announcementsState = announcementsState,
                        checkInsState = checkInsState,
                        leadsState = leadsState,
                        inventoryState = inventoryState,
                        quotationsState = quotationsState,
                        ordersState = ordersState,
                        invoicesState = invoicesState,
                        barcodesState = barcodesState,
                        scanLogsState = scanLogsState,
                        crmCustomersState = crmCustomersState,
                        crmDealsState = crmDealsState,
                        crmActivitiesState = crmActivitiesState,
                        stockGroupsState = stockGroupsState,
                        stockUnitsState = stockUnitsState,
                        godownsState = godownsState,
                        ledgersState = ledgersState,
                        vouchersState = vouchersState,
                        fallbackUserName = userDisplayName,
                        viewModel = viewModel,
                        commerceViewModel = commerceViewModel,
                        opsCrmViewModel = opsCrmViewModel,
                        mastersViewModel = mastersViewModel,
                        voiceAiViewModel = voiceAiViewModel,
                        cashBookViewModel = cashBookViewModel,
                        digitalReconViewModel = digitalReconViewModel,
                        erpSuiteViewModel = erpSuiteViewModel,
                        businessSettings = businessSettings,
                        purchaseBillsState = purchaseBillsState,
                        creditDebitNotesState = creditDebitNotesState,
                        onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                        onNavigate = { currentDestination = it },
                        onNavigateVoiceTarget = handleVoiceNavTarget,
                        onNavigateToCommerce = { tab ->
                            selectedCommerceTab = tab
                            currentDestination = HrmsDestination.COMMERCE
                        },
                        onNavigateToMasters = { tab ->
                            selectedMastersTab = tab
                            currentDestination = HrmsDestination.MASTERS
                        },
                        openGstUploadOnMasters = openGstUploadOnMasters,
                        onGstUploadConsumed = { openGstUploadOnMasters = false },
                        onOpenGstCertificateUpload = {
                            selectedMastersTab = MastersTab.LEDGERS
                            openGstUploadOnMasters = true
                            currentDestination = HrmsDestination.MASTERS
                        },
                        onNavigateToBarcodes = { tab ->
                            selectedBarcodeTab = tab
                            currentDestination = HrmsDestination.BARCODES
                        },
                        onNavigateToCrm = { tab ->
                            selectedCrmTab = tab
                            currentDestination = HrmsDestination.LEADS
                        },
                        onOpenProfile = { showProfileDialog = true }
                    )
                }
            }
        }
    }

    if (showMoreSheet) {
        MoreModulesSheet(
            currentDestination = currentDestination,
            onSelectDestination = { dest ->
                currentDestination = dest
                showMoreSheet = false
            },
            onDismiss = { showMoreSheet = false }
        )
    }

    if (showProfileDialog) {
        val currentProfile = (profileState as? UiState.Success)?.data
        WorkspaceProfileDialog(
            profile = currentProfile,
            fallbackName = userDisplayName,
            fallbackEmail = userEmail,
            onDismiss = { showProfileDialog = false },
            onSave = { name, org, title ->
                viewModel.updateWorkspaceProfile(name, org, title)
                showProfileDialog = false
            },
            onSignOut = {
                showProfileDialog = false
                signOut(
                    credentialManager = credentialManager,
                    scope = scope,
                    onSignOutComplete = onSignedOut
                )
            }
        )
    }
}

@Composable
private fun HrmsDestinationContent(
    destination: HrmsDestination,
    selectedCommerceTab: CommerceTab,
    onSelectCommerceTab: (CommerceTab) -> Unit,
    selectedMastersTab: MastersTab,
    onSelectMastersTab: (MastersTab) -> Unit,
    openGstUploadOnMasters: Boolean,
    onGstUploadConsumed: () -> Unit,
    onOpenGstCertificateUpload: () -> Unit,
    selectedBarcodeTab: BarcodeHubTab,
    onSelectBarcodeTab: (BarcodeHubTab) -> Unit,
    selectedCrmTab: CrmTab,
    onSelectCrmTab: (CrmTab) -> Unit,
    profileState: UiState<WorkspaceProfile?>,
    employeesState: UiState<List<com.example.data.Employee>>,
    attendanceState: UiState<List<com.example.data.AttendanceRecord>>,
    leaveState: UiState<List<com.example.data.LeaveRequest>>,
    payrollState: UiState<List<com.example.data.PayrollRecord>>,
    announcementsState: UiState<List<com.example.data.Announcement>>,
    checkInsState: UiState<List<com.example.data.EmployeeCheckIn>>,
    leadsState: UiState<List<com.example.data.Lead>>,
    inventoryState: UiState<List<InventoryItem>>,
    quotationsState: UiState<List<Quotation>>,
    ordersState: UiState<List<SalesOrder>>,
    invoicesState: UiState<List<Invoice>>,
    barcodesState: UiState<List<BarcodeRecord>>,
    scanLogsState: UiState<List<ScanLog>>,
    crmCustomersState: UiState<List<CrmCustomer>>,
    crmDealsState: UiState<List<CrmDeal>>,
    crmActivitiesState: UiState<List<CrmActivity>>,
    stockGroupsState: UiState<List<StockGroup>>,
    stockUnitsState: UiState<List<StockUnit>>,
    godownsState: UiState<List<Godown>>,
    ledgersState: UiState<List<LedgerAccount>>,
    vouchersState: UiState<List<LedgerVoucher>>,
    fallbackUserName: String,
    viewModel: HrmsViewModel,
    commerceViewModel: CommerceViewModel,
    opsCrmViewModel: OpsCrmViewModel,
    mastersViewModel: MastersViewModel,
    voiceAiViewModel: VoiceAiViewModel,
    cashBookViewModel: CashBookViewModel,
    digitalReconViewModel: DigitalPaymentReconViewModel,
    erpSuiteViewModel: ErpSuiteViewModel,
    businessSettings: BusinessSettings,
    purchaseBillsState: UiState<List<PurchaseBill>>,
    creditDebitNotesState: UiState<List<CreditDebitNote>>,
    onShowMessage: (String) -> Unit,
    onNavigate: (HrmsDestination) -> Unit,
    onNavigateVoiceTarget: (VoiceNavTarget) -> Unit,
    onNavigateToCommerce: (CommerceTab) -> Unit,
    onNavigateToMasters: (MastersTab) -> Unit,
    onNavigateToBarcodes: (BarcodeHubTab) -> Unit,
    onNavigateToCrm: (CrmTab) -> Unit,
    onOpenProfile: () -> Unit
) {
    val profile = (profileState as? UiState.Success)?.data
    val operatorName = profile?.displayName?.ifBlank { fallbackUserName }
        ?: fallbackUserName.ifBlank { "Operator" }

    when (destination) {
        HrmsDestination.OVERVIEW -> DashboardScreen(
            profileState = profileState,
            employeesState = employeesState,
            attendanceState = attendanceState,
            leaveState = leaveState,
            payrollState = payrollState,
            announcementsState = announcementsState,
            checkInsState = checkInsState,
            leadsState = leadsState,
            inventoryState = inventoryState,
            quotationsState = quotationsState,
            ordersState = ordersState,
            invoicesState = invoicesState,
            barcodesState = barcodesState,
            scanLogsState = scanLogsState,
            crmCustomersState = crmCustomersState,
            crmDealsState = crmDealsState,
            crmActivitiesState = crmActivitiesState,
            stockGroupsState = stockGroupsState,
            stockUnitsState = stockUnitsState,
            godownsState = godownsState,
            ledgersState = ledgersState,
            vouchersState = vouchersState,
            fallbackUserName = fallbackUserName,
            onOpenProfileDialog = onOpenProfile,
            onClockIn = { mode -> viewModel.clockIn(mode) },
            onClockOut = { record -> viewModel.clockOut(record) },
            onNavigateToVoiceAi = { onNavigate(HrmsDestination.VOICE_AI) },
            onOpenGstCertificateUpload = onOpenGstCertificateUpload,
            onOpenCashBook = { onNavigate(HrmsDestination.CASH_BOOK) },
            onOpenUpiBankRecon = { onNavigate(HrmsDestination.UPI_BANK_RECON) },
            onNavigateToMasters = onNavigateToMasters,
            onNavigateToPeople = { onNavigate(HrmsDestination.PEOPLE) },
            onNavigateToCheckIn = { onNavigate(HrmsDestination.CHECK_IN) },
            onNavigateToCrm = onNavigateToCrm,
            onNavigateToCommerce = onNavigateToCommerce,
            onNavigateToBarcodes = onNavigateToBarcodes,
            onNavigateToCalculator = { onNavigate(HrmsDestination.CALCULATOR) },
            onNavigateToLeave = { onNavigate(HrmsDestination.TIME_LEAVE) },
            onNavigateToPayroll = { onNavigate(HrmsDestination.PAYROLL) },
            onPostAnnouncement = { title, body, priority ->
                viewModel.postAnnouncement(title, body, priority)
            },
            onDeleteAnnouncement = { id -> viewModel.deleteAnnouncement(id) },
            purchaseBillsCount = (purchaseBillsState as? UiState.Success)?.data?.size ?: 0,
            notesCount = (creditDebitNotesState as? UiState.Success)?.data?.size ?: 0,
            companyGstin = businessSettings.gstin,
            onOpenReports = { onNavigate(HrmsDestination.REPORTS) },
            onOpenPurchases = { onNavigate(HrmsDestination.PURCHASES) },
            onOpenSettings = { onNavigate(HrmsDestination.SETTINGS) }
        )

        HrmsDestination.VOICE_AI -> {
            val inventory = (inventoryState as? UiState.Success)?.data.orEmpty()
            val orders = (ordersState as? UiState.Success)?.data.orEmpty()
            val quotes = (quotationsState as? UiState.Success)?.data.orEmpty()
            val invoices = (invoicesState as? UiState.Success)?.data.orEmpty()
            val leads = (leadsState as? UiState.Success)?.data.orEmpty()
            val customers = (crmCustomersState as? UiState.Success)?.data.orEmpty()
            val deals = (crmDealsState as? UiState.Success)?.data.orEmpty()
            val ledgers = (ledgersState as? UiState.Success)?.data.orEmpty()
            val vouchers = (vouchersState as? UiState.Success)?.data.orEmpty()
            val employees = (employeesState as? UiState.Success)?.data.orEmpty()
            val leaves = (leaveState as? UiState.Success)?.data.orEmpty()

            val stockValueCents = inventory.sumOf { it.unitPriceCents * it.quantityOnHand.toLong() }
            val lowStockCount = inventory.count {
                it.statusEnum() == InventoryStatus.LOW_STOCK || it.statusEnum() == InventoryStatus.OUT_OF_STOCK
            }
            val invoicedCents = invoices.sumOf { it.totalCents }
            val openPipelineCents =
                leads.filter { it.statusEnum() != LeadStatus.LOST && it.statusEnum() != LeadStatus.WON }
                    .sumOf { it.estimatedValueCents } +
                    deals.filter { it.stageEnum() != CrmDealStage.CLOSED_LOST && it.stageEnum() != CrmDealStage.CLOSED_WON }
                        .sumOf { it.valueCents }

            val liveContext = WorkspaceLiveContext(
                organizationName = profile?.organizationName?.ifBlank { "PeopleDesk ERP" } ?: "PeopleDesk ERP",
                operatorName = operatorName,
                todayDate = HrmsFormatters.todayDateKey(),
                totalInventoryCount = inventory.size,
                lowStockCount = lowStockCount,
                stockValueRupees = HrmsFormatters.formatCurrencyCents(stockValueCents),
                topInventoryPreview = inventory.take(5).joinToString(", ") {
                    "${it.name} (Qty ${it.quantityOnHand} @ ${HrmsFormatters.formatCurrencyCents(it.unitPriceCents)})"
                },
                ordersCount = orders.size,
                quotesCount = quotes.size,
                invoicesCount = invoices.size,
                invoicedTotalRupees = HrmsFormatters.formatCurrencyCents(invoicedCents),
                leadsCount = leads.size,
                customersCount = customers.size,
                dealsCount = deals.size,
                openPipelineRupees = HrmsFormatters.formatCurrencyCents(openPipelineCents),
                ledgersCount = ledgers.size,
                topLedgersPreview = ledgers.take(6).joinToString(", ") {
                    "${it.name} (${HrmsFormatters.formatCurrencyCents(it.currentBalanceCents)} ${it.currentSideEnum().shortLabel})"
                },
                vouchersCount = vouchers.size,
                activeEmployeesCount = employees.count { it.statusEnum() == EmploymentStatus.ACTIVE },
                pendingLeavesCount = leaves.count { it.statusEnum() == LeaveStatus.PENDING }
            )

            VoiceAiAssistantScreen(
                workspaceContext = liveContext,
                existingLedgers = ledgers,
                voiceAiViewModel = voiceAiViewModel,
                onNavigateTarget = onNavigateVoiceTarget
            )
        }

        HrmsDestination.PEOPLE -> EmployeesScreen(
            employeesState = employeesState,
            onAddEmployee = viewModel::addEmployee,
            onUpdateEmployee = viewModel::updateEmployee,
            onUpdateStatus = viewModel::updateEmployeeStatus,
            onDeleteEmployee = viewModel::deleteEmployee
        )

        HrmsDestination.CHECK_IN -> CheckInScreen(
            profileState = profileState,
            employeesState = employeesState,
            checkInsState = checkInsState,
            fallbackUserName = fallbackUserName,
            onCheckIn = viewModel::checkInEmployee,
            onCheckOut = viewModel::checkOutEmployee,
            onDeleteCheckIn = viewModel::deleteCheckIn
        )

        HrmsDestination.LEADS -> CrmHubScreen(
            selectedTab = selectedCrmTab,
            onSelectTab = onSelectCrmTab,
            profileState = profileState,
            employeesState = employeesState,
            leadsState = leadsState,
            customersState = crmCustomersState,
            dealsState = crmDealsState,
            activitiesState = crmActivitiesState,
            fallbackUserName = fallbackUserName,
            onAddLead = viewModel::addLead,
            onUpdateLead = viewModel::updateLead,
            onUpdateLeadStatus = viewModel::updateLeadStatus,
            onDeleteLead = viewModel::deleteLead,
            opsCrmViewModel = opsCrmViewModel
        )

        HrmsDestination.COMMERCE -> CommerceHubScreen(
            selectedTab = selectedCommerceTab,
            onSelectTab = onSelectCommerceTab,
            inventoryState = inventoryState,
            quotationsState = quotationsState,
            ordersState = ordersState,
            invoicesState = invoicesState,
            leadsState = leadsState,
            commerceViewModel = commerceViewModel,
            businessSettings = businessSettings,
            ledgers = (ledgersState as? UiState.Success)?.data.orEmpty(),
            onShowMessage = onShowMessage
        )

        HrmsDestination.MASTERS -> MastersHubScreen(
            selectedTab = selectedMastersTab,
            onSelectTab = onSelectMastersTab,
            stockGroupsState = stockGroupsState,
            stockUnitsState = stockUnitsState,
            godownsState = godownsState,
            ledgersState = ledgersState,
            vouchersState = vouchersState,
            inventoryItemCount = (inventoryState as? UiState.Success)?.data?.size ?: 0,
            onOpenStockItems = { onNavigateToCommerce(CommerceTab.INVENTORY) },
            mastersViewModel = mastersViewModel,
            openGstImportOnEntry = openGstUploadOnMasters,
            onGstImportEntryConsumed = onGstUploadConsumed,
            onOpenCashBook = { onNavigate(HrmsDestination.CASH_BOOK) },
            onOpenUpiBankRecon = { onNavigate(HrmsDestination.UPI_BANK_RECON) }
        )

        HrmsDestination.CASH_BOOK -> CashBookReviewScreen(
            ledgersState = ledgersState,
            cashBookViewModel = cashBookViewModel,
            onNavigateBack = { onNavigate(HrmsDestination.OVERVIEW) },
            onOpenLedgers = { onNavigateToMasters(MastersTab.LEDGERS) },
            onOpenDayBook = { onNavigateToMasters(MastersTab.VOUCHERS) }
        )

        HrmsDestination.UPI_BANK_RECON -> DigitalPaymentReconScreen(
            ledgersState = ledgersState,
            vouchersState = vouchersState,
            invoicesState = invoicesState,
            ordersState = ordersState,
            reconViewModel = digitalReconViewModel,
            onNavigateBack = { onNavigate(HrmsDestination.OVERVIEW) },
            onOpenLedgers = { onNavigateToMasters(MastersTab.LEDGERS) },
            onOpenInvoices = { onNavigateToCommerce(CommerceTab.INVOICES) },
            onOpenDayBook = { onNavigateToMasters(MastersTab.VOUCHERS) }
        )

        HrmsDestination.BARCODES -> BarcodeScanHubScreen(
            selectedTab = selectedBarcodeTab,
            onSelectTab = onSelectBarcodeTab,
            barcodesState = barcodesState,
            scanLogsState = scanLogsState,
            inventoryState = inventoryState,
            operatorName = operatorName,
            opsCrmViewModel = opsCrmViewModel
        )

        HrmsDestination.CALCULATOR -> CalculatorHubScreen()

        HrmsDestination.TIME_LEAVE -> TimeLeaveScreen(
            employeesState = employeesState,
            leaveState = leaveState,
            attendanceState = attendanceState,
            fallbackUserName = fallbackUserName,
            onSubmitLeave = viewModel::submitLeaveRequest,
            onReviewLeave = viewModel::reviewLeaveRequest,
            onDeleteLeave = viewModel::deleteLeaveRequest,
            onLogManualShift = viewModel::logManualShift,
            onDeleteAttendance = viewModel::deleteAttendance
        )

        HrmsDestination.PAYROLL -> PayrollScreen(
            employeesState = employeesState,
            payrollState = payrollState,
            onGenerateRun = viewModel::generateMonthlyPayrollRun,
            onAddPayroll = viewModel::addPayrollRecord,
            onUpdateDraft = viewModel::updateDraftPayroll,
            onAdvanceStatus = viewModel::advancePayrollStatus,
            onDeletePayroll = viewModel::deletePayrollRecord
        )

        HrmsDestination.REPORTS -> ReportsScreen(
            settings = businessSettings,
            invoices = (invoicesState as? UiState.Success)?.data.orEmpty(),
            purchaseBills = (purchaseBillsState as? UiState.Success)?.data.orEmpty(),
            notes = (creditDebitNotesState as? UiState.Success)?.data.orEmpty(),
            ledgers = (ledgersState as? UiState.Success)?.data.orEmpty(),
            vouchers = (vouchersState as? UiState.Success)?.data.orEmpty(),
            inventory = (inventoryState as? UiState.Success)?.data.orEmpty(),
            payrollRecords = (payrollState as? UiState.Success)?.data.orEmpty(),
            onShowMessage = onShowMessage,
            onNavigateBack = { onNavigate(HrmsDestination.OVERVIEW) }
        )

        HrmsDestination.PURCHASES -> PurchasesNotesScreen(
            erpSuiteViewModel = erpSuiteViewModel,
            settings = businessSettings,
            purchaseBillsState = purchaseBillsState,
            notesState = creditDebitNotesState,
            ledgers = (ledgersState as? UiState.Success)?.data.orEmpty(),
            inventory = (inventoryState as? UiState.Success)?.data.orEmpty(),
            onNavigateBack = { onNavigate(HrmsDestination.OVERVIEW) }
        )

        HrmsDestination.SETTINGS -> BusinessSettingsScreen(
            settings = businessSettings,
            onSave = erpSuiteViewModel::saveBusinessSettings,
            onNavigateBack = { onNavigate(HrmsDestination.OVERVIEW) }
        )
    }
}

@Composable
private fun WorkspaceProfileDialog(
    profile: WorkspaceProfile?,
    fallbackName: String,
    fallbackEmail: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit,
    onSignOut: () -> Unit
) {
    var displayName by remember { mutableStateOf(profile?.displayName?.ifBlank { fallbackName } ?: fallbackName) }
    var orgName by remember { mutableStateOf(profile?.organizationName ?: "PeopleDesk HQ") }
    var jobTitle by remember { mutableStateOf(profile?.jobTitle ?: "People Operations Lead") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Workspace Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = profile?.email?.ifBlank { fallbackEmail } ?: fallbackEmail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it; errorText = null },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = orgName,
                    onValueChange = { orgName = it; errorText = null },
                    label = { Text("Organization") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = jobTitle,
                    onValueChange = { jobTitle = it; errorText = null },
                    label = { Text("Job Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                errorText?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(4.dp))
                HorizontalDivider()
                Spacer(Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.auth_sign_out))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val n = displayName.trim()
                    val o = orgName.trim()
                    val j = jobTitle.trim()
                    when {
                        n.length !in 1..80 -> errorText = "Name must be 1 to 80 characters."
                        o.length !in 1..80 -> errorText = "Organization must be 1 to 80 characters."
                        j.length !in 1..80 -> errorText = "Job title must be 1 to 80 characters."
                        else -> onSave(n, o, j)
                    }
                },
                modifier = Modifier.testTag("save_workspace_profile_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoreModulesSheet(
    currentDestination: HrmsDestination,
    onSelectDestination: (HrmsDestination) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Workspace Modules",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            CompactMoreDestinations.forEach { dest ->
                val isSelected = currentDestination == dest
                val subtitle = when (dest) {
                    HrmsDestination.REPORTS -> "Trial Balance, P&L, Balance Sheet, GSTR-1/3B, Ageing, Charts & Exports"
                    HrmsDestination.PURCHASES -> "Vendor purchase bills (ITC), AI bill scanner & Credit/Debit Notes"
                    HrmsDestination.UPI_BANK_RECON -> "Upload UPI screenshots & bank PDFs with self-learning mapping"
                    HrmsDestination.CASH_BOOK -> "Scan two-sided Cash Book (Receipts & Payments) with review"
                    HrmsDestination.MASTERS -> "Stock groups, units (UQC), godowns, ledgers & double-entry day book"
                    HrmsDestination.SETTINGS -> "Company GSTIN, Bank/UPI QR, prefixes & auto-posting toggles"
                    HrmsDestination.PEOPLE -> "Searchable staff directory, roles & compensation"
                    HrmsDestination.BARCODES -> "Live camera scanner, QR/Code 128 catalog & scan logs"
                    HrmsDestination.CALCULATOR -> "Standard, Scientific, GST/Margin, EMI, Salary & Units"
                    HrmsDestination.CHECK_IN -> "Employee attendance check-in & check-out"
                    HrmsDestination.TIME_LEAVE -> "Leave balances, approvals & shift history"
                    HrmsDestination.PAYROLL -> "Monthly payroll runs & employee payslips"
                    else -> ""
                }
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectDestination(dest) }
                        .testTag("more_sheet_${dest.route}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(
                            imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = stringResource(dest.labelRes),
                            tint = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(24.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(dest.labelRes),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
