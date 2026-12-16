package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.BotSyncLog
import com.example.data.model.LeaderboardEntry
import com.example.data.model.MatchFormat
import com.example.data.model.ModeratorRecord
import com.example.data.model.ParsedScoreRow
import com.example.data.model.PaymentGateway
import com.example.data.model.RoomAccessCredentials
import com.example.data.model.SyncSource
import com.example.data.model.Tournament
import com.example.data.model.TournamentEntry
import com.example.data.model.TournamentStatus
import com.example.data.model.TransactionType
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
import kotlinx.coroutines.flow.flowOf
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class ArenaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    suspend fun ensureUserProfile(defaultDisplayName: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docPath = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val safeName = defaultDisplayName.trim().ifBlank { "Operator" }.take(60)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "scarfallIgn" to "",
                    "scarfallUid" to "",
                    "region" to "India",
                    "coinBalance" to 0L,
                    "lockedCoins" to 0L,
                    "totalWinnings" to 0L,
                    "totalKills" to 0L,
                    "totalWins" to 0L,
                    "matchesPlayed" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user profile observation." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    suspend fun updateScarfallProfile(
        userId: String,
        displayName: String,
        scarfallIgn: String,
        scarfallUid: String,
        region: String,
        currentProfile: UserProfile?
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user profile update denied." }
            val cleanName = displayName.trim().ifBlank { "Operator" }.take(60)
            val cleanIgn = scarfallIgn.trim()
            val cleanSfUid = scarfallUid.trim()
            val cleanRegion = region.trim().ifBlank { "India" }.take(24)

            require(cleanIgn.length in 2..24) { "ScarFall IGN must be 2 to 24 characters." }
            require(cleanSfUid.length in 2..24) { "ScarFall UID must be 2 to 24 characters." }

            val batch = db.batch()
            val userRef = db.collection("users").document(uid)
            batch.update(
                userRef,
                mapOf(
                    "displayName" to cleanName,
                    "scarfallIgn" to cleanIgn,
                    "scarfallUid" to cleanSfUid,
                    "region" to cleanRegion,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // Sync public leaderboard identity
            val lbRef = db.collection("leaderboard").document(uid)
            val existingLb = lbRef.get().await()
            if (existingLb.exists()) {
                batch.update(
                    lbRef,
                    mapOf(
                        "scarfallIgn" to cleanIgn,
                        "scarfallUid" to cleanSfUid,
                        "region" to cleanRegion,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                val kills = currentProfile?.totalKills ?: 0L
                val wins = currentProfile?.totalWins ?: 0L
                val played = currentProfile?.matchesPlayed ?: 0L
                val earnings = currentProfile?.totalWinnings ?: 0L
                val points = (wins * 120L) + (kills * 15L) + (played * 10L)
                batch.set(
                    lbRef,
                    mapOf(
                        "userId" to uid,
                        "scarfallIgn" to cleanIgn,
                        "scarfallUid" to cleanSfUid,
                        "region" to cleanRegion,
                        "points" to points,
                        "kills" to kills,
                        "wins" to wins,
                        "matchesPlayed" to played,
                        "totalEarnings" to earnings,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeTournaments(): Flow<List<Tournament>> = flow {
        val uid = requireUserId()
        val path = "tournaments"
        emitAll(
            db.collection(path)
                .whereIn("status", listOf("open", "live", "completed", "cancelled"))
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Tournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.startTimeMillis }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeTournament(tournamentId: String): Flow<Tournament?> = flow {
        val uid = requireUserId()
        val path = "tournaments/$tournamentId"
        emitAll(
            db.collection("tournaments").document(tournamentId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(Tournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeEntries(tournamentId: String): Flow<List<TournamentEntry>> = flow {
        val uid = requireUserId()
        val path = "tournaments/$tournamentId/entries"
        emitAll(
            db.collection("tournaments").document(tournamentId).collection("entries")
                .whereEqualTo("tournamentId", tournamentId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(TournamentEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<TournamentEntry> { if (it.placement == 0L) Long.MAX_VALUE else it.placement }
                                .thenByDescending { it.kills }
                        )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun fetchRoomCredentials(tournamentId: String): Result<RoomAccessCredentials?> {
        val path = "tournaments/$tournamentId/roomAccess/credentials"
        return try {
            requireUserId()
            val snap = db.collection("tournaments")
                .document(tournamentId)
                .collection("roomAccess")
                .document("credentials")
                .get()
                .await()
            val creds = snap.toObject(RoomAccessCredentials::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(creds)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun createCustomRoom(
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
        roomPassword: String
    ): Result<String> {
        val path = "tournaments"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanHostIgn = hostIgn.trim()
            val cleanMap = mapName.trim()
            val cleanRules = rulesSummary.trim()
            val cleanCode = roomCode.trim()
            val cleanPass = roomPassword.trim()

            require(cleanTitle.length in 3..80) { "Room title must be 3 to 80 characters." }
            require(cleanHostIgn.length in 2..30) { "Link your ScarFall IGN before hosting." }
            require(cleanMap.length in 2..40) { "Map name must be 2 to 40 characters." }
            require(entryFee in 0L..50_000L) { "Entry fee must be 0 to 50,000 SC." }
            require(prizePool in 0L..500_000L) { "Prize pool must be 0 to 500,000 SC." }
            require(perKillBonus in 0L..10_000L) { "Per-kill bonus must be 0 to 10,000 SC." }
            require(maxSlots in 2L..100L) { "Max slots must be between 2 and 100." }
            require(cleanRules.length <= 400) { "Rules summary cannot exceed 400 characters." }
            require(cleanCode.length in 1..32) { "Room ID must be 1 to 32 characters." }
            require(cleanPass.length in 1..32) { "Room password must be 1 to 32 characters." }

            val tournamentRef = db.collection("tournaments").document()
            val tid = tournamentRef.id
            val credRef = tournamentRef.collection("roomAccess").document("credentials")

            val batch = db.batch()
            batch.set(
                tournamentRef,
                mapOf(
                    "title" to cleanTitle,
                    "hostUid" to uid,
                    "hostIgn" to cleanHostIgn,
                    "format" to format.wireValue,
                    "mapName" to cleanMap,
                    "entryFee" to entryFee,
                    "prizePool" to prizePool,
                    "perKillBonus" to perKillBonus,
                    "maxSlots" to maxSlots,
                    "filledSlots" to 0L,
                    "participantUids" to emptyList<String>(),
                    "rulesSummary" to cleanRules,
                    "startTimeMillis" to startTimeMillis,
                    "status" to TournamentStatus.OPEN.wireValue,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                credRef,
                mapOf(
                    "tournamentId" to tid,
                    "hostUid" to uid,
                    "roomCode" to cleanCode,
                    "roomPassword" to cleanPass,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(tid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinTournament(
        tournament: Tournament,
        profile: UserProfile,
        teammates: List<String>
    ): Result<Unit> {
        val path = "tournaments/${tournament.id}"
        return try {
            val uid = requireUserId()
            require(profile.hasLinkedScarfallId) { "Link your ScarFall IGN & UID in Operator profile first." }
            require(tournament.status == TournamentStatus.OPEN.wireValue) { "This custom room is no longer open for registration." }
            require(tournament.filledSlots < tournament.maxSlots) { "This custom room is already full." }
            require(!tournament.participantUids.contains(uid)) { "You are already registered in this room." }
            require(profile.coinBalance >= tournament.entryFee) {
                "Insufficient ScarCoins (${profile.coinBalance} SC). Top up in Vault to join."
            }

            val cleanTeammates = teammates.map { it.trim() }.filter { it.isNotEmpty() }.take(3)
            val tournamentRef = db.collection("tournaments").document(tournament.id)
            val entryRef = tournamentRef.collection("entries").document(uid)

            val batch = db.batch()
            batch.update(
                tournamentRef,
                mapOf(
                    "participantUids" to FieldValue.arrayUnion(uid),
                    "filledSlots" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                entryRef,
                mapOf(
                    "userId" to uid,
                    "hostUid" to tournament.hostUid,
                    "tournamentId" to tournament.id,
                    "scarfallIgn" to profile.scarfallIgn,
                    "scarfallUid" to profile.scarfallUid,
                    "teammates" to cleanTeammates,
                    "kills" to 0L,
                    "placement" to 0L,
                    "prizeAwarded" to 0L,
                    "prizeClaimed" to false,
                    "refundClaimed" to false,
                    "joinedAt" to FieldValue.serverTimestamp()
                )
            )

            if (tournament.entryFee > 0L) {
                val userRef = db.collection("users").document(uid)
                val txRef = userRef.collection("transactions").document()
                batch.update(
                    userRef,
                    mapOf(
                        "coinBalance" to (profile.coinBalance - tournament.entryFee),
                        "lockedCoins" to (profile.lockedCoins + tournament.entryFee),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "type" to TransactionType.ENTRY_FEE.wireValue,
                        "amount" to tournament.entryFee,
                        "title" to "Joined ${tournament.title}".take(100),
                        "gateway" to PaymentGateway.ARENA.wireValue,
                        "referenceId" to "ROOM_${tournament.id.take(8).uppercase()}",
                        "status" to "completed",
                        "tournamentId" to tournament.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRoomCredentials(
        tournamentId: String,
        roomCode: String,
        roomPassword: String
    ): Result<Unit> {
        val path = "tournaments/$tournamentId/roomAccess/credentials"
        return try {
            requireUserId()
            val cleanCode = roomCode.trim()
            val cleanPass = roomPassword.trim()
            require(cleanCode.length in 1..32) { "Room ID must be 1 to 32 characters." }
            require(cleanPass.length in 1..32) { "Room Password must be 1 to 32 characters." }
            db.collection("tournaments")
                .document(tournamentId)
                .collection("roomAccess")
                .document("credentials")
                .update(
                    mapOf(
                        "roomCode" to cleanCode,
                        "roomPassword" to cleanPass,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTournamentStatus(
        tournamentId: String,
        status: TournamentStatus
    ): Result<Unit> {
        val path = "tournaments/$tournamentId"
        return try {
            requireUserId()
            db.collection("tournaments").document(tournamentId)
                .update(
                    mapOf(
                        "status" to status.wireValue,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordMatchResult(
        tournamentId: String,
        entryUserId: String,
        kills: Long,
        placement: Long,
        prizeAwarded: Long
    ): Result<Unit> {
        val path = "tournaments/$tournamentId/entries/$entryUserId"
        return try {
            requireUserId()
            require(kills in 0L..99L) { "Kills must be 0 to 99." }
            require(placement in 0L..100L) { "Placement must be 0 to 100." }
            require(prizeAwarded in 0L..500_000L) { "Prize must be 0 to 500,000 SC." }
            db.collection("tournaments")
                .document(tournamentId)
                .collection("entries")
                .document(entryUserId)
                .update(
                    mapOf(
                        "kills" to kills,
                        "placement" to placement,
                        "prizeAwarded" to prizeAwarded
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun claimPrize(
        tournament: Tournament,
        entry: TournamentEntry,
        profile: UserProfile
    ): Result<Unit> {
        val path = "tournaments/${tournament.id}/entries/${entry.userId}"
        return try {
            val uid = requireUserId()
            check(uid == entry.userId) { "Cannot claim another player's prize." }
            require(entry.prizeAwarded > 0L && !entry.prizeClaimed) { "No unclaimed prize available." }

            val batch = db.batch()
            val entryRef = db.collection("tournaments").document(tournament.id)
                .collection("entries").document(uid)
            val userRef = db.collection("users").document(uid)
            val txRef = userRef.collection("transactions").document()
            val lbRef = db.collection("leaderboard").document(uid)

            val newBalance = profile.coinBalance + entry.prizeAwarded
            val newLocked = maxOf(0L, profile.lockedCoins - tournament.entryFee)
            val newWinnings = profile.totalWinnings + entry.prizeAwarded
            val newKills = profile.totalKills + entry.kills
            val winAdd = if (entry.placement == 1L) 1L else 0L
            val newWins = profile.totalWins + winAdd
            val newPlayed = profile.matchesPlayed + 1L
            val newPoints = (newWins * 120L) + (newKills * 15L) + (newPlayed * 10L)

            batch.update(entryRef, mapOf("prizeClaimed" to true))
            batch.update(
                userRef,
                mapOf(
                    "coinBalance" to newBalance,
                    "lockedCoins" to newLocked,
                    "totalWinnings" to newWinnings,
                    "totalKills" to newKills,
                    "totalWins" to newWins,
                    "matchesPlayed" to newPlayed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                txRef,
                mapOf(
                    "userId" to uid,
                    "type" to TransactionType.PRIZE_PAYOUT.wireValue,
                    "amount" to entry.prizeAwarded,
                    "title" to "Prize: ${tournament.title}".take(100),
                    "gateway" to PaymentGateway.ARENA.wireValue,
                    "referenceId" to "WIN_${tournament.id.take(8).uppercase()}",
                    "status" to "verified",
                    "tournamentId" to tournament.id,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                lbRef,
                mapOf(
                    "userId" to uid,
                    "scarfallIgn" to profile.scarfallIgn.ifBlank { entry.scarfallIgn },
                    "scarfallUid" to profile.scarfallUid.ifBlank { entry.scarfallUid },
                    "region" to profile.region,
                    "points" to newPoints,
                    "kills" to newKills,
                    "wins" to newWins,
                    "matchesPlayed" to newPlayed,
                    "totalEarnings" to newWinnings,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun claimCancellationRefund(
        tournament: Tournament,
        entry: TournamentEntry,
        profile: UserProfile
    ): Result<Unit> {
        val path = "tournaments/${tournament.id}/entries/${entry.userId}"
        return try {
            val uid = requireUserId()
            check(uid == entry.userId) { "Cannot claim another player's refund." }
            require(tournament.status == TournamentStatus.CANCELLED.wireValue) { "Tournament is not cancelled." }
            require(!entry.refundClaimed && tournament.entryFee > 0L) { "No refund available." }

            val batch = db.batch()
            val entryRef = db.collection("tournaments").document(tournament.id)
                .collection("entries").document(uid)
            val userRef = db.collection("users").document(uid)
            val txRef = userRef.collection("transactions").document()

            batch.update(entryRef, mapOf("refundClaimed" to true))
            batch.update(
                userRef,
                mapOf(
                    "coinBalance" to (profile.coinBalance + tournament.entryFee),
                    "lockedCoins" to maxOf(0L, profile.lockedCoins - tournament.entryFee),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                txRef,
                mapOf(
                    "userId" to uid,
                    "type" to TransactionType.REFUND.wireValue,
                    "amount" to tournament.entryFee,
                    "title" to "Refund: ${tournament.title}".take(100),
                    "gateway" to PaymentGateway.ARENA.wireValue,
                    "referenceId" to "REF_${tournament.id.take(8).uppercase()}",
                    "status" to "completed",
                    "tournamentId" to tournament.id,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeTransactions(userId: String): Flow<List<WalletTransaction>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user transaction observation." }
        val path = "users/$uid/transactions"
        emitAll(
            db.collection("users").document(uid).collection("transactions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(WalletTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun recordGatewayDeposit(
        userId: String,
        currentBalance: Long,
        amountCoins: Long,
        gateway: PaymentGateway,
        paymentMethodLabel: String,
        referenceId: String,
        statusLabel: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user deposit denied." }
            require(amountCoins in 10L..50_000L) { "Top-up must be between 10 and 50,000 SC." }

            val batch = db.batch()
            val userRef = db.collection("users").document(uid)
            val txRef = userRef.collection("transactions").document()
            val cleanMethod = paymentMethodLabel.substringBefore(" (").trim().ifBlank { gateway.displayName }

            batch.update(
                userRef,
                mapOf(
                    "coinBalance" to (currentBalance + amountCoins),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                txRef,
                mapOf(
                    "userId" to uid,
                    "type" to TransactionType.DEPOSIT.wireValue,
                    "amount" to amountCoins,
                    "title" to "${gateway.displayName} • $cleanMethod".take(100),
                    "gateway" to gateway.wireValue,
                    "referenceId" to referenceId.take(100),
                    "status" to statusLabel,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun requestWithdrawal(
        userId: String,
        currentBalance: Long,
        amountCoins: Long,
        destinationHandle: String,
        gateway: PaymentGateway
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user withdrawal denied." }
            val cleanDest = destinationHandle.trim()
            require(cleanDest.length >= 4) { "Enter a valid UPI ID or payout reference." }
            require(amountCoins in 100L..50_000L) { "Minimum withdrawal is 100 SC (max 50,000 SC)." }
            require(currentBalance >= amountCoins) { "Insufficient ScarCoins for withdrawal." }

            val batch = db.batch()
            val userRef = db.collection("users").document(uid)
            val txRef = userRef.collection("transactions").document()
            val refId = "WD_${UUID.randomUUID().toString().take(8).uppercase()}"

            batch.update(
                userRef,
                mapOf(
                    "coinBalance" to (currentBalance - amountCoins),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                txRef,
                mapOf(
                    "userId" to uid,
                    "type" to TransactionType.WITHDRAWAL.wireValue,
                    "amount" to amountCoins,
                    "title" to "Payout to ${cleanDest.take(28)}",
                    "gateway" to gateway.wireValue,
                    "referenceId" to refId,
                    "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeLeaderboard(): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        val path = "leaderboard"
        emitAll(
            db.collection(path)
                .whereGreaterThanOrEqualTo("points", 0L)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.points }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun isBootstrappedAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    fun observeIsModerator(userId: String): Flow<Boolean> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user moderator check." }
        if (isBootstrappedAdmin()) {
            emit(true)
            return@flow
        }
        val path = "moderators/$uid"
        emitAll(
            db.collection("moderators").document(uid)
                .snapshots()
                .map { it.exists() }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    emit(false)
                }
        )
    }

    fun observeModerators(): Flow<List<ModeratorRecord>> = flow {
        val uid = requireUserId()
        if (!isBootstrappedAdmin()) {
            emitAll(flowOf(emptyList()))
            return@flow
        }
        val path = "moderators"
        emitAll(
            db.collection(path)
                .whereGreaterThanOrEqualTo("userId", "")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ModeratorRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun addModerator(targetUid: String, label: String): Result<Unit> {
        val cleanUid = targetUid.trim()
        val path = "moderators/$cleanUid"
        return try {
            val adminUid = requireUserId()
            check(isBootstrappedAdmin()) { "Only the bootstrapped admin can manage moderators." }
            require(cleanUid.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) {
                "Enter a valid Firebase User UID."
            }
            val cleanLabel = label.trim().ifBlank { "Verified Moderator" }.take(60)
            db.collection("moderators").document(cleanUid)
                .set(
                    mapOf(
                        "userId" to cleanUid,
                        "label" to cleanLabel,
                        "addedByUid" to adminUid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeModerator(targetUid: String): Result<Unit> {
        val cleanUid = targetUid.trim()
        val path = "moderators/$cleanUid"
        return try {
            requireUserId()
            check(isBootstrappedAdmin()) { "Only the bootstrapped admin can remove moderators." }
            db.collection("moderators").document(cleanUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeBotSyncLogs(): Flow<List<BotSyncLog>> = flow {
        val uid = requireUserId()
        val path = "botSyncLogs"
        emitAll(
            db.collection(path)
                .whereIn("source", listOf("ocr_screenshot", "bot_webhook", "manual_json"))
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(BotSyncLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun applyLiveRoomSync(
        tournament: Tournament,
        roomCode: String?,
        roomPassword: String?,
        filledSlots: Long?,
        status: TournamentStatus?,
        scoreRows: List<ParsedScoreRow>,
        currentEntries: List<TournamentEntry>,
        source: SyncSource,
        isModerator: Boolean
    ): Result<String> {
        val path = "tournaments/${tournament.id}"
        return try {
            val uid = requireUserId()
            val isHost = tournament.hostUid == uid
            require(isModerator || isHost) {
                "Only the room host or a verified Moderator can push live sync updates."
            }

            val batch = db.batch()
            val summaryParts = mutableListOf<String>()
            val tourRef = db.collection("tournaments").document(tournament.id)
            val isTerminal = tournament.status == TournamentStatus.COMPLETED.wireValue ||
                tournament.status == TournamentStatus.CANCELLED.wireValue

            val tourUpdates = mutableMapOf<String, Any>()
            if (!isTerminal) {
                if (status != null && status.wireValue != tournament.status) {
                    tourUpdates["status"] = status.wireValue
                    summaryParts.add("status=${status.label}")
                }
                if (isModerator && filledSlots != null) {
                    val clampedSlots = filledSlots.coerceIn(0L, tournament.maxSlots)
                    if (clampedSlots != tournament.filledSlots) {
                        tourUpdates["filledSlots"] = clampedSlots
                        summaryParts.add("slots=$clampedSlots/${tournament.maxSlots}")
                    }
                }
            }
            if (tourUpdates.isNotEmpty()) {
                tourUpdates["updatedAt"] = FieldValue.serverTimestamp()
                batch.update(tourRef, tourUpdates)
            }

            val cleanCode = roomCode?.trim().orEmpty()
            val cleanPass = roomPassword?.trim().orEmpty()
            if (cleanCode.isNotEmpty() && cleanPass.isNotEmpty()) {
                require(cleanCode.length <= 32 && cleanPass.length <= 32) {
                    "Room ID & Password must be 1 to 32 characters."
                }
                val credRef = tourRef.collection("roomAccess").document("credentials")
                batch.update(
                    credRef,
                    mapOf(
                        "roomCode" to cleanCode,
                        "roomPassword" to cleanPass,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                summaryParts.add("credentials")
            }

            var matchedScores = 0
            scoreRows.forEach { row ->
                val matchedEntry = currentEntries.firstOrNull { entry ->
                    entry.scarfallIgn.equals(row.ign, ignoreCase = true) ||
                        entry.scarfallUid.equals(row.ign, ignoreCase = true)
                }
                if (matchedEntry != null) {
                    val kills = row.kills.coerceIn(0L, 99L)
                    val placement = row.placement.coerceIn(0L, 100L)
                    val prize = (row.prizeAwarded ?: matchedEntry.prizeAwarded).coerceIn(0L, 500_000L)
                    val entryRef = tourRef.collection("entries").document(matchedEntry.userId)
                    batch.update(
                        entryRef,
                        mapOf(
                            "kills" to kills,
                            "placement" to placement,
                            "prizeAwarded" to prize
                        )
                    )
                    matchedScores++
                }
            }
            if (matchedScores > 0) {
                summaryParts.add("$matchedScores scoreboard row(s)")
            }

            require(summaryParts.isNotEmpty()) {
                "No changes to apply. Edit credentials, status, slots, or match registered IGNs first."
            }

            val summaryText = "Synced ${summaryParts.joinToString(", ")}".take(200)
            if (isModerator) {
                val logRef = db.collection("botSyncLogs").document()
                batch.set(
                    logRef,
                    mapOf(
                        "moderatorUid" to uid,
                        "tournamentId" to tournament.id,
                        "source" to source.wireValue,
                        "summary" to summaryText,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(summaryText)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "bandhwari2010@gmail.com"
    }

    private fun logStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
