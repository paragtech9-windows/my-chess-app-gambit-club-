package com.example.ui.game

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chess.BoardOutcome
import com.example.chess.ChessEngine
import com.example.chess.ChessMove
import com.example.chess.ChessPosition
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.chess.Square
import com.example.data.ChessGame
import com.example.data.ChessRepository
import com.example.data.GameStatus
import com.example.data.unwrapFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PendingPromotion(
    val from: Square,
    val to: Square,
    val color: PieceColor
)

data class GameUiState(
    val isLoading: Boolean = true,
    val isLocalMode: Boolean = false,
    val game: ChessGame? = null,
    val position: ChessPosition = ChessEngine.initialPosition(),
    val replayPositions: List<ChessPosition> = listOf(ChessEngine.initialPosition()),
    val viewingPly: Int = 0, // == movesSan.size when live
    val movesSan: List<String> = emptyList(),
    val lastMoveUci: String = "",
    val selectedSquare: Square? = null,
    val legalTargets: Set<Square> = emptySet(),
    val flipped: Boolean = false,
    val autoFlipLocal: Boolean = false,
    val pendingPromotion: PendingPromotion? = null,
    val whiteClockMs: Long = 300_000L,
    val blackClockMs: Long = 300_000L,
    val localOutcome: BoardOutcome = BoardOutcome.ONGOING,
    val localWinner: PieceColor? = null,
    val isSubmittingMove: Boolean = false,
    val errorMessage: String? = null,
    val feedbackMessage: String? = null
) {
    val isViewingLive: Boolean get() = viewingPly >= movesSan.size
    val displayedPosition: ChessPosition
        get() = replayPositions.getOrElse(viewingPly) { position }
    val checkSquare: Square?
        get() {
            val pos = displayedPosition
            return if (ChessEngine.isInCheck(pos, pos.turn)) pos.findKing(pos.turn) else null
        }
}

class GameViewModel(
    private val repository: ChessRepository,
    val currentUserId: String,
    val roomCode: String? // null = Local Pass & Play mode
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        GameUiState(
            isLoading = roomCode != null,
            isLocalMode = roomCode == null,
            whiteClockMs = 0L,
            blackClockMs = 0L
        )
    )
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var hasAutoFlippedForOnline = false
    private var recordedProfileResultForRoom: String? = null

    init {
        if (roomCode != null) {
            observeOnlineGame(roomCode)
            startClockTicker()
        }
    }

    private fun observeOnlineGame(code: String) {
        viewModelScope.launch {
            repository.observeGame(code)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing game $code", firestoreError ?: error)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.unwrapFirestoreMessage("Could not sync match.")
                        )
                    }
                }
                .collect { game ->
                    if (game == null) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = "Room $code was closed or does not exist."
                            )
                        }
                        return@collect
                    }

                    val parsedPos = try {
                        ChessEngine.parseFen(game.fen)
                    } catch (_: Exception) {
                        ChessEngine.initialPosition()
                    }
                    val replay = ChessEngine.replayFromSan(game.movesSan)
                    val prev = _uiState.value
                    val wasAtLive = prev.viewingPly >= prev.movesSan.size
                    val nextViewingPly = if (wasAtLive || game.movesSan.size != prev.movesSan.size) {
                        game.movesSan.size
                    } else {
                        prev.viewingPly.coerceIn(0, game.movesSan.size)
                    }

                    val shouldAutoFlip = !hasAutoFlippedForOnline && game.blackId == currentUserId
                    if (shouldAutoFlip) hasAutoFlippedForOnline = true

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            game = game,
                            position = parsedPos,
                            replayPositions = if (replay.size == game.movesSan.size + 1) replay else listOf(parsedPos),
                            viewingPly = nextViewingPly,
                            movesSan = game.movesSan,
                            lastMoveUci = game.lastMoveUci,
                            selectedSquare = null,
                            legalTargets = emptySet(),
                            pendingPromotion = null,
                            flipped = if (shouldAutoFlip) true else it.flipped,
                            whiteClockMs = game.whiteTimeMs,
                            blackClockMs = game.blackTimeMs,
                            errorMessage = null
                        )
                    }

                    // Record win/loss/draw once on the player's own profile when match ends
                    if (game.isTerminal() && recordedProfileResultForRoom != game.roomCode) {
                        recordedProfileResultForRoom = game.roomCode
                        val resultTag = when {
                            game.winnerId == "DRAW" -> "DRAW"
                            game.winnerId == currentUserId -> "WIN"
                            else -> "LOSS"
                        }
                        viewModelScope.launch {
                            repository.recordMatchOutcome(resultTag)
                        }
                    }
                }
        }
    }

    private fun startClockTicker() {
        viewModelScope.launch {
            while (true) {
                delay(250L)
                val state = _uiState.value
                val game = state.game ?: continue
                if (game.parsedStatus() != GameStatus.ACTIVE || game.timeControlSeconds <= 0L) continue
                if (game.moveCount == 0L) continue // Clocks begin after first move

                val elapsed = (System.currentTimeMillis() - game.lastMoveAtMs).coerceAtLeast(0L)
                val liveWhite = if (game.turn == "W") (game.whiteTimeMs - elapsed).coerceAtLeast(0L) else game.whiteTimeMs
                val liveBlack = if (game.turn == "B") (game.blackTimeMs - elapsed).coerceAtLeast(0L) else game.blackTimeMs

                _uiState.update { it.copy(whiteClockMs = liveWhite, blackClockMs = liveBlack) }

                // If opponent's clock reached 0, claim timeout automatically
                val opponentTimedOut = (game.turn == "W" && currentUserId == game.blackId && liveWhite == 0L) ||
                    (game.turn == "B" && currentUserId == game.whiteId && liveBlack == 0L)
                if (opponentTimedOut && !state.isSubmittingMove) {
                    _uiState.update { it.copy(isSubmittingMove = true) }
                    repository.claimTimeout(game, liveWhite, liveBlack)
                    _uiState.update { it.copy(isSubmittingMove = false) }
                }
            }
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    fun toggleFlip() {
        _uiState.update { it.copy(flipped = !it.flipped) }
    }

    fun toggleAutoFlipLocal() {
        _uiState.update { it.copy(autoFlipLocal = !it.autoFlipLocal) }
    }

    fun stepReplay(delta: Int) {
        _uiState.update { state ->
            val target = (state.viewingPly + delta).coerceIn(0, state.movesSan.size)
            state.copy(viewingPly = target, selectedSquare = null, legalTargets = emptySet())
        }
    }

    fun jumpToPly(ply: Int) {
        _uiState.update { state ->
            state.copy(
                viewingPly = ply.coerceIn(0, state.movesSan.size),
                selectedSquare = null,
                legalTargets = emptySet()
            )
        }
    }

    fun onSquareClicked(square: Square) {
        val state = _uiState.value
        if (state.isLoading || state.isSubmittingMove || !state.isViewingLive) return

        // Enforce playability
        if (state.isLocalMode) {
            if (state.localOutcome != BoardOutcome.ONGOING) return
        } else {
            val game = state.game ?: return
            if (!game.isPlayersTurn(currentUserId)) return
        }

        val pos = state.position
        val selected = state.selectedSquare

        // Tapping a legal target executes the move (or opens promotion picker)
        if (selected != null && square in state.legalTargets) {
            if (ChessEngine.isPromotionMove(pos, selected, square)) {
                _uiState.update {
                    it.copy(pendingPromotion = PendingPromotion(selected, square, pos.turn))
                }
                return
            }
            executeMove(ChessMove(selected, square))
            return
        }

        // Selecting one of the current side's pieces
        val tappedPiece = pos.pieceAt(square)
        if (tappedPiece != null && tappedPiece.color == pos.turn && selected != square) {
            val targets = ChessEngine.legalMoves(pos, square).map { it.to }.toSet()
            _uiState.update { it.copy(selectedSquare = square, legalTargets = targets) }
        } else {
            _uiState.update { it.copy(selectedSquare = null, legalTargets = emptySet()) }
        }
    }

    fun confirmPromotion(pieceType: PieceType) {
        val promo = _uiState.value.pendingPromotion ?: return
        _uiState.update { it.copy(pendingPromotion = null) }
        executeMove(ChessMove(promo.from, promo.to, promoTypeOrDefault(pieceType)))
    }

    fun dismissPromotion() {
        _uiState.update { it.copy(pendingPromotion = null, selectedSquare = null, legalTargets = emptySet()) }
    }

    private fun promoTypeOrDefault(t: PieceType): PieceType =
        if (t in listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)) t else PieceType.QUEEN

    private fun executeMove(move: ChessMove) {
        val state = _uiState.value
        val applied = ChessEngine.applyMove(state.position, move) ?: return

        if (state.isLocalMode) {
            val newMoves = state.movesSan + applied.san
            val newReplay = state.replayPositions + applied.newPosition
            _uiState.update {
                it.copy(
                    position = applied.newPosition,
                    replayPositions = newReplay,
                    viewingPly = newMoves.size,
                    movesSan = newMoves,
                    lastMoveUci = applied.move.toUci(),
                    selectedSquare = null,
                    legalTargets = emptySet(),
                    localOutcome = applied.outcome,
                    localWinner = applied.winnerColor,
                    flipped = if (it.autoFlipLocal && applied.outcome == BoardOutcome.ONGOING) !it.flipped else it.flipped
                )
            }
            return
        }

        val game = state.game ?: return
        val now = System.currentTimeMillis()
        val elapsed = if (game.moveCount == 0L || game.timeControlSeconds == 0L) 0L else (now - game.lastMoveAtMs).coerceAtLeast(0L)
        val incMs = game.incrementSeconds * 1000L

        val nextWhiteMs = if (game.timeControlSeconds == 0L) 0L else if (game.turn == "W") {
            ((game.whiteTimeMs - elapsed).coerceAtLeast(0L) + incMs).coerceAtMost(86_400_000L)
        } else game.whiteTimeMs

        val nextBlackMs = if (game.timeControlSeconds == 0L) 0L else if (game.turn == "B") {
            ((game.blackTimeMs - elapsed).coerceAtLeast(0L) + incMs).coerceAtMost(86_400_000L)
        } else game.blackTimeMs

        _uiState.update {
            it.copy(
                selectedSquare = null,
                legalTargets = emptySet(),
                isSubmittingMove = true
            )
        }

        viewModelScope.launch {
            val result = repository.submitMove(
                game = game,
                newFen = applied.newPosition.toFen(),
                nextTurn = applied.newPosition.turn,
                san = applied.san,
                uci = applied.move.toUci(),
                inCheck = applied.inCheck,
                outcome = applied.outcome,
                winnerColor = applied.winnerColor,
                whiteTimeMs = nextWhiteMs,
                blackTimeMs = nextBlackMs
            )
            _uiState.update { it.copy(isSubmittingMove = false) }
            result.onFailure { err ->
                _uiState.update {
                    it.copy(feedbackMessage = err.unwrapFirestoreMessage("Could not submit move."))
                }
            }
        }
    }

    fun undoLocalMove() {
        val state = _uiState.value
        if (!state.isLocalMode || state.movesSan.isEmpty()) return
        val trimmedMoves = state.movesSan.dropLast(1)
        val trimmedReplay = state.replayPositions.dropLast(1)
        val restored = trimmedReplay.lastOrNull() ?: ChessEngine.initialPosition()
        _uiState.update {
            it.copy(
                position = restored,
                replayPositions = trimmedReplay,
                viewingPly = trimmedMoves.size,
                movesSan = trimmedMoves,
                lastMoveUci = "",
                selectedSquare = null,
                legalTargets = emptySet(),
                localOutcome = BoardOutcome.ONGOING,
                localWinner = null,
                flipped = if (it.autoFlipLocal) !it.flipped else it.flipped
            )
        }
    }

    fun resetLocalGame() {
        if (!_uiState.value.isLocalMode) return
        _uiState.update {
            GameUiState(
                isLoading = false,
                isLocalMode = true,
                autoFlipLocal = it.autoFlipLocal,
                whiteClockMs = 0L,
                blackClockMs = 0L
            )
        }
    }

    fun resign() {
        val game = _uiState.value.game ?: return
        viewModelScope.launch {
            repository.resignGame(game)
                .onFailure { err ->
                    _uiState.update { it.copy(feedbackMessage = err.unwrapFirestoreMessage("Could not resign.")) }
                }
        }
    }

    fun offerDraw() {
        val game = _uiState.value.game ?: return
        viewModelScope.launch {
            repository.offerDraw(game)
                .onSuccess { _uiState.update { it.copy(feedbackMessage = "Draw offer sent.") } }
                .onFailure { err ->
                    _uiState.update { it.copy(feedbackMessage = err.unwrapFirestoreMessage("Could not offer draw.")) }
                }
        }
    }

    fun acceptDraw() {
        val game = _uiState.value.game ?: return
        viewModelScope.launch {
            repository.acceptDraw(game)
                .onFailure { err ->
                    _uiState.update { it.copy(feedbackMessage = err.unwrapFirestoreMessage("Could not accept draw.")) }
                }
        }
    }

    fun declineDraw() {
        val game = _uiState.value.game ?: return
        viewModelScope.launch {
            repository.declineDraw(game)
                .onFailure { err ->
                    _uiState.update { it.copy(feedbackMessage = err.unwrapFirestoreMessage("Could not decline draw.")) }
                }
        }
    }

    fun cancelWaitingRoom(onCancelled: () -> Unit) {
        val game = _uiState.value.game ?: return
        viewModelScope.launch {
            repository.cancelWaitingGame(game.roomCode)
                .onSuccess { onCancelled() }
                .onFailure { err ->
                    _uiState.update { it.copy(feedbackMessage = err.unwrapFirestoreMessage("Could not cancel room.")) }
                }
        }
    }

    fun requestRematch(onOpenRematch: (String) -> Unit) {
        val game = _uiState.value.game ?: return
        if (game.rematchGameId.isNotBlank()) {
            onOpenRematch(game.rematchGameId)
            return
        }
        val myName = if (game.whiteId == currentUserId) game.whiteName else game.blackName
        viewModelScope.launch {
            repository.createAndLinkRematch(game, myName)
                .onSuccess { newCode -> onOpenRematch(newCode) }
                .onFailure { err ->
                    _uiState.update { it.copy(feedbackMessage = err.unwrapFirestoreMessage("Could not start rematch.")) }
                }
        }
    }

    private companion object {
        const val TAG = "GameVM"
    }
}
