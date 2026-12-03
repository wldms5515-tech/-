package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.data.market.IntradayPoint
import com.example.data.market.MarketSession
import com.example.ui.theme.LocalMarketPalette
import com.example.ui.theme.MonoPriceSmall
import com.example.ui.viewmodel.SessionFilter

@Composable
fun MultiSessionIntradayChart(
    points: List<IntradayPoint>,
    previousClose: Double,
    sessionFilter: SessionFilter,
    currency: String = "USD",
    modifier: Modifier = Modifier
) {
    val palette = LocalMarketPalette.current
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val refLineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)

    val filteredPoints = remember(points, sessionFilter) {
        when (sessionFilter) {
            SessionFilter.ALL -> points
            SessionFilter.PRE_MARKET -> points.filter { it.session == MarketSession.PRE_MARKET }
            SessionFilter.REGULAR -> points.filter { it.session == MarketSession.REGULAR }
            SessionFilter.AFTER_HOURS -> points.filter { it.session == MarketSession.AFTER_HOURS }
        }
    }

    if (filteredPoints.size < 2) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(172.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = when (sessionFilter) {
                    SessionFilter.PRE_MARKET -> "현재 프리마켓 체결 데이터가 없거나 지원되지 않는 종목입니다."
                    SessionFilter.AFTER_HOURS -> "현재 애프터마켓 체결 데이터가 없거나 지원되지 않는 종목입니다."
                    else -> "실시간 차트 데이터를 불러오는 중..."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val minPrice = remember(filteredPoints, previousClose) {
        minOf(filteredPoints.minOf { it.price }, previousClose)
    }
    val maxPrice = remember(filteredPoints, previousClose) {
        maxOf(filteredPoints.maxOf { it.price }, previousClose)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "고 ${formatPrice(maxPrice, currency)}",
                style = MonoPriceSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "전일종가 ${formatPrice(previousClose, currency)}",
                style = MonoPriceSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "저 ${formatPrice(minPrice, currency)}",
                style = MonoPriceSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(156.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val width = size.width
                val height = size.height
                val verticalPadding = 12.dp.toPx()
                val usableHeight = (height - verticalPadding * 2f).coerceAtLeast(1f)
                val priceRange = (maxPrice - minPrice).takeIf { it > 0.0001 } ?: 1.0

                fun yForPrice(price: Double): Float {
                    val ratio = ((price - minPrice) / priceRange).toFloat().coerceIn(0f, 1f)
                    return verticalPadding + usableHeight * (1f - ratio)
                }

                // Subtle horizontal grid
                listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                    val y = verticalPadding + usableHeight * frac
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Previous close dashed reference line
                val prevY = yForPrice(previousClose)
                drawLine(
                    color = refLineColor,
                    start = Offset(0f, prevY),
                    end = Offset(width, prevY),
                    strokeWidth = 1.2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )

                val count = filteredPoints.size
                val coords = filteredPoints.mapIndexed { idx, pt ->
                    val x = (idx.toFloat() / (count - 1).coerceAtLeast(1)) * width
                    Triple(Offset(x, yForPrice(pt.price)), pt.session, pt.price)
                }

                // Subtle area gradient under entire curve
                val lastSession = filteredPoints.last().session
                val fillColor = when (lastSession) {
                    MarketSession.PRE_MARKET -> palette.preMarket
                    MarketSession.REGULAR -> palette.regularMarket
                    MarketSession.AFTER_HOURS -> palette.afterHours
                    MarketSession.CLOSED -> palette.regularMarket
                }
                val fillPath = Path().apply {
                    moveTo(coords.first().first.x, height)
                    coords.forEach { (pt, _, _) -> lineTo(pt.x, pt.y) }
                    lineTo(coords.last().first.x, height)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(fillColor.copy(alpha = 0.24f), Color.Transparent),
                        startY = 0f,
                        endY = height
                    )
                )

                // Draw session-colored line segments + vertical session transition guides
                for (i in 1 until coords.size) {
                    val (prevOffset, prevSess, _) = coords[i - 1]
                    val (currOffset, currSess, _) = coords[i]
                    val segColor = when (currSess) {
                        MarketSession.PRE_MARKET -> palette.preMarket
                        MarketSession.REGULAR -> palette.regularMarket
                        MarketSession.AFTER_HOURS -> palette.afterHours
                        MarketSession.CLOSED -> palette.neutral
                    }
                    if (prevSess != currSess) {
                        drawLine(
                            color = segColor.copy(alpha = 0.35f),
                            start = Offset(currOffset.x, verticalPadding),
                            end = Offset(currOffset.x, height - verticalPadding),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        )
                    }
                    drawLine(
                        color = segColor,
                        start = prevOffset,
                        end = currOffset,
                        strokeWidth = 2.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Glowing live endpoint marker
                val lastOffset = coords.last().first
                drawCircle(
                    color = fillColor.copy(alpha = 0.28f),
                    radius = 8.dp.toPx(),
                    center = lastOffset
                )
                drawCircle(
                    color = fillColor,
                    radius = 3.8.dp.toPx(),
                    center = lastOffset
                )
            }
        }
    }
}

@Composable
fun MiniSparkline(
    points: List<IntradayPoint>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (points.size < 2) return@Canvas
        val minP = points.minOf { it.price }
        val maxP = points.maxOf { it.price }
        val range = (maxP - minP).takeIf { it > 0.0001 } ?: 1.0
        val padY = 4.dp.toPx()
        val usableH = (size.height - padY * 2f).coerceAtLeast(1f)

        val path = Path()
        points.forEachIndexed { idx, pt ->
            val x = (idx.toFloat() / (points.size - 1).coerceAtLeast(1)) * size.width
            val y = padY + usableH * (1f - ((pt.price - minP) / range).toFloat())
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }

        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}
