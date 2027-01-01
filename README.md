<p align="center">
  <img src="docs/images/tempo-logo.svg" alt="TEMPO logo" width="160">
</p>

<h1 align="center">TEMPO</h1>

> [!NOTE]
> This is just a fun side project I built for myself. It worked on my phone, but I can't guarantee it'll work on yours.
> I have no intention of formally supporting or maintaining this as a project or app.

## What is it

An android screensaver app I got GitHub Copilot to write the code for.
It replays your Chess.com games next to a clock.

- **Your last 20 games**, replayed move by move, one after another.
- **A result glow** around the board: green for a win, red for a loss, yellow for a draw.
- **A clock and optional date**, designed for both portrait and landscape.
- **[GothamChess](https://www.chess.com/member/gothamchess) by default**, until you enter your own username.

## Screensaver

These use GothamChess's games.

| State | Landscape | Portrait |
| --- | --- | --- |
| Replay | <img src="docs/images/screenshots/replay-landscape.png" alt="Game replaying in landscape" width="400"> | <img src="docs/images/screenshots/replay-portrait.png" alt="Game replaying in portrait" width="160"> |
| Win | <img src="docs/images/screenshots/win-landscape.png" alt="Won game with a green glow in landscape" width="400"> | <img src="docs/images/screenshots/win-portrait.png" alt="Won game with a green glow in portrait" width="160"> |
| Loss | <img src="docs/images/screenshots/loss-landscape.png" alt="Lost game with a red glow in landscape" width="400"> | <img src="docs/images/screenshots/loss-portrait.png" alt="Lost game with a red glow in portrait" width="160"> |
| Draw | <img src="docs/images/screenshots/draw-landscape.png" alt="Drawn game with a yellow glow in landscape" width="400"> | <img src="docs/images/screenshots/draw-portrait.png" alt="Drawn game with a yellow glow in portrait" width="160"> |

## App

<img src="docs/images/screenshots/app-games.png" alt="TEMPO app showing GothamChess's recent games" width="240">

Enter a Chess.com username and tap **Load** to see the games that were fetched. Tap a game to preview it.
Settings let you show or hide the date, brighten the display and choose the orientation.

## Install

Open the project in Android Studio and run it on a phone with Android 7.0 or newer, or run `./gradlew installDebug`.
Then tap **Set as screensaver** and pick TEMPO.

## Credits

- Chess pieces by Colin M.L. Burnett, used under the [BSD license](app/src/main/assets/cburnett_pieces_LICENSE.txt).
- [Outfit](app/src/main/assets/outfit_OFL.txt) font, used under the SIL Open Font License.
- Move handling by [chesslib](https://github.com/bhlangonijr/chesslib).
- Games come from the [Chess.com public API](https://www.chess.com/news/view/published-data-api).

TEMPO is not affiliated with Chess.com or GothamChess.
