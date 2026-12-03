package com.example.data.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

val DEFAULT_WATCHLIST = listOf("NVDA", "AAPL", "TSLA", "005930.KS", "000660.KS", "MSFT", "AMZN", "035420.KS")

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val shareCode: String = "",
    val portfolioPublic: Boolean = true,
    val watchlist: List<String> = DEFAULT_WATCHLIST,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PortfolioHolding(
    @DocumentId val id: String = "",
    val symbol: String = "",
    val companyName: String = "",
    val shares: Double = 0.0,
    val avgCost: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendLink(
    @DocumentId val id: String = "",
    val shareCode: String = "",
    val friendOwnerId: String = "",
    val nickname: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SharedPortfolio(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val shareCode: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val portfolioPublic: Boolean = true,
    val holdingSymbols: List<String> = emptyList(),
    val holdingNames: List<String> = emptyList(),
    val holdingShares: List<Double> = emptyList(),
    val holdingAvgCosts: List<Double> = emptyList(),
    val lastTotalValue: Double = 0.0,
    val lastTotalCost: Double = 0.0,
    val lastReturnPercent: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toHoldingsList(): List<PortfolioHolding> {
        val count = minOf(
            holdingSymbols.size,
            holdingNames.size,
            holdingShares.size,
            holdingAvgCosts.size
        )
        return (0 until count).map { i ->
            PortfolioHolding(
                id = holdingSymbols[i],
                symbol = holdingSymbols[i],
                companyName = holdingNames[i],
                shares = holdingShares[i],
                avgCost = holdingAvgCosts[i]
            )
        }
    }
}

enum class AnnouncementCategory(val code: String, val labelKo: String) {
    NOTICE("NOTICE", "공지"),
    MARKET("MARKET", "시황"),
    UPDATE("UPDATE", "업데이트"),
    EVENT("EVENT", "이벤트");

    companion object {
        fun fromCode(code: String): AnnouncementCategory =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: NOTICE
    }
}

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val content: String = "",
    val category: String = AnnouncementCategory.NOTICE.code,
    val pinned: Boolean = false,
    val published: Boolean = true,
    val authorId: String = "",
    val authorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
