package com.example.data

import com.example.chess.BoardOutcome
import com.example.chess.ChessEngine
import com.example.chess.PieceColor
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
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
import kotlin.random.Random

class ChessRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun currentDisplayName(): String {
        val raw = auth.currentUser?.displayName?.trim().orEmpty()
        val fallback = auth.currentUser?.email?.substringBefore("@")?.trim().orEmpty()
        return raw.ifBlank { fallback.ifBlank { "Club Player" } }.take(40)
    }

    private fun generateRoomCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { alphabet[Random.nextInt(alphabet.length)] }.joinToString("")
    }

    // --- Profile ---

    fun observeProfile(userId: String): Flow<PlayerProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObject(PlayerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId && firestoreError != null) {
                    handleFirestoreError(firestoreError, OperationType.GET, "users/$userId")
                }
                throw error
            }

    suspend fun ensureProfile(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to currentDisplayName(),
                    "photoUrl" to auth.currentUser?.photoUrl?.toString()?.take(500),
                    "wins" to 0L,
                    "losses" to 0L,
                    "draws" to 0L,
                    "rating" to 1200L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDisplayName(newName: String): Result<Unit> {
        val trimmed = newName.trim().take(40)
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Name cannot be empty."))
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to trimmed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordMatchOutcome(outcome: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                ensureProfile()
            }
            val currentRating = snap.getLong("rating") ?: 1200L
            val updates = when (outcome) {
                "WIN" -> mapOf(
                    "wins" to FieldValue.increment(1L),
                    "rating" to (currentRating + 16L).coerceIn(100L, 4000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                "LOSS" -> mapOf(
                    "losses" to FieldValue.increment(1L),
                    "rating" to (currentRating - 12L).coerceIn(100L, 4000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                else -> mapOf(
                    "draws" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Lobby & Games Queries (aligned 1:1 with firestore.rules) ---

    fun observePublicWaitingGames(): Flow<List<ChessGame>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("games")
                .whereEqualTo("visibility", GameVisibility.PUBLIC_WAITING.name)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChessGame::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid && firestoreError != null) {
                        handleFirestoreError(firestoreError, OperationType.LIST, "games")
                    }
                    throw error
                }
        )
    }

    fun observeMyGames(userId: String): Flow<List<ChessGame>> =
        db.collection("games")
            .whereArrayContains("participantIds", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ChessGame::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId && firestoreError != null) {
                    handleFirestoreError(firestoreError, OperationType.LIST, "games")
                }
                throw error
            }

    fun observeGame(roomCode: String): Flow<ChessGame?> {
        val code = roomCode.trim().uppercase()
        return db.collection("games").document(code)
            .snapshots()
            .map { snapshot ->
                snapshot.toObject(ChessGame::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null && firestoreError != null) {
                    handleFirestoreError(firestoreError, OperationType.GET, "games/$code")
                }
                throw error
            }
    }

    // --- Room Lifecycle Mutations ---

    suspend fun createGame(
        timeControlSeconds: Long,
        incrementSeconds: Long,
        sidePreference: SidePreference,
        isPublic: Boolean,
        creatorDisplayName: String? = null
    ): Result<String> {
        var docPath = "games"
        return try {
            val uid = requireUserId()
            val name = creatorDisplayName?.trim()?.take(40)?.ifBlank { currentDisplayName() } ?: currentDisplayName()
            val playsWhite = when (sidePreference) {
                SidePreference.WHITE -> true
                SidePreference.BLACK -> false
                SidePreference.RANDOM -> Random.nextBoolean()
            }

            // Try up to 4 times for an unused 6-char room code
            var code = generateRoomCode()
            for (attempt in 0 until 4) {
                val candidate = generateRoomCode()
                val existing = db.collection("games").document(candidate).get().await()
                if (!existing.exists()) {
                    code = candidate
                    break
                }
            }

            docPath = "games/$code"
            val initialMs = timeControlSeconds.coerceIn(0L, 3600L) * 1000L
            val incSecs = incrementSeconds.coerceIn(0L, 60L)
            val visibility = if (isPublic) GameVisibility.PUBLIC_WAITING.name else GameVisibility.PRIVATE_WAITING.name

            val payload = mapOf(
                "roomCode" to code,
                "creatorId" to uid,
                "whiteId" to if (playsWhite) uid else "",
                "blackId" to if (playsWhite) "" else uid,
                "whiteName" to if (playsWhite) name else "",
                "blackName" to if (playsWhite) "" else name,
                "participantIds" to listOf(uid),
                "visibility" to visibility,
                "status" to GameStatus.WAITING.name,
                "fen" to ChessEngine.START_FEN,
                "turn" to "W",
                "moveCount" to 0L,
                "movesSan" to emptyList<String>(),
                "lastMoveUci" to "",
                "inCheck" to false,
                "winnerId" to "",
                "drawOfferBy" to "",
                "timeControlSeconds" to timeControlSeconds.coerceIn(0L, 3600L),
                "incrementSeconds" to incSecs,
                "whiteTimeMs" to initialMs,
                "blackTimeMs" to initialMs,
                "lastMoveAtMs" to System.currentTimeMillis(),
                "rematchGameId" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("games").document(code).set(payload).await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinGameByCode(rawCode: String, joinerDisplayName: String? = null): Result<String> {
        val code = rawCode.trim().uppercase().replace(Regex("[^A-Z0-9]"), "")
        if (code.length != 6) {
            return Result.failure(IllegalArgumentException("Enter a 6-character room code."))
        }
        val docPath = "games/$code"
        return try {
            val uid = requireUserId()
            val name = joinerDisplayName?.trim()?.take(40)?.ifBlank { currentDisplayName() } ?: currentDisplayName()
            val docRef = db.collection("games").document(code)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("No room found for code $code."))
            }
            val game = snap.toObject(ChessGame::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Could not load room $code."))

            // Already a participant — simply rejoin the table!
            if (uid in game.participantIds) {
                return Result.success(code)
            }
            if (game.parsedStatus() != GameStatus.WAITING) {
                return Result.failure(IllegalStateException("That room is already in progress or finished."))
            }

            val joinAsWhite = game.whiteId.isBlank()
            val updates = mapOf(
                "whiteId" to if (joinAsWhite) uid else game.whiteId,
                "blackId" to if (joinAsWhite) game.blackId else uid,
                "whiteName" to if (joinAsWhite) name else game.whiteName,
                "blackName" to if (joinAsWhite) game.blackName else name,
                "participantIds" to listOf(game.creatorId, uid),
                "status" to GameStatus.ACTIVE.name,
                "visibility" to GameVisibility.PRIVATE_ACTIVE.name,
                "lastMoveAtMs" to System.currentTimeMillis(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun cancelWaitingGame(roomCode: String): Result<Unit> {
        val code = roomCode.trim().uppercase()
        val docPath = "games/$code"
        return try {
            requireUserId()
            db.collection("games").document(code).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Gameplay Mutations ---

    suspend fun submitMove(
        game: ChessGame,
        newFen: String,
        nextTurn: PieceColor,
        san: String,
        uci: String,
        inCheck: Boolean,
        outcome: BoardOutcome,
        winnerColor: PieceColor?,
        whiteTimeMs: Long,
        blackTimeMs: Long
    ): Result<Unit> {
        val docPath = "games/${game.roomCode}"
        return try {
            requireUserId()
            val nextStatus = when (outcome) {
                BoardOutcome.ONGOING -> GameStatus.ACTIVE
                BoardOutcome.CHECKMATE -> GameStatus.CHECKMATE
                BoardOutcome.STALEMATE -> GameStatus.STALEMATE
                BoardOutcome.DRAW_FIFTY -> GameStatus.DRAW_FIFTY
                BoardOutcome.DRAW_INSUFFICIENT -> GameStatus.DRAW_INSUFFICIENT
            }
            val nextVisibility = if (nextStatus.isTerminal) {
                GameVisibility.FINISHED.name
            } else {
                GameVisibility.PRIVATE_ACTIVE.name
            }
            val winnerId = when {
                nextStatus == GameStatus.CHECKMATE && winnerColor == PieceColor.WHITE -> game.whiteId
                nextStatus == GameStatus.CHECKMATE && winnerColor == PieceColor.BLACK -> game.blackId
                nextStatus.isTerminal -> "DRAW"
                else -> ""
            }
            val updates = mapOf(
                "fen" to newFen,
                "turn" to nextTurn.toToken(),
                "moveCount" to game.moveCount + 1L,
                "movesSan" to (game.movesSan + san),
                "lastMoveUci" to uci,
                "inCheck" to inCheck,
                "status" to nextStatus.name,
                "visibility" to nextVisibility,
                "winnerId" to winnerId,
                "drawOfferBy" to "",
                "whiteTimeMs" to whiteTimeMs.coerceIn(0L, 86_400_000L),
                "blackTimeMs" to blackTimeMs.coerceIn(0L, 86_400_000L),
                "lastMoveAtMs" to System.currentTimeMillis(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("games").document(game.roomCode).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun resignGame(game: ChessGame): Result<Unit> {
        val docPath = "games/${game.roomCode}"
        return try {
            val uid = requireUserId()
            val opponentId = if (uid == game.whiteId) game.blackId else game.whiteId
            db.collection("games").document(game.roomCode).update(
                mapOf(
                    "status" to GameStatus.RESIGNED.name,
                    "visibility" to GameVisibility.FINISHED.name,
                    "winnerId" to opponentId,
                    "drawOfferBy" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun claimTimeout(game: ChessGame, whiteTimeMs: Long, blackTimeMs: Long): Result<Unit> {
        val docPath = "games/${game.roomCode}"
        return try {
            val uid = requireUserId()
            db.collection("games").document(game.roomCode).update(
                mapOf(
                    "status" to GameStatus.TIMEOUT.name,
                    "visibility" to GameVisibility.FINISHED.name,
                    "winnerId" to uid,
                    "whiteTimeMs" to whiteTimeMs.coerceAtLeast(0L),
                    "blackTimeMs" to blackTimeMs.coerceAtLeast(0L),
                    "drawOfferBy" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun offerDraw(game: ChessGame): Result<Unit> {
        val docPath = "games/${game.roomCode}"
        return try {
            val uid = requireUserId()
            db.collection("games").document(game.roomCode).update(
                mapOf(
                    "drawOfferBy" to uid,
                    "status" to GameStatus.ACTIVE.name,
                    "visibility" to GameVisibility.PRIVATE_ACTIVE.name,
                    "winnerId" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun declineDraw(game: ChessGame): Result<Unit> {
        val docPath = "games/${game.roomCode}"
        return try {
            requireUserId()
            db.collection("games").document(game.roomCode).update(
                mapOf(
                    "drawOfferBy" to "",
                    "status" to GameStatus.ACTIVE.name,
                    "visibility" to GameVisibility.PRIVATE_ACTIVE.name,
                    "winnerId" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun acceptDraw(game: ChessGame): Result<Unit> {
        val docPath = "games/${game.roomCode}"
        return try {
            requireUserId()
            db.collection("games").document(game.roomCode).update(
                mapOf(
                    "drawOfferBy" to "",
                    "status" to GameStatus.DRAW_AGREED.name,
                    "visibility" to GameVisibility.FINISHED.name,
                    "winnerId" to "DRAW",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createAndLinkRematch(finishedGame: ChessGame, myDisplayName: String?): Result<String> {
        val nextSide = if (finishedGame.playerIsWhite(requireUserId())) {
            SidePreference.BLACK
        } else {
            SidePreference.WHITE
        }
        val created = createGame(
            timeControlSeconds = finishedGame.timeControlSeconds,
            incrementSeconds = finishedGame.incrementSeconds,
            sidePreference = nextSide,
            isPublic = false,
            creatorDisplayName = myDisplayName
        )
        val newCode = created.getOrNull() ?: return created
        return try {
            db.collection("games").document(finishedGame.roomCode).update(
                mapOf(
                    "rematchGameId" to newCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(newCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "games/${finishedGame.roomCode}")
            Result.success(newCode)
        }
    }
}
