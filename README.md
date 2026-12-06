# Audio Player

An offline Android app for playing your own audio files. Import files or whole folders, sort them into categories you create, and listen with the screen off. It needs no account and has no internet permission.

**Status:** all steps of [PLAN.md](PLAN.md) and of the follow-up [ROADMAP.md](ROADMAP.md) are built and were checked on an emulator (Android 17, API 37). Nothing has run on a physical phone yet; the device checks are listed [below](#what-is-not-verified).

## What it does

- **Import** single files or a whole folder through the system file picker. Files are referenced where they are, not copied, and the app asks for no storage permission.
- **Folders home screen.** A tile for each folder that holds audio, with a cover picture taken from `cover.jpg` or `folder.jpg` in the folder, or from a picture embedded in one of its tracks.
- **Categories.** Create, rename and delete them, and put a track in as many as you like. Deleting a category keeps its tracks. A category filter narrows both the tiles and the open folder.
- **Playback** with play, pause, stop, back and forward 30 seconds, a seek bar, and loop for the current track. Tapping a track queues the list you see. Playback continues with the screen off and can be controlled from the notification, lock screen and a headset.
- **Resume.** The position is saved for every track, and the headset's play button restarts the last track where it stopped, even after the app was closed. A "Continue listening" card on the home screen does the same from the app, and a thin bar on each partly played track shows how far it got.
- **Playback speed** from 0.75× to 2×, kept between runs, and a **sleep timer** (15 to 60 minutes, or the end of the track) that fades out and pauses, also with the screen off.
- **Failure handling.** A missing, unreadable or damaged file shows a message instead of crashing, and importing it again repairs it.
- **Settings.** Seven color presets or a custom accent and background, with a Light, Dark or System switch.

Not included: playlists, search, A–B looping, a home screen widget, backup and export.

## Architecture

Clean architecture with MVVM and one-way data flow: an action goes from the screen to a ViewModel, to a repository or the player, and the new state flows back to the screen.

| Module | Contains | Depends on |
| --- | --- | --- |
| [`:app`](app) | Compose screens, ViewModels, theme, Hilt setup | `:domain`, `:data` (for Hilt bindings only) |
| [`:domain`](domain) | Models and interfaces in plain Kotlin | nothing Android |
| [`:data`](data) | Room database, file import, settings storage, the playback service and its controller | `:domain` |

The screens and ViewModels only see interfaces such as `LibraryRepository`, `PlaybackController` and `SettingsRepository`. That is what lets `:app` be tested with fakes from `:domain`'s `testFixtures`.

```mermaid
flowchart TD
    Picker[System file picker]
    UI[Compose screens] <--> VM[ViewModels]
    UI -->|opens| Picker
    VM --> Repo[LibraryRepository]
    VM --> PC[PlaybackController]
    VM --> Set[SettingsRepository]
    Repo <--> DB[(Room)]
    Set <--> Prefs[(Preferences)]
    PC <--> Svc[PlaybackService: MediaSession + ExoPlayer]
    Svc -->|resolve IDs, save position| Repo
    Controls[Notification / headset] --> Svc
    Repo --> Files[Local audio files via saved URI permissions]
    Svc --> Files
```

### How a track gets played

1. **Import.** The picker returns a content URI. The repository keeps read access to it, reads title, duration and cover picture, and inserts a track.
2. **Show.** Room's `Flow` emits the new list, the ViewModel builds a new UI state, and the screen redraws.
3. **Play.** Tapping a track sends `PlayTrack(id)`. The ViewModel gives the visible list to `PlaybackController`, which sends media IDs, not URIs, to the service.
4. **Resolve.** `PlaybackService` looks each ID up in the repository and hands the real URIs to ExoPlayer. IDs the library no longer knows are dropped, and the start position is adjusted so the right track still starts.
5. **Update.** Player events become a `PlaybackState`, which flows back to the UI. The service saves the position every 5 seconds and on pause, seek and track change.

### Two sources of truth

The player inside the service is the only source of truth for playback, and Room is the only source of truth for the library. `PlaybackState` lives in memory and is never stored. Theme settings, the last track and the playback speed live in preferences, not the database, so they can be read before the first screen draws or before the player exists. The sleep timer runs in the service too, so it works with the screen off; the app starts and cancels it with custom session commands and reads it back from the session's extras.

## Decisions worth knowing

[DECISIONS.md](DECISIONS.md) has the full list with reasons, the problems met along the way and the open items. These are the main ones.

| Decision | Why |
| --- | --- |
| Files are referenced, not copied | Keeps the app small and simple. The cost: moving or deleting a file breaks its track until it is imported again. Copying on import is planned for a later version |
| System file picker, no storage permission | No broad storage access to ask for. The app only gets the files you pick |
| No `INTERNET` permission | The app promises to be offline, so the build removes it, including the ones libraries merge in. Checked with `aapt2 dump permissions` |
| Media3 `MediaSessionService` | The supported way to keep audio running in the background, and it gives notification, lock screen and headset controls |
| The controller sends IDs, the service resolves URIs | The UI never handles file addresses, and a track that left the library can't reach the player |
| Room 3 on the device's own SQLite | No native libraries added. The schema is exported to [`data/schemas`](data/schemas) |
| Same name and size means the same file | The picker returns several URI forms for one file. Re-importing keeps position and categories |
| Every track keeps its own position | Moving the queue on used to start the next track at 0 and erase what was saved |
| A track within a second of its end starts over | Skipping to the end while paused would otherwise resume at the last instant |
| Stop ends the media session | Stop goes back to 0:00 and the service shuts down, so nothing keeps reacting to headset buttons |
| The queue stops at a file it can't play | It does not skip silently, so you see which file failed |
| Only the last track is resumed, not its queue | Keeps resume simple. Loop isn't remembered either |
| One playback speed for every track, kept in preferences | The service applies it when it starts and saves any change, so it survives Stop and a restart |
| The sleep timer lives in the service and pauses, not stops | It must work with the screen off, and a headset's play button should resume. Timers in minutes fade out over the last 5 seconds |
| Chip counts follow the open folder | A chip never promises more tracks than the folder holds |
| Colors are worked out by the app's own code | No color library. Contrast tests cover every preset in light and dark, and sample custom colors |
| A hard-to-see custom accent gets a warning, not a correction | The colors you choose are the colors you get |
| `material-icons-extended` | Replaced text buttons. It adds about 4 MB to an unsigned release build until code shrinking is turned on |

## Building and running

You need Android Studio (or JDK 17 or newer with the Android SDK) and an Android 8.0 (API 26) or newer device or emulator.

```powershell
.\gradlew build -Pksp.incremental=false
```

This builds everything, runs the unit tests and lint. The flag works around repeated `Number of loaded files in snapshots differs` errors from KSP's incremental cache, which were not fixed.

Install on a connected device or emulator:

```powershell
.\gradlew :app:installDebug -Pksp.incremental=false
```

### Tests

- Unit tests run with `build` or `.\gradlew test`: the domain and its fakes, both ViewModels, the folder grouping, the filter counts, the speed and sleep timer labels, the error messages and the color schemes.
- Database and settings tests need a device or emulator:

```powershell
.\gradlew :data:connectedDebugAndroidTest -Pksp.incremental=false
```

The playback service, file reading, the library repository and the Compose screens have no automated tests. They were checked by hand on the emulator.

## What is not verified

- **A real phone.** Playback for 60 minutes with the screen off on battery, swiping the app from recents, a phone call, another media app, unplugged headphones, resuming from a headset after a 15 minute pause, and the Android 17 background-audio hardening (`adb shell cmd audio set-enable-hardening throw`, then `disable`) are all still to run. See "Testing" in [PLAN.md](PLAN.md).
- **Things not seen on the emulator:** the screen and folder transitions in motion, the sleep timer's fade, the import progress banner (an import was too fast to catch it), and the pitch at other speeds. A long sleep timer, and the new screens in dark and custom themes, were not tried.
- **Airplane mode** on a device, with the network permissions removed.
- **Large libraries.** Importing a big folder, and the cap Android puts on saved file access (about 512 items on current versions, not tested here).

## Known limits

- Moving or deleting a file breaks its track until it is imported again.
- An import shows progress and a result, but a skipped file is only counted, not listed.
- Errors show in the app only, not in the notification.
- The debug build starts slowly on the emulator, and the icon library makes the app bigger than it needs to be.
- The package name `com.example.audioplayer` is a placeholder. Change it before any release.

## Project files

| File | What it is |
| --- | --- |
| [PLAN.md](PLAN.md) | The original plan, the 17 implementation steps and their status |
| [ROADMAP.md](ROADMAP.md) | The ten follow-up steps (18 to 27): UI changes, playback speed and the sleep timer, each with its design and what was checked |
| [DECISIONS.md](DECISIONS.md) | Decisions, challenges, mistakes and open items |
