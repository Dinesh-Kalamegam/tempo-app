package com.example.tempo

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Build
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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

internal class ReplayView(context: Context, private val startGameId: String? = null) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val handler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()
    private val repository = ChessRepository(context)
    private val preferences = context.getSharedPreferences(ChessRepository.PREFS, Context.MODE_PRIVATE)
    private val clockTypeface = outfit(context, 700, Typeface.BOLD)
    private val dateTypeface = outfit(context, 500, Typeface.NORMAL)
    private val calendarIcon = requireNotNull(context.getDrawable(R.drawable.ic_calendar)).mutate()
    private val renderer = BoardRenderer(context)
    private val glyphBounds = Rect()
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
        username = ChessRepository.username(preferences)
        games = repository.cached(username)
        gameIndex = startIndex(games.map { it.id }, startGameId, preferences.getString("last_game", null))
        if (games.isNotEmpty()) startGame()
        refresh(false)
        handler.post(tick)
    }

    override fun onDetachedFromWindow() {
        attached = false
        handler.removeCallbacksAndMessages(null)
        executor.shutdownNow()
        super.onDetachedFromWindow()
    }

    private fun refresh(atLoop: Boolean) {
        if (refreshing) return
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
        preferences.edit().putString("last_game", games[gameIndex].id).apply()
    }

    private val tick = object : Runnable {
        override fun run() {
            if (!attached) return
            val now = SystemClock.uptimeMillis()
            if (games.isNotEmpty()) {
                val game = games[gameIndex]
                val active = moving
                if (active != null && now - animationAt >= MOVE_MILLIS) {
                    if (!board.doMove(active, true)) {
                        Log.e(TAG, "Invalid replay move: $active")
                        status = "This game could not be replayed."
                        resultUntil = now + 3000
                    }
                    moving = null
                }
                if (moving == null && resultUntil == 0L && now >= nextMoveAt) {
                    if (moveIndex >= game.moves.size) {
                        resultUntil = now + RESULT_MILLIS
                    } else {
                        val move = game.moves[moveIndex++]
                        moving = move
                        val piece = board.getPiece(move.from)
                        capture = board.getPiece(move.to) != Piece.NONE ||
                            (piece.pieceType == PieceType.PAWN && move.from.file != move.to.file)
                        ownerCapture = (piece.pieceSide == Side.WHITE) == username.equals(game.white, true)
                        animationAt = now
                        nextMoveAt = now + 2000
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
        val scale = min(width / if (landscape) 1920f else 1080f, height / if (landscape) 1080f else 1920f)
        // Layout covers the whole screen in reference units, not just a centred 16:9 area.
        val screenWidth = width / scale
        val screenHeight = height / scale
        val wall = System.currentTimeMillis()
        val minute = wall / 60000
        val density = resources.displayMetrics.density
        canvas.save()
        canvas.scale(scale, scale)
        canvas.translate(burnInOffset(minute, wall % 60000, 37, 24 * density / scale),
            burnInOffset(minute, wall % 60000, 23, 16 * density / scale))
        val clockSize = if (landscape) 530f else 500f
        paint.typeface = clockTypeface
        paint.textSize = clockSize
        paint.getTextBounds("0", 0, 1, glyphBounds)
        val digitHeight = glyphBounds.height().toFloat()
        val layout = if (landscape) {
            // Equal space left of the board, between board and clock, and right of the clock.
            // The board lines up with the top of the hour and the bottom of the minutes.
            val offset = (screenHeight - 1080f) / 2
            val hours = 485f + offset
            val minutes = 946f + offset
            val boardSize = minutes - (hours - digitHeight)
            // Visible ink of two digits, not their advance widths, so the gaps look equal.
            val clockWidth = clockSize * .6f + glyphBounds.width()
            val gap = (screenWidth - boardSize - clockWidth) / 3
            Layout(gap, hours - digitHeight, boardSize, gap * 2 + boardSize + clockWidth / 2,
                hours, minutes, 1026f + offset, 1026f + offset)
        } else {
            // Equal space above the board, between board and clock, and below the date.
            val clockHeight = digitHeight + 540f
            val boardSize = min(840f, screenHeight - clockHeight - 140f - 180f)
            val gap = (screenHeight - clockHeight - boardSize - 140f) / 3
            val boardTop = gap + 70f
            val hours = boardTop + boardSize + 70f + gap + digitHeight
            Layout((screenWidth - boardSize) / 2, boardTop, boardSize, screenWidth / 2,
                hours, hours + 440f, hours + 540f, boardTop + boardSize + 55f)
        }
        if (games.isNotEmpty()) drawGame(canvas, games[gameIndex], layout)
        else text(canvas, status, layout.boardLeft + layout.boardSize / 2, layout.boardTop + layout.boardSize / 2,
            34f, 0xff888888.toInt(), Paint.Align.CENTER, Typeface.DEFAULT)
        val date = Date(wall)
        val hour = SimpleDateFormat("HH", Locale.getDefault()).format(date)
        val minuteText = SimpleDateFormat("mm", Locale.getDefault()).format(date)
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
        drawDigits(canvas, previousHour!!, currentHour!!, layout.clockCenter, layout.hourBaseline, clockSize, fade)
        drawDigits(canvas, previousMinute!!, currentMinute!!, layout.clockCenter, layout.minuteBaseline, clockSize, fade)
        if (preferences.getBoolean("show_date", true)) drawDate(canvas, date, layout.clockCenter, layout.dateBaseline)
        canvas.restore()
    }

    private fun drawDate(canvas: Canvas, date: Date, center: Float, baseline: Float) {
        val value = SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(date).uppercase(Locale.getDefault())
        paint.typeface = dateTypeface
        paint.textSize = 42f
        paint.letterSpacing = 8f / 42f
        // Icon (34) and gap (16) precede the text; the trailing letter space is not visible.
        val left = center - (34f + 16f + paint.measureText(value) - 8f) / 2
        calendarIcon.setBounds(left.toInt(), (baseline - 35f).toInt(), (left + 34f).toInt(), (baseline - 1f).toInt())
        calendarIcon.draw(canvas)
        text(canvas, value, left + 50f, baseline, 42f, 0xff777777.toInt(), Paint.Align.LEFT, dateTypeface)
        paint.letterSpacing = 0f
    }

    private fun drawGame(canvas: Canvas, game: ChessRepository.Game, layout: Layout) {
        val x = layout.boardLeft
        val y = layout.boardTop
        val size = layout.boardSize
        val whiteBottom = username.equals(game.white, true)
        val cell = size / 8
        val dim = 0.90 + 0.10 * cos(System.currentTimeMillis() * PI * 2 / 120000.0)
        canvas.saveLayerAlpha(x, y, x + size, y + size, (dim * 255).toInt())
        val active = moving
        val slides = active?.let { slides(it) }.orEmpty()
        renderer.draw(canvas, board, whiteBottom, x, y, size,
            highlight = if (capture) active?.to else null,
            highlightColor = if (ownerCapture) 0xff648978.toInt() else 0xff956b6b.toInt(),
            hidden = slides.mapTo(HashSet()) { it.first })
        if (slides.isNotEmpty()) {
            var progress = min(1f, (SystemClock.uptimeMillis() - animationAt) / MOVE_MILLIS.toFloat())
            progress = 1 - (1 - progress) * (1 - progress)
            for ((from, to) in slides) {
                val fromX = squareX(from, whiteBottom)
                val fromY = squareY(from, whiteBottom)
                renderer.drawPiece(canvas, board.getPiece(from),
                    x + (fromX + (squareX(to, whiteBottom) - fromX) * progress) * cell,
                    y + (fromY + (squareY(to, whiteBottom) - fromY) * progress) * cell, cell)
            }
        }
        canvas.restore()
        if (resultUntil != 0L && moveIndex >= game.moves.size) drawResultGlow(canvas, game, x, y, size)
        val bottomName = layout.bottomNameBaseline
        text(canvas, if (whiteBottom) game.black else game.white, x, y - 24, 32f, 0xff999999.toInt(), Paint.Align.LEFT, dateTypeface)
        text(canvas, if (whiteBottom) game.white else game.black, x, bottomName, 32f, 0xff999999.toInt(), Paint.Align.LEFT, dateTypeface)
        if (resultUntil != 0L) text(canvas, game.result, x + size, bottomName, 32f, 0xffcccccc.toInt(), Paint.Align.RIGHT, clockTypeface)
        if (status.isNotEmpty()) text(canvas, status, x, bottomName + 40, 24f, 0xff888888.toInt(), Paint.Align.LEFT, dateTypeface)
    }

    /** A soft outline around the finished board: green for a win, red for a loss, yellow for a draw. */
    private fun drawResultGlow(canvas: Canvas, game: ChessRepository.Game, x: Float, y: Float, size: Float) {
        val color = when (game.outcome(username)) {
            ChessRepository.Outcome.WIN -> 0x6fbf94
            ChessRepository.Outcome.LOSS -> 0xc97a7a
            ChessRepository.Outcome.DRAW -> 0xd2b464
        }
        val shownFor = SystemClock.uptimeMillis() - (resultUntil - RESULT_MILLIS)
        val fade = (shownFor / 1000f).coerceIn(0f, 1f)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = GLOW_STEP
        // Stacked rings instead of a blur, which hardware canvases lack before Android 9.
        for (ring in 0 until GLOW_RINGS) {
            val strength = 1f - ring / GLOW_RINGS.toFloat()
            val alpha = if (ring < 2) 220 else (110 * strength * strength).toInt()
            paint.color = color or ((alpha * fade).toInt() shl 24)
            val out = GLOW_STEP * (ring + .5f)
            canvas.drawRoundRect(x - out, y - out, x + size + out, y + size + out, out, out, paint)
        }
        paint.style = Paint.Style.FILL
    }

    /** Squares a move travels between: one pair, or two when castling so the rook slides too. */
    private fun slides(move: Move): List<Pair<Square, Square>> {
        val from = move.from.ordinal
        val step = move.to.ordinal - from
        if (board.getPiece(move.from).pieceType != PieceType.KING || abs(step) != 2) {
            return listOf(move.from to move.to)
        }
        val rookFrom = Square.squareAt(from / 8 * 8 + if (step > 0) 7 else 0)
        return listOf(move.from to move.to, rookFrom to Square.squareAt(from + step / 2))
    }

    private fun squareX(square: Square, whiteBottom: Boolean): Int =
        if (whiteBottom) square.ordinal % 8 else 7 - square.ordinal % 8
    private fun squareY(square: Square, whiteBottom: Boolean): Int =
        if (whiteBottom) 7 - square.ordinal / 8 else square.ordinal / 8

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

    private class Layout(
        val boardLeft: Float, val boardTop: Float, val boardSize: Float, val clockCenter: Float,
        val hourBaseline: Float, val minuteBaseline: Float, val dateBaseline: Float, val bottomNameBaseline: Float,
    )

    companion object {
        private const val TAG = "ReplayView"
        private const val MOVE_MILLIS = 350L
        private const val RESULT_MILLIS = 6000L
        private const val GLOW_RINGS = 10
        private const val GLOW_STEP = 2.5f

        /** The requested game if any, otherwise the one after the last game shown. */
        fun startIndex(ids: List<String>, requested: String?, last: String?): Int {
            val index = ids.indexOf(requested)
            return when {
                index >= 0 -> index
                ids.isEmpty() -> 0
                else -> (ids.indexOf(last) + 1) % ids.size
            }
        }

        private fun outfit(context: Context, weight: Int, fallbackStyle: Int): Typeface =
            if (Build.VERSION.SDK_INT >= 26) {
                Typeface.Builder(context.assets, "outfit_variable.ttf")
                    .setFontVariationSettings("'wght' $weight").build()
            } else {
                Typeface.create(Typeface.createFromAsset(context.assets, "outfit_variable.ttf"), fallbackStyle)
            }

        fun burnInOffset(minute: Long, elapsed: Long, period: Long, amplitude: Float): Float {
            val fraction = (elapsed / 3000f).coerceIn(0f, 1f)
            val eased = (1 - cos(PI * fraction)) / 2
            val previous = sin(2 * PI * ((minute - 1) % period) / period)
            val current = sin(2 * PI * (minute % period) / period)
            return ((previous + (current - previous) * eased) * amplitude).toFloat()
        }
    }
}
