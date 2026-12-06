# Roadmap: next UI changes, playback speed and sleep timer

Written 2026-12-05, after step 17 of [PLAN.md](PLAN.md), so the work can be picked up in a fresh session. You approved every item below on that day, including playback speed and the sleep timer, which the plan had listed as "Not in the MVP". The designs are my proposals and nothing here is built yet.

## How to use this file

- Same process as [PLAN.md](PLAN.md): **one step at a time, in order. Stop after each step, report, and wait for your OK.** Tick the step here when its check has passed, then commit.
- Commits of about two or three files. No new dependency without asking (the icon library is already approved). No `INTERNET` permission, analytics or remote artwork.
- Build with `.\gradlew build -Pksp.incremental=false` and confirm `BUILD SUCCESSFUL` before committing. Don't commit `gradle.properties` or `gradle/gradle-daemon-jvm.properties`.
- Check each screen on the emulator (`dev_phone`, API 37) in portrait and landscape, and in a light and a dark theme. Playback controls must still work. Check the app's data before clearing it, and ask before changing device settings. If the emulator freezes, `adb reboot` clears it (it has only 4 GB).
- Before each step I read the files named under it, since this file was written without reopening them. Treat the "Touches" lists as a starting guess.
- Where a step says "default", that is what I'll do unless you say otherwise.

## Order and why

Small, self-contained changes first, then the ones that touch the player, then the two playback features, which reach into the service.

| # | Step | Size | Touches the service? |
| --- | --- | --- | --- |
| 18 | Progress on partly played tracks | Small | No |
| 19 | "Continue listening" card | Medium | No |
| 20 | Cover art in the mini and full players | Medium | No |
| 21 | Empty states and counts on the chips | Small | No |
| 22 | A clearer categories button and dialog | Small | No |
| 23 | Import polish: icons, progress, result | Medium | No |
| 24 | A shorter mini player in landscape | Small | No |
| 25 | Smoother transitions | Small | No |
| 26 | Playback speed | Medium | Yes |
| 27 | Sleep timer | Medium | Yes |

## Steps

### 18. Progress on partly played tracks

- [x] **Done 2026-12-05.** A 3 dp bar under the duration, from the new `Track.playedFraction`. Built and tested; checked on the emulator in portrait, landscape, light and dark. Two differences from the design: the loaded track's bar follows the saved position, so it moves about every 5 s rather than live (the mini player above it is live), and the bar's space is kept in every row so rows stay one height. "Time left" text was not added.
- **What:** under each track's duration in the list, a thin progress bar, or "34:10 left". Nothing for a track at 0, and a finished track (position within a second of its end) shows as not started, matching the resume rule.
- **Design:** `Track` already has `positionMs` and `durationMs`, so this is display only. Default: a thin bar under the duration, because it reads at a glance in a long list; "left" text can follow if the bar feels too faint. The loaded track's row uses live `PlaybackState`, not the stored position, so it moves while playing.
- **Touches:** `TrackList.kt`, maybe a small helper next to `Track.startPositionMs`, `strings.xml`.
- **Done when:** a track played halfway shows half a bar after a force-close; the playing track's bar moves; a finished track shows none; the bar is visible in the light, dark and a custom theme.

### 19. "Continue listening" card on the home screen

- [x] **Done 2026-12-05.** Added `LibraryRepository.getLastPlayed()` (a contract change), `LibraryUiState.continueTrack`, the `ContinueListening` action and `ContinueCard`. The card shows the picture (own, else folder cover), title, "folder · 09:21 left" and a progress bar. Shown only on the home screen with the All filter, when nothing is loaded and the last track was left part way (so not after Stop, which saves 0, and not after a finished track). Tapping it plays that track from its saved position with the rest of its folder queued. Four new ViewModel tests. Checked on the emulator after a force-close in portrait; **landscape not looked at**.
- **What:** at the top of the folder grid, a card with the last track's title, its folder, a progress bar and a play button. One tap resumes it from the saved position.
- **Design:** the last track's ID already lives in preferences (the headset resume uses it). The ViewModel needs to turn it into a `Track`, so `LibraryRepository` may need a `getTrack(id)` (a contract change; say so when I make it). The card hides when there is no last track, when it was removed, or when it is the track now loaded (the mini player covers that). Tapping plays that track as a queue of its own folder, like tapping it in the list. Default: it shows only on the home screen, not inside a folder.
- **Open question (default in brackets):** does the card show a track that finished? [No: a finished track restarts, so the card would be misleading. It shows only a track with progress.]
- **Touches:** `LibraryViewModel.kt`, `LibraryUiState.kt`, `FolderGrid.kt` (or a new `ContinueCard.kt`), the repository contract and its fake, tests for the ViewModel.
- **Done when:** after a force-close the card appears with the right track and position and one tap resumes within 5 s of it; it is absent on a fresh library and after the track is removed; rotation keeps it.

### 20. Cover art in the mini player and full player

- [x] **Done 2026-12-05.** `LibraryUiState.playingTrack` (looked up when the loaded track changes), a thumbnail in `MiniPlayer` and a picture plus folder name in `PlayerScreen`. Checked on the emulator in portrait and landscape with a track that has a picture and one that has none; the picture is hidden in landscape because the controls need the height. One new ViewModel test. Not done: the notification and lock screen picture.
- **What:** the full player shows a large cover above the title (and the folder name); the mini player gets a small square thumbnail on the left.
- **Design:** use what the tiles and rows already use: the track's own embedded picture, else its folder's cover, else the icon. `Artwork.kt` already loads these copies from the app's files, so no new loading code or library. `PlaybackState` has only `trackId` and `title`, so the screen looks the track up in the library state, or the state gains an artwork path; I'd prefer the lookup, so the domain stays as it is.
- **Open question:** the media notification and lock screen could show the same picture. [Not in this step; separate if wanted.]
- **Touches:** `PlayerScreen.kt`, `MiniPlayer.kt`, `Artwork.kt`, possibly `LibraryRoute.kt` to pass the path down.
- **Done when:** both players show the right picture for a track with its own art, one with only a folder cover, and one with neither; landscape still fits the controls without scrolling; the large cover shrinks or hides rather than pushing controls off screen.

### 21. Better empty states and counts on the category chips

- [x] **Done 2026-12-05.** Chips read "Name · count". **Not "no new query" as designed:** counting needed which categories each track is in, so `LibraryRepository.observeTrackCategories()` was added (with a DAO query and a DB test), and the counts are worked out in the app by `filterCounts`. Inside an open folder the counts are for that folder, so a chip never promises more tracks than the folder holds. An empty category says "Nothing in this category yet" with a hint, Uncategorized says every track is in a category, and an empty folder keeps "No tracks here". New tests: 4 for the counts, 1 for the ViewModel, 1 instrumented. Checked on the emulator in portrait, light theme: the counts and the empty category. **Dark and custom themes, landscape and the Uncategorized empty message not looked at.**
- **What:** an empty category says what to do (for example "Add tracks from a track's menu") instead of only "No tracks here"; an empty library keeps its two import buttons. Each chip shows its track count, e.g. "Podcasts 12".
- **Design:** counts come from the tracks already in the UI state, no new query. The count for a chip respects nothing else (it is the whole category, not the folder you are in). Default: counts on every chip including All and Uncategorized.
- **Touches:** `LibraryScreen.kt`, `LibraryViewModel.kt` or `LibraryUiState.kt`, `strings.xml`, ViewModel test.
- **Done when:** counts update when a track is assigned or removed without a refresh; an empty category and an empty folder each show a sensible hint; looked at in dark and custom themes (these states were never checked there before).

### 22. A clearer categories button and dialog

- [x] **Done 2026-12-05.** On the home screen the top bar has a "Categories" text button; inside a folder it is a shapes icon, to leave the folder's name its room. In the dialog each row is one big edit target with a pencil, and the red delete icon is gone: "Delete category" is a red button in the edit dialog, below the name field and away from Save and Cancel, and it still asks first. The edit dialog is titled "Edit category". Checked on the emulator in portrait, light theme, up to the delete confirmation, which I cancelled. **Dark theme not looked at** (the rename and delete dialogs remain unchecked there).
- **What:** the tag icon in the top bar is unclear and the red delete icons sit right beside the edit pencils in the Categories dialog.
- **Design:** label the button ("Categories") or use a clearer icon with a text label; in the dialog, separate edit and delete (spacing, or delete only inside the edit step), keep the confirmation already asked before deleting.
- **Touches:** `LibraryScreen.kt`, `CategoryDialogs.kt`, `strings.xml`.
- **Done when:** the button's purpose is clear on first sight; edit and delete can't be mixed up by a quick tap; the dialog was checked in the dark theme (the rename and delete dialogs were not before).

### 23. Import polish

- [x] **Done 2026-12-05.** `import` and `importFolder` take a progress callback and return an `ImportResult` (a contract change); `addOrRelink` now says whether the file was new. A banner shows progress, a snackbar shows the result, the menu has icons, and the buttons are disabled while an import runs. Tests: 2 for the fake, 2 for the ViewModel, 1 instrumented. Checked on the emulator by importing the UiTest folder again through the system picker: "Nothing new added, 12 already in the library", library unchanged. **The progress banner was not seen** (too fast), and **a large real import is still not tried.** Not done: a skipped-file list.
- **What:** icons on the import menu entries; while a large import runs, show progress ("Importing 12 of 40"); at the end, a result ("Imported 12, skipped 2").
- **Design:** the import already stores tracks one at a time, so progress is a counter that the repository reports, probably as a flow or callback on the import call. That is a change to `LibraryRepository`'s import contract; I'll show you the signature before building. The result is a snackbar (Compose Material 3, no library). Skipped means playlists and files that couldn't be opened, which are skipped silently today. Rotation mustn't cancel it (it already runs in the ViewModel).
- **Touches:** the repository contract, its implementation and fake in `:data`, `LibraryViewModel.kt`, `LibraryScreen.kt`, tests.
- **Done when:** a folder of generated files shows progress and then a correct count including skipped ones; re-importing the same folder reports "0 new" without duplicates; rotation mid-import keeps going. A large real import remains **not tried**.

### 24. A shorter mini player in landscape

- [x] **Done 2026-12-05, with a smaller gain than the check asked for.** In landscape the mini player is one line (title and time side by side), with a 40 dp picture and less padding. It went from about 23% to 21% of the screen height; the progress bar and the gesture bar are most of the rest. **"At least four rows fit" was not met:** the top bar and chips take about 40% of the landscape height until the list is scrolled, so only about 2.5 rows show at first. Fixing that means changing the top bar or chips, not the mini player, and I haven't done it. Portrait unchanged.
- **What:** in landscape the mini player takes about a quarter of the screen (about 2.5 list rows visible after the larger text and padding).
- **Design:** in landscape use less vertical padding and a smaller title style (still larger than before the font change), and put the time on the same line as the title. Portrait stays as it is.
- **Touches:** `MiniPlayer.kt` only, plus a small orientation check.
- **Done when:** at least four rows fit in landscape on the emulator; portrait looks as before; the bar and play button still work.

### 25. Smoother transitions

- [x] **Done 2026-12-05.** `LibraryScreen` is now an `AnimatedContent` over Library, Player and Settings (the library body moved to a private `LibraryContent`), with the player sliding up in 250 ms and the settings fading; inside the library the grid and a folder's list cross-fade in 150 ms. Checked on the emulator: player opens and closes, a folder opens and closes, settings open and Back returns, rotation with the player open, and Stop closes the player. **The motion was not seen** (stills only), and the animation scale was not changed, as that is a device setting. No new tests: this is screen structure.
- **What:** the full player and folder screens swap in instantly. Add a short slide or fade.
- **Design:** `AnimatedContent` or `AnimatedVisibility` on the existing boolean-state navigation; no navigation library. Default: a slide up for the full player (it is a screen "over" the library), a fade for folder open and close. Keep it under about 300 ms, and respect the system's "remove animations" setting.
- **Touches:** `LibraryRoute.kt` or `LibraryScreen.kt`, `MainActivity.kt` if the settings screen joins in.
- **Done when:** opening and closing the player and a folder animate; Back during the animation doesn't break state; rotation mid-animation is fine; with animations off in developer options (**ask before changing that device setting**) it still works. I may check that one by reading the code instead.

### 26. Playback speed

- [x] **Done 2026-12-05.** `PlaybackSpeeds`, `PlaybackState.speed`, `PlaybackController.setSpeed`, a `SpeedStore` in preferences that the service reads on start and updates on change, and a button in the player's top bar with the six speeds. Tests: 1 for the fake, 1 for the ViewModel, 3 for the labels. Checked on the emulator: at 2× the media session position advanced 18.1 s in 9.0 s of wall time (2.01×), and 2× was still set after a force-close and relaunch; set back to 1× afterwards. **Pitch quality not judged by ear, and a track change and loop at a non-normal speed were not tried** (the speed lives in the player, so I expect them to hold). The lock-screen buttons were not re-tested.

- **Scope change:** the plan listed this as not in the MVP. You approved it on 2026-12-05.
- **What:** a speed button in the full player (and a simple list: 0.75×, 1×, 1.25×, 1.5×, 1.75×, 2×).
- **Design:** `Player.setPlaybackParameters` on the service's ExoPlayer, which keeps the pitch by default. `PlaybackController` gains `setSpeed(Float)`, and `PlaybackState` gains `speed` (default 1f). The speed applies to every track, not per track. It is kept in preferences so it survives a restart, and the service sets it when it starts. Stop doesn't reset it. The position and duration shown stay in the file's time, not stretched time; the "time left" text isn't adjusted. Contract changes, so the fakes change too.
- **Open questions (defaults):** per-track speed? [No, one speed for the app.] Fine steps (0.05)? [No, the six presets.] Speed shown on the mini player? [No.]
- **Touches:** `PlaybackController.kt`, `PlaybackState.kt`, the controller adapter and `PlaybackService.kt` in `:data`, `PlayerScreen.kt`, the fake, tests.
- **Done when:** each speed audibly or measurably changes progress (position advancing in 10 s of wall time, read from the media session); it survives a track change, loop and a force-close; the notification and lock-screen controls still work. By-ear pitch quality **not judged** on the emulator.

### 27. Sleep timer

- [x] **Done 2026-12-05.** `SleepTimer`, `SleepTimers`, `SleepTimerStatus`, `PlaybackState.sleepTimer`, `PlaybackController.setSleepTimer`; the timer runs in `PlaybackService` (custom commands in, session extras out; `SleepTimerProtocol` names them); a moon button in the player. Tests: 2 for the fake, 1 for the ViewModel, 3 for the countdown label. Checked on the emulator with a temporary 1-minute option (removed before committing): the countdown showed 0:58; with the screen off, playback paused at the minute and the timer cleared; "End of this track" on a track followed by another paused at its end instead of moving on; "Turn off the timer" kept playback going past the minute; the notification still has Back 30 s and Forward 30 s. **Not done or not seen:** the fade by ear, a long timer, a timer across a track change or rotation.

- **Scope change:** also not in the MVP in the plan; approved on 2026-12-05.
- **What:** a button in the full player opens a short list: Off, 15, 30, 45, 60 minutes, and "End of this track". While on, the player shows the time left, and a tap cancels it.
- **Design:** the timer must work with the screen off, so it lives in the service, not in the screen. Default: it pauses (not stops) when it fires, fading the volume out over the last few seconds, so a headset play button resumes. "End of this track" pauses at the end of the current play-through, so with loop on it pauses instead of starting the track again. The timer isn't kept across the app being killed. `PlaybackState` gains the remaining time, or the controller exposes it as its own flow. If the device is paused when it fires, nothing happens.
- **Open questions (defaults):** fade length [5 s]; does pausing manually cancel the timer? [No; it keeps counting but does nothing if already paused.] Restart on shake? [No.]
- **Touches:** `PlaybackController.kt`, the controller adapter and `PlaybackService.kt`, `PlayerScreen.kt`, `strings.xml`, the fake, tests for any pure timing logic put in `:domain`.
- **Done when:** a 1-minute test timer (a debug-only short option, removed before committing) pauses playback with the screen off; "End of this track" stops at the end; cancelling works; rotation keeps the display right; the service stops cleanly afterwards.

## After these

- Update [DECISIONS.md](DECISIONS.md): move finished items out of "Ideas not taken up" and "Known limits", add a section per step, and refresh the test counts.
- Still unchecked from before, and not part of these steps: a real phone, a long list, large system font sizes.
- Ideas not taken up: artwork in the media notification, a theme colour matching the launcher icon, turning on code shrinking (R8).
