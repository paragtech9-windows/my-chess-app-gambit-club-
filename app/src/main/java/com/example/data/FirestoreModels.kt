package com.example.data

import androidx.annotation.Keep
import com.example.chess.ChessEngine
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class PlayerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Club Player",
    val photoUrl: String? = null,
    val wins: Long = 0L,
    val losses: Long = 0L,
    val draws: Long = 0L,
    val rating: Long = 1200L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChessGame(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val creatorId: String = "",
    val whiteId: String = "",
    val blackId: String = "",
    val whiteName: String = "",
    val blackName: String = "",
    val participantIds: List<String> = emptyList(),
    val visibility: String = GameVisibility.PUBLIC_WAITING.name,
    val status: String = GameStatus.WAITING.name,
    val fen: String = ChessEngine.START_FEN,
    val turn: String = "W",
    val moveCount: Long = 0L,
    val movesSan: List<String> = emptyList(),
    val lastMoveUci: String = "",
    val inCheck: Boolean = false,
    val winnerId: String = "",
    val drawOfferBy: String = "",
    val timeControlSeconds: Long = 300L,
    val incrementSeconds: Long = 3L,
    val whiteTimeMs: Long = 300_000L,
    val blackTimeMs: Long = 300_000L,
    val lastMoveAtMs: Long = 0L,
    val rematchGameId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedStatus(): GameStatus =
        enumValues<GameStatus>().firstOrNull { it.name == status } ?: GameStatus.WAITING

    fun parsedVisibility(): GameVisibility =
        enumValues<GameVisibility>().firstOrNull { it.name == visibility } ?: GameVisibility.PRIVATE_ACTIVE

    fun isTerminal(): Boolean = parsedStatus().isTerminal

    fun opponentNameFor(uid: String): String = when {
        uid == whiteId -> blackName.ifBlank { "Waiting for opponent..." }
        uid == blackId -> whiteName.ifBlank { "Waiting for opponent..." }
        else -> blackName.ifBlank { whiteName.ifBlank { "Opponent" } }
    }

    fun playerIsWhite(uid: String): Boolean = uid == whiteId

    fun isPlayersTurn(uid: String): Boolean =
        parsedStatus() == GameStatus.ACTIVE &&
            ((turn == "W" && uid == whiteId) || (turn == "B" && uid == blackId))

    fun timeControlLabel(): String = when (timeControlSeconds) {
        0L -> "Untimed"
        else -> {
            val mins = timeControlSeconds / 60
            val secs = timeControlSeconds % 60
            val base = if (secs == 0L) "$mins" else "${mins}m${secs}s"
            if (incrementSeconds > 0L) "$base+$incrementSeconds" else "$base min"
        }
    }
}

enum class GameVisibility {
    PUBLIC_WAITING,
    PRIVATE_WAITING,
    PRIVATE_ACTIVE,
    FINISHED
}

enum class GameStatus(val isTerminal: Boolean) {
    WAITING(false),
    ACTIVE(false),
    CHECKMATE(true),
    STALEMATE(true),
    DRAW_AGREED(true),
    DRAW_FIFTY(true),
    DRAW_REPETITION(true),
    DRAW_INSUFFICIENT(true),
    RESIGNED(true),
    TIMEOUT(true),
    ABANDONED(true)
}

enum class SidePreference(val label: String) {
    WHITE("White"),
    RANDOM("Random"),
    BLACK("Black")
}

data class TimeControlPreset(
    val label: String,
    val category: String,
    val seconds: Long,
    val incrementSeconds: Long
) {
    companion object {
        val ALL = listOf(
            TimeControlPreset("1+0", "Bullet", 60L, 0L),
            TimeControlPreset("3+2", "Blitz", 180L, 2L),
            TimeControlPreset("5+3", "Blitz", 300L, 3L),
            TimeControlPreset("10+0", "Rapid", 600L, 0L),
            TimeControlPreset("15+10", "Rapid", 900L, 10L),
            TimeControlPreset("Untimed", "Casual", 0L, 0L)
        )
    }
}
