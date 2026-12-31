package com.example.tempo

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.Drawable
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Square
import kotlin.math.roundToInt

/** Draws a board and its pieces, shared by the screensaver and the game list. */
internal class BoardRenderer(context: Context) {
    private val paint = Paint()
    private val pieces: Map<Piece, Drawable> = mapOf(
        Piece.WHITE_KING to R.drawable.piece_white_king,
        Piece.WHITE_QUEEN to R.drawable.piece_white_queen,
        Piece.WHITE_ROOK to R.drawable.piece_white_rook,
        Piece.WHITE_BISHOP to R.drawable.piece_white_bishop,
        Piece.WHITE_KNIGHT to R.drawable.piece_white_knight,
        Piece.WHITE_PAWN to R.drawable.piece_white_pawn,
        Piece.BLACK_KING to R.drawable.piece_black_king,
        Piece.BLACK_QUEEN to R.drawable.piece_black_queen,
        Piece.BLACK_ROOK to R.drawable.piece_black_rook,
        Piece.BLACK_BISHOP to R.drawable.piece_black_bishop,
        Piece.BLACK_KNIGHT to R.drawable.piece_black_knight,
        Piece.BLACK_PAWN to R.drawable.piece_black_pawn,
    ).mapValues { requireNotNull(context.getDrawable(it.value)).mutate() }

    fun draw(
        canvas: Canvas, board: Board, whiteBottom: Boolean, x: Float, y: Float, size: Float,
        highlight: Square? = null, highlightColor: Int = 0, hidden: Set<Square> = emptySet(),
    ) {
        val cell = size / 8
        for (row in 0..7) for (col in 0..7) {
            val file = if (whiteBottom) col else 7 - col
            val rank = if (whiteBottom) 7 - row else row
            val square = Square.squareAt(rank * 8 + file)
            paint.color = when {
                square == highlight -> highlightColor
                (row + col) % 2 == 0 -> LIGHT_SQUARE
                else -> DARK_SQUARE
            }
            canvas.drawRect(x + col * cell, y + row * cell, x + (col + 1) * cell, y + (row + 1) * cell, paint)
            val piece = board.getPiece(square)
            if (piece != Piece.NONE && square !in hidden) drawPiece(canvas, piece, x + col * cell, y + row * cell, cell)
        }
    }

    fun drawPiece(canvas: Canvas, piece: Piece, left: Float, top: Float, cell: Float) {
        val drawable = pieces[piece] ?: return
        // Drawable bounds are integers, so position with the canvas to keep animation smooth.
        canvas.save()
        canvas.translate(left, top)
        val bounds = cell.roundToInt()
        canvas.scale(cell / bounds, cell / bounds)
        drawable.setBounds(0, 0, bounds, bounds)
        drawable.draw(canvas)
        canvas.restore()
    }

    private companion object {
        const val LIGHT_SQUARE = 0xff8c8c8c.toInt()
        const val DARK_SQUARE = 0xff5c5c5c.toInt()
    }
}
