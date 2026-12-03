package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.market.MarketRegion
import com.example.data.market.MarketSession
import com.example.ui.theme.LocalMarketPalette
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

private val usdFormatter = DecimalFormat("#,##0.00")
private val krwFormatter = DecimalFormat("#,##0")
private val shareFormatter = DecimalFormat("#,##0.####")

fun formatUsd(value: Double): String = "$${usdFormatter.format(value)}"

fun formatKrw(value: Double): String = "₩${krwFormatter.format(value.roundToLong())}"

fun formatPrice(value: Double, currency: String): String {
    return if (currency.equals("KRW", ignoreCase = true)) {
        formatKrw(value)
    } else {
        formatUsd(value)
    }
}

fun formatSignedPrice(value: Double, currency: String): String {
    val isKrw = currency.equals("KRW", ignoreCase = true)
    val threshold = if (isKrw) 0.5 else 0.004
    val prefix = when {
        value > threshold -> "+"
        value < -threshold -> "-"
        else -> ""
    }
    val absVal = abs(value)
    return if (isKrw) {
        "${prefix}₩${krwFormatter.format(absVal.roundToLong())}"
    } else {
        "${prefix}$${usdFormatter.format(absVal)}"
    }
}

fun formatSignedUsd(value: Double): String = formatSignedPrice(value, "USD")

fun formatSignedPercent(value: Double): String {
    val prefix = when {
        value > 0.004 -> "+"
        value < -0.004 -> "-"
        else -> ""
    }
    return String.format(Locale.US, "%s%.2f%%", prefix, abs(value))
}

fun formatShares(shares: Double): String = shareFormatter.format(shares)

fun formatVolume(volume: Long?): String {
    if (volume == null || volume <= 0L) return "-"
    return when {
        volume >= 1_000_000_000L -> String.format(Locale.US, "%.2fB", volume / 1_000_000_000.0)
        volume >= 1_000_000L -> String.format(Locale.US, "%.2fM", volume / 1_000_000.0)
        volume >= 1_000L -> String.format(Locale.US, "%.1fK", volume / 1_000.0)
        else -> volume.toString()
    }
}

fun formatClockTime(millis: Long): String {
    if (millis <= 0L) return "--:--:--"
    val formatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    return formatter.format(Date(millis))
}

@Composable
fun directionColor(value: Double): Color {
    val palette = LocalMarketPalette.current
    return when {
        value > 0.0001 -> palette.rise
        value < -0.0001 -> palette.fall
        else -> palette.neutral
    }
}

@Composable
fun sessionAccentColor(session: MarketSession): Color {
    val palette = LocalMarketPalette.current
    return when (session) {
        MarketSession.PRE_MARKET -> palette.preMarket
        MarketSession.REGULAR -> palette.regularMarket
        MarketSession.AFTER_HOURS -> palette.afterHours
        MarketSession.CLOSED -> palette.neutral
    }
}

@Composable
fun LivePulseDot(
    color: Color,
    isPulsing: Boolean = true,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "live_pulse")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    Box(
        modifier = modifier.size(10.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isPulsing) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .alpha(alpha * 0.55f)
                    .clip(CircleShape)
                    .background(color)
            )
        }
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
    }
}

@Composable
fun SessionStatusPill(
    session: MarketSession,
    compact: Boolean = false,
    showPulse: Boolean = false,
    modifier: Modifier = Modifier
) {
    val accent = sessionAccentColor(session)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(
                horizontal = if (compact) 7.dp else 10.dp,
                vertical = if (compact) 3.dp else 5.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (showPulse && session != MarketSession.CLOSED) {
            LivePulseDot(color = accent)
        }
        Text(
            text = if (compact) session.shortLabelKo else session.labelKo,
            color = accent,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = if (compact) 10.sp else 11.sp
            )
        )
    }
}

@Composable
fun RegionBadge(
    region: MarketRegion,
    modifier: Modifier = Modifier
) {
    val tint = if (region == MarketRegion.KR) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.primary
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = region.labelKo,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = tint
        )
    }
}
