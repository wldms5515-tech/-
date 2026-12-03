package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.Announcement
import com.example.data.firebase.AnnouncementCategory
import com.example.data.firebase.DEFAULT_WATCHLIST
import com.example.data.firebase.FriendLink
import com.example.data.firebase.PortfolioHolding
import com.example.data.firebase.PortfolioRepository
import com.example.data.firebase.SharedPortfolioSnapshot
import com.example.data.firebase.UserProfile
import com.example.data.market.MarketDataRepository
import com.example.data.market.MarketSession
import com.example.data.market.StockSearchResult
import com.example.data.market.StockSessionData
import com.example.data.market.currencyForSymbol
import com.example.data.market.isKoreanSymbol
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class SessionFilter(val labelKo: String) {
    ALL("전체"),
    PRE_MARKET("프리마켓"),
    REGULAR("정규장"),
    AFTER_HOURS("애프터마켓")
}

enum class MarketFilter(val labelKo: String) {
    ALL("전체"),
    US("미국"),
    KR("국내")
}

enum class DisplayCurrency(val code: String, val labelKo: String) {
    KRW("KRW", "원화 ₩"),
    USD("USD", "달러 $")
}

data class HoldingValuation(
    val holding: PortfolioHolding,
    val quote: StockSessionData?,
    val currency: String,
    val livePrice: Double,
    val marketValueNative: Double,
    val costBasisNative: Double,
    val profitLossNative: Double,
    val marketValueConverted: Double,
    val costBasisConverted: Double,
    val profitLossConverted: Double,
    val returnPercent: Double,
    val dayChangeConverted: Double,
    val activeSession: MarketSession
)

data class PortfolioValuation(
    val items: List<HoldingValuation> = emptyList(),
    val displayCurrency: DisplayCurrency = DisplayCurrency.KRW,
    val totalValue: Double = 0.0,
    val totalCost: Double = 0.0,
    val totalProfitLoss: Double = 0.0,
    val totalReturnPercent: Double = 0.0,
    val totalDayChange: Double = 0.0
)

data class FriendPortfolioCard(
    val shareCode: String,
    val displayName: String,
    val photoUrl: String?,
    val isMe: Boolean,
    val isPrivate: Boolean,
    val valuation: PortfolioValuation,
    val topSymbols: List<String>,
    val holdingsCount: Int
)

data class StockPulseUiState(
    val isLoadingProfile: Boolean = true,
    val userProfile: UserProfile? = null,
    val holdings: List<PortfolioHolding> = emptyList(),
    val watchlist: List<String> = DEFAULT_WATCHLIST,
    val quotes: Map<String, StockSessionData> = emptyMap(),
    val usdKrwRate: Double = 1400.0,
    val isRefreshingQuotes: Boolean = false,
    val lastQuoteSyncMillis: Long = 0L,
    val quoteError: String? = null,
    val selectedSymbol: String = "NVDA",
    val selectedSessionFilter: SessionFilter = SessionFilter.ALL,
    val selectedMarketFilter: MarketFilter = MarketFilter.ALL,
    val displayCurrency: DisplayCurrency = DisplayCurrency.KRW,
    val myValuation: PortfolioValuation = PortfolioValuation(),
    val friendLinks: List<FriendLink> = emptyList(),
    val leaderboard: List<FriendPortfolioCard> = emptyList(),
    val searchQuery: String = "",
    val searchResults: List<StockSearchResult> = emptyList(),
    val isSearching: Boolean = false,
    val koreanColorMode: Boolean = true,
    val announcements: List<Announcement> = emptyList(),
    val isAdmin: Boolean = false,
    val isSavingAnnouncement: Boolean = false,
    val snackbarMessage: String? = null,
    val firestoreError: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class StockPulseViewModel(
    private val portfolioRepository: PortfolioRepository,
    private val marketRepository: MarketDataRepository,
    private val currentUserId: String,
    private val currentUserDisplayName: String?,
    private val currentUserPhotoUrl: String?
) : ViewModel() {

    private val _quotes = MutableStateFlow<Map<String, StockSessionData>>(emptyMap())
    private val _usdKrwRate = MutableStateFlow(1400.0)
    private val _isRefreshingQuotes = MutableStateFlow(false)
    private val _lastQuoteSyncMillis = MutableStateFlow(0L)
    private val _quoteError = MutableStateFlow<String?>(null)
    private val _selectedSymbol = MutableStateFlow("NVDA")
    private val _selectedSessionFilter = MutableStateFlow(SessionFilter.ALL)
    private val _selectedMarketFilter = MutableStateFlow(MarketFilter.ALL)
    private val _displayCurrency = MutableStateFlow(DisplayCurrency.KRW)
    private val _searchQuery = MutableStateFlow("")
    private val _searchResults = MutableStateFlow<List<StockSearchResult>>(emptyList())
    private val _isSearching = MutableStateFlow(false)
    private val _koreanColorMode = MutableStateFlow(true)
    private val _isAdmin = MutableStateFlow(false)
    private val _isSavingAnnouncement = MutableStateFlow(false)
    private val _snackbarMessage = MutableStateFlow<String?>(null)
    private val _firestoreError = MutableStateFlow<String?>(null)

    private var searchJob: Job? = null
    private var lastSyncedHash: Int = 0

    private val userProfileFlow: StateFlow<UserProfile?> = portfolioRepository
        .observeUserProfile(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing profile", root)
            _firestoreError.value = root.localizedMessage ?: "프로필을 불러오지 못했습니다."
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val holdingsFlow: StateFlow<List<PortfolioHolding>> = portfolioRepository
        .observeHoldings(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing holdings", root)
            _firestoreError.value = root.localizedMessage ?: "보유 종목을 불러오지 못했습니다."
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val friendLinksFlow: StateFlow<List<FriendLink>> = portfolioRepository
        .observeFriendLinks(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing friend links", root)
            _firestoreError.value = root.localizedMessage ?: "친구 목록을 불러오지 못했습니다."
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val friendPortfoliosFlow: StateFlow<Map<String, SharedPortfolioSnapshot>> =
        friendLinksFlow.flatMapLatest { links ->
            if (links.isEmpty()) {
                flowOf(emptyMap())
            } else {
                val flows = links.map { link ->
                    portfolioRepository.observeSharedPortfolio(link.shareCode)
                        .combine(flowOf(link.shareCode)) { snap, code -> code to snap }
                }
                combine(flows) { pairs -> pairs.toMap() }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    private val announcementsFlow: StateFlow<List<Announcement>> = portfolioRepository
        .observeAnnouncements()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing announcements", firestoreError ?: error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val _uiState = MutableStateFlow(StockPulseUiState())
    val uiState: StateFlow<StockPulseUiState> = _uiState.asStateFlow()

    init {
        initializeUserProfile()
        resolveAdminStatus()
        observeCombinedState()
        startLiveQuotePolling()
    }

    private fun resolveAdminStatus() {
        viewModelScope.launch {
            _isAdmin.value = portfolioRepository.checkIsAdmin(currentUserId)
        }
    }

    private fun initializeUserProfile() {
        viewModelScope.launch {
            val result = portfolioRepository.ensureUserInitialized(
                userId = currentUserId,
                rawDisplayName = currentUserDisplayName,
                rawPhotoUrl = currentUserPhotoUrl
            )
            result.onFailure { err ->
                _firestoreError.value = err.localizedMessage ?: "계정 초기화에 실패했습니다."
            }
        }
    }

    private fun observeCombinedState() {
        viewModelScope.launch {
            combine(
                combine(userProfileFlow, holdingsFlow, friendLinksFlow, friendPortfoliosFlow) { profile, holdings, links, friendMaps ->
                    FirestoreBundle(profile, holdings, links, friendMaps)
                },
                combine(_quotes, _usdKrwRate, _isRefreshingQuotes, _lastQuoteSyncMillis, _quoteError) { quotes, fxRate, refreshing, syncMs, qErr ->
                    QuoteBundle(quotes, fxRate, refreshing, syncMs, qErr)
                },
                combine(_selectedSymbol, _selectedSessionFilter, _selectedMarketFilter, _searchQuery, _searchResults) { sym, sFilter, mFilter, query, results ->
                    UiControlBundle(sym, sFilter, mFilter, query, results)
                },
                combine(_isSearching, _displayCurrency, _koreanColorMode, _snackbarMessage, _firestoreError) { searching, dispCur, krColor, snack, fsErr ->
                    MetaBundle(searching, dispCur, krColor, snack, fsErr)
                },
                combine(announcementsFlow, _isAdmin, _isSavingAnnouncement) { notices, admin, saving ->
                    AdminNoticeBundle(notices, admin, saving)
                }
            ) { fs, q, ctrl, meta, noticeBundle ->
                val watchlist = fs.profile?.watchlist?.takeIf { it.isNotEmpty() } ?: DEFAULT_WATCHLIST
                val effectiveSelected = if (ctrl.selectedSymbol in watchlist || ctrl.selectedSymbol in q.quotes.keys) {
                    ctrl.selectedSymbol
                } else {
                    watchlist.firstOrNull() ?: "NVDA"
                }

                val myValuation = calculateValuation(
                    holdings = fs.holdings,
                    quotes = q.quotes,
                    usdKrwRate = q.usdKrwRate,
                    displayCurrency = meta.displayCurrency
                )

                val cards = mutableListOf<FriendPortfolioCard>()
                if (fs.profile != null) {
                    cards.add(
                        FriendPortfolioCard(
                            shareCode = fs.profile.shareCode,
                            displayName = fs.profile.displayName.ifBlank { "나" },
                            photoUrl = fs.profile.photoUrl,
                            isMe = true,
                            isPrivate = !fs.profile.portfolioPublic,
                            valuation = myValuation,
                            topSymbols = myValuation.items
                                .sortedByDescending { it.marketValueConverted }
                                .take(4)
                                .map { it.holding.symbol },
                            holdingsCount = fs.holdings.size
                        )
                    )
                }

                fs.links.forEach { link ->
                    val snap = fs.friendPortfolios[link.shareCode]
                    when (snap) {
                        is SharedPortfolioSnapshot.Available -> {
                            val sp = snap.portfolio
                            val friendHoldings = sp.toHoldingsList()
                            val liveVal = if (friendHoldings.isNotEmpty()) {
                                calculateValuation(
                                    holdings = friendHoldings,
                                    quotes = q.quotes,
                                    usdKrwRate = q.usdKrwRate,
                                    displayCurrency = meta.displayCurrency
                                )
                            } else {
                                PortfolioValuation(
                                    displayCurrency = meta.displayCurrency,
                                    totalValue = sp.lastTotalValue,
                                    totalCost = sp.lastTotalCost,
                                    totalProfitLoss = sp.lastTotalValue - sp.lastTotalCost,
                                    totalReturnPercent = sp.lastReturnPercent
                                )
                            }
                            cards.add(
                                FriendPortfolioCard(
                                    shareCode = link.shareCode,
                                    displayName = sp.displayName.ifBlank { link.nickname },
                                    photoUrl = sp.photoUrl,
                                    isMe = false,
                                    isPrivate = false,
                                    valuation = liveVal,
                                    topSymbols = liveVal.items
                                        .sortedByDescending { it.marketValueConverted }
                                        .take(4)
                                        .map { it.holding.symbol },
                                    holdingsCount = friendHoldings.size
                                )
                            )
                        }
                        else -> {
                            cards.add(
                                FriendPortfolioCard(
                                    shareCode = link.shareCode,
                                    displayName = link.nickname.ifBlank { link.shareCode },
                                    photoUrl = null,
                                    isMe = false,
                                    isPrivate = true,
                                    valuation = PortfolioValuation(displayCurrency = meta.displayCurrency),
                                    topSymbols = emptyList(),
                                    holdingsCount = 0
                                )
                            )
                        }
                    }
                }

                val sortedLeaderboard = cards.sortedWith(
                    compareBy<FriendPortfolioCard> { it.isPrivate }
                        .thenByDescending { it.valuation.totalReturnPercent }
                )

                if (fs.profile != null) {
                    val syncHash = listOf(
                        fs.profile.displayName,
                        fs.profile.portfolioPublic,
                        fs.holdings.map { "${it.symbol}:${it.shares}:${it.avgCost}" },
                        (myValuation.totalReturnPercent * 10).toInt()
                    ).hashCode()
                    if (syncHash != lastSyncedHash) {
                        lastSyncedHash = syncHash
                        syncMySharedPortfolioAsync(fs.profile, fs.holdings, myValuation)
                    }
                }

                StockPulseUiState(
                    isLoadingProfile = fs.profile == null && meta.firestoreError == null,
                    userProfile = fs.profile,
                    holdings = fs.holdings,
                    watchlist = watchlist,
                    quotes = q.quotes,
                    usdKrwRate = q.usdKrwRate,
                    isRefreshingQuotes = q.isRefreshing,
                    lastQuoteSyncMillis = q.lastSyncMillis,
                    quoteError = q.quoteError,
                    selectedSymbol = effectiveSelected,
                    selectedSessionFilter = ctrl.sessionFilter,
                    selectedMarketFilter = ctrl.marketFilter,
                    displayCurrency = meta.displayCurrency,
                    myValuation = myValuation,
                    friendLinks = fs.links,
                    leaderboard = sortedLeaderboard,
                    searchQuery = ctrl.searchQuery,
                    searchResults = ctrl.searchResults,
                    isSearching = meta.isSearching,
                    koreanColorMode = meta.koreanColorMode,
                    announcements = noticeBundle.announcements,
                    isAdmin = noticeBundle.isAdmin,
                    isSavingAnnouncement = noticeBundle.isSavingAnnouncement,
                    snackbarMessage = meta.snackbarMessage,
                    firestoreError = meta.firestoreError
                )
            }.collect { newState ->
                _uiState.value = newState
            }
        }
    }

    private fun startLiveQuotePolling() {
        viewModelScope.launch {
            while (isActive) {
                refreshAllQuotesInternal()
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    fun refreshQuotesNow() {
        viewModelScope.launch {
            refreshAllQuotesInternal()
        }
    }

    private suspend fun refreshAllQuotesInternal() {
        val state = _uiState.value
        val friendSymbols = friendPortfoliosFlow.value.values
            .filterIsInstance<SharedPortfolioSnapshot.Available>()
            .flatMap { it.portfolio.holdingSymbols }

        val allSymbols = buildSet {
            addAll(state.watchlist)
            addAll(state.holdings.map { it.symbol })
            addAll(friendSymbols)
            if (state.selectedSymbol.isNotBlank()) add(state.selectedSymbol)
        }.toList()

        if (allSymbols.isEmpty()) return

        _isRefreshingQuotes.value = true
        try {
            coroutineScope {
                val quotesDeferred = async { marketRepository.fetchQuotes(allSymbols) }
                val fxDeferred = async { marketRepository.fetchUsdKrwRate() }

                val fresh = quotesDeferred.await()
                val fxRate = fxDeferred.await()

                if (fxRate != null) {
                    _usdKrwRate.value = fxRate
                }
                if (fresh.isNotEmpty()) {
                    _quotes.update { existing -> existing + fresh }
                    _lastQuoteSyncMillis.value = System.currentTimeMillis()
                    _quoteError.value = null
                } else if (_quotes.value.isEmpty()) {
                    _quoteError.value = "실시간 시세를 불러오는 중 네트워크 응답이 지연되고 있습니다."
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed polling quotes: ${e.message}")
            if (_quotes.value.isEmpty()) {
                _quoteError.value = "실시간 시세를 불러오지 못했습니다. 네트워크를 확인해 주세요."
            }
        } finally {
            _isRefreshingQuotes.value = false
        }
    }

    private fun syncMySharedPortfolioAsync(
        profile: UserProfile,
        holdings: List<PortfolioHolding>,
        valuation: PortfolioValuation
    ) {
        viewModelScope.launch {
            portfolioRepository.syncSharedPortfolio(
                userId = currentUserId,
                profile = profile,
                holdings = holdings,
                totalValue = valuation.totalValue,
                totalCost = valuation.totalCost,
                returnPercent = valuation.totalReturnPercent
            )
        }
    }

    private fun convertAmount(amount: Double, fromCurrency: String, toCurrency: DisplayCurrency, usdKrwRate: Double): Double {
        val safeRate = usdKrwRate.takeIf { it > 100.0 } ?: 1400.0
        val isFromKrw = fromCurrency.equals("KRW", ignoreCase = true)
        return when (toCurrency) {
            DisplayCurrency.KRW -> if (isFromKrw) amount else amount * safeRate
            DisplayCurrency.USD -> if (isFromKrw) amount / safeRate else amount
        }
    }

    private fun calculateValuation(
        holdings: List<PortfolioHolding>,
        quotes: Map<String, StockSessionData>,
        usdKrwRate: Double,
        displayCurrency: DisplayCurrency
    ): PortfolioValuation {
        if (holdings.isEmpty()) return PortfolioValuation(displayCurrency = displayCurrency)

        var totalVal = 0.0
        var totalCost = 0.0
        var totalDayChange = 0.0

        val items = holdings.map { holding ->
            val symbolUpper = holding.symbol.uppercase()
            val quote = quotes[symbolUpper]
            val nativeCurrency = currencyForSymbol(symbolUpper, quote?.currency)
            val livePrice = quote?.currentLivePrice ?: holding.avgCost

            val marketValueNative = livePrice * holding.shares
            val costBasisNative = holding.avgCost * holding.shares
            val profitLossNative = marketValueNative - costBasisNative
            val returnPct = if (costBasisNative > 0.0) (profitLossNative / costBasisNative) * 100.0 else 0.0
            val dayChangeNative = (quote?.currentLiveChange ?: 0.0) * holding.shares

            val marketValueConverted = convertAmount(marketValueNative, nativeCurrency, displayCurrency, usdKrwRate)
            val costBasisConverted = convertAmount(costBasisNative, nativeCurrency, displayCurrency, usdKrwRate)
            val profitLossConverted = marketValueConverted - costBasisConverted
            val dayChangeConverted = convertAmount(dayChangeNative, nativeCurrency, displayCurrency, usdKrwRate)

            totalVal += marketValueConverted
            totalCost += costBasisConverted
            totalDayChange += dayChangeConverted

            HoldingValuation(
                holding = holding,
                quote = quote,
                currency = nativeCurrency,
                livePrice = livePrice,
                marketValueNative = marketValueNative,
                costBasisNative = costBasisNative,
                profitLossNative = profitLossNative,
                marketValueConverted = marketValueConverted,
                costBasisConverted = costBasisConverted,
                profitLossConverted = profitLossConverted,
                returnPercent = returnPct,
                dayChangeConverted = dayChangeConverted,
                activeSession = quote?.activeSession ?: MarketSession.REGULAR
            )
        }.sortedByDescending { it.marketValueConverted }

        val totalPnl = totalVal - totalCost
        val totalReturnPct = if (totalCost > 0.0) (totalPnl / totalCost) * 100.0 else 0.0

        return PortfolioValuation(
            items = items,
            displayCurrency = displayCurrency,
            totalValue = totalVal,
            totalCost = totalCost,
            totalProfitLoss = totalPnl,
            totalReturnPercent = totalReturnPct,
            totalDayChange = totalDayChange
        )
    }

    fun selectSymbol(symbol: String) {
        val normalized = symbol.trim().uppercase()
        _selectedSymbol.value = normalized
        if (!_quotes.value.containsKey(normalized)) {
            viewModelScope.launch {
                val fetched = marketRepository.fetchSingleStock(normalized)
                if (fetched != null) {
                    _quotes.update { it + (normalized to fetched) }
                }
            }
        }
    }

    fun selectSessionFilter(filter: SessionFilter) {
        _selectedSessionFilter.value = filter
    }

    fun selectMarketFilter(filter: MarketFilter) {
        _selectedMarketFilter.value = filter
        val watchlist = _uiState.value.watchlist
        val matching = watchlist.filter { sym ->
            when (filter) {
                MarketFilter.ALL -> true
                MarketFilter.US -> !isKoreanSymbol(sym)
                MarketFilter.KR -> isKoreanSymbol(sym)
            }
        }
        if (matching.isNotEmpty() && _selectedSymbol.value !in matching) {
            selectSymbol(matching.first())
        }
    }

    fun toggleDisplayCurrency() {
        _displayCurrency.update { current ->
            if (current == DisplayCurrency.KRW) DisplayCurrency.USD else DisplayCurrency.KRW
        }
    }

    fun toggleKoreanColorMode() {
        _koreanColorMode.update { !it }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        searchJob?.cancel()
        if (query.trim().isEmpty()) {
            _searchResults.value = emptyList()
            _isSearching.value = false
            return
        }
        searchJob = viewModelScope.launch {
            _isSearching.value = true
            delay(250L)
            val results = marketRepository.searchStocks(query)
            _searchResults.value = results
            _isSearching.value = false
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        _searchQuery.value = ""
        _searchResults.value = emptyList()
        _isSearching.value = false
    }

    fun addToWatchlist(symbol: String) {
        val normalized = symbol.trim().uppercase()
        val currentList = _uiState.value.watchlist
        if (normalized in currentList) {
            _selectedSymbol.value = normalized
            _snackbarMessage.value = "$normalized 종목이 이미 관심 목록에 있습니다."
            return
        }
        if (currentList.size >= 30) {
            _snackbarMessage.value = "관심 종목은 최대 30개까지 등록할 수 있습니다."
            return
        }
        val updated = listOf(normalized) + currentList
        _selectedSymbol.value = normalized
        viewModelScope.launch {
            portfolioRepository.updateWatchlist(currentUserId, updated)
                .onSuccess {
                    _snackbarMessage.value = "$normalized 종목을 실시간 목록에 추가했어요."
                    refreshAllQuotesInternal()
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "관심 종목 추가에 실패했습니다."
                }
        }
    }

    fun removeFromWatchlist(symbol: String) {
        val currentList = _uiState.value.watchlist
        if (currentList.size <= 1) {
            _snackbarMessage.value = "최소 1개 이상의 관심 종목이 필요합니다."
            return
        }
        val updated = currentList.filterNot { it.equals(symbol, ignoreCase = true) }
        viewModelScope.launch {
            portfolioRepository.updateWatchlist(currentUserId, updated)
                .onSuccess { _snackbarMessage.value = "$symbol 종목을 관심 목록에서 삭제했어요." }
                .onFailure { err -> _snackbarMessage.value = err.localizedMessage ?: "삭제 실패" }
        }
    }

    fun saveHolding(symbol: String, companyName: String, shares: Double, avgCost: Double) {
        val normalized = symbol.trim().uppercase()
        viewModelScope.launch {
            val resolvedName = companyName.trim().ifBlank {
                _quotes.value[normalized]?.companyName
                    ?: marketRepository.fetchSingleStock(normalized)?.companyName
                    ?: normalized
            }
            portfolioRepository.upsertHolding(
                userId = currentUserId,
                rawSymbol = normalized,
                rawCompanyName = resolvedName,
                shares = shares,
                avgCost = avgCost
            ).onSuccess {
                _snackbarMessage.value = "$resolvedName($normalized) 보유 종목이 저장되었어요."
                refreshAllQuotesInternal()
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "종목 저장에 실패했습니다."
            }
        }
    }

    fun deleteHolding(holding: PortfolioHolding) {
        viewModelScope.launch {
            portfolioRepository.deleteHolding(currentUserId, holding.id)
                .onSuccess {
                    _snackbarMessage.value = "${holding.companyName} 종목을 포트폴리오에서 삭제했어요."
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "종목 삭제에 실패했습니다."
                }
        }
    }

    fun togglePortfolioPublic(isPublic: Boolean) {
        val shareCode = _uiState.value.userProfile?.shareCode.orEmpty()
        viewModelScope.launch {
            portfolioRepository.setPortfolioPublic(currentUserId, shareCode, isPublic)
                .onSuccess {
                    _snackbarMessage.value = if (isPublic) {
                        "친구에게 포트폴리오가 공개됩니다."
                    } else {
                        "포트폴리오가 비공개로 전환되었습니다."
                    }
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "공개 설정 변경에 실패했습니다."
                }
        }
    }

    fun addFriend(shareCode: String, onComplete: (Boolean) -> Unit = {}) {
        val myCode = _uiState.value.userProfile?.shareCode.orEmpty()
        viewModelScope.launch {
            portfolioRepository.addFriendByShareCode(currentUserId, myCode, shareCode)
                .onSuccess { friendName ->
                    _snackbarMessage.value = "${friendName}님을 친구 포트폴리오에 추가했어요!"
                    onComplete(true)
                    refreshAllQuotesInternal()
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "친구 추가에 실패했습니다."
                    onComplete(false)
                }
        }
    }

    fun removeFriend(shareCode: String, displayName: String) {
        viewModelScope.launch {
            portfolioRepository.removeFriend(currentUserId, shareCode)
                .onSuccess {
                    _snackbarMessage.value = "${displayName}님을 친구 목록에서 삭제했어요."
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "친구 삭제에 실패했습니다."
                }
        }
    }

    fun publishAnnouncement(
        title: String,
        content: String,
        category: AnnouncementCategory,
        pinned: Boolean,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!_isAdmin.value) {
            _snackbarMessage.value = "관리자만 공지를 작성할 수 있습니다."
            onComplete(false)
            return
        }
        val authorName = _uiState.value.userProfile?.displayName?.ifBlank { "관리자" }
            ?: currentUserDisplayName?.ifBlank { "관리자" }
            ?: "관리자"
        viewModelScope.launch {
            _isSavingAnnouncement.value = true
            portfolioRepository.createAnnouncement(
                userId = currentUserId,
                rawAuthorName = authorName,
                rawTitle = title,
                rawContent = content,
                category = category,
                pinned = pinned
            ).onSuccess {
                _snackbarMessage.value = "공지사항이 등록되었어요."
                onComplete(true)
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "공지 등록에 실패했습니다."
                onComplete(false)
            }
            _isSavingAnnouncement.value = false
        }
    }

    fun updateAnnouncement(
        announcementId: String,
        title: String,
        content: String,
        category: AnnouncementCategory,
        pinned: Boolean,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!_isAdmin.value) {
            _snackbarMessage.value = "관리자만 공지를 수정할 수 있습니다."
            onComplete(false)
            return
        }
        viewModelScope.launch {
            _isSavingAnnouncement.value = true
            portfolioRepository.updateAnnouncement(
                userId = currentUserId,
                announcementId = announcementId,
                rawTitle = title,
                rawContent = content,
                category = category,
                pinned = pinned
            ).onSuccess {
                _snackbarMessage.value = "공지사항이 수정되었어요."
                onComplete(true)
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "공지 수정에 실패했습니다."
                onComplete(false)
            }
            _isSavingAnnouncement.value = false
        }
    }

    fun toggleAnnouncementPinned(announcement: Announcement) {
        if (!_isAdmin.value) return
        val nextPinned = !announcement.pinned
        viewModelScope.launch {
            portfolioRepository.toggleAnnouncementPinned(currentUserId, announcement.id, nextPinned)
                .onSuccess {
                    _snackbarMessage.value = if (nextPinned) {
                        "공지를 상단에 고정했어요."
                    } else {
                        "상단 고정을 해제했어요."
                    }
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "고정 설정 변경에 실패했습니다."
                }
        }
    }

    fun deleteAnnouncement(announcement: Announcement) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            portfolioRepository.deleteAnnouncement(currentUserId, announcement.id)
                .onSuccess {
                    _snackbarMessage.value = "공지사항을 삭제했어요."
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "공지 삭제에 실패했습니다."
                }
        }
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun clearFirestoreError() {
        _firestoreError.value = null
    }

    private data class FirestoreBundle(
        val profile: UserProfile?,
        val holdings: List<PortfolioHolding>,
        val links: List<FriendLink>,
        val friendPortfolios: Map<String, SharedPortfolioSnapshot>
    )

    private data class QuoteBundle(
        val quotes: Map<String, StockSessionData>,
        val usdKrwRate: Double,
        val isRefreshing: Boolean,
        val lastSyncMillis: Long,
        val quoteError: String?
    )

    private data class UiControlBundle(
        val selectedSymbol: String,
        val sessionFilter: SessionFilter,
        val marketFilter: MarketFilter,
        val searchQuery: String,
        val searchResults: List<StockSearchResult>
    )

    private data class MetaBundle(
        val isSearching: Boolean,
        val displayCurrency: DisplayCurrency,
        val koreanColorMode: Boolean,
        val snackbarMessage: String?,
        val firestoreError: String?
    )

    private data class AdminNoticeBundle(
        val announcements: List<Announcement>,
        val isAdmin: Boolean,
        val isSavingAnnouncement: Boolean
    )

    private companion object {
        const val TAG = "StockPulseVM"
        const val STOP_TIMEOUT_MS = 5000L
        const val POLL_INTERVAL_MS = 10_000L
    }
}
