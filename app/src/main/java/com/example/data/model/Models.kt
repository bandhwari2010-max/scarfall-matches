package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class MatchFormat(val wireValue: String, val label: String, val maxTeammates: Int) {
    SOLO("solo", "Solo", 0),
    DUO("duo", "Duo", 1),
    SQUAD("squad", "Squad", 3);

    companion object {
        fun fromWire(raw: String): MatchFormat =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: SOLO
    }
}

enum class TournamentStatus(val wireValue: String, val label: String) {
    OPEN("open", "OPEN"),
    LIVE("live", "LIVE"),
    COMPLETED("completed", "COMPLETED"),
    CANCELLED("cancelled", "CANCELLED");

    companion object {
        fun fromWire(raw: String): TournamentStatus =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: OPEN
    }
}

enum class PaymentGateway(val wireValue: String, val displayName: String, val subtitle: String) {
    RAZORPAY("razorpay", "Razorpay", "UPI, RuPay, Cards & NetBanking"),
    STRIPE("stripe", "Stripe", "Global Cards, Apple/Google Pay"),
    ARENA("arena", "Arena Vault", "Internal tournament escrow");

    companion object {
        fun fromWire(raw: String): PaymentGateway =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: RAZORPAY
    }
}

enum class PaymentMethod(val label: String, val gateway: PaymentGateway) {
    RAZORPAY_UPI("UPI (GPay / PhonePe / Paytm)", PaymentGateway.RAZORPAY),
    RAZORPAY_CARD("Debit / Credit Card", PaymentGateway.RAZORPAY),
    RAZORPAY_NETBANKING("NetBanking", PaymentGateway.RAZORPAY),
    RAZORPAY_WALLET("Mobile Wallets", PaymentGateway.RAZORPAY),
    STRIPE_CARD("Credit / Debit Card", PaymentGateway.STRIPE),
    STRIPE_GPAY("Google Pay", PaymentGateway.STRIPE),
    STRIPE_BANK("Bank Transfer", PaymentGateway.STRIPE);

    companion object {
        fun forGateway(gateway: PaymentGateway): List<PaymentMethod> =
            entries.filter { it.gateway == gateway }
    }
}

object ScarFallMaps {
    val officialMaps = listOf(
        "Andaman",
        "Mumbai",
        "Goa",
        "Snow Park",
        "Kirok",
        "Iceland",
        "Snow Dust"
    )
}

enum class TransactionType(val wireValue: String, val label: String, val isCredit: Boolean) {
    DEPOSIT("deposit", "Wallet Top-Up", true),
    ENTRY_FEE("entry_fee", "Room Entry", false),
    PRIZE_PAYOUT("prize_payout", "Prize Payout", true),
    REFUND("refund", "Match Refund", true),
    WITHDRAWAL("withdrawal", "Withdrawal", false);

    companion object {
        fun fromWire(raw: String): TransactionType =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: DEPOSIT
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val scarfallIgn: String = "",
    val scarfallUid: String = "",
    val region: String = "India",
    val coinBalance: Long = 0L,
    val lockedCoins: Long = 0L,
    val totalWinnings: Long = 0L,
    val totalKills: Long = 0L,
    val totalWins: Long = 0L,
    val matchesPlayed: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val hasLinkedScarfallId: Boolean
        get() = scarfallIgn.trim().length >= 2 && scarfallUid.trim().length >= 2
}

@Keep
@IgnoreExtraProperties
data class WalletTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = TransactionType.DEPOSIT.wireValue,
    val amount: Long = 0L,
    val title: String = "",
    val gateway: String = PaymentGateway.RAZORPAY.wireValue,
    val referenceId: String = "",
    val status: String = "completed",
    val tournamentId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Tournament(
    @DocumentId val id: String = "",
    val title: String = "",
    val hostUid: String = "",
    val hostIgn: String = "",
    val format: String = MatchFormat.SQUAD.wireValue,
    val mapName: String = "Andaman",
    val entryFee: Long = 0L,
    val prizePool: Long = 0L,
    val perKillBonus: Long = 0L,
    val maxSlots: Long = 24L,
    val filledSlots: Long = 0L,
    val participantUids: List<String> = emptyList(),
    val rulesSummary: String = "",
    val startTimeMillis: Long = 0L,
    val status: String = TournamentStatus.OPEN.wireValue,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TournamentEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val hostUid: String = "",
    val tournamentId: String = "",
    val scarfallIgn: String = "",
    val scarfallUid: String = "",
    val teammates: List<String> = emptyList(),
    val kills: Long = 0L,
    val placement: Long = 0L,
    val prizeAwarded: Long = 0L,
    val prizeClaimed: Boolean = false,
    val refundClaimed: Boolean = false,
    @ServerTimestamp val joinedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomAccessCredentials(
    @DocumentId val id: String = "",
    val tournamentId: String = "",
    val hostUid: String = "",
    val roomCode: String = "",
    val roomPassword: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val scarfallIgn: String = "",
    val scarfallUid: String = "",
    val region: String = "India",
    val points: Long = 0L,
    val kills: Long = 0L,
    val wins: Long = 0L,
    val matchesPlayed: Long = 0L,
    val totalEarnings: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class SyncSource(val wireValue: String, val label: String) {
    OCR_SCREENSHOT("ocr_screenshot", "Screenshot OCR"),
    BOT_WEBHOOK("bot_webhook", "Bot Sync API"),
    MANUAL_JSON("manual_json", "Bot JSON Paste");

    companion object {
        fun fromWire(raw: String): SyncSource =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: OCR_SCREENSHOT
    }
}

@Keep
@IgnoreExtraProperties
data class ModeratorRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "",
    val addedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BotSyncLog(
    @DocumentId val id: String = "",
    val moderatorUid: String = "",
    val tournamentId: String = "",
    val source: String = SyncSource.OCR_SCREENSHOT.wireValue,
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class ParsedScoreRow(
    val ign: String,
    val kills: Long,
    val placement: Long,
    val prizeAwarded: Long? = null
)

data class ParsedRoomTelemetry(
    val roomCode: String? = null,
    val roomPassword: String? = null,
    val filledSlots: Long? = null,
    val maxSlots: Long? = null,
    val status: TournamentStatus? = null,
    val scoreRows: List<ParsedScoreRow> = emptyList(),
    val rawText: String = "",
    val source: SyncSource = SyncSource.OCR_SCREENSHOT
)

