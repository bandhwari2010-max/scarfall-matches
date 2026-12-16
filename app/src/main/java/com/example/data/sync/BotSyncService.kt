package com.example.data.sync

import com.example.BuildConfig
import com.example.data.model.ParsedRoomTelemetry
import com.example.data.model.ParsedScoreRow
import com.example.data.model.SyncSource
import com.example.data.model.TournamentStatus
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class BotSyncEntryPayload(
    val ign: String,
    val kills: Long = 0L,
    val placement: Long = 0L,
    val prizeAwarded: Long? = null
)

@JsonClass(generateAdapter = true)
data class BotSyncRoomPayload(
    val tournamentId: String? = null,
    val roomCode: String? = null,
    val roomPassword: String? = null,
    val filledSlots: Long? = null,
    val maxSlots: Long? = null,
    val status: String? = null,
    val entries: List<BotSyncEntryPayload> = emptyList()
)

@JsonClass(generateAdapter = true)
data class BotSyncFeedResponse(
    val rooms: List<BotSyncRoomPayload> = emptyList()
)

interface BotSyncApi {
    @GET("rooms/{tournamentId}")
    suspend fun getRoomTelemetry(
        @Path("tournamentId") tournamentId: String,
        @Header("X-Bot-Secret") botSecret: String
    ): BotSyncRoomPayload

    @GET("rooms/live")
    suspend fun getLiveRooms(
        @Header("X-Bot-Secret") botSecret: String
    ): BotSyncFeedResponse
}

data class BotSyncConfigStatus(
    val apiUrlDisplay: String,
    val secretConfigured: Boolean,
    val liveBotConnected: Boolean
)

class BotSyncClient {
    private val botApiUrl: String = BuildConfig.BOT_SYNC_API_URL.trim()
    private val botSecret: String = BuildConfig.BOT_SYNC_SECRET.trim()

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    val isLiveBotConfigured: Boolean
        get() = botApiUrl.startsWith("https://") &&
            !botApiUrl.contains("api.example.com") &&
            botSecret.isNotBlank() &&
            !botSecret.contains("PLACEHOLDER")

    fun getConfigStatus(): BotSyncConfigStatus {
        val safeUrl = if (botApiUrl.isBlank() || botApiUrl.contains("api.example.com")) {
            "Not configured (Standby)"
        } else {
            botApiUrl
        }
        return BotSyncConfigStatus(
            apiUrlDisplay = safeUrl,
            secretConfigured = botSecret.isNotBlank() && !botSecret.contains("PLACEHOLDER"),
            liveBotConnected = isLiveBotConfigured
        )
    }

    private fun buildApi(): BotSyncApi {
        val baseUrl = if (botApiUrl.endsWith("/")) botApiUrl else "$botApiUrl/"
        // Never log headers so X-Bot-Secret is never leaked to Logcat
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.NONE
        }
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(BotSyncApi::class.java)
    }

    suspend fun fetchRoomTelemetry(tournamentId: String): Result<ParsedRoomTelemetry> {
        return try {
            if (!isLiveBotConfigured) {
                Result.failure(
                    IllegalStateException(
                        "Bot Sync API not configured. Set BOT_SYNC_API_URL and BOT_SYNC_SECRET in AI Studio Secrets, or paste JSON / scan screenshot below."
                    )
                )
            } else {
                val payload = buildApi().getRoomTelemetry(tournamentId, botSecret)
                Result.success(payloadToTelemetry(payload, SyncSource.BOT_WEBHOOK))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchLiveRooms(): Result<List<BotSyncRoomPayload>> {
        return try {
            if (!isLiveBotConfigured) {
                Result.failure(
                    IllegalStateException(
                        "Bot Sync API is in standby. Configure BOT_SYNC_API_URL & BOT_SYNC_SECRET in AI Studio Secrets."
                    )
                )
            } else {
                val feed = buildApi().getLiveRooms(botSecret)
                Result.success(feed.rooms)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun parseManualJson(rawJson: String): Result<ParsedRoomTelemetry> {
        return try {
            val trimmed = rawJson.trim()
            require(trimmed.isNotEmpty()) { "Paste a valid JSON telemetry payload first." }
            val singleAdapter = moshi.adapter(BotSyncRoomPayload::class.java)
            val parsedSingle = runCatching { singleAdapter.fromJson(trimmed) }.getOrNull()
            if (parsedSingle != null && (
                    parsedSingle.roomCode != null ||
                        parsedSingle.roomPassword != null ||
                        parsedSingle.filledSlots != null ||
                        parsedSingle.status != null ||
                        parsedSingle.entries.isNotEmpty()
                    )
            ) {
                return Result.success(payloadToTelemetry(parsedSingle, SyncSource.MANUAL_JSON))
            }

            val feedAdapter = moshi.adapter(BotSyncFeedResponse::class.java)
            val parsedFeed = feedAdapter.fromJson(trimmed)
            val firstRoom = parsedFeed?.rooms?.firstOrNull()
                ?: return Result.failure(IllegalArgumentException("JSON must match the ScarDrop Bot Webhook schema."))
            Result.success(payloadToTelemetry(firstRoom, SyncSource.MANUAL_JSON))
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Invalid JSON format: ${e.localizedMessage ?: "parse error"}"))
        }
    }

    private fun payloadToTelemetry(payload: BotSyncRoomPayload, source: SyncSource): ParsedRoomTelemetry {
        val status = payload.status?.trim()?.takeIf { it.isNotEmpty() }?.let {
            TournamentStatus.fromWire(it)
        }
        return ParsedRoomTelemetry(
            roomCode = payload.roomCode?.trim()?.takeIf { it.isNotEmpty() },
            roomPassword = payload.roomPassword?.trim()?.takeIf { it.isNotEmpty() },
            filledSlots = payload.filledSlots?.coerceIn(0L, 100L),
            maxSlots = payload.maxSlots?.coerceIn(2L, 100L),
            status = status,
            scoreRows = payload.entries.map {
                ParsedScoreRow(
                    ign = it.ign.trim(),
                    kills = it.kills.coerceIn(0L, 99L),
                    placement = it.placement.coerceIn(0L, 100L),
                    prizeAwarded = it.prizeAwarded?.coerceIn(0L, 500_000L)
                )
            }.filter { it.ign.isNotBlank() },
            rawText = "",
            source = source
        )
    }

    companion object {
        val SAMPLE_BOT_PAYLOAD_JSON = """
            {
              "roomCode": "SF-84920",
              "roomPassword": "DROP99",
              "filledSlots": 22,
              "status": "live",
              "entries": [
                { "ign": "ViperActual", "kills": 7, "placement": 1, "prizeAwarded": 500 }
              ]
            }
        """.trimIndent()
    }
}
