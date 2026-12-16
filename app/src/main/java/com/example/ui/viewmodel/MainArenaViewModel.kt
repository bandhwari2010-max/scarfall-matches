package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.BotSyncLog
import com.example.data.model.LeaderboardEntry
import com.example.data.model.MatchFormat
import com.example.data.model.ModeratorRecord
import com.example.data.model.ParsedRoomTelemetry
import com.example.data.model.ParsedScoreRow
import com.example.data.model.PaymentGateway
import com.example.data.model.RoomAccessCredentials
import com.example.data.model.SyncSource
import com.example.data.model.Tournament
import com.example.data.model.TournamentEntry
import com.example.data.model.TournamentStatus
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
import com.example.data.payment.GatewayConfigStatus
import com.example.data.payment.PaymentGatewayClient
import com.example.data.repository.ArenaRepository
import com.example.data.sync.BotSyncClient
import com.example.data.sync.BotSyncConfigStatus
import com.example.data.sync.ScreenshotOcrScanner
import com.example.data.sync.SpectatorChecklistStore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MainArenaViewModel(
    private val repository: ArenaRepository,
    private val paymentClient: PaymentGatewayClient,
    private val botSyncClient: BotSyncClient = BotSyncClient(),
    private val checklistStore: SpectatorChecklistStore? = null,
    val currentUserId: String,
    private val initialDisplayName: String
) : ViewModel() {

    val gatewayConfigStatus: GatewayConfigStatus = paymentClient.getConfigStatus()
    val botSyncConfigStatus: BotSyncConfigStatus = botSyncClient.getConfigStatus()
    val isBootstrappedAdmin: Boolean = repository.isBootstrappedAdmin()

    val isModeratorState: StateFlow<Boolean> =
        repository.observeIsModerator(currentUserId)
            .catch { emit(false) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), isBootstrappedAdmin)

    val moderatorsState: StateFlow<List<ModeratorRecord>> =
        if (isBootstrappedAdmin) {
            repository.observeModerators()
                .catch { emit(emptyList()) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
        } else {
            MutableStateFlow<List<ModeratorRecord>>(emptyList()).asStateFlow()
        }

    val botSyncLogsState: StateFlow<List<BotSyncLog>> =
        isModeratorState.flatMapLatest { isMod ->
            if (!isMod) flowOf(emptyList())
            else repository.observeBotSyncLogs().catch { emit(emptyList()) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val spectatorChecklistState: StateFlow<Set<String>> =
        (checklistStore?.completedStepIds ?: flowOf(emptySet()))
            .catch { emit(emptySet()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .asUiState("Failed to load operator profile")

    val tournamentsState: StateFlow<UiState<List<Tournament>>> =
        repository.observeTournaments()
            .asUiState("Failed to load custom rooms")

    val transactionsState: StateFlow<UiState<List<WalletTransaction>>> =
        repository.observeTransactions(currentUserId)
            .asUiState("Failed to load wallet ledger")

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> =
        repository.observeLeaderboard()
            .asUiState("Failed to load leaderboard")

    private val _selectedTournamentId = MutableStateFlow<String?>(null)
    val selectedTournamentId: StateFlow<String?> = _selectedTournamentId.asStateFlow()

    val selectedTournamentState: StateFlow<UiState<Tournament?>> =
        _selectedTournamentId.flatMapLatest { tid ->
            if (tid.isNullOrBlank()) flowOf(UiState.Success(null))
            else repository.observeTournament(tid).map<Tournament?, UiState<Tournament?>> { UiState.Success(it) }
                .catch { emit(UiState.Error(unwrapFirestoreError(it, "Failed to load room details"))) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val selectedEntriesState: StateFlow<UiState<List<TournamentEntry>>> =
        _selectedTournamentId.flatMapLatest { tid ->
            if (tid.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else repository.observeEntries(tid).map<List<TournamentEntry>, UiState<List<TournamentEntry>>> {
                UiState.Success(it)
            }.catch { emit(UiState.Error(unwrapFirestoreError(it, "Failed to load room roster"))) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _roomCredentials = MutableStateFlow<RoomAccessCredentials?>(null)
    val roomCredentials: StateFlow<RoomAccessCredentials?> = _roomCredentials.asStateFlow()

    private val _credentialsLoading = MutableStateFlow(false)
    val credentialsLoading: StateFlow<Boolean> = _credentialsLoading.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _isScanningOrSyncing = MutableStateFlow(false)
    val isScanningOrSyncing: StateFlow<Boolean> = _isScanningOrSyncing.asStateFlow()

    private val _parsedTelemetry = MutableStateFlow<ParsedRoomTelemetry?>(null)
    val parsedTelemetry: StateFlow<ParsedRoomTelemetry?> = _parsedTelemetry.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(initialDisplayName)
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun selectTournament(tournamentId: String?) {
        _selectedTournamentId.value = tournamentId
        _roomCredentials.value = null
        if (!tournamentId.isNullOrBlank()) {
            loadRoomCredentials(tournamentId)
        }
    }

    fun loadRoomCredentials(tournamentId: String) {
        viewModelScope.launch {
            _credentialsLoading.value = true
            val res = repository.fetchRoomCredentials(tournamentId)
            _credentialsLoading.value = false
            res.onSuccess { creds ->
                _roomCredentials.value = creds
            }.onFailure {
                // Non-participants get PERMISSION_DENIED by design; keep credentials null
                _roomCredentials.value = null
            }
        }
    }

    fun updateScarfallProfile(
        displayName: String,
        scarfallIgn: String,
        scarfallUid: String,
        region: String,
        currentProfile: UserProfile?
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.updateScarfallProfile(
                userId = currentUserId,
                displayName = displayName,
                scarfallIgn = scarfallIgn,
                scarfallUid = scarfallUid,
                region = region,
                currentProfile = currentProfile
            )
            _isSubmitting.value = false
            _actionMessage.value = result.fold(
                onSuccess = { "Operator profile & ScarFall ID synced." },
                onFailure = { it.localizedMessage ?: "Failed to update ScarFall ID." }
            )
        }
    }

    fun createRoom(
        title: String,
        hostIgn: String,
        format: MatchFormat,
        mapName: String,
        entryFee: Long,
        prizePool: Long,
        perKillBonus: Long,
        maxSlots: Long,
        rulesSummary: String,
        startTimeMillis: Long,
        roomCode: String,
        roomPassword: String,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.createCustomRoom(
                title = title,
                hostIgn = hostIgn,
                format = format,
                mapName = mapName,
                entryFee = entryFee,
                prizePool = prizePool,
                perKillBonus = perKillBonus,
                maxSlots = maxSlots,
                rulesSummary = rulesSummary,
                startTimeMillis = startTimeMillis,
                roomCode = roomCode,
                roomPassword = roomPassword
            )
            _isSubmitting.value = false
            result.onSuccess { tid ->
                _actionMessage.value = "Custom room deployed to Arena!"
                onCreated(tid)
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to create custom room."
            }
        }
    }

    fun joinRoom(tournament: Tournament, profile: UserProfile, teammates: List<String>) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.joinTournament(tournament, profile, teammates)
            _isSubmitting.value = false
            result.onSuccess {
                _actionMessage.value = "Slot confirmed! Room ID & Password unlocked."
                loadRoomCredentials(tournament.id)
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Unable to join room."
            }
        }
    }

    fun updateRoomCredentials(tournamentId: String, roomCode: String, roomPassword: String) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.updateRoomCredentials(tournamentId, roomCode, roomPassword)
            _isSubmitting.value = false
            result.onSuccess {
                _actionMessage.value = "Room credentials updated."
                loadRoomCredentials(tournamentId)
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to update credentials."
            }
        }
    }

    fun updateTournamentStatus(tournamentId: String, status: TournamentStatus) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.updateTournamentStatus(tournamentId, status)
            _isSubmitting.value = false
            _actionMessage.value = result.fold(
                onSuccess = { "Match status updated to ${status.label}." },
                onFailure = { it.localizedMessage ?: "Failed to update match status." }
            )
        }
    }

    fun recordEntryResult(
        tournamentId: String,
        entryUserId: String,
        kills: Long,
        placement: Long,
        prizeAwarded: Long
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.recordMatchResult(
                tournamentId = tournamentId,
                entryUserId = entryUserId,
                kills = kills,
                placement = placement,
                prizeAwarded = prizeAwarded
            )
            _isSubmitting.value = false
            _actionMessage.value = result.fold(
                onSuccess = { "Match result & prize recorded." },
                onFailure = { it.localizedMessage ?: "Failed to save match result." }
            )
        }
    }

    fun claimPrize(tournament: Tournament, entry: TournamentEntry, profile: UserProfile) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.claimPrize(tournament, entry, profile)
            _isSubmitting.value = false
            _actionMessage.value = result.fold(
                onSuccess = { "+${entry.prizeAwarded} SC credited to your Vault!" },
                onFailure = { it.localizedMessage ?: "Failed to claim prize." }
            )
        }
    }

    fun claimRefund(tournament: Tournament, entry: TournamentEntry, profile: UserProfile) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.claimCancellationRefund(tournament, entry, profile)
            _isSubmitting.value = false
            _actionMessage.value = result.fold(
                onSuccess = { "+${tournament.entryFee} SC refunded to your Vault." },
                onFailure = { it.localizedMessage ?: "Failed to claim refund." }
            )
        }
    }

    fun topUpWallet(
        currentBalance: Long,
        amountCoins: Long,
        gateway: PaymentGateway,
        paymentMethodLabel: String
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val checkoutResult = paymentClient.processTopUp(
                userId = currentUserId,
                amountCoins = amountCoins,
                gateway = gateway
            )
            checkoutResult.onSuccess { session ->
                val ledgerResult = repository.recordGatewayDeposit(
                    userId = currentUserId,
                    currentBalance = currentBalance,
                    amountCoins = amountCoins,
                    gateway = gateway,
                    paymentMethodLabel = paymentMethodLabel,
                    referenceId = session.referenceId,
                    statusLabel = session.statusLabel
                )
                _isSubmitting.value = false
                _actionMessage.value = ledgerResult.fold(
                    onSuccess = {
                        val modeTag = if (session.isSandbox) " (Sandbox)" else ""
                        "+$amountCoins SC added via ${gateway.displayName}$modeTag."
                    },
                    onFailure = { it.localizedMessage ?: "Failed to credit wallet." }
                )
            }.onFailure { err ->
                _isSubmitting.value = false
                _actionMessage.value = err.localizedMessage ?: "Gateway checkout failed."
            }
        }
    }

    fun withdrawCoins(
        currentBalance: Long,
        amountCoins: Long,
        destinationHandle: String,
        gateway: PaymentGateway
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.requestWithdrawal(
                userId = currentUserId,
                currentBalance = currentBalance,
                amountCoins = amountCoins,
                destinationHandle = destinationHandle,
                gateway = gateway
            )
            _isSubmitting.value = false
            _actionMessage.value = result.fold(
                onSuccess = { "Withdrawal of $amountCoins SC submitted." },
                onFailure = { it.localizedMessage ?: "Withdrawal request failed." }
            )
        }
    }

    fun clearParsedTelemetry() {
        _parsedTelemetry.value = null
    }

    fun scanScreenshot(context: Context, imageUri: Uri) {
        viewModelScope.launch {
            _isScanningOrSyncing.value = true
            val result = ScreenshotOcrScanner.scanUri(context, imageUri)
            _isScanningOrSyncing.value = false
            result.onSuccess { parsed ->
                _parsedTelemetry.value = parsed
                val foundItems = buildList {
                    if (!parsed.roomCode.isNullOrBlank()) add("Room ID")
                    if (!parsed.roomPassword.isNullOrBlank()) add("Password")
                    if (parsed.filledSlots != null) add("Slots")
                    if (parsed.scoreRows.isNotEmpty()) add("${parsed.scoreRows.size} score(s)")
                }
                _actionMessage.value = if (foundItems.isEmpty()) {
                    "Screenshot scanned. Review raw OCR text and fill any missing fields."
                } else {
                    "Extracted ${foundItems.joinToString(", ")} from screenshot."
                }
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "OCR scan failed."
            }
        }
    }

    fun pullBotRoomSync(tournamentId: String) {
        viewModelScope.launch {
            _isScanningOrSyncing.value = true
            val result = botSyncClient.fetchRoomTelemetry(tournamentId)
            _isScanningOrSyncing.value = false
            result.onSuccess { parsed ->
                _parsedTelemetry.value = parsed
                _actionMessage.value = "Live telemetry fetched from Bot Sync API."
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to pull bot sync feed."
            }
        }
    }

    fun parseManualBotJson(rawJson: String) {
        val result = botSyncClient.parseManualJson(rawJson)
        result.onSuccess { parsed ->
            _parsedTelemetry.value = parsed
            _actionMessage.value = "Bot JSON payload parsed. Review and apply to room."
        }.onFailure { err ->
            _actionMessage.value = err.localizedMessage ?: "Invalid bot JSON payload."
        }
    }

    fun applyLiveRoomSync(
        tournament: Tournament,
        roomCode: String?,
        roomPassword: String?,
        filledSlots: Long?,
        status: TournamentStatus?,
        scoreRows: List<ParsedScoreRow>,
        currentEntries: List<TournamentEntry>,
        source: SyncSource,
        onApplied: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val isMod = isModeratorState.value
            val result = repository.applyLiveRoomSync(
                tournament = tournament,
                roomCode = roomCode,
                roomPassword = roomPassword,
                filledSlots = filledSlots,
                status = status,
                scoreRows = scoreRows,
                currentEntries = currentEntries,
                source = source,
                isModerator = isMod
            )
            _isSubmitting.value = false
            result.onSuccess { summary ->
                _actionMessage.value = summary
                loadRoomCredentials(tournament.id)
                _parsedTelemetry.value = null
                onApplied()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to apply live room sync."
            }
        }
    }

    fun addModerator(targetUid: String, label: String) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.addModerator(targetUid, label)
            _isSubmitting.value = false
            _actionMessage.value = result.fold(
                onSuccess = { "Verified Moderator added to roster." },
                onFailure = { it.localizedMessage ?: "Failed to add moderator." }
            )
        }
    }

    fun removeModerator(targetUid: String) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.removeModerator(targetUid)
            _isSubmitting.value = false
            _actionMessage.value = result.fold(
                onSuccess = { "Moderator removed from roster." },
                onFailure = { it.localizedMessage ?: "Failed to remove moderator." }
            )
        }
    }

    fun toggleSpectatorChecklistStep(stepId: String) {
        viewModelScope.launch {
            checklistStore?.toggleStep(stepId)
        }
    }

    fun resetSpectatorChecklist() {
        viewModelScope.launch {
            checklistStore?.resetAll()
            _actionMessage.value = "Spectator checklist reset for next match."
        }
    }

    private fun <T> Flow<T>.asUiState(fallbackError: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val message = unwrapFirestoreError(error, fallbackError)
                emit(UiState.Error(message))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private fun unwrapFirestoreError(error: Throwable, fallback: String): String {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        return (firestoreError ?: error).localizedMessage ?: fallback
    }
}
