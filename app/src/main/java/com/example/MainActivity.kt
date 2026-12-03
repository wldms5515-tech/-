package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import com.example.auth.signOutWithCleanup
import com.example.data.firebase.PortfolioRepository
import com.example.data.market.MarketDataRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.FriendsScreen
import com.example.ui.screens.HoldingDraft
import com.example.ui.screens.MarketScreen
import com.example.ui.screens.NoticesScreen
import com.example.ui.screens.PortfolioScreen
import com.example.ui.theme.AmberPreMarket
import com.example.ui.theme.StockPulseTheme
import com.example.ui.viewmodel.StockPulseViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class MainTab(
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    MARKET(
        titleRes = R.string.nav_market,
        selectedIcon = Icons.AutoMirrored.Filled.ShowChart,
        unselectedIcon = Icons.AutoMirrored.Filled.ShowChart,
        tag = "nav_tab_market"
    ),
    PORTFOLIO(
        titleRes = R.string.nav_portfolio,
        selectedIcon = Icons.Filled.AccountBalanceWallet,
        unselectedIcon = Icons.Outlined.AccountBalanceWallet,
        tag = "nav_tab_portfolio"
    ),
    FRIENDS(
        titleRes = R.string.nav_friends,
        selectedIcon = Icons.Filled.Groups,
        unselectedIcon = Icons.Outlined.Groups,
        tag = "nav_tab_friends"
    ),
    NOTICES(
        titleRes = R.string.nav_notices,
        selectedIcon = Icons.Filled.Campaign,
        unselectedIcon = Icons.Outlined.Campaign,
        tag = "nav_tab_notices"
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            StockPulseRoot()
        }
    }
}

@Composable
private fun StockPulseRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        StockPulseTheme(darkTheme = true, koreanColorMode = true) {
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        }
    } else {
        val uid = user.uid
        // Key both composition and ViewModel by uid so sign-out or account switch disposes listeners cleanly
        key(uid) {
            val viewModel: StockPulseViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        StockPulseViewModel(
                            portfolioRepository = PortfolioRepository(db),
                            marketRepository = MarketDataRepository(),
                            currentUserId = uid,
                            currentUserDisplayName = user.displayName,
                            currentUserPhotoUrl = user.photoUrl?.toString()
                        )
                    }
                }
            )
            AuthenticatedAppShell(
                viewModel = viewModel,
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedAppShell(
    viewModel: StockPulseViewModel,
    onSignedOut: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentTab by rememberSaveable { mutableStateOf(MainTab.MARKET) }
    var pendingHoldingDraft by remember { mutableStateOf<HoldingDraft?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    LaunchedEffect(uiState.firestoreError) {
        val err = uiState.firestoreError
        if (err != null) {
            snackbarHostState.showSnackbar(err)
            viewModel.clearFirestoreError()
        }
    }

    // BackHandler for secondary tabs to return smoothly to the primary Market tab
    BackHandler(enabled = currentTab != MainTab.MARKET) {
        currentTab = MainTab.MARKET
    }

    StockPulseTheme(
        darkTheme = true,
        koreanColorMode = uiState.koreanColorMode
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground
                        ),
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ShowChart,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                }
                                if (uiState.isAdmin) {
                                    Surface(
                                        color = AmberPreMarket.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, AmberPreMarket.copy(alpha = 0.4f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.AdminPanelSettings,
                                                contentDescription = stringResource(R.string.notices_admin_badge),
                                                tint = AmberPreMarket,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = stringResource(R.string.notices_admin_badge),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AmberPreMarket
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = {
                                    signOutWithCleanup(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onSignOutComplete = onSignedOut
                                    )
                                },
                                modifier = Modifier.testTag("sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = stringResource(R.string.sign_out),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            MainTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.titleRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.titleRes)) },
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            MainTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.titleRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.titleRes)) },
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val contentModifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)

                        when (currentTab) {
                            MainTab.MARKET -> MarketScreen(
                                uiState = uiState,
                                onSelectSymbol = viewModel::selectSymbol,
                                onSelectSessionFilter = viewModel::selectSessionFilter,
                                onSelectMarketFilter = viewModel::selectMarketFilter,
                                onRefreshNow = viewModel::refreshQuotesNow,
                                onToggleColorMode = viewModel::toggleKoreanColorMode,
                                onSearchQueryChanged = viewModel::updateSearchQuery,
                                onClearSearch = viewModel::clearSearch,
                                onAddWatchlistSymbol = viewModel::addToWatchlist,
                                onRemoveWatchlistSymbol = viewModel::removeFromWatchlist,
                                onAddToPortfolioRequest = { symbol, companyName, currentPrice ->
                                    val isKr = com.example.data.market.isKoreanSymbol(symbol)
                                    pendingHoldingDraft = HoldingDraft(
                                        symbol = symbol,
                                        companyName = companyName,
                                        avgCostText = if (currentPrice > 0.0) {
                                            if (isKr) {
                                                String.format(java.util.Locale.US, "%.0f", currentPrice)
                                            } else {
                                                String.format(java.util.Locale.US, "%.2f", currentPrice)
                                            }
                                        } else ""
                                    )
                                    currentTab = MainTab.PORTFOLIO
                                },
                                onOpenNotices = { currentTab = MainTab.NOTICES },
                                modifier = contentModifier
                            )

                            MainTab.PORTFOLIO -> PortfolioScreen(
                                uiState = uiState,
                                initialDraft = pendingHoldingDraft,
                                onClearInitialDraft = { pendingHoldingDraft = null },
                                onSaveHolding = viewModel::saveHolding,
                                onDeleteHolding = viewModel::deleteHolding,
                                onTogglePublic = viewModel::togglePortfolioPublic,
                                onToggleDisplayCurrency = viewModel::toggleDisplayCurrency,
                                onSelectStockToInspect = { sym ->
                                    viewModel.selectSymbol(sym)
                                    currentTab = MainTab.MARKET
                                },
                                modifier = contentModifier
                            )

                            MainTab.FRIENDS -> FriendsScreen(
                                uiState = uiState,
                                onAddFriend = viewModel::addFriend,
                                onRemoveFriend = viewModel::removeFriend,
                                onCopyCodeSuccess = {
                                    viewModel.showMessage(context.getString(R.string.friends_code_copied))
                                },
                                onAddSymbolToWatchlist = { sym ->
                                    viewModel.addToWatchlist(sym)
                                    viewModel.selectSymbol(sym)
                                    currentTab = MainTab.MARKET
                                },
                                modifier = contentModifier
                            )

                            MainTab.NOTICES -> NoticesScreen(
                                uiState = uiState,
                                onPublishAnnouncement = viewModel::publishAnnouncement,
                                onUpdateAnnouncement = viewModel::updateAnnouncement,
                                onTogglePinned = viewModel::toggleAnnouncementPinned,
                                onDeleteAnnouncement = viewModel::deleteAnnouncement,
                                modifier = contentModifier
                            )
                        }
                    }
                }
            }
        }
    }
}
