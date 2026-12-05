# Decisions and challenges

State as of 2026-12-05, after step 12 of [PLAN.md](PLAN.md) and a change to how the queue resumes (commit `6fa97e9`).

## Where things stand

| Steps | State |
| --- | --- |
| 1–3, 5–12 | Done and ticked |
| 4 (playback service) | Built and checked on the emulator. **Real-phone check not run** |
| 13 | Not started |

All checks so far ran on an emulator (API 37), mostly through scripted taps and generated test audio. Nothing has run on a physical phone.

Tests: 9 unit tests for the domain (fakes and `Track`), 13 for `LibraryViewModel` and 12 instrumented database tests. The controller, service, file reading, repository and Compose screens have no automated tests.

## Decisions you approved

| Decision | Why |
| --- | --- |
| Step 3 added permissions only; the `<service>` entry moved to step 4 | The class didn't exist yet, and lint was expected to fail on it |
| Room 3.0.3 rather than 2.8.5 | Current release, and a new project has nothing to migrate |
| Files with the same name and size are one track | A unique URI alone let the same file in twice |
| Emulator swipe lock switched on for the step 6 test, then off again | The lock screen was disabled |
| Carry on without the step 4 phone check | Only the emulator is available for now |
| Each track keeps its position when the queue moves to it, unlike the reference code | Moving on started it at 0 and overwrote the saved position |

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

### Library screen

- Importing is a top-bar "Import" menu, plus two buttons when the library is empty. No icon library was added.
- An empty category says "No tracks here" and offers no import, because imports don't assign categories.
- The queue is the list as shown when you tap. Changing the filter afterwards leaves the queue alone.
- Imports run in the ViewModel, so rotation doesn't cancel them (by design; not tested with a large import).
- The selected filter survives rotation, not the process being killed.

### Category management

- **Added `getCategoryIds(trackId)` to `LibraryRepository`.** The plan's contract had no way to show which categories a track is already in.
- Categories are created, renamed and deleted from a "Categories" button in the top bar. Long-pressing a track offers only assigning and removing.
- Names are trimmed and must be unique, ignoring case. This is enforced in the app, not the database.
- Deleting a category and removing a track both ask first.
- Deleting the selected category switches the filter to All.
- **Removing the track that is playing doesn't stop it.** It stays queued until playback moves on or stops.

### Player

- A mini player (progress, title, time, play/pause) sits under the library while a track is loaded. Tapping it opens the full player.
- The full player is a screen over the library, not a bottom sheet or a navigation destination. Close or Back returns. No navigation library was added.
- Stop closes the full player. Choosing a track from the list stays on the list.
- Controls are text buttons; no icon library was added.
- Tapping the media notification opens the app where you left it. The service now sets a session activity from the app's launch intent.
- While the player is open, the library's scroll position is kept (by design; not tested with a long list).

### Resume

- **A track left within one second of its end starts over** (`Track.startPositionMs`). Skipping past the end while paused leaves it just short, not finished.
- Only the last track is resumed, not the queue it was in. Loop isn't remembered.
- The last track's ID is kept in preferences, not the database, because the button receiver must read it immediately.
- `ResumptionReceiver` subclasses Media3's `MediaButtonReceiver`, so it can decline to start the service when there is nothing to resume.
- Stop saves 0, so the headset's play button after Stop starts the last track from the beginning.
- The queue returns to saved positions when it moves on by itself, or with next or previous. A looping track still starts over.
- "Previous" more than a few seconds into a track restarts it, which saves 0 for that track. A second press goes back.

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
| Emulator froze briefly after reboot | "System UI isn't responding" | Emulator issue; choosing Wait cleared it |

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

### Known limits and risks

- **Saved access is capped.** From my knowledge of Android, not tested here: 512 items on Android 11+ and 128 before, oldest dropped first. Each singly picked file uses one; a folder uses one in total. Moving a track to a new URI doesn't release the old one.
- **Possible wrong track:** the service drops IDs it can't find, which would shift the start index. Found by reading the code; not reproduced (step 13).
- **No import progress or result message.** Skipped files go unreported.
- **Removing a track keeps its saved file access**, which counts toward the cap above.
- **A removed track can stay in the current queue** (step 13 should cover it with the other missing-track cases).
- **For the UI pass:** the name field in the category dialogs isn't focused automatically.
- **Resuming a missing file is untested.** The service could start with nothing to show, which Android treats as a crash (step 13).
- **No resume card after a reboot.** The plan doesn't ask for one.
- **A track the queue moves to may be heard from its start for a moment** before jumping to its saved position, which is read from the database first. Not judged by ear.
- **Playback errors show as raw Media3 codes** in both players, and have not been triggered in testing (step 13).
- **Lint warnings:** backup rules, the exported service (expected for Media3) and `toUri` and preference-editing suggestions.
- **For the UI pass:** icons instead of text buttons, and a look at the player layout.

### Your feedback, deferred

- The UI needs to be improved. Left for later at your request; step 9 was function first.

## Working notes (for picking this up again)

- **Process:** one plan step at a time, then report and wait for approval. Commits of about two or three files. Tick a step only when its check has passed; manual or physical-device checks are yours to run.
- **Don't commit** `gradle.properties` or `gradle/gradle-daemon-jvm.properties`. `DECISIONS.md` itself has been tracked in git since 2026-12-05.
- **Builds:** `.\gradlew build -Pksp.incremental=false`. Database tests: `.\gradlew :data:connectedDebugAndroidTest -Pksp.incremental=false`. Check the build succeeded before committing or installing.
- **Emulator:** `dev_phone`, API 37, lock screen disabled. Check the app's data before clearing or overwriting it. Ask before changing device settings.
- **UI testing so far:** `adb` taps located with `uiautomator dump`; playback state from `dumpsys media_session`; saved access from `dumpsys activity permissions`.

### Not mine, still uncommitted

- `gradle.properties` (parallel sync flag) and `gradle/gradle-daemon-jvm.properties` (Gradle on JDK 25) appear to come from Android Studio.
