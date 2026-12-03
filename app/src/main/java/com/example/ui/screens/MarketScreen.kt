package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.firebase.AnnouncementCategory
import com.example.data.market.MarketRegion
import com.example.data.market.MarketSession
import com.example.data.market.POPULAR_KR_STOCKS
import com.example.data.market.POPULAR_US_STOCKS
import com.example.data.market.SessionQuote
import com.example.data.market.StockSearchResult
import com.example.data.market.StockSessionData
import com.example.data.market.isKoreanSymbol
import com.example.ui.components.LivePulseDot
import com.example.ui.components.MiniSparkline
import com.example.ui.components.MultiSessionIntradayChart
import com.example.ui.components.RegionBadge
import com.example.ui.components.SessionStatusPill
import com.example.ui.components.directionColor
import com.example.ui.components.formatClockTime
import com.example.ui.components.formatPrice
import com.example.ui.components.formatSignedPercent
import com.example.ui.components.formatSignedPrice
import com.example.ui.components.formatVolume
import com.example.ui.components.sessionAccentColor
import com.example.ui.theme.MonoPriceLarge
import com.example.ui.theme.MonoPriceMedium
import com.example.ui.theme.MonoPriceSmall
import com.example.ui.viewmodel.MarketFilter
import com.example.ui.viewmodel.SessionFilter
import com.example.ui.viewmodel.StockPulseUiState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketScreen(
    uiState: StockPulseUiState,
    onSelectSymbol: (String) -> Unit,
    onSelectSessionFilter: (SessionFilter) -> Unit,
    onSelectMarketFilter: (MarketFilter) -> Unit,
    onRefreshNow: () -> Unit,
    onToggleColorMode: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onClearSearch: () -> Unit,
    onAddWatchlistSymbol: (String) -> Unit,
    onRemoveWatchlistSymbol: (String) -> Unit,
    onAddToPortfolioRequest: (symbol: String, companyName: String, currentPrice: Double) -> Unit,
    onOpenNotices: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showSearchSheet by remember { mutableStateOf(false) }

    val selectedData = uiState.quotes[uiState.selectedSymbol]
    val activeMarketSession = selectedData?.activeSession
        ?: uiState.quotes.values.firstOrNull()?.activeSession
        ?: MarketSession.REGULAR

    val filteredWatchlist = remember(uiState.watchlist, uiState.selectedMarketFilter) {
        uiState.watchlist.filter { sym ->
            when (uiState.selectedMarketFilter) {
                MarketFilter.ALL -> true
                MarketFilter.US -> !isKoreanSymbol(sym)
                MarketFilter.KR -> isKoreanSymbol(sym)
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Live Session Status & FX Header
        item {
            LiveSessionTopBar(
                activeSession = activeMarketSession,
                sessionHoursText = selectedData?.sessionHoursLabel ?: activeMarketSession.hoursEt,
                usdKrwRate = uiState.usdKrwRate,
                lastUpdatedMillis = uiState.lastQuoteSyncMillis,
                isRefreshing = uiState.isRefreshingQuotes,
                koreanColorMode = uiState.koreanColorMode,
                onRefresh = onRefreshNow,
                onToggleColorMode = onToggleColorMode
            )
        }

        // 1.5. Pinned / Latest Announcement Ticker Banner (or Admin Quick Compose CTA)
        val topAnnouncement = uiState.announcements.firstOrNull()
        if (topAnnouncement != null || uiState.isAdmin) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (topAnnouncement?.pinned == true) {
                            com.example.ui.theme.AmberPreMarket.copy(alpha = 0.4f)
                        } else {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenNotices() }
                        .testTag("market_notice_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Campaign,
                            contentDescription = stringResource(R.string.notices_title),
                            tint = if (topAnnouncement?.pinned == true) {
                                com.example.ui.theme.AmberPreMarket
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        if (topAnnouncement != null) {
                            AnnouncementCategoryBadge(
                                category = AnnouncementCategory.fromCode(topAnnouncement.category)
                            )
                            Text(
                                text = topAnnouncement.title,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.notices_banner_admin_cta),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = com.example.ui.theme.AmberPreMarket,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // 2. Market Region + Session Filter Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MarketFilter.entries.forEach { mFilter ->
                        val selected = uiState.selectedMarketFilter == mFilter
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectMarketFilter(mFilter) },
                            label = {
                                Text(
                                    text = when (mFilter) {
                                        MarketFilter.ALL -> "전체 시장"
                                        MarketFilter.US -> "미국 주식"
                                        MarketFilter.KR -> "국내 주식"
                                    },
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f),
                                selectedLabelColor = MaterialTheme.colorScheme.secondary
                            ),
                            modifier = Modifier.testTag("market_filter_${mFilter.name.lowercase()}")
                        )
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(SessionFilter.entries) { filter ->
                        val selected = uiState.selectedSessionFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectSessionFilter(filter) },
                            label = {
                                Text(
                                    text = filter.labelKo,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("session_filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // 3. Selected Stock Hero Terminal Card (Pre / Regular / After + Chart)
        item {
            SelectedStockHeroCard(
                symbol = uiState.selectedSymbol,
                data = selectedData,
                sessionFilter = uiState.selectedSessionFilter,
                quoteError = uiState.quoteError,
                onRetry = onRefreshNow,
                onAddToPortfolio = {
                    val price = selectedData?.currentLivePrice ?: 0.0
                    val name = selectedData?.companyName ?: uiState.selectedSymbol
                    onAddToPortfolioRequest(uiState.selectedSymbol, name, price)
                }
            )
        }

        // 4. Watchlist Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "실시간 종목 시세 (${filteredWatchlist.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "미국 프리·정규·애프터 · 국내 KRX 10초 자동 갱신",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = { showSearchSheet = true },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("add_watchlist_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.market_add_watchlist),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "종목 추가",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        // 5. Watchlist Stock Cards
        if (filteredWatchlist.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "선택한 시장에 등록된 관심 종목이 없습니다.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = { showSearchSheet = true }) {
                            Text("종목 검색하여 추가하기")
                        }
                    }
                }
            }
        } else {
            items(filteredWatchlist, key = { it }) { symbol ->
                val stockData = uiState.quotes[symbol]
                WatchlistSessionCard(
                    symbol = symbol,
                    data = stockData,
                    isSelected = symbol == uiState.selectedSymbol,
                    sessionFilter = uiState.selectedSessionFilter,
                    canRemove = uiState.watchlist.size > 1,
                    onClick = { onSelectSymbol(symbol) },
                    onRemove = { onRemoveWatchlistSymbol(symbol) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showSearchSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                showSearchSheet = false
                onClearSearch()
            },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            StockSearchSheetContent(
                query = uiState.searchQuery,
                isSearching = uiState.isSearching,
                results = uiState.searchResults,
                existingSymbols = uiState.watchlist.toSet(),
                onQueryChanged = onSearchQueryChanged,
                onSelectResult = { sym ->
                    onAddWatchlistSymbol(sym)
                    showSearchSheet = false
                    onClearSearch()
                }
            )
        }
    }
}

@Composable
private fun LiveSessionTopBar(
    activeSession: MarketSession,
    sessionHoursText: String,
    usdKrwRate: Double,
    lastUpdatedMillis: Long,
    isRefreshing: Boolean,
    koreanColorMode: Boolean,
    onRefresh: () -> Unit,
    onToggleColorMode: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SessionStatusPill(
                    session = activeSession,
                    showPulse = true
                )
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LivePulseDot(
                            color = MaterialTheme.colorScheme.secondary,
                            isPulsing = isRefreshing
                        )
                        Text(
                            text = if (isRefreshing) "갱신 중" else formatClockTime(lastUpdatedMillis),
                            style = MonoPriceSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "$sessionHoursText · 1$=${String.format(Locale.US, "%,.0f", usdKrwRate)}원",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onToggleColorMode() }
                        .testTag("toggle_color_mode_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Palette,
                            contentDescription = "색상 모드 전환",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(
                                if (koreanColorMode) R.string.color_mode_kr else R.string.color_mode_us
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("refresh_quotes_button")
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.market_refresh),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedStockHeroCard(
    symbol: String,
    data: StockSessionData?,
    sessionFilter: SessionFilter,
    quoteError: String?,
    onRetry: () -> Unit,
    onAddToPortfolio: () -> Unit
) {
    val activeAccent = sessionAccentColor(data?.activeSession ?: MarketSession.REGULAR)

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            activeAccent.copy(alpha = 0.09f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(16.dp)
        ) {
            if (data == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (quoteError != null) {
                        Text(
                            text = quoteError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        OutlinedButton(onClick = onRetry) {
                            Text(stringResource(R.string.retry))
                        }
                    } else {
                        CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                        Text(
                            text = "$symbol 실시간 시세 데이터 불러오는 중...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                return@Surface
            }

            val focusedQuote = when (sessionFilter) {
                SessionFilter.PRE_MARKET -> data.preMarket ?: data.regularMarket
                SessionFilter.REGULAR -> data.regularMarket
                SessionFilter.AFTER_HOURS -> data.afterHours ?: data.regularMarket
                SessionFilter.ALL -> null
            }
            val displayPrice = focusedQuote?.price ?: data.currentLivePrice
            val displayChange = focusedQuote?.change ?: data.currentLiveChange
            val displayPercent = focusedQuote?.changePercent ?: data.currentLiveChangePercent
            val changeCol = directionColor(displayChange)

            // Title Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RegionBadge(region = data.region)
                        Text(
                            text = if (data.isKoreanStock) data.companyName else data.symbol,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        SessionStatusPill(
                            session = data.activeSession,
                            compact = true,
                            showPulse = true
                        )
                    }
                    Text(
                        text = if (data.isKoreanStock) {
                            "${data.symbol} · ${data.exchangeName} · ${data.currency}"
                        } else {
                            "${data.companyName} · ${data.exchangeName}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onAddToPortfolio() }
                        .testTag("hero_add_to_portfolio_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddBusiness,
                            contentDescription = "보유 종목 추가",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "보유 등록",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Main Live Price Row
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = formatPrice(displayPrice, data.currency),
                    style = MonoPriceLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${formatSignedPrice(displayChange, data.currency)} (${formatSignedPercent(displayPercent)})",
                    style = MonoPriceMedium.copy(fontSize = 14.sp),
                    color = changeCol,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 3-Column Live Session Breakdown (Pre / Regular / After)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SessionPriceTile(
                    session = MarketSession.PRE_MARKET,
                    labelOverride = if (data.isKoreanStock) "장전" else null,
                    currency = data.currency,
                    quote = data.preMarket,
                    isActive = data.activeSession == MarketSession.PRE_MARKET,
                    modifier = Modifier.weight(1f)
                )
                SessionPriceTile(
                    session = MarketSession.REGULAR,
                    labelOverride = if (data.isKoreanStock) "KRX 정규" else null,
                    currency = data.currency,
                    quote = data.regularMarket,
                    isActive = data.activeSession == MarketSession.REGULAR,
                    modifier = Modifier.weight(1f)
                )
                SessionPriceTile(
                    session = MarketSession.AFTER_HOURS,
                    labelOverride = if (data.isKoreanStock) "장후" else null,
                    currency = data.currency,
                    quote = data.afterHours,
                    isActive = data.activeSession == MarketSession.AFTER_HOURS,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Multi-session Canvas Intraday Chart
            MultiSessionIntradayChart(
                points = data.chartPoints,
                previousClose = data.previousClose,
                sessionFilter = if (data.isKoreanStock) SessionFilter.ALL else sessionFilter,
                currency = data.currency
            )

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(10.dp))

            // Market Stats Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MarketStatItem(
                    label = stringResource(R.string.market_prev_close),
                    value = formatPrice(data.previousClose, data.currency)
                )
                MarketStatItem(
                    label = stringResource(R.string.market_day_range),
                    value = if (data.dayLow != null && data.dayHigh != null) {
                        "${formatPrice(data.dayLow, data.currency)} - ${formatPrice(data.dayHigh, data.currency)}"
                    } else "-"
                )
                MarketStatItem(
                    label = stringResource(R.string.market_volume),
                    value = formatVolume(data.volume)
                )
            }
        }
    }
}

@Composable
private fun SessionPriceTile(
    session: MarketSession,
    labelOverride: String?,
    currency: String,
    quote: SessionQuote?,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val sessionColor = sessionAccentColor(session)
    val borderColor = if (isActive) {
        sessionColor.copy(alpha = 0.7f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isActive) 0.95f else 0.55f),
        border = BorderStroke(if (isActive) 1.3.dp else 1.dp, borderColor),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isActive) {
                    LivePulseDot(color = sessionColor)
                }
                Text(
                    text = labelOverride ?: session.labelKo,
                    style = MaterialTheme.typography.labelSmall,
                    color = sessionColor,
                    maxLines = 1
                )
            }
            if (quote != null) {
                Text(
                    text = formatPrice(quote.price, currency),
                    style = MonoPriceMedium.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = formatSignedPercent(quote.changePercent),
                    style = MonoPriceSmall.copy(fontSize = 11.sp),
                    color = directionColor(quote.change),
                    maxLines = 1
                )
            } else {
                Text(
                    text = "-",
                    style = MonoPriceMedium.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "미제공",
                    style = MonoPriceSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MarketStatItem(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MonoPriceSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun WatchlistSessionCard(
    symbol: String,
    data: StockSessionData?,
    isSelected: Boolean,
    sessionFilter: SessionFilter,
    canRemove: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val isKr = data?.isKoreanStock ?: isKoreanSymbol(symbol)
    val borderCol = if (isSelected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (isSelected) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (isSelected) 1.4.dp else 1.dp, borderCol),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable { onClick() }
            .testTag("stock_card_$symbol")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1.25f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RegionBadge(region = if (isKr) MarketRegion.KR else MarketRegion.US)
                        Text(
                            text = if (isKr && data != null) data.companyName else symbol,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (data != null) {
                            SessionStatusPill(session = data.activeSession, compact = true)
                        }
                    }
                    Text(
                        text = if (isKr) {
                            "$symbol · ${data?.exchangeName ?: "KRX"}"
                        } else {
                            data?.companyName ?: "시세 불러오는 중..."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (data != null) {
                    val sparkPoints = when (sessionFilter) {
                        SessionFilter.ALL -> data.chartPoints
                        SessionFilter.PRE_MARKET -> data.chartPoints.filter { it.session == MarketSession.PRE_MARKET }
                        SessionFilter.REGULAR -> data.chartPoints.filter { it.session == MarketSession.REGULAR }
                        SessionFilter.AFTER_HOURS -> data.chartPoints.filter { it.session == MarketSession.AFTER_HOURS }
                    }.ifEmpty { data.chartPoints }

                    val mainPrice = when (sessionFilter) {
                        SessionFilter.PRE_MARKET -> data.preMarket?.price ?: data.currentLivePrice
                        SessionFilter.REGULAR -> data.regularMarket.price
                        SessionFilter.AFTER_HOURS -> data.afterHours?.price ?: data.currentLivePrice
                        SessionFilter.ALL -> data.currentLivePrice
                    }
                    val mainPct = when (sessionFilter) {
                        SessionFilter.PRE_MARKET -> data.preMarket?.changePercent ?: data.currentLiveChangePercent
                        SessionFilter.REGULAR -> data.regularMarket.changePercent
                        SessionFilter.AFTER_HOURS -> data.afterHours?.changePercent ?: data.currentLiveChangePercent
                        SessionFilter.ALL -> data.currentLiveChangePercent
                    }
                    val col = directionColor(mainPct)

                    MiniSparkline(
                        points = sparkPoints,
                        lineColor = col,
                        modifier = Modifier
                            .width(56.dp)
                            .height(28.dp)
                            .padding(horizontal = 4.dp)
                    )

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = formatPrice(mainPrice, data.currency),
                            style = MonoPriceMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = formatSignedPercent(mainPct),
                            style = MonoPriceSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = col
                        )
                    }
                } else {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                }

                if (canRemove) {
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "$symbol 삭제",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Compact Session Readout Strip
            if (data != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.55f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (data.isKoreanStock) {
                        CompactSessionReadout("KRX 정규", MarketSession.REGULAR, data.regularMarket)
                        Text(
                            text = "전일종가 ${formatPrice(data.previousClose, data.currency)}",
                            style = MonoPriceSmall.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "거래량 ${formatVolume(data.volume)}",
                            style = MonoPriceSmall.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        CompactSessionReadout("프리", MarketSession.PRE_MARKET, data.preMarket)
                        CompactSessionReadout("정규", MarketSession.REGULAR, data.regularMarket)
                        CompactSessionReadout("애프터", MarketSession.AFTER_HOURS, data.afterHours)
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactSessionReadout(
    label: String,
    session: MarketSession,
    quote: SessionQuote?
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = sessionAccentColor(session)
        )
        Text(
            text = if (quote != null) formatSignedPercent(quote.changePercent) else "-",
            style = MonoPriceSmall.copy(fontSize = 11.sp),
            color = if (quote != null) directionColor(quote.change) else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StockSearchSheetContent(
    query: String,
    isSearching: Boolean,
    results: List<StockSearchResult>,
    existingSymbols: Set<String>,
    onQueryChanged: (String) -> Unit,
    onSelectResult: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.market_add_watchlist),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )

        OutlinedTextField(
            value = query,
            onValueChange = onQueryChanged,
            singleLine = true,
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text(stringResource(R.string.market_search_hint)) },
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("stock_search_input")
        )

        if (query.isBlank()) {
            Text(
                text = "인기 국내 주식 (코스피 · 코스닥)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(POPULAR_KR_STOCKS.take(12)) { preset ->
                    val already = preset.symbol in existingSymbols
                    FilterChip(
                        selected = already,
                        onClick = { onSelectResult(preset.symbol) },
                        label = { Text(preset.nameKo) }
                    )
                }
            }

            Text(
                text = "인기 미국 주식 · ETF",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(POPULAR_US_STOCKS) { preset ->
                    val already = preset.symbol in existingSymbols
                    FilterChip(
                        selected = already,
                        onClick = { onSelectResult(preset.symbol) },
                        label = { Text(preset.symbol) }
                    )
                }
            }
        } else if (isSearching) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            }
        } else if (results.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "검색 결과가 없습니다. 미국 티커(예: NVDA) 또는 국내 6자리 종목코드(예: 005930)를 입력해 보세요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val clean = query.trim().uppercase()
                if (clean.matches(Regex("^[A-Z0-9.\\-]{1,12}$"))) {
                    OutlinedButton(
                        onClick = { onSelectResult(clean) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("$clean 직접 추가하기")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(results, key = { it.symbol }) { item ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectResult(item.symbol) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    RegionBadge(region = item.region)
                                    Text(
                                        text = if (item.region == MarketRegion.KR) item.shortName else item.symbol,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = if (item.region == MarketRegion.KR) {
                                        "${item.symbol} · ${item.exchange}"
                                    } else {
                                        "${item.shortName} · ${item.exchange}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = if (item.symbol in existingSymbols) "등록됨" else "+ 추가",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}
