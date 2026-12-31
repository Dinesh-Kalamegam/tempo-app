package com.example.tempo

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.MoveList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessReplayTest {
    @Test fun annotatedPgnReplaysCapturesAndCastling() {
        val pgn = "[Event \"Example\"]\n[Result \"1-0\"]\n\n" +
            "1. e4 {[%clk 0:05:00]} e5 2. Nf3 Nc6 (2... d6) 3. Bc4 Nf6 " +
            "4. O-O Nxe4 5. Re1 \$1 Nd6 1-0"
        val moves = MoveList()
        moves.loadFromSan(ChessRepository.cleanPgn(pgn))
        val board = Board()
        moves.forEach { assertTrue(board.doMove(it, true)) }
        assertEquals(10, moves.size)
        assertEquals(Piece.WHITE_KING, board.getPiece(Square.G1))
        assertEquals(Piece.WHITE_ROOK, board.getPiece(Square.E1))
        assertEquals(Piece.BLACK_KNIGHT, board.getPiece(Square.D6))
    }

    @Test fun replayCyclesOnFromTheLastGameShown() {
        val ids = listOf("a", "b", "c")
        assertEquals(1, ReplayView.startIndex(ids, null, "a"))
        assertEquals(0, ReplayView.startIndex(ids, null, "c"))
        assertEquals(0, ReplayView.startIndex(ids, null, "gone"))
        assertEquals(2, ReplayView.startIndex(ids, "c", "a"))
        assertEquals(0, ReplayView.startIndex(emptyList(), null, "a"))
    }

    @Test fun burnInMovesSmoothlyBetweenMinutePositions() {
        assertEquals(ReplayView.burnInOffset(21, 60_000, 37, 24f),
            ReplayView.burnInOffset(22, 0, 37, 24f), .001f)
        assertEquals(ReplayView.burnInOffset(22, 3_000, 37, 24f),
            ReplayView.burnInOffset(22, 40_000, 37, 24f), .001f)
    }
}
