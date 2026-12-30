package com.example.chess

import kotlin.math.abs

object ChessEngine {
    const val START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

    fun initialPosition(): ChessPosition = parseFen(START_FEN)

    fun parseFen(fen: String): ChessPosition {
        val parts = fen.trim().split(Regex("\\s+"))
        require(parts.isNotEmpty()) { "Invalid FEN string" }
        val ranks = parts[0].split("/")
        require(ranks.size == 8) { "FEN must contain 8 ranks" }

        val board = MutableList(8) { MutableList<ChessPiece?>(8) { null } }
        for (r in 0..7) {
            var col = 0
            for (ch in ranks[r]) {
                if (ch.isDigit()) {
                    col += ch.digitToInt()
                } else {
                    if (col in 0..7) {
                        board[r][col] = ChessPiece.fromFenChar(ch)
                    }
                    col++
                }
            }
        }

        val turn = if (parts.getOrNull(1) == "b") PieceColor.BLACK else PieceColor.WHITE
        val castling = CastlingRights.fromFen(parts.getOrNull(2) ?: "-")
        val epRaw = parts.getOrNull(3) ?: "-"
        val enPassant = if (epRaw != "-") Square.fromAlgebraic(epRaw) else null
        val halfMove = parts.getOrNull(4)?.toIntOrNull() ?: 0
        val fullMove = parts.getOrNull(5)?.toIntOrNull() ?: 1

        return ChessPosition(
            board = board.map { it.toList() },
            turn = turn,
            castling = castling,
            enPassant = enPassant,
            halfMoveClock = halfMove,
            fullMoveNumber = fullMove
        )
    }

    fun isInCheck(position: ChessPosition, color: PieceColor): Boolean {
        val kingSq = position.findKing(color) ?: return false
        return isSquareAttackedBy(position, kingSq, color.opposite())
    }

    fun isSquareAttackedBy(position: ChessPosition, target: Square, attacker: PieceColor): Boolean {
        // Pawn attacks
        val pawnRow = if (attacker == PieceColor.WHITE) target.row + 1 else target.row - 1
        for (dc in listOf(-1, 1)) {
            val sq = Square(pawnRow, target.col + dc)
            val p = position.pieceAt(sq)
            if (p != null && p.color == attacker && p.type == PieceType.PAWN) return true
        }

        // Knight attacks
        val knightDeltas = listOf(
            -2 to -1, -2 to 1, -1 to -2, -1 to 2,
            1 to -2, 1 to 2, 2 to -1, 2 to 1
        )
        for ((dr, dc) in knightDeltas) {
            val p = position.pieceAt(Square(target.row + dr, target.col + dc))
            if (p != null && p.color == attacker && p.type == PieceType.KNIGHT) return true
        }

        // King attacks
        for (dr in -1..1) {
            for (dc in -1..1) {
                if (dr == 0 && dc == 0) continue
                val p = position.pieceAt(Square(target.row + dr, target.col + dc))
                if (p != null && p.color == attacker && p.type == PieceType.KING) return true
            }
        }

        // Bishop / Queen diagonal rays
        val diagDirs = listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
        for ((dr, dc) in diagDirs) {
            var r = target.row + dr
            var c = target.col + dc
            while (r in 0..7 && c in 0..7) {
                val p = position.board[r][c]
                if (p != null) {
                    if (p.color == attacker && (p.type == PieceType.BISHOP || p.type == PieceType.QUEEN)) {
                        return true
                    }
                    break
                }
                r += dr
                c += dc
            }
        }

        // Rook / Queen straight rays
        val straightDirs = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
        for ((dr, dc) in straightDirs) {
            var r = target.row + dr
            var c = target.col + dc
            while (r in 0..7 && c in 0..7) {
                val p = position.board[r][c]
                if (p != null) {
                    if (p.color == attacker && (p.type == PieceType.ROOK || p.type == PieceType.QUEEN)) {
                        return true
                    }
                    break
                }
                r += dr
                c += dc
            }
        }

        return false
    }

    fun legalMoves(position: ChessPosition, fromFilter: Square? = null): List<ChessMove> {
        val color = position.turn
        val pseudo = mutableListOf<ChessMove>()

        for (r in 0..7) {
            for (c in 0..7) {
                val sq = Square(r, c)
                if (fromFilter != null && sq != fromFilter) continue
                val piece = position.board[r][c] ?: continue
                if (piece.color != color) continue
                generatePseudoMovesForPiece(position, sq, piece, pseudo)
            }
        }

        return pseudo.filter { move ->
            val next = applyUnchecked(position, move)
            !isInCheck(next, color)
        }
    }

    private fun generatePseudoMovesForPiece(
        pos: ChessPosition,
        from: Square,
        piece: ChessPiece,
        out: MutableList<ChessMove>
    ) {
        val color = piece.color
        when (piece.type) {
            PieceType.PAWN -> {
                val dir = if (color == PieceColor.WHITE) -1 else 1
                val startRow = if (color == PieceColor.WHITE) 6 else 1
                val promoRow = if (color == PieceColor.WHITE) 0 else 7
                val promos = listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)

                // Forward 1
                val oneStep = Square(from.row + dir, from.col)
                if (oneStep.isValid() && pos.pieceAt(oneStep) == null) {
                    if (oneStep.row == promoRow) {
                        promos.forEach { out.add(ChessMove(from, oneStep, it)) }
                    } else {
                        out.add(ChessMove(from, oneStep))
                        // Forward 2 from start
                        val twoStep = Square(from.row + dir * 2, from.col)
                        if (from.row == startRow && twoStep.isValid() && pos.pieceAt(twoStep) == null) {
                            out.add(ChessMove(from, twoStep))
                        }
                    }
                }

                // Captures & En Passant
                for (dc in listOf(-1, 1)) {
                    val diag = Square(from.row + dir, from.col + dc)
                    if (!diag.isValid()) continue
                    val target = pos.pieceAt(diag)
                    if (target != null && target.color != color) {
                        if (diag.row == promoRow) {
                            promos.forEach { out.add(ChessMove(from, diag, it)) }
                        } else {
                            out.add(ChessMove(from, diag))
                        }
                    } else if (pos.enPassant == diag) {
                        out.add(ChessMove(from, diag))
                    }
                }
            }

            PieceType.KNIGHT -> {
                val deltas = listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
                for ((dr, dc) in deltas) {
                    val to = Square(from.row + dr, from.col + dc)
                    if (!to.isValid()) continue
                    val occ = pos.pieceAt(to)
                    if (occ == null || occ.color != color) {
                        out.add(ChessMove(from, to))
                    }
                }
            }

            PieceType.BISHOP -> addSlidingMoves(pos, from, color, listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1), out)
            PieceType.ROOK -> addSlidingMoves(pos, from, color, listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1), out)
            PieceType.QUEEN -> addSlidingMoves(
                pos,
                from,
                color,
                listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1, -1 to 0, 1 to 0, 0 to -1, 0 to 1),
                out
            )

            PieceType.KING -> {
                for (dr in -1..1) {
                    for (dc in -1..1) {
                        if (dr == 0 && dc == 0) continue
                        val to = Square(from.row + dr, from.col + dc)
                        if (!to.isValid()) continue
                        val occ = pos.pieceAt(to)
                        if (occ == null || occ.color != color) {
                            out.add(ChessMove(from, to))
                        }
                    }
                }
                // Castling
                val enemy = color.opposite()
                val homeRow = if (color == PieceColor.WHITE) 7 else 0
                if (from.row == homeRow && from.col == 4 && !isSquareAttackedBy(pos, from, enemy)) {
                    val canKing = if (color == PieceColor.WHITE) pos.castling.whiteKingSide else pos.castling.blackKingSide
                    val canQueen = if (color == PieceColor.WHITE) pos.castling.whiteQueenSide else pos.castling.blackQueenSide

                    if (canKing &&
                        pos.board[homeRow][5] == null &&
                        pos.board[homeRow][6] == null &&
                        pos.board[homeRow][7]?.let { it.color == color && it.type == PieceType.ROOK } == true &&
                        !isSquareAttackedBy(pos, Square(homeRow, 5), enemy) &&
                        !isSquareAttackedBy(pos, Square(homeRow, 6), enemy)
                    ) {
                        out.add(ChessMove(from, Square(homeRow, 6)))
                    }

                    if (canQueen &&
                        pos.board[homeRow][3] == null &&
                        pos.board[homeRow][2] == null &&
                        pos.board[homeRow][1] == null &&
                        pos.board[homeRow][0]?.let { it.color == color && it.type == PieceType.ROOK } == true &&
                        !isSquareAttackedBy(pos, Square(homeRow, 3), enemy) &&
                        !isSquareAttackedBy(pos, Square(homeRow, 2), enemy)
                    ) {
                        out.add(ChessMove(from, Square(homeRow, 2)))
                    }
                }
            }
        }
    }

    private fun addSlidingMoves(
        pos: ChessPosition,
        from: Square,
        color: PieceColor,
        dirs: List<Pair<Int, Int>>,
        out: MutableList<ChessMove>
    ) {
        for ((dr, dc) in dirs) {
            var r = from.row + dr
            var c = from.col + dc
            while (r in 0..7 && c in 0..7) {
                val occ = pos.board[r][c]
                if (occ == null) {
                    out.add(ChessMove(from, Square(r, c)))
                } else {
                    if (occ.color != color) out.add(ChessMove(from, Square(r, c)))
                    break
                }
                r += dr
                c += dc
            }
        }
    }

    fun applyMove(position: ChessPosition, requestedMove: ChessMove): AppliedMove? {
        val legal = legalMoves(position, requestedMove.from)
        val matched = legal.firstOrNull {
            it.to == requestedMove.to && it.promotion == requestedMove.promotion
        } ?: return null

        val movingPiece = position.pieceAt(matched.from) ?: return null
        val capturedPiece = position.pieceAt(matched.to)
        val isEnPassant = movingPiece.type == PieceType.PAWN &&
            matched.to == position.enPassant &&
            capturedPiece == null
        val isCapture = capturedPiece != null || isEnPassant
        val isCastleKingSide = movingPiece.type == PieceType.KING && matched.to.col - matched.from.col == 2
        val isCastleQueenSide = movingPiece.type == PieceType.KING && matched.from.col - matched.to.col == 2

        val nextPos = applyUnchecked(position, matched)
        val opponentInCheck = isInCheck(nextPos, nextPos.turn)
        val opponentLegal = legalMoves(nextPos)

        val outcome = when {
            opponentLegal.isEmpty() && opponentInCheck -> BoardOutcome.CHECKMATE
            opponentLegal.isEmpty() -> BoardOutcome.STALEMATE
            isInsufficientMaterial(nextPos) -> BoardOutcome.DRAW_INSUFFICIENT
            nextPos.halfMoveClock >= 100 -> BoardOutcome.DRAW_FIFTY
            else -> BoardOutcome.ONGOING
        }

        val winner = when (outcome) {
            BoardOutcome.CHECKMATE -> movingPiece.color
            else -> null
        }

        val san = buildSan(
            position = position,
            move = matched,
            movingPiece = movingPiece,
            isCapture = isCapture,
            isCastleKingSide = isCastleKingSide,
            isCastleQueenSide = isCastleQueenSide,
            isCheck = opponentInCheck,
            isCheckmate = outcome == BoardOutcome.CHECKMATE
        )

        return AppliedMove(
            move = matched,
            san = san,
            newPosition = nextPos,
            inCheck = opponentInCheck,
            outcome = outcome,
            winnerColor = winner
        )
    }

    private fun applyUnchecked(pos: ChessPosition, move: ChessMove): ChessPosition {
        val nextBoard = pos.board.map { it.toMutableList() }.toMutableList()
        val moving = nextBoard[move.from.row][move.from.col] ?: return pos

        nextBoard[move.from.row][move.from.col] = null
        val captured = nextBoard[move.to.row][move.to.col]

        // En passant capture removes the passed pawn
        var isEnPassant = false
        if (moving.type == PieceType.PAWN && move.to == pos.enPassant && captured == null) {
            isEnPassant = true
            nextBoard[move.from.row][move.to.col] = null
        }

        // Promotion
        val placedPiece = if (moving.type == PieceType.PAWN && move.promotion != null) {
            ChessPiece(moving.color, move.promotion)
        } else {
            moving
        }
        nextBoard[move.to.row][move.to.col] = placedPiece

        // Castling rook move
        if (moving.type == PieceType.KING) {
            val row = move.from.row
            if (move.to.col - move.from.col == 2) {
                nextBoard[row][5] = nextBoard[row][7]
                nextBoard[row][7] = null
            } else if (move.from.col - move.to.col == 2) {
                nextBoard[row][3] = nextBoard[row][0]
                nextBoard[row][0] = null
            }
        }

        // Update castling rights
        var wk = pos.castling.whiteKingSide
        var wq = pos.castling.whiteQueenSide
        var bk = pos.castling.blackKingSide
        var bq = pos.castling.blackQueenSide

        if (moving.type == PieceType.KING) {
            if (moving.color == PieceColor.WHITE) { wk = false; wq = false }
            else { bk = false; bq = false }
        }
        if (move.from == Square(7, 7) || move.to == Square(7, 7)) wk = false
        if (move.from == Square(7, 0) || move.to == Square(7, 0)) wq = false
        if (move.from == Square(0, 7) || move.to == Square(0, 7)) bk = false
        if (move.from == Square(0, 0) || move.to == Square(0, 0)) bq = false

        // En passant square
        val newEp = if (moving.type == PieceType.PAWN && abs(move.to.row - move.from.row) == 2) {
            Square((move.from.row + move.to.row) / 2, move.from.col)
        } else {
            null
        }

        val resetClock = moving.type == PieceType.PAWN || captured != null || isEnPassant
        val nextHalf = if (resetClock) 0 else pos.halfMoveClock + 1
        val nextFull = if (pos.turn == PieceColor.BLACK) pos.fullMoveNumber + 1 else pos.fullMoveNumber

        return ChessPosition(
            board = nextBoard.map { it.toList() },
            turn = pos.turn.opposite(),
            castling = CastlingRights(wk, wq, bk, bq),
            enPassant = newEp,
            halfMoveClock = nextHalf,
            fullMoveNumber = nextFull
        )
    }

    private fun buildSan(
        position: ChessPosition,
        move: ChessMove,
        movingPiece: ChessPiece,
        isCapture: Boolean,
        isCastleKingSide: Boolean,
        isCastleQueenSide: Boolean,
        isCheck: Boolean,
        isCheckmate: Boolean
    ): String {
        val sb = StringBuilder()
        when {
            isCastleKingSide -> sb.append("O-O")
            isCastleQueenSide -> sb.append("O-O-O")
            movingPiece.type == PieceType.PAWN -> {
                if (isCapture) {
                    sb.append('a' + move.from.col).append('x')
                }
                sb.append(move.to.toAlgebraic())
                if (move.promotion != null) {
                    sb.append('=').append(move.promotion.symbol)
                }
            }
            else -> {
                sb.append(movingPiece.type.symbol)
                // Disambiguation
                val others = legalMoves(position).filter { m ->
                    m.from != move.from &&
                        m.to == move.to &&
                        position.pieceAt(m.from)?.let { it.color == movingPiece.color && it.type == movingPiece.type } == true
                }
                if (others.isNotEmpty()) {
                    val sameFile = others.any { it.from.col == move.from.col }
                    val sameRank = others.any { it.from.row == move.from.row }
                    if (!sameFile) {
                        sb.append('a' + move.from.col)
                    } else if (!sameRank) {
                        sb.append(8 - move.from.row)
                    } else {
                        sb.append(move.from.toAlgebraic())
                    }
                }
                if (isCapture) sb.append('x')
                sb.append(move.to.toAlgebraic())
            }
        }
        when {
            isCheckmate -> sb.append('#')
            isCheck -> sb.append('+')
        }
        return sb.toString()
    }

    fun isInsufficientMaterial(pos: ChessPosition): Boolean {
        val nonKings = mutableListOf<Triple<PieceColor, PieceType, Square>>()
        for (r in 0..7) {
            for (c in 0..7) {
                val p = pos.board[r][c] ?: continue
                if (p.type != PieceType.KING) nonKings.add(Triple(p.color, p.type, Square(r, c)))
            }
        }
        if (nonKings.isEmpty()) return true // K vs K
        if (nonKings.size == 1) {
            val t = nonKings[0].second
            return t == PieceType.BISHOP || t == PieceType.KNIGHT // K+B vs K or K+N vs K
        }
        if (nonKings.size == 2) {
            val (c1, t1, s1) = nonKings[0]
            val (c2, t2, s2) = nonKings[1]
            // K+B vs K+B with same-colored bishops
            if (t1 == PieceType.BISHOP && t2 == PieceType.BISHOP && c1 != c2) {
                return (s1.row + s1.col) % 2 == (s2.row + s2.col) % 2
            }
        }
        return false
    }

    fun isPromotionMove(position: ChessPosition, from: Square, to: Square): Boolean {
        val p = position.pieceAt(from) ?: return false
        if (p.type != PieceType.PAWN) return false
        val targetRow = if (p.color == PieceColor.WHITE) 0 else 7
        return to.row == targetRow && legalMoves(position, from).any { it.to == to }
    }

    /** Reconstruct board positions for every ply from initial position using SAN list. */
    fun replayFromSan(movesSan: List<String>): List<ChessPosition> {
        val positions = mutableListOf(initialPosition())
        var current = positions.first()
        for (san in movesSan) {
            val clean = san.trim()
            val matchedMove = legalMoves(current).firstOrNull { candidate ->
                applyMove(current, candidate)?.san == clean
            } ?: break
            val next = applyMove(current, matchedMove)?.newPosition ?: break
            positions.add(next)
            current = next
        }
        return positions
    }
}
