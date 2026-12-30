package com.example

import com.example.chess.BoardOutcome
import com.example.chess.ChessEngine
import com.example.chess.ChessMove
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.chess.Square
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessEngineTest {

    @Test
    fun initialPositionHasTwentyLegalMovesAndRoundTripsFen() {
        val pos = ChessEngine.initialPosition()
        assertEquals(20, ChessEngine.legalMoves(pos).size)
        assertEquals(ChessEngine.START_FEN, pos.toFen())
        assertFalse(ChessEngine.isInCheck(pos, PieceColor.WHITE))
    }

    @Test
    fun foolsMateProducesCheckmateForBlack() {
        var pos = ChessEngine.initialPosition()
        val sequence = listOf(
            "f2f3", "e7e5", "g2g4", "d8h4"
        )
        var lastOutcome = BoardOutcome.ONGOING
        var lastSan = ""
        var winner: PieceColor? = null
        for (uci in sequence) {
            val applied = ChessEngine.applyMove(pos, ChessMove.fromUci(uci)!!)
            assertNotNull("Expected legal move $uci", applied)
            pos = applied!!.newPosition
            lastOutcome = applied.outcome
            lastSan = applied.san
            winner = applied.winnerColor
        }
        assertEquals(BoardOutcome.CHECKMATE, lastOutcome)
        assertEquals(PieceColor.BLACK, winner)
        assertEquals("Qh4#", lastSan)
    }

    @Test
    fun enPassantCaptureRemovesPassedPawn() {
        val fen = "rnbqkbnr/ppp1pppp/8/3pP3/8/8/PPPP1PPP/RNBQKBNR w KQkq d6 0 2"
        val pos = ChessEngine.parseFen(fen)
        val move = ChessMove(Square.fromAlgebraic("e5")!!, Square.fromAlgebraic("d6")!!)
        val applied = ChessEngine.applyMove(pos, move)
        assertNotNull(applied)
        assertEquals("exd6", applied!!.san)
        assertNull(applied.newPosition.pieceAt(Square.fromAlgebraic("d5")!!))
        assertEquals(PieceType.PAWN, applied.newPosition.pieceAt(Square.fromAlgebraic("d6")!!)?.type)
    }

    @Test
    fun castlingMovesBothKingAndRookAndRevokesRights() {
        val fen = "r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1"
        val pos = ChessEngine.parseFen(fen)
        val castleKing = ChessMove(Square.fromAlgebraic("e1")!!, Square.fromAlgebraic("g1")!!)
        val applied = ChessEngine.applyMove(pos, castleKing)
        assertNotNull(applied)
        assertEquals("O-O", applied!!.san)
        assertEquals(PieceType.KING, applied.newPosition.pieceAt(Square.fromAlgebraic("g1")!!)?.type)
        assertEquals(PieceType.ROOK, applied.newPosition.pieceAt(Square.fromAlgebraic("f1")!!)?.type)
        assertFalse(applied.newPosition.castling.whiteKingSide)
        assertFalse(applied.newPosition.castling.whiteQueenSide)
    }

    @Test
    fun pawnPromotionCreatesSelectedPiece() {
        val fen = "7k/4P3/8/8/8/8/8/4K3 w - - 0 1"
        val pos = ChessEngine.parseFen(fen)
        assertTrue(ChessEngine.isPromotionMove(pos, Square.fromAlgebraic("e7")!!, Square.fromAlgebraic("e8")!!))
        val applied = ChessEngine.applyMove(pos, ChessMove.fromUci("e7e8q")!!)
        assertNotNull(applied)
        assertEquals("e8=Q+", applied!!.san)
        assertEquals(PieceType.QUEEN, applied.newPosition.pieceAt(Square.fromAlgebraic("e8")!!)?.type)
    }

    @Test
    fun stalemateAndInsufficientMaterialDetected() {
        val stalemateFen = "7k/5Q2/6K1/8/8/8/8/8 b - - 0 1"
        val stalematePos = ChessEngine.parseFen(stalemateFen)
        assertEquals(0, ChessEngine.legalMoves(stalematePos).size)
        assertFalse(ChessEngine.isInCheck(stalematePos, PieceColor.BLACK))

        val kvk = ChessEngine.parseFen("8/8/4k3/8/8/3K4/8/8 w - - 0 1")
        assertTrue(ChessEngine.isInsufficientMaterial(kvk))
    }

    @Test
    fun replayFromSanReconstructsAccurateBoard() {
        val positions = ChessEngine.replayFromSan(listOf("e4", "e5", "Nf3", "Nc6", "Bb5"))
        assertEquals(6, positions.size)
        val finalPos = positions.last()
        assertEquals(PieceType.BISHOP, finalPos.pieceAt(Square.fromAlgebraic("b5")!!)?.type)
        assertEquals(PieceColor.BLACK, finalPos.turn)
    }
}
