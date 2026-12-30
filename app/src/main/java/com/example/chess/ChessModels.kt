package com.example.chess

enum class PieceColor {
    WHITE, BLACK;

    fun opposite(): PieceColor = if (this == WHITE) BLACK else WHITE
    fun toToken(): String = if (this == WHITE) "W" else "B"

    companion object {
        fun fromToken(token: String): PieceColor = if (token.equals("B", ignoreCase = true)) BLACK else WHITE
    }
}

enum class PieceType(val symbol: Char, val value: Int) {
    PAWN('P', 1),
    KNIGHT('N', 3),
    BISHOP('B', 3),
    ROOK('R', 5),
    QUEEN('Q', 9),
    KING('K', 0);

    companion object {
        fun fromChar(c: Char): PieceType? = when (c.uppercaseChar()) {
            'P' -> PAWN
            'N' -> KNIGHT
            'B' -> BISHOP
            'R' -> ROOK
            'Q' -> QUEEN
            'K' -> KING
            else -> null
        }
    }
}

data class ChessPiece(
    val color: PieceColor,
    val type: PieceType
) {
    fun toFenChar(): Char = if (color == PieceColor.WHITE) type.symbol else type.symbol.lowercaseChar()

    companion object {
        fun fromFenChar(c: Char): ChessPiece? {
            val type = PieceType.fromChar(c) ?: return null
            val color = if (c.isUpperCase()) PieceColor.WHITE else PieceColor.BLACK
            return ChessPiece(color, type)
        }
    }
}

data class Square(val row: Int, val col: Int) {
    // row 0 = rank 8 (top), row 7 = rank 1 (bottom)
    // col 0 = file a (left), col 7 = file h (right)
    fun isValid(): Boolean = row in 0..7 && col in 0..7

    fun toAlgebraic(): String {
        val file = ('a' + col)
        val rank = (8 - row)
        return "$file$rank"
    }

    companion object {
        fun fromAlgebraic(s: String): Square? {
            if (s.length < 2) return null
            val col = s[0] - 'a'
            val rank = s[1].digitToIntOrNull() ?: return null
            val row = 8 - rank
            return Square(row, col).takeIf { it.isValid() }
        }
    }
}

data class ChessMove(
    val from: Square,
    val to: Square,
    val promotion: PieceType? = null
) {
    fun toUci(): String = from.toAlgebraic() + to.toAlgebraic() + (promotion?.symbol?.lowercaseChar()?.toString() ?: "")

    companion object {
        fun fromUci(uci: String): ChessMove? {
            if (uci.length < 4) return null
            val from = Square.fromAlgebraic(uci.substring(0, 2)) ?: return null
            val to = Square.fromAlgebraic(uci.substring(2, 4)) ?: return null
            val promo = if (uci.length >= 5) PieceType.fromChar(uci[4]) else null
            return ChessMove(from, to, promo)
        }
    }
}

data class CastlingRights(
    val whiteKingSide: Boolean = true,
    val whiteQueenSide: Boolean = true,
    val blackKingSide: Boolean = true,
    val blackQueenSide: Boolean = true
) {
    fun toFen(): String {
        val sb = StringBuilder()
        if (whiteKingSide) sb.append('K')
        if (whiteQueenSide) sb.append('Q')
        if (blackKingSide) sb.append('k')
        if (blackQueenSide) sb.append('q')
        return if (sb.isEmpty()) "-" else sb.toString()
    }

    companion object {
        fun fromFen(s: String): CastlingRights = CastlingRights(
            whiteKingSide = s.contains('K'),
            whiteQueenSide = s.contains('Q'),
            blackKingSide = s.contains('k'),
            blackQueenSide = s.contains('q')
        )
    }
}

enum class BoardOutcome {
    ONGOING,
    CHECKMATE,
    STALEMATE,
    DRAW_FIFTY,
    DRAW_INSUFFICIENT
}

data class AppliedMove(
    val move: ChessMove,
    val san: String,
    val newPosition: ChessPosition,
    val inCheck: Boolean,
    val outcome: BoardOutcome,
    val winnerColor: PieceColor? // null if ongoing or draw
)

data class ChessPosition(
    val board: List<List<ChessPiece?>>, // 8x8
    val turn: PieceColor = PieceColor.WHITE,
    val castling: CastlingRights = CastlingRights(),
    val enPassant: Square? = null,
    val halfMoveClock: Int = 0,
    val fullMoveNumber: Int = 1
) {
    fun pieceAt(square: Square): ChessPiece? =
        if (square.isValid()) board[square.row][square.col] else null

    fun toFen(): String {
        val rows = (0..7).joinToString("/") { r ->
            val sb = StringBuilder()
            var empty = 0
            for (c in 0..7) {
                val p = board[r][c]
                if (p == null) {
                    empty++
                } else {
                    if (empty > 0) {
                        sb.append(empty)
                        empty = 0
                    }
                    sb.append(p.toFenChar())
                }
            }
            if (empty > 0) sb.append(empty)
            sb.toString()
        }
        val side = if (turn == PieceColor.WHITE) "w" else "b"
        val ep = enPassant?.toAlgebraic() ?: "-"
        return "$rows $side ${castling.toFen()} $ep $halfMoveClock $fullMoveNumber"
    }

    fun findKing(color: PieceColor): Square? {
        for (r in 0..7) {
            for (c in 0..7) {
                val p = board[r][c]
                if (p != null && p.color == color && p.type == PieceType.KING) {
                    return Square(r, c)
                }
            }
        }
        return null
    }

    fun capturedBy(capturingColor: PieceColor): List<PieceType> {
        val lostColor = capturingColor.opposite()
        val initialCounts = mapOf(
            PieceType.QUEEN to 1,
            PieceType.ROOK to 2,
            PieceType.BISHOP to 2,
            PieceType.KNIGHT to 2,
            PieceType.PAWN to 8
        )
        val present = mutableMapOf<PieceType, Int>()
        for (r in 0..7) {
            for (c in 0..7) {
                val p = board[r][c]
                if (p != null && p.color == lostColor && p.type != PieceType.KING) {
                    present[p.type] = (present[p.type] ?: 0) + 1
                }
            }
        }
        val captured = mutableListOf<PieceType>()
        listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT, PieceType.PAWN).forEach { type ->
            val missing = ((initialCounts[type] ?: 0) - (present[type] ?: 0)).coerceAtLeast(0)
            repeat(missing) { captured.add(type) }
        }
        return captured
    }

    fun materialBalanceForWhite(): Int {
        var score = 0
        for (r in 0..7) {
            for (c in 0..7) {
                val p = board[r][c] ?: continue
                score += if (p.color == PieceColor.WHITE) p.type.value else -p.type.value
            }
        }
        return score
    }
}
