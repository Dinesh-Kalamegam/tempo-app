package com.example.tempo

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.View
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import org.json.JSONException
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

internal class ReplayView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val handler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()
    private val repository = ChessRepository(context)
    private val preferences = context.getSharedPreferences(ChessRepository.PREFS, Context.MODE_PRIVATE)
    private val clockTypeface = Typeface.create(Typeface.createFromAsset(context.assets, "outfit_variable.ttf"), Typeface.BOLD)
    private val board = Board()
    private var games = emptyList<ChessRepository.Game>()
    private var gameIndex = 0
    private var moveIndex = 0
    private var nextMoveAt = 0L
    private var animationAt = 0L
    private var resultUntil = 0L
    private var moving: Move? = null
    private var capture = false
    private var ownerCapture = false
    private var refreshing = false
    private var attached = false
    private var username = ""
    private var status = "Loading games…"
    private var previousHour: String? = null
    private var previousMinute: String? = null
    private var currentHour: String? = null
    private var currentMinute: String? = null
    private var clockChangedAt = 0L

    init { setBackgroundColor(Color.BLACK) }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        attached = true
        username = preferences.getString("username", "").orEmpty().trim()
        if (username.isEmpty()) {
            status = "Enter your Chess.com username in TEMPO settings."
        } else {
            games = repository.cached(username)
            if (games.isNotEmpty()) startGame()
            refresh(false)
        }
        handler.post(tick)
    }

    override fun onDetachedFromWindow() {
        attached = false
        handler.removeCallbacksAndMessages(null)
        executor.shutdownNow()
        super.onDetachedFromWindow()
    }

    private fun refresh(atLoop: Boolean) {
        if (refreshing || username.isEmpty()) return
        refreshing = true
        executor.execute {
            var loaded: List<ChessRepository.Game>? = null
            var message: String? = null
            try {
                loaded = repository.refresh(username)
            } catch (e: IOException) {
                Log.w(TAG, "Unable to refresh games", e)
                message = e.message
            } catch (e: JSONException) {
                Log.w(TAG, "Unable to parse games", e)
                message = e.message
            }
            val updated = loaded
            val error = message
            handler.post {
                if (!attached) return@post
                refreshing = false
                if (updated != null) {
                    if (games.isEmpty() || atLoop) {
                        games = updated
                        gameIndex = 0
                        if (games.isNotEmpty()) startGame()
                    }
                    status = if (updated.isEmpty()) "No supported completed games found." else ""
                } else {
                    status = if (games.isEmpty()) "Unable to load games. $error" else "Offline · playing saved games"
                }
                invalidate()
            }
        }
    }

    private fun startGame() {
        board.loadFromFen("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1")
        moveIndex = 0
        moving = null
        resultUntil = 0
        nextMoveAt = SystemClock.uptimeMillis() + 2000
    }

    private val tick = object : Runnable {
        override fun run() {
            if (!attached) return
            val now = SystemClock.uptimeMillis()
            if (games.isNotEmpty()) {
                val game = games[gameIndex]
                val active = moving
                if (active != null && now - animationAt >= 350) {
                    if (!board.doMove(active, true)) {
                        Log.e(TAG, "Invalid replay move: $active")
                        status = "This game could not be replayed."
                        resultUntil = now + 3000
                    }
                    moving = null
                }
                if (moving == null && resultUntil == 0L && now >= nextMoveAt) {
                    if (moveIndex >= game.moves.size) {
                        resultUntil = now + 3000
                    } else {
                        val move = game.moves[moveIndex++]
                        moving = move
                        val piece = board.getPiece(move.from)
                        capture = board.getPiece(move.to) != Piece.NONE ||
                            (piece.pieceType == PieceType.PAWN && move.from.file != move.to.file)
                        ownerCapture = (piece.pieceSide == Side.WHITE) == username.equals(game.white, true)
                        animationAt = now
                        nextMoveAt = now + 2000
                        if (!preferences.getBoolean("animation", true)) animationAt -= 350
                    }
                } else if (resultUntil != 0L && now >= resultUntil) {
                    gameIndex++
                    if (gameIndex >= games.size) {
                        gameIndex = 0
                        refresh(true)
                    }
                    startGame()
                }
            }
            invalidate()
            handler.postDelayed(this, 33)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val landscape = width > height
        val rw = if (landscape) 1920f else 1080f
        val rh = if (landscape) 1080f else 1920f
        val scale = min(width / rw, height / rh)
        val wall = System.currentTimeMillis()
        val minute = wall / 60000
        val density = resources.displayMetrics.density
        canvas.save()
        canvas.translate((width - rw * scale) / 2f, (height - rh * scale) / 2f)
        canvas.scale(scale, scale)
        canvas.translate(burnInOffset(minute, wall % 60000, 37, 24 * density / scale),
            burnInOffset(minute, wall % 60000, 23, 16 * density / scale))
        val boardSize = if (landscape) 770f else 720f
        val bx = if (landscape) 175f else 180f
        val by = if (landscape) 145f else 120f
        if (games.isNotEmpty()) drawBoard(canvas, games[gameIndex], bx, by, boardSize)
        else text(canvas, status, rw / if (landscape) 3.4f else 2f, if (landscape) 530f else 550f,
            34f, 0xff888888.toInt(), Paint.Align.CENTER, Typeface.DEFAULT)
        val date = Date(wall)
        val hour = SimpleDateFormat("HH", Locale.getDefault()).format(date)
        val minuteText = SimpleDateFormat("mm", Locale.getDefault()).format(date)
        val cx = if (landscape) 1360f else 540f
        if (currentHour == null) {
            previousHour = hour
            currentHour = hour
            previousMinute = minuteText
            currentMinute = minuteText
        } else if (hour != currentHour || minuteText != currentMinute) {
            previousHour = currentHour
            previousMinute = currentMinute
            currentHour = hour
            currentMinute = minuteText
            clockChangedAt = SystemClock.uptimeMillis()
        }
        val fade = min(1f, (SystemClock.uptimeMillis() - clockChangedAt) / 800f)
        drawDigits(canvas, previousHour!!, currentHour!!, cx, if (landscape) 455f else 1330f, if (landscape) 530f else 500f, fade)
        drawDigits(canvas, previousMinute!!, currentMinute!!, cx, if (landscape) 916f else 1770f, if (landscape) 530f else 500f, fade)
        if (preferences.getBoolean("show_date", true)) {
            text(canvas, SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(date).uppercase(Locale.getDefault()),
                cx, if (landscape) 996f else 1870f, 42f, 0xff888888.toInt(), Paint.Align.CENTER, Typeface.DEFAULT)
        }
        canvas.restore()
    }

    private fun drawBoard(canvas: Canvas, game: ChessRepository.Game, x: Float, y: Float, size: Float) {
        val whiteBottom = username.equals(game.white, true)
        val cell = size / 8
        val dim = 0.90 + 0.10 * cos(System.currentTimeMillis() * PI * 2 / 120000.0)
        canvas.saveLayerAlpha(x, y, x + size, y + size, (dim * 255).toInt())
        val active = moving
        for (row in 0..7) for (col in 0..7) {
            val file = if (whiteBottom) col else 7 - col
            val rank = if (whiteBottom) 7 - row else row
            val square = Square.squareAt(rank * 8 + file)
            paint.color = if ((row + col) % 2 == 0) 0xff626262.toInt() else 0xff353535.toInt()
            if (active != null && capture && square == active.to) {
                paint.color = if (ownerCapture) 0xff648978.toInt() else 0xff956b6b.toInt()
            }
            canvas.drawRect(x + col * cell, y + row * cell, x + (col + 1) * cell, y + (row + 1) * cell, paint)
            val piece = board.getPiece(square)
            if (piece != Piece.NONE && (active == null || square != active.from)) {
                drawPiece(canvas, piece, x + (col + .5f) * cell, y + (row + .5f) * cell, cell)
            }
        }
        if (active != null) {
            var progress = min(1f, (SystemClock.uptimeMillis() - animationAt) / 350f)
            progress = 1 - (1 - progress) * (1 - progress)
            val fromX = squareX(active.from, whiteBottom)
            val toX = squareX(active.to, whiteBottom)
            val fromY = squareY(active.from, whiteBottom)
            val toY = squareY(active.to, whiteBottom)
            drawPiece(canvas, board.getPiece(active.from), x + (fromX + (toX - fromX) * progress + .5f) * cell,
                y + (fromY + (toY - fromY) * progress + .5f) * cell, cell)
        }
        canvas.restore()
        text(canvas, if (whiteBottom) game.black else game.white, x, y - 25, 30f, 0xff999999.toInt(), Paint.Align.LEFT, Typeface.DEFAULT)
        text(canvas, if (whiteBottom) game.white else game.black, x, y + size + 45, 30f, 0xff999999.toInt(), Paint.Align.LEFT, Typeface.DEFAULT)
        if (resultUntil != 0L) text(canvas, game.result, x + size, y + size + 45, 30f, 0xffcccccc.toInt(), Paint.Align.RIGHT, Typeface.DEFAULT_BOLD)
        if (status.isNotEmpty()) text(canvas, status, x, y + size + 85, 24f, 0xff888888.toInt(), Paint.Align.LEFT, Typeface.DEFAULT)
    }

    private fun squareX(square: Square, whiteBottom: Boolean): Int =
        if (whiteBottom) square.ordinal % 8 else 7 - square.ordinal % 8
    private fun squareY(square: Square, whiteBottom: Boolean): Int =
        if (whiteBottom) 7 - square.ordinal / 8 else square.ordinal / 8

    private fun drawPiece(canvas: Canvas, piece: Piece, x: Float, y: Float, cell: Float) {
        paint.typeface = Typeface.DEFAULT
        paint.textSize = cell * .77f
        paint.textAlign = Paint.Align.CENTER
        val white = piece.pieceSide == Side.WHITE
        val glyph = Piece.make(Side.BLACK, piece.pieceType).fanSymbol
        paint.color = if (white) 0xff222222.toInt() else 0xffdddddd.toInt()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = cell * .035f
        canvas.drawText(glyph, x, y - (paint.ascent() + paint.descent()) / 2, paint)
        paint.color = if (white) 0xfff4f4f4.toInt() else 0xff171717.toInt()
        paint.style = Paint.Style.FILL
        canvas.drawText(glyph, x, y - (paint.ascent() + paint.descent()) / 2, paint)
    }

    private fun drawDigits(canvas: Canvas, previous: String, current: String, x: Float, baseline: Float, size: Float, fade: Float) {
        val halfCell = size * .3f
        for (index in 0..1) {
            val digitX = x + if (index == 0) -halfCell else halfCell
            val before = previous[index]
            val after = current[index]
            if (before != after && fade < 1) {
                text(canvas, before.toString(), digitX, baseline, size,
                    Color.argb(((1 - fade) * 255).toInt(), 204, 204, 204), Paint.Align.CENTER, clockTypeface)
            }
            text(canvas, after.toString(), digitX, baseline, size,
                Color.argb(if (before == after) 255 else (fade * 255).toInt(), 204, 204, 204), Paint.Align.CENTER, clockTypeface)
        }
    }

    private fun text(canvas: Canvas, value: String, x: Float, y: Float, size: Float, color: Int, align: Paint.Align, typeface: Typeface) {
        paint.style = Paint.Style.FILL
        paint.color = color
        paint.typeface = typeface
        paint.textSize = size
        paint.textAlign = align
        canvas.drawText(value, x, y, paint)
    }

    companion object {
        private const val TAG = "ReplayView"
        fun burnInOffset(minute: Long, elapsed: Long, period: Long, amplitude: Float): Float {
            val fraction = (elapsed / 3000f).coerceIn(0f, 1f)
            val eased = (1 - cos(PI * fraction)) / 2
            val previous = sin(2 * PI * ((minute - 1) % period) / period)
            val current = sin(2 * PI * (minute % period) / period)
            return ((previous + (current - previous) * eased) * amplitude).toFloat()
        }
    }
}
