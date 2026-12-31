package com.example.tempo

import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.bhlangonijr.chesslib.Board
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        enableEdgeToEdge()
        val preferences = getSharedPreferences(ChessRepository.PREFS, MODE_PRIVATE)
        setContent {
            TempoTheme {
                var settingsOpen by rememberSaveable { mutableStateOf(false) }
                BackHandler(enabled = settingsOpen) { settingsOpen = false }
                if (settingsOpen) SettingsScreen(preferences) { settingsOpen = false }
                else HomeScreen(preferences) { settingsOpen = true }
            }
        }
    }

    companion object {
        fun orientation(prefs: SharedPreferences): Int = when (prefs.getInt("orientation", 0)) {
            1 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            2 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
}

private data class Library(val games: List<ChessRepository.Game>, val loading: Boolean, val error: String? = null)

@Composable
private fun HomeScreen(preferences: SharedPreferences, onSettings: () -> Unit) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val repository = remember(context) { ChessRepository(context) }
    val renderer = remember(context) { BoardRenderer(context) }
    var username by remember { mutableStateOf(ChessRepository.username(preferences)) }
    var input by rememberSaveable { mutableStateOf(username) }
    var invalid by rememberSaveable { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var library by remember { mutableStateOf(Library(emptyList(), true)) }

    fun select(name: String) {
        val trimmed = name.trim()
        invalid = !trimmed.matches(Regex("[A-Za-z0-9_-]{1,25}"))
        if (invalid) return
        preferences.edit().putString("username", trimmed).apply()
        input = trimmed
        username = trimmed
        attempt++
        focus.clearFocus()
    }

    LaunchedEffect(username, attempt) {
        library = Library(emptyList(), true)
        val cached = withContext(Dispatchers.IO) { repository.cached(username) }
        library = Library(cached, true)
        library = try {
            Library(withContext(Dispatchers.IO) { repository.refresh(username) }, false)
        } catch (e: IOException) {
            Log.w("MainActivity", "Unable to load games", e)
            Library(cached, false, e.message)
        } catch (e: JSONException) {
            Log.w("MainActivity", "Unable to parse games", e)
            Library(cached, false, e.message)
        }
    }

    fun preview(gameId: String? = null) = context.startActivity(
        Intent(context, PreviewActivity::class.java).putExtra(PreviewActivity.EXTRA_GAME, gameId))

    // On short (landscape phone) screens a fixed header and button bar would hide the games,
    // so the header scrolls with the list and carries the buttons.
    val short = LocalConfiguration.current.screenHeightDp < 500
    val actions: @Composable (Modifier) -> Unit = { modifier ->
        OutlinedButton(onClick = {
            val intent = Intent(Settings.ACTION_DREAM_SETTINGS)
            context.startActivity(
                if (intent.resolveActivity(context.packageManager) != null) intent else Intent(Settings.ACTION_SETTINGS))
        }, modifier = modifier.height(48.dp)) { Text("Set as screensaver", maxLines = 1) }
        Button(onClick = { preview() }, modifier = modifier.height(48.dp)) { Text("Preview") }
    }
    val header: @Composable () -> Unit = {
        Column {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("TEMPO", Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium, letterSpacing = 4.sp)
                if (short) actions(Modifier)
                SettingsIconButton(onSettings)
            }
            HorizontalDivider(color = Divider)
        }
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp)) {
        if (!short) header()
        LazyVerticalGrid(
            columns = GridCells.Adaptive(320.dp),
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (short) item(span = { GridItemSpan(maxLineSpan) }) { header() }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.padding(top = 16.dp)) {
                    Text("Whose games?", style = MaterialTheme.typography.titleLarge)
                    Row(Modifier.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChessRepository.PRESETS.forEach { (label, name) ->
                            FilterChip(selected = username.equals(name, true), onClick = { select(name) },
                                label = { Text(label) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = input,
                            onValueChange = { input = it; invalid = false },
                            modifier = Modifier.weight(1f),
                            label = { Text("Chess.com username") },
                            singleLine = true,
                            isError = invalid,
                            supportingText = if (invalid) ({ Text("Enter a valid Chess.com username.") }) else null,
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false,
                                keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { select(input) }),
                        )
                        Spacer(Modifier.width(12.dp))
                        Button(onClick = { select(input) }, modifier = Modifier.padding(top = 6.dp).height(52.dp),
                            shape = RoundedCornerShape(14.dp)) { Text("Load") }
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.padding(top = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Recent games", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                        if (library.loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        else Text("${library.games.size} fetched", color = Secondary,
                            style = MaterialTheme.typography.bodyMedium)
                    }
                    library.error?.let {
                        Text(if (library.games.isEmpty()) it else "$it Showing saved games.",
                            color = LossColor, style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { attempt++ }) { Text("Try again") }
                    }
                    if (!library.loading && library.error == null && library.games.isEmpty()) {
                        Text("No supported completed games found.", color = Secondary,
                            style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            items(library.games, key = { it.id }) { game -> GameCard(game, username, renderer) { preview(game.id) } }
            item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(4.dp)) }
        }
        if (!short) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                actions(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun GameCard(game: ChessRepository.Game, username: String, renderer: BoardRenderer, onClick: () -> Unit) {
    val finalPosition = remember(game.id) { Board().apply { game.moves.forEach { doMove(it, true) } } }
    val playsWhite = game.white.equals(username, ignoreCase = true)
    val opponent = if (playsWhite) game.blackPlayer else game.whitePlayer
    val (outcome, outcomeColor) = when (game.outcome(username)) {
        ChessRepository.Outcome.WIN -> "Won" to WinColor
        ChessRepository.Outcome.LOSS -> "Lost" to LossColor
        ChessRepository.Outcome.DRAW -> "Draw" to Foreground
    }
    val details = listOfNotNull(
        game.timeClass.replaceFirstChar { it.uppercase() }.takeIf { it.isNotEmpty() },
        "${(game.moves.size + 1) / 2} moves",
        game.endTime.takeIf { it > 0 }?.let { SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(it * 1000)) },
    ).joinToString(" · ")
    Surface(onClick = onClick, color = Card, shape = RoundedCornerShape(18.dp), border = CardBorder) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(96.dp).clip(RoundedCornerShape(8.dp))) {
                drawIntoCanvas { renderer.draw(it.nativeCanvas, finalPosition, playsWhite, 0f, 0f, size.width) }
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text("vs ${opponent.name}", style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(listOfNotNull(opponent.rating.takeIf { it > 0 }?.toString(),
                    if (playsWhite) "as White" else "as Black").joinToString(" · "),
                    color = Secondary, style = MaterialTheme.typography.bodySmall)
                Text(details, color = Secondary, style = MaterialTheme.typography.bodySmall)
            }
            Text(outcome, Modifier.padding(start = 8.dp), color = outcomeColor,
                style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun SettingsScreen(preferences: SharedPreferences, onBack: () -> Unit) {
    var showDate by remember { mutableStateOf(preferences.getBoolean("show_date", true)) }
    var bright by remember { mutableStateOf(preferences.getBoolean("bright", false)) }
    var orientation by remember { mutableIntStateOf(preferences.getInt("orientation", 0)) }

    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            BackIconButton(onBack)
            Text("Settings", style = MaterialTheme.typography.titleLarge)
        }
        HorizontalDivider(color = Divider)
        ToggleRow("Show date", showDate) {
            showDate = it
            preferences.edit().putBoolean("show_date", it).apply()
        }
        ToggleRow("Bright screensaver", bright) {
            bright = it
            preferences.edit().putBoolean("bright", it).apply()
        }
        Text("Orientation", Modifier.padding(top = 20.dp, bottom = 4.dp), style = MaterialTheme.typography.bodyLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Follow device", "Portrait", "Landscape").forEachIndexed { index, label ->
                FilterChip(selected = orientation == index, onClick = {
                    orientation = index
                    preferences.edit().putInt("orientation", index).apply()
                }, label = { Text(label) })
            }
        }
    }
}

@Composable
private fun ToggleRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.height(72.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onChange)
    }
    HorizontalDivider(color = Divider)
}

@Composable
private fun BackIconButton(onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = "Back" }) {
        Canvas(Modifier.size(24.dp)) {
            val stroke = 2.dp.toPx()
            drawLine(Foreground, Offset(size.width * .65f, size.height * .15f), Offset(size.width * .3f, size.height * .5f), stroke)
            drawLine(Foreground, Offset(size.width * .3f, size.height * .5f), Offset(size.width * .65f, size.height * .85f), stroke)
        }
    }
}

@Composable
private fun SettingsIconButton(onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = "Settings" }) {
        Canvas(Modifier.size(24.dp)) {
            val stroke = 2.dp.toPx()
            val radius = size.width * .13f
            for ((x, y) in listOf(.35f to .32f, .68f to .68f)) {
                drawLine(Foreground, Offset(0f, size.height * y), Offset(size.width, size.height * y), stroke)
                drawCircle(Color.Black, radius + stroke, Offset(size.width * x, size.height * y))
                drawCircle(Foreground, radius, Offset(size.width * x, size.height * y), style = Stroke(stroke))
            }
        }
    }
}
