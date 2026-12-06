# Decisions and challenges

State as of 2026-12-06 (the work was done on 2026-12-05), after step 17 of [PLAN.md](PLAN.md) and all ten steps (18–27) of [ROADMAP.md](ROADMAP.md).

## Where things stand

| Steps | State |
| --- | --- |
| 1–3, 5–17 | Done and ticked |
| 4 (playback service) | Built and checked on the emulator. **Real-phone check not run** |
| Device checks under "Testing" | **Not run** |
| UI pass: icons, player, dialogs, folder tiles | Done and checked on the emulator, light and dark themes |
| 14–17: color themes and the settings page | Done and checked on the emulator, including restart and rotation |
| Mini player progress bar, padding and text | Done and checked on the emulator, portrait and landscape, light and dark |
| 18: progress on partly played tracks | Done and checked on the emulator, portrait and landscape, light and dark |
| 19: "Continue listening" card | Done and checked on the emulator in portrait. Landscape not looked at |
| 20: cover art in both players | Done and checked on the emulator, portrait and landscape |
| 21: chip counts and empty states | Done and checked on the emulator in portrait, light theme |
| 22: categories button and dialog | Done and checked on the emulator in portrait, light theme |
| 23: import progress and result | Done. The result message was checked on the emulator; the progress banner was not seen (too fast) |
| 24: landscape mini player | Done and checked on the emulator. Smaller gain than hoped, see below |
| 25: transitions | Done. Navigation checked on the emulator; the motion itself was not seen (see below) |
| 26: playback speed | Done and checked on the emulator, including a restart. Pitch not judged by ear |
| 27: sleep timer | Done and checked on the emulator: countdown, pause with the screen off, end of track, cancel. The fade was not heard |

All checks so far ran on an emulator (API 37), mostly through scripted taps and generated test audio. Nothing has run on a physical phone.

Tests: 21 unit tests for the domain, 29 for `LibraryViewModel`, 4 for the folder tiles, 6 for the filter counts and filters, 3 for the speed labels, 3 for the sleep timer label, 3 for the error messages, 6 for the color schemes, 5 for color editing, 4 for `SettingsViewModel`, 17 instrumented database tests and 4 instrumented settings tests. The controller, service, file reading, library repository and Compose screens have no automated tests.

## Decisions you approved

| Decision | Why |
| --- | --- |
| Step 3 added permissions only; the `<service>` entry moved to step 4 | The class didn't exist yet, and lint was expected to fail on it |
| Room 3.0.3 rather than 2.8.5 | Current release, and a new project has nothing to migrate |
| Files with the same name and size are one track | A unique URI alone let the same file in twice |
| Emulator swipe lock switched on for the step 6 test, then off again | The lock screen was disabled |
| Carry on without the step 4 phone check | Only the emulator is available for now |
| Each track keeps its position when the queue moves to it, unlike the reference code | Moving on started it at 0 and overwrote the saved position |
| Icons from `material-icons-extended` | Replaces the text buttons |
| Home screen of folder tiles with local cover images, beyond the original MVP scope | Modelled on the Podcast Addict grid, with folders in place of podcasts |
| Settings page for the app's colors, beyond the original MVP scope | Seven presets, and a custom theme of two colors: accent and background |
| A Light, Dark or System switch | Added to the settings plan |
| A progress bar, more padding and larger text in the mini player | Asked for after step 17 |
| Ten more steps (18–27) in [ROADMAP.md](ROADMAP.md): partly played progress, a "Continue listening" card, cover art in both players, empty states and chip counts, a clearer categories button, import progress and result, a shorter landscape mini player, transitions, **playback speed and a sleep timer** | Approved 2026-12-05 after a second walkthrough. Speed and the timer were "Not in the MVP" in the plan, so this widens the scope. Same process: one step at a time, wait for your OK |

## Decisions I made

These weren't spelled out in the plan, so change any you disagree with.

### Project setup

- **Versions:** AGP 9.5.3, Gradle 9.9.3, Kotlin 2.5.0, KSP 2.3.15, Hilt 2.61, Compose BOM 2026.12.00, Media3 1.11.1, Room 3.0.3, coroutines 1.11.0.
- **`compileSdk` 37.1:** Compose 1.13 requires it. `targetSdk` is 37 and `minSdk` 26.
- **Package name:** `com.example.audioplayer`. Change it before any release.
- **Backup:** `allowBackup="false"`. On Android 12+ this covers cloud backup, not device-to-device transfer.
- **Commits:** one to three files each, apart from the initial project and one schema change with four.

### Contracts and tests

- The fakes live in `domain/src/testFixtures`, so `:app` tests can reuse them.
- `getTracks` promises no order; callers reorder by ID.

### Playback

- The in-memory library moved from step 4 to step 5, where it was first used. Room has since replaced it.
- **Stop ends the media session**, which the reference code didn't do. The controller disconnects, the service stops itself, and the next command reconnects. Loop resets after Stop.
- The lock screen has no Stop or Loop button, matching the reference code.

### Database

- Tracks are listed by title, ignoring case. This is also the queue order.
- The device's built-in SQLite is used, so no native libraries are added.
- The schema is exported to `data/schemas`. It changed in place at version 1, because nothing is released.
- ID lookups are split into batches of 900, below the query limit of older SQLite.

### Import

- Re-importing a file under a new URI moves the existing track to it, keeping position and categories.
- A file with an unknown size never matches another by name.
- Playlists are skipped. Unopenable files are skipped silently. Files with unreadable tags are still added.
- Read access is saved only for files that are stored.
- Tracks are stored one at a time, so a large import appears gradually.
- **`import` and `importFolder` now return an `ImportResult` and take a progress callback.** The result counts files added, already in the library and skipped. Skipped means a playlist, a file that cannot be opened, or one whose access could not be kept. A folder that cannot be opened at all returns zeros, shown as "No audio files found".
- While an import runs, a banner under the top bar says "Importing 12 of 40" with a bar, or "Looking for audio files…" while a folder is searched. Afterwards a snackbar says, for example, "Added 12 tracks, 2 already in the library, 1 skipped", or "Nothing new added, 12 already in the library".
- **One import at a time.** The import buttons are disabled while one runs, and a second request that gets through is ignored, not queued.
- The import menu has icons.

### Library screen

- The top bar has a categories button and a "+" import menu. An empty library also shows two import buttons.
- The category chips, and the top bar, scroll away to leave room in landscape.
- An empty library offers import. An empty folder says "No tracks here". An empty category says "Nothing in this category yet" and how to add tracks; an empty Uncategorized says every track is in a category. The others offer no import.
- **Added `observeTrackCategories()` to `LibraryRepository`**, for the chip counts. Each chip reads "Name · count". On the home screen the counts are for the whole library, and inside a folder for that folder, so a chip never promises more than the folder holds. They follow the library, not the selected filter.
- The loaded track is highlighted. Each row has a menu button; long-press still works.
- A track with saved progress shows a thin bar under its duration. A finished track shows none, as it restarts. On the loaded track the bar follows the saved position (about every 5 s), not live. Every row keeps room for the bar so rows stay one height.
- The queue is the open folder's list as shown when you tap. Changing the filter afterwards leaves the queue alone.
- Imports run in the ViewModel, so rotation doesn't cancel them (by design; not tested with a large import).
- The selected filter and the open folder survive rotation, not the process being killed.

### Continue card

- **Added `getLastPlayed()` to `LibraryRepository`.** The last track's ID lived only in preferences, so the ViewModel had no way to get the track.
- A "Continue listening" card sits above the folder tiles on the home screen, with the All filter. It appears only while nothing is loaded, so after a restart or a stop, but not while the mini player shows a track. A track left at its start or finished gets no card, so Stop clears it.
- Tapping it plays the track from its saved position with the other tracks of its folder queued, as if you had opened the folder and tapped it.
- The card is re-evaluated when the library changes, which includes each saved position.

### Folder tiles

- The home screen has a tile for each folder that holds audio, subfolders separately, by name. Files picked one at a time share an "Other files" tile.
- A tile shows `cover.jpg` or `folder.jpg` (also `.jpeg`, `.png`) from its folder, else a picture embedded in one of its tracks, else an icon. A track row shows only its own embedded picture.
- A category filter narrows both the tiles and the open folder. There is no list of every track, so a queue can't cross folders.
- Pictures are copied at import, at most 512 px, into the app's files. Unused copies are cleared after an import or a removal.
- A file imported again takes the new folder; picking it on its own leaves it in its folder. The same file in two folders is one track, in the folder imported last.
- Database version 2 adds the folder and picture columns, with a migration that keeps the library. Tracks imported before it show under "Other files" until their folder is imported again.
- A folder that loses its last track stays on screen as empty until you go back.

### Category management

- **Added `getCategoryIds(trackId)` to `LibraryRepository`.** The plan's contract had no way to show which categories a track is already in.
- Categories are created, edited and deleted from the "Categories" button in the top bar (a shapes icon inside a folder, where the folder's name needs the room). A track's menu offers only assigning and removing. Categories apply to tracks, not folders.
- In the Categories dialog a row has one action: tapping it opens "Edit category". The red delete icon beside the pencil was removed because the two were easy to mix up; "Delete category" is now in the edit dialog, apart from Save and Cancel.
- The name field takes focus when its dialog opens. Delete and Remove are red.
- Names are trimmed and must be unique, ignoring case. This is enforced in the app, not the database.
- Deleting a category and removing a track both ask first.
- Deleting the selected category switches the filter to All.
- **Removing the track that is playing doesn't stop it.** It stays queued until playback moves on or stops.

### Player

- A mini player (progress, title, time, play/pause) sits under the library while a track is loaded. Tapping it opens the full player.
- The mini player's progress bar is 6 dp, runs to the edges, and has a visible track in the outline color, with no gap or stop dot. The title is a larger, semibold style, with 24 dp padding on the left and 20 dp on the right. In landscape that took about 23% of the screen height, so in landscape it is now one line (title with the time beside it), with a 40 dp picture and 4 dp padding; it takes about 21%. Most of what is left is the progress bar and the system navigation bar, which stay. Portrait is as before.
- The full player is a screen over the library, not a bottom sheet or a navigation destination. The down arrow or Back returns. It slides up over the library in 250 ms and back down; the settings page fades in; the folder grid and a folder's list cross-fade in 150 ms. These are Compose's `AnimatedContent`, with no new library, and they follow the system animation scale. No navigation library was added.
- Stop closes the full player. Choosing a track from the list stays on the list.
- The title sits above; the seek bar and one row of controls sit low: loop, back 30 s, play or pause, forward 30 s, stop.
- Both players show the track's picture: its own, else its folder's cover, else a music-note icon. The mini player has a 48 dp thumbnail. The full player has a square picture up to 320 dp with the title and folder name under it. The picture is left out when less than 120 dp would fit, so in landscape the full player is as before plus the folder name.
- The loaded track is looked up in the library when it changes (`LibraryUiState.playingTrack`), so the picture is right even when the list on screen is filtered. `PlaybackState` is unchanged.
- Tapping the media notification opens the app where you left it. The service now sets a session activity from the app's launch intent.
- While the player is open, the library's scroll position is kept (by design; not tested with a long list).

### Playback speed

- **Added `setSpeed(Float)` to `PlaybackController` and `speed` to `PlaybackState`** (a contract change, beyond the original MVP scope; approved 2026-12-05).
- Six speeds, from 0.75× to 2×, in a button in the full player's top bar. ExoPlayer keeps the pitch.
- One speed for every track, kept in preferences (`SpeedStore`). The service applies it when it starts and saves any change, so it holds after Stop and after the app is closed. Stop doesn't reset it.
- The times shown are the file's own, not stretched, so at 2× the position runs twice as fast. The notification and lock screen have no speed control.

### Sleep timer

- **Added `setSleepTimer(SleepTimer?)` to `PlaybackController` and `sleepTimer` to `PlaybackState`** (beyond the original MVP scope; approved 2026-12-05).
- Options: 15, 30, 45 and 60 minutes, and the end of the current track, from a moon button in the full player's top bar. While one runs, the button shows the time left (or "End of track") and the list offers to turn it off.
- **It runs in the service**, so it works with the screen off. The controller starts and cancels it with custom session commands (`onConnect` now lists them) and reads it from the session extras, which hold the wall-clock time it fires.
- A timer in minutes **fades the volume out over the last 5 seconds and pauses**, not stops, so the headset's play button resumes. The volume is put back to full either way.
- The end-of-track timer uses ExoPlayer's pause at the end of each media item, so it also stops a looping track or one that would move to the next. It clears itself when it fires.
- Starting a timer replaces a running one. Pausing by hand does not cancel it, and a timer that fires while paused does nothing. Stop ends it with the session. It is not kept if the app or service is killed.
- No new dependency. The Media3 opt-in for `pauseAtEndOfMediaItems` and the connection result needed `@OptIn(UnstableApi::class)`, as lint requires.

### Resume

- **A track left within one second of its end starts over** (`Track.startPositionMs`). Skipping past the end while paused leaves it just short, not finished.
- Only the last track is resumed, not the queue it was in. Loop isn't remembered.
- The last track's ID is kept in preferences, not the database, because the button receiver must read it immediately.
- `ResumptionReceiver` subclasses Media3's `MediaButtonReceiver`, so it can decline to start the service when there is nothing to resume.
- Stop saves 0, so the headset's play button after Stop starts the last track from the beginning.
- The queue returns to saved positions when it moves on by itself, or with next or previous. A looping track still starts over.
- "Previous" more than a few seconds into a track restarts it, which saves 0 for that track. A second press goes back.

### Themes and settings

- No new library. The color sets are worked out by the app's own code; contrast tests cover every preset and a sample of custom colors.
- Purple is Material's default look. The light Orange theme's accent is a rust shade, darker than its circle, so that text stays readable.
- A custom theme uses the chosen accent and background as given and works out the text colors. It looks the same in light and dark, so the mode switch is off while it is selected.
- **A hard-to-see accent gets a warning, not a correction.** If saved, headings, the playing track's title and controls in that color are faint.
- Presets and the mode apply at once. Custom colors apply on Save; Cancel or Back drops them.
- The choice is kept in preferences, not the database, so it is read before the first screen draws.

### Failure cases

- A missing or inaccessible file says "File missing or no access. Import it again." A damaged, empty or unsupported one says "Damaged or unsupported file." Other errors show the Media3 code.
- **The queue stops at a file that can't be played.** It doesn't skip to the next one.
- A failed track keeps its saved position, and importing the file again restores access.
- A track removed from the library but already queued still plays when the queue reaches it.
- If a track is gone before its queue starts, the next one plays instead (or the previous one, at the end), from its own saved position.

### After the code review (2026-12-06)

- **An import that fails says so** ("The import stopped because of an error. Files added before it stay.") instead of ending the app. Tested in `LibraryViewModelTest`; the test fails without the change.
- **A position that can't be saved is skipped** and logged, so a full disk can't end the app while it plays with the screen off. The next save tries again. Not tested: `PositionSaver` has no tests.
- **The controller drops a failed connection** and connects again on the next command, where before it kept the failure and threw on every later one. Not tested.
- **Errors nothing handled in the app scope are logged**, not thrown, because ending the app would also end playback. This can hide a bug, so watch the log (`ApplicationScope`).
- **The full player stays closed once playback has ended.** It used to reopen by itself when playback started again, as it can after the app is killed and brought back with the player open. Choosing Continue on the home screen now also leaves the player closed, as choosing a track does. Reproduced on the emulator with the old code and checked with the new.
- **The seek bar stays where it was dropped** until the player is within 1.5 s of it, for at most a second, so it doesn't jump back for a moment. Tap and drag still land on target. **The jump itself was never seen, so the improvement is unconfirmed.**
- **The library is no longer worked out again on every tick of the player.** The tiles, the filtered list and the counts are now built only when the library, the filter or the open folder changes, and the screen keeps the same lists in between. The ViewModel reads one list of every track and applies the filter and the open folder in memory (`tracksMatching`), so a saved position causes one query, where it caused two. A test checks the lists are the same instances after a tick, and fails on the old code.
  - **The saving was small.** On a desktop JVM one rebuild took about 1 ms for 5,000 tracks and 4 ms for 20,000, so on a phone it was perhaps 5 to 20 ms, twice a second. The change matters more for what the screen redraws, which I haven't measured.
  - Checked on the emulator against the real database: assigning a category updates the chips and the list, and a folder's counts follow the folder.
  - The list and the category links now arrive from two queries, so for a moment after a category change they can disagree.
  - `observeTracks` for Uncategorized and for one category is no longer used by the app, but is still in the repository and tested. It could be removed.

What was run on the emulator, with no crashes:

| Case | Result |
| --- | --- |
| Deleted file tapped, or reached by the queue | Error shown; another track then plays |
| Random bytes or an empty file | Imports with duration 00:00; error on play |
| No read access | Error shown; re-import restored playback at the saved position. **Simulated** by pointing a database row at a file that was never granted |
| Headset play with the last file deleted | Error shown, service stays in the foreground (watched for about a minute) |
| File deleted while playing | Kept playing, also after a seek. Only tried with a one-minute file |
| Unknown ID in a queue | The right track played. **Simulated** with a temporary change to the controller |

## Challenges

| Problem | What happened | Outcome |
| --- | --- | --- |
| Compose needed a newer SDK | The build failed with `compileSdk` 37.0 | Moved to 37.1 |
| Hilt couldn't read Kotlin 2.5 | Hilt 2.61 stops at Kotlin 2.4 metadata | Added `kotlin-metadata-jvm` to its processor. Remove once Hilt catches up |
| KSP cache errors | Repeated `Number of loaded files in snapshots differs` failures | **Not fixed.** I built with `-Pksp.incremental=false`; `.\gradlew :app:clean` also clears it |
| Stop left the session alive | It still received headset buttons. `stopSelf()` on an empty queue was undone when Media3 restarted the service moments later | The service now stops when the app's controller disconnects. This depends on event order, so retest after Media3 upgrades |
| One file, several URIs | The picker returned `raw:` and `msf:` forms of the same file | Match on name and size too |
| Skipped playlist kept access | Access was saved before the file was checked | Check first, then save |
| Network permission check proved little | Nothing requested network access at step 3 | Compared builds with Media3, with and without the removal rules |
| Lock screen unavailable | Disabled on the emulator | Enabled with your OK, then restored |
| Finished tracks saved at their end | Choosing another track after one had finished stored its end position. Seen on the emulator | The saver remembers that the track ended. The start-over rule above also covers it |
| Resource build failure | An unescaped apostrophe in a new string stopped the build with a `Failed to flatten XML` error | Renamed the string and removed the apostrophe |
| Emulator froze briefly after reboot | "System UI isn't responding" | Emulator issue; choosing Wait cleared it |
| Emulator froze after long scripted use | "System isn't responding" and late taps, so a scripted walkthrough drifted (a stray track started, a dialog opened late). A looping `uiautomator dump` hung | Stopped the loop and rebooted the emulator with your OK. Your Blue and System settings were restored exactly. For long runs, use direct taps with waits and screenshots instead of repeated dumps |

### Mistakes on my side

- One commit (`72e5f3f`) went in after a failed build that my command hid. A clean build afterwards confirmed the code was fine.
- While debugging Stop, some test runs used an old APK because a build or install had failed. I fixed the script and reran them.
- Step 12's first commits passed the compile check but failed lint, which only the full build runs. Fixed in a follow-up commit.
- In one loop test, a track ended instead of moving to the next. I hadn't recorded the queue size and couldn't reproduce it in four attempts, so the cause is unconfirmed.

## Open items

### Still to verify

- Step 4 on a real phone: screen off, on battery, headphones unplugged.
- Every device check listed under "Testing" in the plan.
- Playback without `ACCESS_NETWORK_STATE` on a physical device.
- Resuming from a real headset, including after a long pause. Only emulated key presses so far.
- On a phone, from steps 18 to 27: how the transitions look, the sleep timer's fade and a long timer, the pitch at other speeds, a large real import with its progress banner, and the new screens in dark and custom themes and in landscape.

### Known limits and risks

- **Saved access is capped.** From my knowledge of Android, not tested here: 512 items on Android 11+ and 128 before, oldest dropped first. Each singly picked file uses one; a folder uses one in total. Moving a track to a new URI doesn't release the old one.
- **The import progress banner was not seen on screen:** an import of a dozen files finishes too fast on the emulator. Its code is simple, and the result message was seen.
- **Removing a track keeps its saved file access**, which counts toward the cap above.
- **A few states weren't looked at in the dark theme:** the empty library, an error in the player, and the rename and delete-category dialogs.
- **Dialogs, menus, errors and the empty library weren't looked at in a custom theme.**
- **The sleep timer's fade was not heard,** and a 60-minute run was not waited out. I used a temporary 1-minute option, removed before committing, and checked the pause from the media session. Rotation during a timer and a timer across a track change were not tried.
- **The transitions were not watched in motion.** On the emulator I could only take stills before and after, so I checked that the player, the folder and settings open and close, Back works, and rotation with the player open keeps it. Whether the 250 ms slide looks right, and whether the outgoing folder list flickers as it fades (it briefly shows the home list's tracks), is for you to judge on a phone. Not tried with the animation scale off.
- **In landscape the list still shows only about 2.5 rows with a track loaded**, until the top bar and chips scroll away. They take about 40% of the height, so the mini player is not the main cause.
- **In landscape the editor's preview scrolls out of view** while you use the sliders.
- **The startup screen was not checked** with a theme that differs from the phone's light or dark setting.
- **The app is bigger:** the icon library took the unsigned release APK from 12.5 to 16.7 MB. Turning on code shrinking (R8) would remove the unused icons; not done or tested.
- **Cold start of the debug build is slow on the emulator:** about 4 s after the UI pass, and 5–6 s after the settings work, measured differently. Not investigated.
- **Folder import with cover images is only tried with a few small generated files.**
- **No resume card after a reboot.** The plan doesn't ask for one.
- **A track the queue moves to may be heard from its start for a moment** before jumping to its saved position, which is read from the database first. Not judged by ear.
- **Errors appear only in the app.** The notification and lock-screen controls don't show them.
- **Play on a failed track fails again** until the file is back. Stop clears it.
- **The playback service has no automated tests**, including where a queue starts inside it.
- **Lint warnings:** backup rules, the exported service (expected for Media3) and `toUri` and preference-editing suggestions.

### Ideas not taken up

- Artwork in the media notification and lock screen. (Artwork in the mini and full players, and the saved position on partly played tracks, are done: steps 20 and 18 of the roadmap.)
- A theme colour matching the launcher icon, in place of the default purple.

## Working notes (for picking this up again)

- **Process:** one plan step at a time, then report and wait for approval. For steps 19 to 27 you asked me to build them all in one go, so I did, with a commit set and a docs update per step. Commits of about two or three files. Tick a step only when its check has passed; manual or physical-device checks are yours to run.
- **Don't commit** `gradle.properties` or `gradle/gradle-daemon-jvm.properties`. `DECISIONS.md` itself has been tracked in git since 2026-12-05.
- **Builds:** `.\gradlew build -Pksp.incremental=false`. Database tests: `.\gradlew :data:connectedDebugAndroidTest -Pksp.incremental=false`. Check the build succeeded before committing or installing.
- **Emulator:** `dev_phone`, API 37, lock screen disabled. Check the app's data before clearing or overwriting it. Ask before changing device settings.
- **Next work:** the roadmap is finished. Not checked so far: a real phone, a long list, large system font sizes, and the items under "Still to verify".
- **UI testing so far:** `adb` taps located with `uiautomator dump`; playback state from `dumpsys media_session`; saved access from `dumpsys activity permissions`. The speed and sleep timer were checked from the media session's position and state (a temporary 1-minute timer option, removed afterwards). Screenshots were taken with `adb exec-out screencap`, which is too slow to catch an animation. Auto-rotate on the emulator is left locked to portrait.

### Not mine, still uncommitted

- `gradle.properties` (parallel sync flag) and `gradle/gradle-daemon-jvm.properties` (Gradle on JDK 25) appear to come from Android Studio.
