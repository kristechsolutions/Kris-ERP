package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.AssignmentReturn
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Warehouse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Announcement
import com.example.data.AnnouncementPriority
import com.example.data.AttendanceRecord
import com.example.data.BarcodeRecord
import com.example.data.CheckInStatus
import com.example.data.CrmActivity
import com.example.data.CrmActivityStatus
import com.example.data.CrmCustomer
import com.example.data.CrmDeal
import com.example.data.CrmDealStage
import com.example.data.Employee
import com.example.data.EmployeeCheckIn
import com.example.data.EmploymentStatus
import com.example.data.Godown
import com.example.data.HrmsFormatters
import com.example.data.InventoryItem
import com.example.data.InventoryStatus
import com.example.data.Invoice
import com.example.data.Lead
import com.example.data.LeadStatus
import com.example.data.LeaveRequest
import com.example.data.LeaveStatus
import com.example.data.LedgerAccount
import com.example.data.LedgerVoucher
import com.example.data.PayrollRecord
import com.example.data.Quotation
import com.example.data.SalesOrder
import com.example.data.ScanLog
import com.example.data.StockGroup
import com.example.data.StockUnit
import com.example.data.WorkMode
import com.example.data.WorkspaceProfile
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.InlineErrorBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.delay

private data class DashboardModuleAction(
    val title: String,
    val subtitle: String,
    val badge: String?,
    val icon: ImageVector,
    val tone: BadgeTone,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
fun DashboardScreen(
    profileState: UiState<WorkspaceProfile?>,
    employeesState: UiState<List<Employee>>,
    attendanceState: UiState<List<AttendanceRecord>>,
    leaveState: UiState<List<LeaveRequest>>,
    payrollState: UiState<List<PayrollRecord>>,
    announcementsState: UiState<List<Announcement>>,
    checkInsState: UiState<List<EmployeeCheckIn>>,
    leadsState: UiState<List<Lead>>,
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
    onOpenProfileDialog: () -> Unit,
    onClockIn: (WorkMode) -> Unit,
    onClockOut: (AttendanceRecord) -> Unit,
    onNavigateToVoiceAi: () -> Unit,
    onOpenGstCertificateUpload: () -> Unit,
    onOpenCashBook: () -> Unit,
    onOpenUpiBankRecon: () -> Unit,
    onNavigateToMasters: (MastersTab) -> Unit,
    onNavigateToPeople: () -> Unit,
    onNavigateToCheckIn: () -> Unit,
    onNavigateToCrm: (CrmTab) -> Unit,
    onNavigateToCommerce: (CommerceTab) -> Unit,
    onNavigateToBarcodes: (BarcodeHubTab) -> Unit,
    onNavigateToCalculator: () -> Unit,
    onNavigateToLeave: () -> Unit,
    onNavigateToPayroll: () -> Unit,
    onPostAnnouncement: (String, String, AnnouncementPriority) -> Unit,
    onDeleteAnnouncement: (String) -> Unit,
    purchaseBillsCount: Int = 0,
    notesCount: Int = 0,
    companyGstin: String = "",
    onOpenReports: () -> Unit = {},
    onOpenPurchases: () -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    val profile = (profileState as? UiState.Success)?.data
    val employees = (employeesState as? UiState.Success)?.data.orEmpty()
    val attendance = (attendanceState as? UiState.Success)?.data.orEmpty()
    val leaves = (leaveState as? UiState.Success)?.data.orEmpty()
    val payrolls = (payrollState as? UiState.Success)?.data.orEmpty()
    val announcements = (announcementsState as? UiState.Success)?.data.orEmpty()
    val checkIns = (checkInsState as? UiState.Success)?.data.orEmpty()
    val leads = (leadsState as? UiState.Success)?.data.orEmpty()
    val inventory = (inventoryState as? UiState.Success)?.data.orEmpty()
    val quotations = (quotationsState as? UiState.Success)?.data.orEmpty()
    val orders = (ordersState as? UiState.Success)?.data.orEmpty()
    val invoices = (invoicesState as? UiState.Success)?.data.orEmpty()
    val barcodes = (barcodesState as? UiState.Success)?.data.orEmpty()
    val scanLogs = (scanLogsState as? UiState.Success)?.data.orEmpty()
    val customers = (crmCustomersState as? UiState.Success)?.data.orEmpty()
    val deals = (crmDealsState as? UiState.Success)?.data.orEmpty()
    val activities = (crmActivitiesState as? UiState.Success)?.data.orEmpty()
    val stockGroups = (stockGroupsState as? UiState.Success)?.data.orEmpty()
    val stockUnits = (stockUnitsState as? UiState.Success)?.data.orEmpty()
    val godowns = (godownsState as? UiState.Success)?.data.orEmpty()
    val ledgers = (ledgersState as? UiState.Success)?.data.orEmpty()
    val vouchers = (vouchersState as? UiState.Success)?.data.orEmpty()

    val activeShift = remember(attendance) {
        attendance.firstOrNull { it.status == "CLOCKED_IN" }
    }
    var selectedWorkMode by remember { mutableStateOf(WorkMode.OFFICE) }
    var showAnnouncementDialog by remember { mutableStateOf(false) }

    // Live executive business metrics (all in INR ₹)
    val stockValueCents = remember(inventory) {
        inventory.sumOf { it.unitPriceCents * it.quantityOnHand.toLong() }
    }
    val lowStockCount = remember(inventory) {
        inventory.count { it.statusEnum() == InventoryStatus.LOW_STOCK || it.statusEnum() == InventoryStatus.OUT_OF_STOCK }
    }
    val invoicedTotalCents = remember(invoices) {
        invoices.sumOf { it.totalCents }
    }
    val openPipelineCents = remember(leads, deals) {
        val openLeads = leads.filter { it.statusEnum() != LeadStatus.LOST && it.statusEnum() != LeadStatus.WON }
            .sumOf { it.estimatedValueCents }
        val openDeals = deals.filter { it.stageEnum() != CrmDealStage.CLOSED_LOST && it.stageEnum() != CrmDealStage.CLOSED_WON }
            .sumOf { it.valueCents }
        openLeads + openDeals
    }
    val activeEmployeesCount = employees.count { it.statusEnum() == EmploymentStatus.ACTIVE }
    val activeCheckInsCount = checkIns.count { it.statusEnum() == CheckInStatus.CHECKED_IN }
    val pendingLeavesCount = leaves.count { it.statusEnum() == LeaveStatus.PENDING }
    val openActivitiesCount = activities.count { it.statusEnum() == CrmActivityStatus.SCHEDULED }
    val stockMastersTotal = stockGroups.size + stockUnits.size + godowns.size
    val currentPeriod = remember { HrmsFormatters.currentPayPeriod() }
    val monthlyPayrollCents = remember(payrolls, employees, currentPeriod) {
        val currentMonthRecords = payrolls.filter { it.payPeriod == currentPeriod }
        if (currentMonthRecords.isNotEmpty()) currentMonthRecords.sumOf { it.netPayCents }
        else employees.filter { it.statusEnum() == EmploymentStatus.ACTIVE }.sumOf { it.monthlySalaryCents }
    }

    val displayName = profile?.displayName?.ifBlank { fallbackUserName } ?: fallbackUserName.ifBlank { "Administrator" }
    val orgName = profile?.organizationName?.ifBlank { "Business ERP Suite" } ?: "Business ERP Suite"

    val firstError = listOf(
        profileState, employeesState, attendanceState, leaveState, payrollState,
        announcementsState, inventoryState, invoicesState, ledgersState
    ).filterIsInstance<UiState.Error>().firstOrNull()?.message

    // Categorized ERP Command Center Actions
    val masterCreationActions = listOf(
        DashboardModuleAction(
            title = "Stock Masters",
            subtitle = "Groups, Units (UQC) & Godowns",
            badge = "$stockMastersTotal masters",
            icon = Icons.Rounded.AccountTree,
            tone = BadgeTone.INFO,
            testTag = "dash_btn_stock_masters",
            onClick = { onNavigateToMasters(MastersTab.STOCK_MASTERS) }
        ),
        DashboardModuleAction(
            title = "Stock Items",
            subtitle = "Create SKUs, prices (₹) & stock",
            badge = "${inventory.size} items",
            icon = Icons.Rounded.Inventory2,
            tone = BadgeTone.NEUTRAL,
            testTag = "dash_btn_stock_items",
            onClick = { onNavigateToCommerce(CommerceTab.INVENTORY) }
        ),
        DashboardModuleAction(
            title = "Ledgers Master",
            subtitle = "Accounts, GSTIN & Dr/Cr bal",
            badge = "${ledgers.size} ledgers",
            icon = Icons.Rounded.AccountBalance,
            tone = BadgeTone.POSITIVE,
            testTag = "dash_btn_ledgers_master",
            onClick = { onNavigateToMasters(MastersTab.LEDGERS) }
        ),
        DashboardModuleAction(
            title = "Vouchers / Day Book",
            subtitle = "Receipt, Payment, Contra & Jrnl",
            badge = "${vouchers.size} entries",
            icon = Icons.Rounded.Receipt,
            tone = BadgeTone.WARNING,
            testTag = "dash_btn_vouchers",
            onClick = { onNavigateToMasters(MastersTab.VOUCHERS) }
        )
    )

    val reportsPurchasesActions = listOf(
        DashboardModuleAction(
            title = "Reports & GST Returns",
            subtitle = "Trial Bal, P&L, GSTR-1/3B & PDF",
            badge = "5 Tabs",
            icon = Icons.Rounded.Assessment,
            tone = BadgeTone.POSITIVE,
            testTag = "dash_btn_reports",
            onClick = onOpenReports
        ),
        DashboardModuleAction(
            title = "Purchase Bills & AI",
            subtitle = "Vendor bills, ITC & AI scanner",
            badge = "$purchaseBillsCount bills",
            icon = Icons.Rounded.ShoppingCart,
            tone = BadgeTone.INFO,
            testTag = "dash_btn_purchases",
            onClick = onOpenPurchases
        ),
        DashboardModuleAction(
            title = "Credit & Debit Notes",
            subtitle = "Sales & purchase GST returns",
            badge = "$notesCount notes",
            icon = Icons.Rounded.AssignmentReturn,
            tone = BadgeTone.WARNING,
            testTag = "dash_btn_credit_debit_notes",
            onClick = onOpenPurchases
        ),
        DashboardModuleAction(
            title = "Business & GST Setup",
            subtitle = "GSTIN, Bank/UPI QR & Auto-Post",
            badge = if (companyGstin.isNotBlank()) "GST Active" else "Configure",
            icon = Icons.Rounded.Settings,
            tone = if (companyGstin.isNotBlank()) BadgeTone.POSITIVE else BadgeTone.NEUTRAL,
            testTag = "dash_btn_business_settings",
            onClick = onOpenSettings
        )
    )

    val commerceActions = listOf(
        DashboardModuleAction(
            title = "Invoicing",
            subtitle = "GST tax invoices & payments",
            badge = "${invoices.size} bills",
            icon = Icons.Rounded.ReceiptLong,
            tone = BadgeTone.POSITIVE,
            testTag = "dash_btn_invoicing",
            onClick = { onNavigateToCommerce(CommerceTab.INVOICES) }
        ),
        DashboardModuleAction(
            title = "Sales Orders",
            subtitle = "Track order fulfillment",
            badge = "${orders.size} orders",
            icon = Icons.Rounded.ShoppingBag,
            tone = BadgeTone.INFO,
            testTag = "dash_btn_orders",
            onClick = { onNavigateToCommerce(CommerceTab.ORDERS) }
        ),
        DashboardModuleAction(
            title = "Quotations",
            subtitle = "Estimates & price quotes",
            badge = "${quotations.size} quotes",
            icon = Icons.Rounded.Description,
            tone = BadgeTone.NEUTRAL,
            testTag = "dash_btn_quotations",
            onClick = { onNavigateToCommerce(CommerceTab.QUOTES) }
        ),
        DashboardModuleAction(
            title = "Inventory",
            subtitle = if (lowStockCount > 0) "$lowStockCount low stock alert" else "Stock levels & valuation",
            badge = HrmsFormatters.formatCompactCurrencyCents(stockValueCents),
            icon = Icons.Rounded.Warehouse,
            tone = if (lowStockCount > 0) BadgeTone.WARNING else BadgeTone.POSITIVE,
            testTag = "dash_btn_inventory",
            onClick = { onNavigateToCommerce(CommerceTab.INVENTORY) }
        )
    )

    val crmActions = listOf(
        DashboardModuleAction(
            title = "Leads Pipeline",
            subtitle = "Prospects & qualification",
            badge = "${leads.size} leads",
            icon = Icons.Rounded.TrendingUp,
            tone = BadgeTone.INFO,
            testTag = "dash_btn_crm_leads",
            onClick = { onNavigateToCrm(CrmTab.LEADS) }
        ),
        DashboardModuleAction(
            title = "Customers",
            subtitle = "Accounts, tiers & LTV (₹)",
            badge = "${customers.size} clients",
            icon = Icons.Rounded.Business,
            tone = BadgeTone.POSITIVE,
            testTag = "dash_btn_crm_customers",
            onClick = { onNavigateToCrm(CrmTab.CUSTOMERS) }
        ),
        DashboardModuleAction(
            title = "Sales Deals",
            subtitle = "Opportunities & win stages",
            badge = "${deals.size} deals",
            icon = Icons.Rounded.Handshake,
            tone = BadgeTone.WARNING,
            testTag = "dash_btn_crm_deals",
            onClick = { onNavigateToCrm(CrmTab.DEALS) }
        ),
        DashboardModuleAction(
            title = "CRM Activities",
            subtitle = "Calls, demos & follow-ups",
            badge = "$openActivitiesCount open",
            icon = Icons.Rounded.TaskAlt,
            tone = BadgeTone.NEUTRAL,
            testTag = "dash_btn_crm_activities",
            onClick = { onNavigateToCrm(CrmTab.ACTIVITIES) }
        )
    )

    val toolsActions = listOf(
        DashboardModuleAction(
            title = "Barcode Scanner",
            subtitle = "Live camera QR & 1D scan",
            badge = "Camera",
            icon = Icons.Rounded.QrCodeScanner,
            tone = BadgeTone.INFO,
            testTag = "dash_btn_scanner",
            onClick = { onNavigateToBarcodes(BarcodeHubTab.SCANNER) }
        ),
        DashboardModuleAction(
            title = "Barcode Catalog",
            subtitle = "Generate QR & Code 128",
            badge = "${barcodes.size} codes",
            icon = Icons.Rounded.QrCode2,
            tone = BadgeTone.NEUTRAL,
            testTag = "dash_btn_barcodes",
            onClick = { onNavigateToBarcodes(BarcodeHubTab.CATALOG) }
        ),
        DashboardModuleAction(
            title = "Scan Audit Logs",
            subtitle = "Stock-in/out scan trail",
            badge = "${scanLogs.size} logs",
            icon = Icons.Rounded.History,
            tone = BadgeTone.WARNING,
            testTag = "dash_btn_scan_logs",
            onClick = { onNavigateToBarcodes(BarcodeHubTab.LOGS) }
        ),
        DashboardModuleAction(
            title = "Multi Calculator",
            subtitle = "GST, EMI, Margin & Units",
            badge = "6 Modes",
            icon = Icons.Rounded.Calculate,
            tone = BadgeTone.POSITIVE,
            testTag = "dash_btn_calculator",
            onClick = onNavigateToCalculator
        )
    )

    val hrmsActions = listOf(
        DashboardModuleAction(
            title = "People Directory",
            subtitle = "Staff profiles & roles",
            badge = "$activeEmployeesCount active",
            icon = Icons.Rounded.Groups,
            tone = BadgeTone.INFO,
            testTag = "dash_btn_people",
            onClick = onNavigateToPeople
        ),
        DashboardModuleAction(
            title = "Check-In Desk",
            subtitle = "Daily attendance logs",
            badge = "$activeCheckInsCount in",
            icon = Icons.Rounded.HowToReg,
            tone = BadgeTone.POSITIVE,
            testTag = "dash_btn_check_in",
            onClick = onNavigateToCheckIn
        ),
        DashboardModuleAction(
            title = "Time & Leave",
            subtitle = "Leave queue & shift hours",
            badge = "$pendingLeavesCount pending",
            icon = Icons.Rounded.EventNote,
            tone = if (pendingLeavesCount > 0) BadgeTone.WARNING else BadgeTone.NEUTRAL,
            testTag = "dash_btn_leave",
            onClick = onNavigateToLeave
        ),
        DashboardModuleAction(
            title = "Payroll Runs",
            subtitle = "Monthly ₹ payslips",
            badge = HrmsFormatters.formatCompactCurrencyCents(monthlyPayrollCents),
            icon = Icons.Rounded.AccountBalanceWallet,
            tone = BadgeTone.POSITIVE,
            testTag = "dash_btn_payroll",
            onClick = onNavigateToPayroll
        )
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Executive Top Greeting & Profile Button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = orgName.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Welcome, ${displayName.substringBefore(" ")}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${HrmsFormatters.readableTodayDate()} • INR (₹)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenProfileDialog)
                        .testTag("workspace_profile_button"),
                    contentAlignment = Alignment.Center
                ) {
                    InitialsAvatar(name = displayName, size = 44.dp)
                }
            }
        }

        if (firstError != null) {
            item { InlineErrorBanner(message = firstError) }
        }

        // Hero Executive Business Pulse Banner (INR ₹)
        item {
            ExecutiveBusinessPulseBanner(
                stockValueCents = stockValueCents,
                invoicedTotalCents = invoicedTotalCents,
                openPipelineCents = openPipelineCents,
                ledgersCount = ledgers.size,
                vouchersCount = vouchers.size,
                activeEmployeesCount = activeEmployeesCount,
                onTapInventory = { onNavigateToCommerce(CommerceTab.INVENTORY) },
                onTapInvoices = { onNavigateToCommerce(CommerceTab.INVOICES) },
                onTapCrm = { onNavigateToCrm(CrmTab.DEALS) },
                onTapLedgers = { onNavigateToMasters(MastersTab.LEDGERS) }
            )
        }

        // Voice & AI ERP Copilot Quick Launch Banner
        item {
            VoiceAiQuickLaunchCard(onClick = onNavigateToVoiceAi)
        }

        // 1. MASTER CREATION & AI ACCOUNTING
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DashboardModuleSection(
                    title = stringResource(R.string.dash_sec_masters),
                    actions = masterCreationActions
                )
                UpiBankReconQuickCard(
                    onClick = onOpenUpiBankRecon
                )
                CashBookQuickScanCard(
                    onClick = onOpenCashBook
                )
                GstCertificateQuickUploadCard(
                    onClick = onOpenGstCertificateUpload
                )
            }
        }

        // 2. REPORTS, GST RETURNS & PURCHASES
        item {
            DashboardModuleSection(
                title = stringResource(R.string.dash_sec_reports_purchases),
                actions = reportsPurchasesActions
            )
        }

        // 3. BILLING, ORDERS & INVENTORY
        item {
            DashboardModuleSection(
                title = stringResource(R.string.dash_sec_commerce),
                actions = commerceActions
            )
        }

        // 3. CRM & GROWTH
        item {
            DashboardModuleSection(
                title = stringResource(R.string.dash_sec_crm),
                actions = crmActions
            )
        }

        // 4. WAREHOUSE & SMART TOOLS
        item {
            DashboardModuleSection(
                title = stringResource(R.string.dash_sec_tools),
                actions = toolsActions
            )
        }

        // 5. HRMS & WORKFORCE
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DashboardModuleSection(
                    title = stringResource(R.string.dash_sec_hrms),
                    actions = hrmsActions
                )
                CompactLiveShiftCard(
                    activeShift = activeShift,
                    selectedWorkMode = selectedWorkMode,
                    onSelectWorkMode = { selectedWorkMode = it },
                    onClockIn = { onClockIn(selectedWorkMode) },
                    onClockOut = { activeShift?.let(onClockOut) }
                )
            }
        }

        // Company Announcements Section
        item {
            SectionHeader(
                title = stringResource(R.string.dashboard_announcements),
                actionLabel = "+ ${stringResource(R.string.dashboard_post_announcement)}",
                onActionClick = { showAnnouncementDialog = true },
                actionTestTag = "post_announcement_button"
            )
        }

        if (announcements.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.Campaign,
                    title = "No bulletins yet",
                    description = "Publish policy updates, billing notices, or team milestones for your workspace.",
                    actionLabel = "Post Announcement",
                    onActionClick = { showAnnouncementDialog = true },
                    actionTestTag = "empty_post_announcement_button"
                )
            }
        } else {
            items(announcements, key = { it.id }) { item ->
                AnnouncementCard(
                    announcement = item,
                    onDelete = { onDeleteAnnouncement(item.id) }
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showAnnouncementDialog) {
        PostAnnouncementDialog(
            onDismiss = { showAnnouncementDialog = false },
            onConfirm = { title, body, priority ->
                onPostAnnouncement(title, body, priority)
                showAnnouncementDialog = false
            }
        )
    }
}

@Composable
private fun GstCertificateQuickUploadCard(
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("dash_btn_upload_gst_cert"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.secondary,
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.UploadFile,
                    contentDescription = stringResource(R.string.gst_upload_title),
                    tint = MaterialTheme.colorScheme.onSecondary,
                    modifier = Modifier.padding(10.dp).size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.gst_upload_banner_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    StatusBadge(
                        label = stringResource(R.string.gst_upload_badge),
                        tone = BadgeTone.INFO
                    )
                }
                Text(
                    text = stringResource(R.string.gst_upload_banner_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

@Composable
private fun CashBookQuickScanCard(
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("dash_btn_cash_book_review"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.tertiary,
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MenuBook,
                    contentDescription = stringResource(R.string.cashbook_title),
                    tint = MaterialTheme.colorScheme.onTertiary,
                    modifier = Modifier.padding(10.dp).size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.cashbook_banner_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    StatusBadge(
                        label = stringResource(R.string.cashbook_badge),
                        tone = BadgeTone.POSITIVE
                    )
                }
                Text(
                    text = stringResource(R.string.cashbook_banner_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary
            )
        }
    }
}

@Composable
private fun UpiBankReconQuickCard(
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("dash_btn_upi_bank_recon"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.QrCode2,
                    contentDescription = stringResource(R.string.upi_recon_title),
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(10.dp).size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.upi_recon_banner_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    StatusBadge(
                        label = stringResource(R.string.upi_recon_badge),
                        tone = BadgeTone.INFO
                    )
                }
                Text(
                    text = stringResource(R.string.upi_recon_banner_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun ExecutiveBusinessPulseBanner(
    stockValueCents: Long,
    invoicedTotalCents: Long,
    openPipelineCents: Long,
    ledgersCount: Int,
    vouchersCount: Int,
    activeEmployeesCount: Int,
    onTapInventory: () -> Unit,
    onTapInvoices: () -> Unit,
    onTapCrm: () -> Unit,
    onTapLedgers: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_erp_suite_hero_1796445664753),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.28f,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.94f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "EXECUTIVE ERP OVERVIEW",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White.copy(alpha = 0.9f)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "$activeEmployeesCount Staff • INR ₹",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BannerMetricTile(
                        label = "Stock Value",
                        value = HrmsFormatters.formatCompactCurrencyCents(stockValueCents),
                        onClick = onTapInventory,
                        modifier = Modifier.weight(1f)
                    )
                    BannerMetricTile(
                        label = "Invoiced",
                        value = HrmsFormatters.formatCompactCurrencyCents(invoicedTotalCents),
                        onClick = onTapInvoices,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BannerMetricTile(
                        label = "CRM Pipeline",
                        value = HrmsFormatters.formatCompactCurrencyCents(openPipelineCents),
                        onClick = onTapCrm,
                        modifier = Modifier.weight(1f)
                    )
                    BannerMetricTile(
                        label = "Accounts",
                        value = "$ledgersCount A/c • $vouchersCount Vch",
                        onClick = onTapLedgers,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun BannerMetricTile(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.13f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun VoiceAiQuickLaunchCard(onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dash_btn_voice_ai")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = stringResource(R.string.cd_voice_mic),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Voice & AI ERP Copilot",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Text(
                    text = "Speak to place orders, create GST invoices, calculate ₹, post vouchers & ask live insights",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Open Voice & AI Copilot",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun CompactLiveShiftCard(
    activeShift: AttendanceRecord?,
    selectedWorkMode: WorkMode,
    onSelectWorkMode: (WorkMode) -> Unit,
    onClockIn: () -> Unit,
    onClockOut: () -> Unit
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(activeShift?.id) {
        if (activeShift != null) {
            while (true) {
                nowMillis = System.currentTimeMillis()
                delay(1000L)
            }
        }
    }

    val isClockedIn = activeShift != null
    val elapsedText = if (activeShift != null) {
        HrmsFormatters.formatElapsedSeconds(nowMillis - activeShift.clockInMillis)
    } else {
        "00:00:00"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusBadge(
                            label = if (isClockedIn) {
                                "${stringResource(R.string.dashboard_on_duty)} • ${activeShift!!.workModeEnum().label}"
                            } else {
                                stringResource(R.string.dashboard_not_clocked_in)
                            },
                            tone = if (isClockedIn) BadgeTone.POSITIVE else BadgeTone.NEUTRAL
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (isClockedIn && activeShift != null) {
                            "$elapsedText  •  In ${HrmsFormatters.formatTimeMillis(activeShift.clockInMillis)}"
                        } else {
                            elapsedText
                        },
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Button(
                    onClick = { if (isClockedIn) onClockOut() else onClockIn() },
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isClockedIn) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag(if (isClockedIn) "clock_out_button" else "clock_in_button")
                ) {
                    Icon(
                        imageVector = if (isClockedIn) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isClockedIn) {
                            stringResource(R.string.dashboard_clock_out)
                        } else {
                            stringResource(R.string.dashboard_clock_in)
                        }
                    )
                }
            }

            if (!isClockedIn) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WorkMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedWorkMode == mode,
                            onClick = { onSelectWorkMode(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("work_mode_${mode.name.lowercase()}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardModuleSection(
    title: String,
    actions: List<DashboardModuleAction>
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(title = title)
        actions.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowItems.forEach { item ->
                    DashboardModuleTile(
                        action = item,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowItems.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun DashboardModuleTile(
    action: DashboardModuleAction,
    modifier: Modifier = Modifier
) {
    val iconContainerColor = when (action.tone) {
        BadgeTone.POSITIVE -> MaterialTheme.colorScheme.secondaryContainer
        BadgeTone.INFO -> MaterialTheme.colorScheme.primaryContainer
        BadgeTone.WARNING -> MaterialTheme.colorScheme.tertiaryContainer
        BadgeTone.DANGER -> MaterialTheme.colorScheme.errorContainer
        BadgeTone.NEUTRAL -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val iconTint = when (action.tone) {
        BadgeTone.POSITIVE -> MaterialTheme.colorScheme.onSecondaryContainer
        BadgeTone.INFO -> MaterialTheme.colorScheme.onPrimaryContainer
        BadgeTone.WARNING -> MaterialTheme.colorScheme.onTertiaryContainer
        BadgeTone.DANGER -> MaterialTheme.colorScheme.onErrorContainer
        BadgeTone.NEUTRAL -> MaterialTheme.colorScheme.primary
    }

    Card(
        onClick = action.onClick,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.testTag(action.testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = iconContainerColor,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = action.icon,
                            contentDescription = action.title,
                            tint = iconTint,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
                if (!action.badge.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Text(
                            text = action.badge,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = action.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = action.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun AnnouncementCard(
    announcement: Announcement,
    onDelete: () -> Unit
) {
    val tone = when (announcement.priorityEnum()) {
        AnnouncementPriority.URGENT -> BadgeTone.DANGER
        AnnouncementPriority.IMPORTANT -> BadgeTone.WARNING
        AnnouncementPriority.INFO -> BadgeTone.INFO
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusBadge(label = announcement.priorityEnum().label, tone = tone)
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_item),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = announcement.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = announcement.body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Posted by ${announcement.authorName}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PostAnnouncementDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, AnnouncementPriority) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf(AnnouncementPriority.INFO) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Post Announcement") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; validationError = null },
                    label = { Text("Headline") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("announcement_title_input")
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it; validationError = null },
                    label = { Text("Message") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("announcement_body_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AnnouncementPriority.entries.forEach { item ->
                        FilterChip(
                            selected = priority == item,
                            onClick = { priority = item },
                            label = { Text(item.label) }
                        )
                    }
                }
                validationError?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    val cleanBody = body.trim()
                    when {
                        cleanTitle.length !in 2..120 -> validationError = "Headline must be 2 to 120 characters."
                        cleanBody.length !in 2..600 -> validationError = "Message must be 2 to 600 characters."
                        else -> onConfirm(cleanTitle, cleanBody, priority)
                    }
                },
                modifier = Modifier.testTag("announcement_submit_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Publish")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
