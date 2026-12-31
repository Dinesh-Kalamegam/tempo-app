package com.example.tempo

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.github.bhlangonijr.chesslib.move.MoveConversionException
import com.github.bhlangonijr.chesslib.move.MoveList
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

internal class ChessRepository(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    data class Player(val name: String, val rating: Int, val result: String)

    data class Game(
        val id: String, val whitePlayer: Player, val blackPlayer: Player, val result: String,
        val timeClass: String, val endTime: Long, val moves: MoveList,
    ) {
        val white get() = whitePlayer.name
        val black get() = blackPlayer.name

        fun outcome(username: String): Outcome {
            val playsWhite = white.equals(username, ignoreCase = true)
            val own = if (playsWhite) whitePlayer else blackPlayer
            val opponent = if (playsWhite) blackPlayer else whitePlayer
            return when {
                own.result == "win" -> Outcome.WIN
                opponent.result == "win" -> Outcome.LOSS
                else -> Outcome.DRAW
            }
        }
    }

    enum class Outcome { WIN, LOSS, DRAW }

    fun cached(username: String): List<Game> {
        if (!username.equals(preferences.getString("cache_user", ""), ignoreCase = true)) return emptyList()
        return try {
            val entries = JSONArray(preferences.getString("cache_games", "[]"))
            (0 until entries.length()).mapNotNull { parseGame(entries.getJSONObject(it)) }
        } catch (e: JSONException) {
            Log.e(TAG, "Cached games are invalid", e)
            emptyList()
        }
    }

    @Throws(IOException::class, JSONException::class)
    fun refresh(username: String): List<Game> {
        if (!username.matches(Regex("[A-Za-z0-9_-]{1,25}"))) throw IOException("Enter a valid Chess.com username.")
        val base = "https://api.chess.com/pub/player/${username.lowercase(Locale.ROOT)}"
        val archives = JSONObject(get("$base/games/archives")).getJSONArray("archives")
        val selected = JSONArray()
        val games = mutableListOf<Game>()
        for (month in archives.length() - 1 downTo 0) {
            if (games.size >= 20) break
            val archive = archives.getString(month)
            if (!archive.matches(Regex("https://api\\.chess\\.com/pub/player/[A-Za-z0-9_-]+/games/\\d{4}/\\d{2}"))) {
                throw IOException("Chess.com returned an invalid archive address.")
            }
            val entries = JSONObject(get(archive)).getJSONArray("games")
            for (index in entries.length() - 1 downTo 0) {
                if (games.size >= 20) break
                val entry = entries.getJSONObject(index)
                val game = parseGame(entry) ?: continue
                selected.put(entry)
                games.add(game)
            }
        }
        // A slow request for a previously selected player must not replace the current player's cache.
        if (username.equals(username(preferences), ignoreCase = true)) {
            preferences.edit().putString("cache_user", username).putString("cache_games", selected.toString()).apply()
        }
        return games
    }

    private fun parseGame(entry: JSONObject): Game? {
        if (entry.optString("rules") != "chess" || !entry.has("pgn")) return null
        val pgn = entry.getString("pgn")
        if (Regex("\\[(?:FEN|SetUp)\\s+\"[^\"]*\"\\]").containsMatchIn(pgn)) return null
        val moves = MoveList()
        try {
            moves.loadFromSan(cleanPgn(pgn))
        } catch (e: MoveConversionException) {
            Log.w(TAG, "Skipping game with unsupported moves", e)
            return null
        }
        if (moves.isEmpty()) return null
        val result = Regex("\\[Result\\s+\"([^\"]+)\"\\]").find(pgn)?.groupValues?.get(1) ?: "*"
        return Game(entry.optString("url", pgn), parsePlayer(entry.getJSONObject("white")),
            parsePlayer(entry.getJSONObject("black")), result, entry.optString("time_class"),
            entry.optLong("end_time"), moves)
    }

    private fun parsePlayer(player: JSONObject) =
        Player(player.getString("username"), player.optInt("rating"), player.optString("result"))

    private fun get(address: String): String {
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout = 15000
        connection.readTimeout = 15000
        connection.setRequestProperty("User-Agent", "TEMPO Android screensaver")
        connection.setRequestProperty("Accept", "application/json")
        try {
            val status = connection.responseCode
            if (status == 404) throw IOException("Chess.com could not find this username.")
            if (status != 200) throw IOException("Chess.com returned HTTP $status.")
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val PREFS = "tempo"
        private const val TAG = "ChessRepository"

        /** Label to Chess.com username. The first entry is used until the user picks one. */
        val PRESETS = listOf("Magnus" to "MagnusCarlsen", "Hikaru" to "Hikaru", "GothamChess" to "GothamChess")

        fun username(preferences: SharedPreferences): String =
            preferences.getString("username", null)?.trim()?.takeIf { it.isNotEmpty() } ?: PRESETS.first().second

        fun cleanPgn(pgn: String): String {
            val withoutHeaders = pgn.replace(Regex("(?m)^\\s*\\[[^\\r\\n]*\\]\\s*"), " ")
            val text = StringBuilder()
            var variation = 0
            var comment = false
            var lineComment = false
            for (char in withoutHeaders) {
                if (lineComment) { if (char == '\n') lineComment = false; continue }
                if (comment) { if (char == '}') comment = false; continue }
                when {
                    char == '{' -> comment = true
                    char == ';' -> lineComment = true
                    char == '(' -> variation++
                    char == ')' && variation > 0 -> variation--
                    variation == 0 -> text.append(char)
                }
            }
            return text.toString().replace(Regex("\\$\\d+"), " ")
                .replace(Regex("(?<!\\S)(?:1-0|0-1|1/2-1/2|\\*)(?!\\S)"), " ")
                .replace(Regex("[!?]+"), "").trim()
        }
    }
}
