package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.ReauthResult
import com.example.auth.deleteCurrentFirebaseUserAndClearState
import com.example.auth.reauthenticateWithGoogle
import com.example.auth.signOut
import com.example.data.AdminRepository
import com.example.data.CourierLedgerRepository
import com.example.data.LeaderboardRepository
import com.example.model.EntryCategory
import com.example.model.EntryType
import com.example.model.LedgerEntry
import com.example.ui.components.DeleteAccountDialog
import com.example.ui.components.EntryFormSheet
import com.example.ui.theme.LocalCourierColors
import com.example.util.CourierAnalytics
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.CourierLedgerViewModel
import com.example.viewmodel.CourierTab
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private data class SheetLaunchRequest(
    val editingEntry: LedgerEntry? = null,
    val defaultType: EntryType = EntryType.INCOME,
    val defaultCategory: EntryCategory = EntryCategory.PACKAGE_FEE,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourierAppScaffold(
    currentUserId: String,
    userEmail: String?,
    userName: String?,
    isVerifiedAdmin: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val defaultDisplayName = remember(userName, currentUserId) {
        CourierAnalytics.formatPublicDisplayName(userName, currentUserId)
    }

    val viewModel: CourierLedgerViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CourierLedgerViewModel(
                    repository = CourierLedgerRepository(db, Firebase.auth),
                    leaderboardRepository = LeaderboardRepository(db, Firebase.auth),
                    currentUserId = currentUserId,
                    defaultDisplayName = defaultDisplayName,
                )
            }
        }
    )

    val entriesState by viewModel.entriesState.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val selectedProfileDailyStats by viewModel.selectedProfileDailyStats.collectAsStateWithLifecycle()
    val controls by viewModel.controls.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var sheetRequest by remember { mutableStateOf<SheetLaunchRequest?>(null) }
    var showAccountDialog by remember { mutableStateOf(false) }
    var showAdminPanel by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var isDeletingAccount by remember { mutableStateOf(false) }
    var deleteAccountError by remember { mutableStateOf<String?>(null) }

    val adminViewModel: AdminViewModel? = if (isVerifiedAdmin) {
        viewModel(
            key = "admin_$currentUserId",
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY]) {
                        "APPLICATION_KEY missing from CreationExtras"
                    }
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    AdminViewModel(
                        adminRepository = AdminRepository(db, Firebase.auth),
                        leaderboardRepository = LeaderboardRepository(db, Firebase.auth),
                        adminUserId = currentUserId,
                    )
                }
            }
        )
    } else null

    val adminUsersState = adminViewModel?.usersState?.collectAsStateWithLifecycle()?.value
    val adminControls = adminViewModel?.controls?.collectAsStateWithLifecycle()?.value

    LaunchedEffect(adminControls?.feedbackMessage) {
        val message = adminControls?.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        adminViewModel.clearFeedback()
    }

    val rankedLeaderboard = remember(leaderboardState, controls.leaderboardMetric) {
        val list = (leaderboardState as? UiState.Success)?.data ?: emptyList()
        CourierAnalytics.rankLeaderboard(list, controls.leaderboardMetric)
    }
    val selectedProfileIndex = remember(rankedLeaderboard, controls.selectedProfileUserId) {
        val targetId = controls.selectedProfileUserId
        if (targetId == null) -1 else rankedLeaderboard.indexOfFirst { it.userId == targetId }
    }
    val selectedProfile = if (selectedProfileIndex >= 0) rankedLeaderboard[selectedProfileIndex] else null

    LaunchedEffect(controls.snackbarMessage) {
        val message = controls.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
    }

    if (showAdminPanel && isVerifiedAdmin) {
        BackHandler {
            showAdminPanel = false
        }
    } else if (selectedProfile != null) {
        BackHandler {
            viewModel.closeCourierProfile()
        }
    } else if (controls.selectedTab != CourierTab.LEDGER) {
        BackHandler {
            viewModel.selectTab(CourierTab.LEDGER)
        }
    }

    val currentEntries = (entriesState as? UiState.Success)?.data ?: emptyList()
    val latestOdometerKm = remember(currentEntries) {
        CourierAnalytics.computeVehicleStats(currentEntries).latestOdometerKm
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                val semanticColors = LocalCourierColors.current
                Column(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
                    CenterAlignedTopAppBar(
                        navigationIcon = {
                            if (showAdminPanel && isVerifiedAdmin) {
                                IconButton(
                                    onClick = { showAdminPanel = false },
                                    modifier = Modifier.testTag("admin_back_button"),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f),
                                        ),
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                                contentDescription = "Uygulamaya Dön",
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            } else if (selectedProfile != null) {
                                IconButton(
                                    onClick = viewModel::closeCourierProfile,
                                    modifier = Modifier.testTag("profile_back_button"),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f),
                                        ),
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                                contentDescription = "Sıralamaya Dön",
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        title = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = when {
                                        showAdminPanel && isVerifiedAdmin -> "Yönetici Paneli"
                                        selectedProfile != null -> selectedProfile.displayName
                                        else -> "Kurye Defteri"
                                    },
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(semanticColors.income),
                                    )
                                    Text(
                                        text = when {
                                            showAdminPanel && isVerifiedAdmin -> "Kullanıcı Yönetimi"
                                            selectedProfile != null -> "Kurye Profili"
                                            else -> controls.selectedTab.labelTr
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        },
                        actions = {
                            if (isVerifiedAdmin && !showAdminPanel) {
                                IconButton(
                                    onClick = { showAdminPanel = true },
                                    modifier = Modifier.testTag("open_admin_panel_button"),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        border = BorderStroke(
                                            1.dp,
                                            semanticColors.income.copy(alpha = 0.25f),
                                        ),
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.AdminPanelSettings,
                                                contentDescription = "Yönetici Paneli",
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            IconButton(
                                onClick = { showAccountDialog = true },
                                modifier = Modifier.testTag("account_menu_button"),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f),
                                    ),
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = "Hesap ve Çıkış",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                        ),
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    )
                }
            },
            bottomBar = {
                if (!useNavigationRail && !(showAdminPanel && isVerifiedAdmin)) {
                    Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        )
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            modifier = Modifier.navigationBarsPadding(),
                        ) {
                            CourierTab.entries.forEach { tab ->
                                val selected = controls.selectedTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = {
                                        Icon(
                                            imageVector = tabIcon(tab, selected),
                                            contentDescription = tab.labelTr,
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.labelTr,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.onBackground,
                                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                                )
                            }
                        }
                    }
                }
            },
            floatingActionButton = {
                if (!(showAdminPanel && isVerifiedAdmin) && entriesState is UiState.Success && controls.selectedTab != CourierTab.RANKING) {
                    FloatingActionButton(
                        onClick = {
                            sheetRequest = when (controls.selectedTab) {
                                CourierTab.EXPENSE_KM -> SheetLaunchRequest(
                                    defaultType = EntryType.EXPENSE,
                                    defaultCategory = EntryCategory.FUEL,
                                )
                                else -> SheetLaunchRequest(
                                    defaultType = EntryType.INCOME,
                                    defaultCategory = EntryCategory.PACKAGE_FEE,
                                )
                            }
                        },
                        shape = RoundedCornerShape(18.dp),
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                        modifier = Modifier.testTag("fab_add_entry"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Yeni Kayıt Ekle",
                        )
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavigationRail && !(showAdminPanel && isVerifiedAdmin)) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        CourierTab.entries.forEach { tab ->
                            val selected = controls.selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.labelTr,
                                    )
                                },
                                label = { Text(tab.labelTr) },
                                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    if (showAdminPanel && isVerifiedAdmin && adminViewModel != null && adminUsersState != null && adminControls != null) {
                        AdminPanelScreen(
                            usersState = adminUsersState,
                            controls = adminControls,
                            onSearchChange = adminViewModel::setSearchQuery,
                            onFilterChange = adminViewModel::setFilter,
                            onBanUser = adminViewModel::banUser,
                            onUnbanUser = adminViewModel::unbanUser,
                            onDeleteUser = adminViewModel::deleteUser,
                        )
                    } else when (val state = entriesState) {
                        UiState.Loading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator()
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Kayıtların yükleniyor...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        is UiState.Error -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = MaterialTheme.shapes.large,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(36.dp),
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = "Veriler Alınamadı",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = state.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                        )
                                    }
                                }
                            }
                        }

                        is UiState.Success -> {
                            when (controls.selectedTab) {
                                CourierTab.LEDGER -> {
                                    LedgerTableScreen(
                                        entries = state.data,
                                        periodFilter = controls.periodFilter,
                                        typeFilter = controls.typeFilter,
                                        searchQuery = controls.searchQuery,
                                        onPeriodFilterChange = viewModel::setPeriodFilter,
                                        onTypeFilterChange = viewModel::setTypeFilter,
                                        onSearchQueryChange = viewModel::setSearchQuery,
                                        onAddQuickIncome = {
                                            sheetRequest = SheetLaunchRequest(
                                                defaultType = EntryType.INCOME,
                                                defaultCategory = EntryCategory.PACKAGE_FEE,
                                            )
                                        },
                                        onAddQuickExpense = {
                                            sheetRequest = SheetLaunchRequest(
                                                defaultType = EntryType.EXPENSE,
                                                defaultCategory = EntryCategory.FUEL,
                                            )
                                        },
                                        onEntryClick = { entry ->
                                            sheetRequest = SheetLaunchRequest(
                                                editingEntry = entry,
                                                defaultType = entry.resolvedType,
                                                defaultCategory = entry.resolvedCategory,
                                            )
                                        },
                                    )
                                }

                                CourierTab.EXPENSE_KM -> {
                                    VehicleExpenseScreen(
                                        entries = state.data,
                                        onAddFuel = {
                                            sheetRequest = SheetLaunchRequest(
                                                defaultType = EntryType.EXPENSE,
                                                defaultCategory = EntryCategory.FUEL,
                                            )
                                        },
                                        onAddMaintenance = {
                                            sheetRequest = SheetLaunchRequest(
                                                defaultType = EntryType.EXPENSE,
                                                defaultCategory = EntryCategory.MAINTENANCE,
                                            )
                                        },
                                        onEntryClick = { entry ->
                                            sheetRequest = SheetLaunchRequest(
                                                editingEntry = entry,
                                                defaultType = entry.resolvedType,
                                                defaultCategory = entry.resolvedCategory,
                                            )
                                        },
                                    )
                                }

                                CourierTab.REPORTS -> {
                                    ReportsScreen(
                                        entries = state.data,
                                        granularity = controls.reportGranularity,
                                        weekOffset = controls.reportWeekOffset,
                                        onGranularityChange = viewModel::setReportGranularity,
                                        onShiftWeek = viewModel::shiftReportWeek,
                                    )
                                }

                                CourierTab.RANKING -> {
                                    if (selectedProfile != null) {
                                        CourierProfileScreen(
                                            profile = selectedProfile,
                                            rank = selectedProfileIndex + 1,
                                            totalCouriers = rankedLeaderboard.size,
                                            isCurrentUser = selectedProfile.userId == currentUserId,
                                            dailyStatsState = selectedProfileDailyStats,
                                        )
                                    } else {
                                        LeaderboardScreen(
                                            leaderboardState = leaderboardState,
                                            currentUserId = currentUserId,
                                            defaultDisplayName = defaultDisplayName,
                                            selectedMetric = controls.leaderboardMetric,
                                            isSaving = controls.isSaving,
                                            onMetricChange = viewModel::setLeaderboardMetric,
                                            onSaveDisplayName = viewModel::updateLeaderboardName,
                                            onOpenProfile = viewModel::openCourierProfile,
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

    val activeSheet = sheetRequest
    if (activeSheet != null) {
        EntryFormSheet(
            initialEntry = activeSheet.editingEntry,
            defaultType = activeSheet.defaultType,
            defaultCategory = activeSheet.defaultCategory,
            latestOdometerKm = latestOdometerKm,
            isSaving = controls.isSaving,
            onDismiss = { sheetRequest = null },
            onSave = { entry ->
                viewModel.saveEntry(entry) {
                    sheetRequest = null
                }
            },
            onDelete = { entryId ->
                viewModel.deleteEntry(entryId)
                sheetRequest = null
            },
        )
    }

    if (showAccountDialog) {
        AlertDialog(
            onDismissRequest = { showAccountDialog = false },
            title = { Text("Kurye Hesabı") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!userName.isNullOrBlank()) {
                        Text(
                            text = userName,
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    if (!userEmail.isNullOrBlank()) {
                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tüm gelir, yakıt ve bakım kayıtlarınız bu Google hesabıyla bulutta senkronize edilir.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (isVerifiedAdmin) {
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(
                            onClick = {
                                showAccountDialog = false
                                showAdminPanel = true
                            },
                            modifier = Modifier.testTag("account_open_admin_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Yönetici Panelini Aç",
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    TextButton(
                        onClick = {
                            showAccountDialog = false
                            deleteAccountError = null
                            showDeleteAccountDialog = true
                        },
                        modifier = Modifier.testTag("open_delete_account_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteForever,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Hesabımı Sil",
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAccountDialog = false
                        signOut(credentialManager = credentialManager, scope = scope)
                    },
                    modifier = Modifier.testTag("sign_out_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Çıkış Yap",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showAccountDialog = false }) {
                    Text("Kapat")
                }
            },
        )
    }

    if (showDeleteAccountDialog) {
        DeleteAccountDialog(
            userEmail = userEmail,
            isDeleting = isDeletingAccount,
            errorMessage = deleteAccountError,
            onDismiss = {
                showDeleteAccountDialog = false
                deleteAccountError = null
            },
            onConfirmDelete = {
                deleteAccountError = null
                isDeletingAccount = true
                scope.launch {
                    when (val reauth = reauthenticateWithGoogle(context, credentialManager)) {
                        ReauthResult.Cancelled -> {
                            isDeletingAccount = false
                            deleteAccountError = "Doğrulama iptal edildi. Hesabınız silinmedi."
                        }
                        is ReauthResult.Error -> {
                            isDeletingAccount = false
                            deleteAccountError = reauth.message
                        }
                        ReauthResult.Success -> {
                            val dataResult = viewModel.deleteOwnAccountData()
                            if (dataResult.isFailure) {
                                isDeletingAccount = false
                                deleteAccountError = dataResult.exceptionOrNull()?.localizedMessage
                                    ?: "Verileriniz silinirken bir hata oluştu."
                                return@launch
                            }
                            val authDeleteResult = deleteCurrentFirebaseUserAndClearState(credentialManager)
                            if (authDeleteResult.isFailure) {
                                viewModel.setAccountDeletionInProgress(false)
                                isDeletingAccount = false
                                deleteAccountError = authDeleteResult.exceptionOrNull()?.localizedMessage
                                    ?: "Hesap silinemedi. Lütfen tekrar deneyin."
                            } else {
                                isDeletingAccount = false
                                showDeleteAccountDialog = false
                            }
                        }
                    }
                }
            },
        )
    }
}

private fun tabIcon(tab: CourierTab, selected: Boolean) = when (tab) {
    CourierTab.LEDGER -> if (selected) Icons.AutoMirrored.Rounded.ReceiptLong else Icons.AutoMirrored.Outlined.ReceiptLong
    CourierTab.EXPENSE_KM -> if (selected) Icons.Rounded.LocalGasStation else Icons.Outlined.LocalGasStation
    CourierTab.REPORTS -> if (selected) Icons.Rounded.BarChart else Icons.Outlined.BarChart
    CourierTab.RANKING -> if (selected) Icons.Rounded.EmojiEvents else Icons.Outlined.EmojiEvents
}
