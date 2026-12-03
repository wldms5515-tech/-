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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.firebase.PortfolioHolding
import com.example.data.market.MarketRegion
import com.example.data.market.MarketSession
import com.example.data.market.POPULAR_KR_STOCKS
import com.example.data.market.POPULAR_US_STOCKS
import com.example.data.market.currencyForSymbol
import com.example.data.market.isKoreanSymbol
import com.example.ui.components.RegionBadge
import com.example.ui.components.SessionStatusPill
import com.example.ui.components.directionColor
import com.example.ui.components.formatPrice
import com.example.ui.components.formatShares
import com.example.ui.components.formatSignedPercent
import com.example.ui.components.formatSignedPrice
import com.example.ui.theme.AmberPreMarket
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.IndigoAfterHours
import com.example.ui.theme.KrRiseRed
import com.example.ui.theme.MonoPriceLarge
import com.example.ui.theme.MonoPriceMedium
import com.example.ui.theme.MonoPriceSmall
import com.example.ui.viewmodel.DisplayCurrency
import com.example.ui.viewmodel.HoldingValuation
import com.example.ui.viewmodel.PortfolioValuation
import com.example.ui.viewmodel.StockPulseUiState
import java.util.Locale

data class HoldingDraft(
    val symbol: String = "",
    val companyName: String = "",
    val sharesText: String = "",
    val avgCostText: String = "",
    val isEditing: Boolean = false
)

private val AllocationPalette = listOf(
    ElectricCyan,
    EmeraldPulse,
    AmberPreMarket,
    IndigoAfterHours,
    KrRiseRed,
    Color(0xFF14B8A6),
    Color(0xFFA855F7)
)

@Composable
fun PortfolioScreen(
    uiState: StockPulseUiState,
    initialDraft: HoldingDraft?,
    onClearInitialDraft: () -> Unit,
    onSaveHolding: (symbol: String, companyName: String, shares: Double, avgCost: Double) -> Unit,
    onDeleteHolding: (PortfolioHolding) -> Unit,
    onTogglePublic: (Boolean) -> Unit,
    onToggleDisplayCurrency: () -> Unit,
    onSelectStockToInspect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeDraft by remember(initialDraft) { mutableStateOf(initialDraft) }

    val valuation = uiState.myValuation
    val isPublic = uiState.userProfile?.portfolioPublic ?: true
    val shareCode = uiState.userProfile?.shareCode.orEmpty()
    val activeSession = uiState.quotes.values.firstOrNull()?.activeSession ?: MarketSession.REGULAR

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Portfolio Summary Hero Card (KRW / USD integrated via live FX)
        item {
            PortfolioSummaryHeroCard(
                valuation = valuation,
                usdKrwRate = uiState.usdKrwRate,
                activeSession = activeSession,
                isPublic = isPublic,
                shareCode = shareCode,
                onTogglePublic = onTogglePublic,
                onToggleDisplayCurrency = onToggleDisplayCurrency
            )
        }

        // 2. Visual Allocation Breakdown Bar
        if (valuation.items.isNotEmpty() && valuation.totalValue > 0.0) {
            item {
                PortfolioAllocationCard(valuation = valuation)
            }
        }

        // 3. Holdings Section Header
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
                        text = "${stringResource(R.string.portfolio_holdings_title)} (${valuation.items.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "미국·국내 보유 종목 실시간 시세 및 환율 통합 계산",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { activeDraft = HoldingDraft() },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("add_holding_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.portfolio_add_holding),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.portfolio_add_holding),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        // 4. Holdings List or Empty State
        if (valuation.items.isEmpty()) {
            item {
                PortfolioEmptyCard(onAddClick = { activeDraft = HoldingDraft() })
            }
        } else {
            items(valuation.items, key = { it.holding.id }) { item ->
                val weight = if (valuation.totalValue > 0.0) {
                    (item.marketValueConverted / valuation.totalValue) * 100.0
                } else 0.0
                HoldingItemCard(
                    item = item,
                    weightPercent = weight,
                    onClick = { onSelectStockToInspect(item.holding.symbol) },
                    onEdit = {
                        val isKrw = item.currency.equals("KRW", ignoreCase = true)
                        activeDraft = HoldingDraft(
                            symbol = item.holding.symbol,
                            companyName = item.holding.companyName,
                            sharesText = formatShares(item.holding.shares).replace(",", ""),
                            avgCostText = if (isKrw) {
                                String.format(Locale.US, "%.0f", item.holding.avgCost)
                            } else {
                                String.format(Locale.US, "%.2f", item.holding.avgCost)
                            },
                            isEditing = true
                        )
                    },
                    onDelete = { onDeleteHolding(item.holding) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    val currentDraft = activeDraft
    if (currentDraft != null) {
        HoldingEditorDialog(
            draft = currentDraft,
            liveQuotes = uiState.quotes,
            onDismiss = {
                activeDraft = null
                onClearInitialDraft()
            },
            onSave = { symbol, companyName, shares, avgCost ->
                onSaveHolding(symbol, companyName, shares, avgCost)
                activeDraft = null
                onClearInitialDraft()
            }
        )
    }
}

@Composable
private fun PortfolioSummaryHeroCard(
    valuation: PortfolioValuation,
    usdKrwRate: Double,
    activeSession: MarketSession,
    isPublic: Boolean,
    shareCode: String,
    onTogglePublic: (Boolean) -> Unit,
    onToggleDisplayCurrency: () -> Unit
) {
    val curCode = valuation.displayCurrency.code
    val pnlColor = directionColor(valuation.totalProfitLoss)
    val dayColor = directionColor(valuation.totalDayChange)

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
                    Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f)
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.portfolio_total_value),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SessionStatusPill(session = activeSession, compact = true, showPulse = true)
                }

                // 1-tap KRW / USD currency toggle
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onToggleDisplayCurrency() }
                        .testTag("toggle_currency_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CurrencyExchange,
                            contentDescription = "통화 전환",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = valuation.displayCurrency.labelKo,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = formatPrice(valuation.totalValue, curCode),
                style = MonoPriceLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = pnlColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = formatSignedPercent(valuation.totalReturnPercent),
                        style = MonoPriceMedium.copy(fontSize = 13.sp),
                        color = pnlColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = formatSignedPrice(valuation.totalProfitLoss, curCode),
                    style = MonoPriceMedium.copy(fontSize = 14.sp),
                    color = pnlColor
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "적용 환율 1 USD = ₩${String.format(Locale.US, "%,.1f", usdKrwRate)}",
                style = MonoPriceSmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.55f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.portfolio_total_cost),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatPrice(valuation.totalCost, curCode),
                        style = MonoPriceMedium.copy(fontSize = 14.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "금일 세션 변동",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatSignedPrice(valuation.totalDayChange, curCode),
                        style = MonoPriceMedium.copy(fontSize = 14.sp),
                        color = dayColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isPublic) Icons.Filled.Public else Icons.Filled.Lock,
                        contentDescription = null,
                        tint = if (isPublic) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.portfolio_share_toggle),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (shareCode.isNotBlank()) {
                            Text(
                                text = "초대 코드: $shareCode",
                                style = MonoPriceSmall.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                Switch(
                    checked = isPublic,
                    onCheckedChange = onTogglePublic,
                    modifier = Modifier.testTag("portfolio_public_switch")
                )
            }
        }
    }
}

@Composable
private fun PortfolioAllocationCard(valuation: PortfolioValuation) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.PieChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "종목 비중",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                valuation.items.forEachIndexed { idx, item ->
                    val weight = (item.marketValueConverted / valuation.totalValue).toFloat().coerceAtLeast(0.02f)
                    Box(
                        modifier = Modifier
                            .weight(weight)
                            .height(10.dp)
                            .background(AllocationPalette[idx % AllocationPalette.size])
                    )
                }
            }

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(valuation.items.take(5).withIndex().toList()) { (idx, item) ->
                    val pct = (item.marketValueConverted / valuation.totalValue) * 100.0
                    val label = if (isKoreanSymbol(item.holding.symbol)) {
                        item.holding.companyName.take(6)
                    } else {
                        item.holding.symbol
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(AllocationPalette[idx % AllocationPalette.size])
                        )
                        Text(
                            text = "$label ${String.format(Locale.US, "%.0f%%", pct)}",
                            style = MonoPriceSmall.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HoldingItemCard(
    item: HoldingValuation,
    weightPercent: Double,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val pnlColor = directionColor(item.profitLossNative)
    val isKr = isKoreanSymbol(item.holding.symbol)

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable { onClick() }
            .testTag("holding_card_${item.holding.symbol}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RegionBadge(region = if (isKr) MarketRegion.KR else MarketRegion.US)
                        Text(
                            text = if (isKr) item.holding.companyName else item.holding.symbol,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        SessionStatusPill(session = item.activeSession, compact = true)
                        Text(
                            text = String.format(Locale.US, "%.1f%%", weightPercent),
                            style = MonoPriceSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = if (isKr) {
                            "${item.holding.symbol} · ${formatShares(item.holding.shares)}주"
                        } else {
                            "${item.holding.companyName} · ${formatShares(item.holding.shares)}주"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatPrice(item.marketValueNative, item.currency),
                        style = MonoPriceMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${formatSignedPrice(item.profitLossNative, item.currency)} (${formatSignedPercent(item.returnPercent)})",
                        style = MonoPriceSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = pnlColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.5f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "평단 ${formatPrice(item.holding.avgCost, item.currency)} → 현재 ${formatPrice(item.livePrice, item.currency)}",
                    style = MonoPriceSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = stringResource(R.string.portfolio_edit_holding),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = stringResource(R.string.portfolio_delete_holding),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PortfolioEmptyCard(onAddClick: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.PieChart,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = stringResource(R.string.portfolio_empty_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.portfolio_empty_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedButton(
                onClick = onAddClick,
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.portfolio_add_holding))
            }
        }
    }
}

@Composable
private fun HoldingEditorDialog(
    draft: HoldingDraft,
    liveQuotes: Map<String, com.example.data.market.StockSessionData>,
    onDismiss: () -> Unit,
    onSave: (symbol: String, companyName: String, shares: Double, avgCost: Double) -> Unit
) {
    var symbolInput by remember(draft) { mutableStateOf(draft.symbol) }
    var companyName by remember(draft) { mutableStateOf(draft.companyName) }
    var sharesText by remember(draft) { mutableStateOf(draft.sharesText) }
    var avgCostText by remember(draft) { mutableStateOf(draft.avgCostText) }
    var validationError by remember { mutableStateOf<String?>(null) }

    // Smart inline preset lookup so user can type "삼성전자" or "NVDA" directly
    val inlineMatches = remember(symbolInput, draft.isEditing) {
        if (draft.isEditing || symbolInput.trim().isEmpty()) {
            emptyList()
        } else {
            val q = symbolInput.trim().lowercase()
            (POPULAR_KR_STOCKS + POPULAR_US_STOCKS).filter { preset ->
                preset.symbol.lowercase().contains(q) ||
                    preset.nameKo.lowercase().contains(q) ||
                    preset.aliases.any { it.lowercase().contains(q) }
            }.take(4)
        }
    }

    val normalizedSymbol = symbolInput.trim().uppercase()
    val matchedQuote = liveQuotes[normalizedSymbol]
    val detectedCurrency = currencyForSymbol(normalizedSymbol, matchedQuote?.currency)
    val isKrw = detectedCurrency.equals("KRW", ignoreCase = true)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(
                    if (draft.isEditing) R.string.portfolio_edit_holding else R.string.portfolio_add_holding
                ),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = symbolInput,
                    onValueChange = {
                        if (!draft.isEditing) {
                            symbolInput = it.take(24)
                            validationError = null
                        }
                    },
                    enabled = !draft.isEditing,
                    singleLine = true,
                    label = { Text(stringResource(R.string.holding_symbol_label)) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("holding_symbol_input")
                )

                // Quick pick popular KR + US presets when empty
                if (!draft.isEditing && symbolInput.isBlank()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(POPULAR_KR_STOCKS.take(4) + POPULAR_US_STOCKS.take(4)) { preset ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    symbolInput = preset.symbol
                                    companyName = preset.nameKo
                                    validationError = null
                                },
                                label = {
                                    Text(
                                        text = if (preset.region == MarketRegion.KR) preset.nameKo else preset.symbol,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }
                }

                // Inline autocomplete matches (for Hangul names like 삼성전자, 하이닉스, 현대차)
                if (inlineMatches.isNotEmpty() && inlineMatches.none { it.symbol.equals(normalizedSymbol, ignoreCase = true) }) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(inlineMatches) { preset ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    symbolInput = preset.symbol
                                    companyName = preset.nameKo
                                    validationError = null
                                },
                                label = {
                                    Text(
                                        text = "${preset.nameKo} (${preset.symbol})",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }
                }

                if (matchedQuote != null) {
                    Text(
                        text = "${matchedQuote.companyName} · 현재가 ${formatPrice(matchedQuote.currentLivePrice, matchedQuote.currency)}",
                        style = MonoPriceSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                OutlinedTextField(
                    value = sharesText,
                    onValueChange = {
                        sharesText = it
                        validationError = null
                    },
                    singleLine = true,
                    label = { Text(stringResource(R.string.holding_shares_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("holding_shares_input")
                )

                OutlinedTextField(
                    value = avgCostText,
                    onValueChange = {
                        avgCostText = it
                        validationError = null
                    },
                    singleLine = true,
                    label = {
                        Text(
                            if (isKrw) "평균 매입단가 (KRW ₩)" else "평균 매입단가 (USD $)"
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("holding_avg_cost_input")
                )

                if (matchedQuote != null && avgCostText.isBlank()) {
                    TextButton(
                        onClick = {
                            avgCostText = if (matchedQuote.isKoreanStock) {
                                String.format(Locale.US, "%.0f", matchedQuote.currentLivePrice)
                            } else {
                                String.format(Locale.US, "%.2f", matchedQuote.currentLivePrice)
                            }
                            if (companyName.isBlank()) companyName = matchedQuote.companyName
                        }
                    ) {
                        Text("현재 실시간 가격(${formatPrice(matchedQuote.currentLivePrice, matchedQuote.currency)})으로 채우기")
                    }
                }

                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedInput = symbolInput.trim()
                    val presetExact = (POPULAR_KR_STOCKS + POPULAR_US_STOCKS).firstOrNull { p ->
                        p.nameKo.equals(trimmedInput, ignoreCase = true) ||
                            p.aliases.any { it.equals(trimmedInput, ignoreCase = true) }
                    }
                    val resolvedSymbol = when {
                        presetExact != null -> presetExact.symbol
                        trimmedInput.matches(Regex("^\\d{6}$")) -> "$trimmedInput.KS"
                        else -> trimmedInput.uppercase()
                    }
                    val resolvedName = companyName.ifBlank {
                        presetExact?.nameKo ?: liveQuotes[resolvedSymbol]?.companyName ?: resolvedSymbol
                    }
                    val shares = sharesText.trim().toDoubleOrNull()
                    val avgCost = avgCostText.trim().toDoubleOrNull()
                    when {
                        resolvedSymbol.isBlank() || !resolvedSymbol.matches(Regex("^[A-Z0-9.\\-\\^]{1,12}$")) ->
                            validationError = "종목을 선택하거나 티커(예: NVDA, 005930.KS)를 입력해 주세요."
                        shares == null || shares <= 0.0 ->
                            validationError = "보유 수량은 0보다 큰 숫자여야 합니다."
                        avgCost == null || avgCost <= 0.0 ->
                            validationError = "평균 매입단가는 0보다 큰 숫자여야 합니다."
                        else -> onSave(resolvedSymbol, resolvedName, shares, avgCost)
                    }
                },
                modifier = Modifier.testTag("save_holding_confirm_button")
            ) {
                Text(stringResource(R.string.holding_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.holding_cancel))
            }
        }
    )
}
