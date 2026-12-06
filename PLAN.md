# Local Audio Player: Android MVP Plan

An offline Android app: import local audio, sort it into your own categories, and play it reliably with the screen off.

## How to work through this plan (instructions for Claude Code)

- Implement **one step at a time**, in order. Stop after each step, report how its "Done when" check went, and wait for approval.
- Build and run tests before calling a step done. Tick its checkbox and commit.
- Checks that need a physical device or manual interaction: list them for me to run. Do not mark them as passed yourself.
- The code under "Reference code" has **never been compiled** and omits imports. Treat it as a starting point and verify APIs against the library versions you install.
- Use current stable versions of AGP, Kotlin, Compose, Hilt, KSP and Room. Media3 was 1.11.1 when this plan was written (2026-12-02).
- Until Room exists (step 7), bind an in-memory `LibraryRepository` so the playback steps can run.
- If you need to deviate from the scope or architecture, ask first.
- Keep commits very small (about two or three files): for example, adding dependencies, then defining a data model, then using it in one screen. Only the initial empty-project commit may be large.

## Scope and assumptions

| Area | In the MVP | Assumption |
| --- | --- | --- |
| Import | Pick files or a whole folder | System file picker (Storage Access Framework), so no storage permission; files are referenced, not copied |
| Categories | Create, rename, delete, assign | A track can be in several categories; deleting a category keeps its tracks |
| Folders | Home screen of folder tiles with cover images (added in the UI pass, 2026-12-05) | A tile per device folder that holds audio; pictures come from the files themselves, never the network |
| Transport | Play, pause, stop, back 30 s, forward 30 s, seek bar | Stop returns to 0:00 and ends the media session |
| Loop | Toggle on the player | Loops the current track only |
| Queue | Tapping a track queues the visible list, within the open folder | No manual reordering |
| Resume | Position saved per track | Finished tracks restart from the beginning |
| Settings | Color theme (7 presets or custom) and Light, Dark or System (added 2026-12-05) | A custom theme is an accent and a background, and looks the same in light and dark, so the switch is off for it |
| Network | None | No `INTERNET` permission; no analytics or remote artwork |
| Platform | Phone, portrait and landscape | Kotlin, Compose, minSdk 26, compile and target SDK 37 |

**Not in the MVP:** playlists, search, A–B looping, home screen widget, backup and export. (Playback speed and the sleep timer were on this list; approved on 2026-12-05 and planned as steps 26 and 27 in [ROADMAP.md](ROADMAP.md).)

**Planned for V2:** copy files into app storage on import, so moving or deleting originals doesn't break playback.

## Architecture

Clean architecture, MVVM, unidirectional data flow.

| Module | Contains | Depends on |
| --- | --- | --- |
| `:app` | Compose screens, ViewModels, Hilt setup | `:domain`, `:data` (for Hilt bindings) |
| `:domain` | Pure Kotlin models and interfaces | nothing Android |
| `:data` | Room, file import, `MediaController` adapter, `PlaybackService` with ExoPlayer | `:domain` |

- Flow: action → ViewModel → repository or controller → new state → UI.
- The player in the service is the only source of truth for playback. Room is the source of truth for the library.
- Skip use cases until there is logic beyond pass-through.

```mermaid
flowchart TD
    Picker[System file picker]
    UI[Compose screens] <--> VM[LibraryViewModel]
    UI -->|opens| Picker
    VM --> Repo[LibraryRepository]
    VM --> PC[PlaybackController / MediaController]
    Repo <--> DB[(Room)]
    PC <--> Svc[PlaybackService: MediaSession + ExoPlayer]
    Svc -->|resolve IDs, save position| Repo
    Controls[Notification / headset] --> Svc
    Repo --> Files[Local audio files via persisted URI permissions]
    Svc --> Files
```

## Data models

```mermaid
erDiagram
    TRACK ||--o{ TRACK_CATEGORY : has
    CATEGORY ||--o{ TRACK_CATEGORY : has
    TRACK {
        Long id PK
        String uri "unique"
        String title
        Long durationMs
        Long positionMs
        String folderKey "null for single files"
        String folderName
        String folderCoverPath
        String artworkPath
    }
    TRACK_CATEGORY {
        Long trackId PK, FK "cascade delete"
        Long categoryId PK, FK "cascade delete"
    }
    CATEGORY {
        Long id PK
        String name
    }
```

`PlaybackState` is held in memory and never stored: `trackId`, `title`, `isPlaying`, `isLooping`, `positionMs`, `durationMs`, `error`.

`ThemeSettings` is kept in preferences, not the database: `preset`, `mode`, `custom` (accent and background) and `useCustom`.

## Main data flow: select a file and play it

1. **Select.** The user taps Import, and the system picker returns a content URI.
2. **Store.** The ViewModel passes it to `LibraryRepository`, which keeps the read permission, reads title and duration, and inserts a `Track`.
3. **Show.** Room's `Flow` emits the new list, the ViewModel builds a new `UiState`, and the screen redraws.
4. **Play.** Tapping the track sends `PlayTrack(id)`. The ViewModel gives the visible queue to `PlaybackController`, which sends media IDs and the saved position to the service.
5. **Resolve.** `PlaybackService` looks up each ID's URI in the repository, and ExoPlayer reads the file.
6. **Update.** Player events become `PlaybackState`, which flows through the ViewModel to the UI. The service saves the position to Room.

## Implementation steps

- [x] **1. Project setup.** Compose app plus `:domain` (pure Kotlin) and `:data` (Android library) modules, version catalog, Hilt, KSP.
  - Done when: an empty screen launches and `:domain` has no Android dependency.
- [x] **2. Domain contracts.** `Track`, `Category`, `CategoryFilter`, `PlaybackState`, `LibraryRepository`, `PlaybackController`.
  - Done when: fakes for both interfaces compile in tests.
- [x] **3. Lock down permissions.** Add the manifest below (permissions only; the `<service>` entry moves to step 4, with its class).
  - Done when: `aapt2 dump permissions app-debug.apk` shows no `INTERNET`.
- [ ] **4. Playback service.** `MediaSessionService` with ExoPlayer, audio focus, noisy-output handling and local wake mode.
  - Done when: a hard-coded picked file keeps playing with the screen off.
  - Status: built and checked on the emulator. **Still to run on a real phone**, once the app is more stable.
- [x] **5. Controller adapter.** Implement `PlaybackController` over `MediaController`; resolve media IDs in the service.
  - Done when: play, pause, stop and seek work from a temporary screen.
- [x] **6. Loop and 30-second skips.** Repeat-one toggle, seek increments, notification buttons.
  - Done when: all controls work from the lock screen, and loop restarts the track.
- [x] **7. Database.** Room tables `tracks`, `categories`, `track_category` (composite key, cascade delete); unique track URI.
  - Done when: DAO tests pass, including category deletion keeping tracks.
- [x] **8. Import.** `OpenMultipleDocuments` and `OpenDocumentTree`, persist read grants, walk folders, read title and duration on `Dispatchers.IO`.
  - Done when: re-importing creates no duplicates and files still play after a reboot.
- [x] **9. Library screen.** Category filter chips (All, Uncategorized, yours), track list, import button, empty state.
  - Done when: tapping a track plays it and queues the visible list.
- [x] **10. Category management.** Create, rename, delete; long-press a track to assign categories or remove it.
  - Done when: the filtered list updates without a manual refresh.
- [x] **11. Player UI.** Mini player plus full controls: seek bar, ±30 s, play/pause, stop, loop.
  - Done when: rotation and reopening from the notification show the correct state.
- [x] **12. Resume.** Save position every 5 s and on pause or seek; add `MediaButtonReceiver` with `onPlaybackResumption`.
  - Done when: after force-closing, a track resumes within 5 s of where it was.
- [x] **13. Failure cases and hardening.** Missing files, revoked grants, corrupt audio, then the device checks below.
  - Done when: a deleted file shows an error and playback does not crash.
  - Status: passed on the emulator. **The device checks below are still to run.**
- [x] **14. Theme colors.** Full light and dark color sets for the presets (Purple, the default look, then Blue, Teal, Green, Orange, Red, Pink), and one from a custom accent and background. No new library.
  - Done when: contrast tests pass for every preset in light and dark, and for custom colors.
- [x] **15. Save and apply the theme.** Keep the choice in preferences, read before the first screen draws.
  - Done when: it survives a force-close, and the default looks as it did.
- [x] **16. Settings page.** Gear icon on the library screen; preset circles and the Light, Dark or System switch.
  - Done when: a change applies at once and rotation keeps the page open.
- [x] **17. Custom theme editor.** Hue, saturation and brightness sliders and a hex field per color, a preview, Save and Cancel; warn when the accent is hard to see, without changing it.
  - Done when: custom colors survive a restart and rotation, and status bar icons stay visible.

Steps 18–27 (more UI changes, playback speed and a sleep timer) are in [ROADMAP.md](ROADMAP.md).

## Reference code

Dependencies for `:data` include `media3-exoplayer`, `media3-session` and `kotlinx-coroutines-guava`. Define an `@ApplicationScope` Hilt qualifier and provide an app-lifetime `CoroutineScope` for it.

### Manifest (`:data`, merged into the app)

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:tools="http://schemas.android.com/tools">

  <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
  <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK" />
  <uses-permission android:name="android.permission.WAKE_LOCK" />

  <uses-permission android:name="android.permission.INTERNET" tools:node="remove" />
  <!-- Merged in by Media3. Verify playback on a device after removing it. -->
  <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" tools:node="remove" />

  <application>
    <service
        android:name=".playback.PlaybackService"
        android:foregroundServiceType="mediaPlayback"
        android:exported="true">
      <intent-filter>
        <action android:name="androidx.media3.session.MediaSessionService" />
      </intent-filter>
    </service>

    <!-- Uncomment in step 12, only together with onPlaybackResumption.
    <receiver android:name="androidx.media3.session.MediaButtonReceiver"
        android:exported="true">
      <intent-filter>
        <action android:name="android.intent.action.MEDIA_BUTTON" />
      </intent-filter>
    </receiver>
    -->
  </application>
</manifest>
```

### Domain contracts (`:domain`)

```kotlin
data class Track(val id: Long, val uri: String, val title: String,
                 val durationMs: Long, val positionMs: Long)
data class Category(val id: Long, val name: String)

data class PlaybackState(
    val trackId: Long? = null,
    val title: String = "",
    val isPlaying: Boolean = false,
    val isLooping: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val error: String? = null,
)

interface PlaybackController {
    val state: StateFlow<PlaybackState>
    fun play(queue: List<Track>, startIndex: Int)
    fun togglePlayPause()
    fun stop()
    fun skipBack()
    fun skipForward()
    fun seekTo(positionMs: Long)
    fun toggleLoop()
}

interface LibraryRepository {
    fun observeTracks(filter: CategoryFilter): Flow<List<Track>>
    fun observeCategories(): Flow<List<Category>>
    suspend fun getTracks(ids: List<Long>): List<Track>
    suspend fun import(uris: List<String>)
    suspend fun importFolder(treeUri: String)
    suspend fun createCategory(name: String)
    suspend fun renameCategory(id: Long, name: String)
    suspend fun deleteCategory(id: Long)
    suspend fun setCategories(trackId: Long, categoryIds: Set<Long>)
    suspend fun removeTrack(id: Long)
    suspend fun savePosition(id: Long, positionMs: Long)
}

sealed interface CategoryFilter {
    data object All : CategoryFilter
    data object Uncategorized : CategoryFilter
    data class One(val id: Long) : CategoryFilter
}
```

### Playback service (`:data`)

```kotlin
@OptIn(UnstableApi::class)
@AndroidEntryPoint
class PlaybackService : MediaSessionService() {
    @Inject lateinit var library: LibraryRepository
    @Inject @field:ApplicationScope lateinit var appScope: CoroutineScope // outlives the service
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true) // pause when headphones unplug
            .setWakeMode(C.WAKE_MODE_LOCAL)    // keep CPU awake while playing
            .setSeekBackIncrementMs(30_000)
            .setSeekForwardIncrementMs(30_000)
            .build()

        player.addListener(positionSaver)
        session = MediaSession.Builder(this, player)
            .setCallback(callback)
            .setMediaButtonPreferences(listOf(
                button(CommandButton.ICON_SKIP_BACK_30, Player.COMMAND_SEEK_BACK, "Back 30 s"),
                button(CommandButton.ICON_SKIP_FORWARD_30, Player.COMMAND_SEEK_FORWARD, "Forward 30 s"),
            ))
            .build()

        scope.launch {
            while (isActive) {
                delay(5_000)
                if (player.isPlaying) save(player.currentMediaItem, player.currentPosition)
            }
        }
    }

    private fun button(icon: Int, command: Int, label: String) =
        CommandButton.Builder(icon).setPlayerCommand(command).setDisplayName(label).build()

    // The controller sends IDs only; real URIs are resolved here.
    private val callback = object : MediaSession.Callback {
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
        ): ListenableFuture<List<MediaItem>> = scope.future {
            val ids = mediaItems.mapNotNull { it.mediaId.toLongOrNull() }
            val byId = library.getTracks(ids).associateBy { it.id }
            ids.mapNotNull { byId[it]?.toMediaItem() }
        }
        // Step 12: override onPlaybackResumption to return the last track and position.
    }

    private val positionSaver = object : Player.Listener {
        override fun onPositionDiscontinuity(
            old: Player.PositionInfo, new: Player.PositionInfo, reason: Int,
        ) {
            when {
                reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION -> save(old.mediaItem, 0)
                old.mediaItem?.mediaId != new.mediaItem?.mediaId -> save(old.mediaItem, old.positionMs)
                else -> save(new.mediaItem, new.positionMs)
            }
        }

        override fun onEvents(player: Player, events: Player.Events) {
            if (events.contains(Player.EVENT_IS_PLAYING_CHANGED) && !player.isPlaying) {
                val ended = player.playbackState == Player.STATE_ENDED
                save(player.currentMediaItem, if (ended) 0 else player.currentPosition)
            }
        }
    }

    private fun save(item: MediaItem?, positionMs: Long) {
        val id = item?.mediaId?.toLongOrNull() ?: return
        appScope.launch { library.savePosition(id, positionMs) }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onDestroy() {
        scope.cancel()
        session?.run { player.release(); release() }
        session = null
        super.onDestroy()
    }
}

fun Track.toMediaItem() = MediaItem.Builder()
    .setMediaId(id.toString())
    .setUri(uri)
    .setMediaMetadata(MediaMetadata.Builder().setTitle(title).build())
    .build()
```

### Controller adapter (`:data`)

```kotlin
@Singleton
class Media3PlaybackController @Inject constructor(
    @ApplicationContext private val context: Context,
) : PlaybackController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(PlaybackState())
    override val state = _state.asStateFlow()

    private val controller = scope.async {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        MediaController.Builder(context, token).buildAsync().await().also { c ->
            c.addListener(object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) = publish(player)
            })
            publish(c)
        }
    }

    init {
        scope.launch {
            val c = controller.await()
            while (isActive) {
                // Poll position only while something is observing.
                if (c.isPlaying && _state.subscriptionCount.value > 0) publish(c)
                delay(500)
            }
        }
    }

    private fun command(block: MediaController.() -> Unit) {
        scope.launch { controller.await().block() }
    }

    override fun play(queue: List<Track>, startIndex: Int) = command {
        val items = queue.map { MediaItem.Builder().setMediaId(it.id.toString()).build() }
        setMediaItems(items, startIndex, queue[startIndex].positionMs)
        prepare()
        play()
    }
    override fun togglePlayPause() = command {
        if (isPlaying) pause() else {
            if (playbackState == Player.STATE_IDLE) prepare()
            if (playbackState == Player.STATE_ENDED) seekTo(0L)
            play()
        }
    }
    override fun stop() = command { pause(); seekTo(0L); stop(); clearMediaItems() }
    override fun skipBack() = command { seekBack() }
    override fun skipForward() = command { seekForward() }
    override fun seekTo(positionMs: Long) = command { seekTo(positionMs) }
    override fun toggleLoop() = command {
        repeatMode = if (repeatMode == Player.REPEAT_MODE_ONE) Player.REPEAT_MODE_OFF
                     else Player.REPEAT_MODE_ONE
    }

    private fun publish(p: Player) {
        _state.value = PlaybackState(
            trackId = p.currentMediaItem?.mediaId?.toLongOrNull(),
            title = p.mediaMetadata.title?.toString().orEmpty(),
            isPlaying = p.isPlaying,
            isLooping = p.repeatMode == Player.REPEAT_MODE_ONE,
            positionMs = p.currentPosition.coerceAtLeast(0),
            durationMs = p.duration.takeIf { it != C.TIME_UNSET } ?: 0,
            error = p.playerError?.errorCodeName,
        )
    }
}
```

### ViewModel (`:app`): state down, actions up

```kotlin
data class LibraryUiState(
    val categories: List<Category> = emptyList(),
    val filter: CategoryFilter = CategoryFilter.All,
    val tracks: List<Track> = emptyList(),
    val playback: PlaybackState = PlaybackState(),
)

sealed interface LibraryAction {
    data class SelectFilter(val filter: CategoryFilter) : LibraryAction
    data class PlayTrack(val id: Long) : LibraryAction
    data class Import(val uris: List<String>) : LibraryAction
    data class CreateCategory(val name: String) : LibraryAction
    data object TogglePlayPause : LibraryAction
    data object Stop : LibraryAction
    data object SkipBack : LibraryAction
    data object SkipForward : LibraryAction
    data class Seek(val positionMs: Long) : LibraryAction
    data object ToggleLoop : LibraryAction
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val library: LibraryRepository,
    private val player: PlaybackController,
) : ViewModel() {
    private val filter = MutableStateFlow<CategoryFilter>(CategoryFilter.All)
    private val content = filter.flatMapLatest { f ->
        library.observeTracks(f).map { f to it }
    }

    val uiState: StateFlow<LibraryUiState> =
        combine(library.observeCategories(), content, player.state) { cats, (f, tracks), playback ->
            LibraryUiState(cats, f, tracks, playback)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    fun onAction(action: LibraryAction) {
        when (action) {
            is LibraryAction.SelectFilter -> filter.value = action.filter
            is LibraryAction.PlayTrack -> {
                val queue = uiState.value.tracks
                val index = queue.indexOfFirst { it.id == action.id }
                if (index >= 0) player.play(queue, index)
            }
            is LibraryAction.Import -> viewModelScope.launch { library.import(action.uris) }
            is LibraryAction.CreateCategory -> viewModelScope.launch {
                action.name.trim().takeIf { it.isNotEmpty() }?.let { library.createCategory(it) }
            }
            LibraryAction.TogglePlayPause -> player.togglePlayPause()
            LibraryAction.Stop -> player.stop()
            LibraryAction.SkipBack -> player.skipBack()
            LibraryAction.SkipForward -> player.skipForward()
            is LibraryAction.Seek -> player.seekTo(action.positionMs)
            LibraryAction.ToggleLoop -> player.toggleLoop()
        }
    }
}
```

The screen collects with `collectAsStateWithLifecycle()` and only calls `onAction`. Add the remaining category and import actions in steps 8–10.

## Background playback limits

A media foreground service is the supported way to keep playing, but no app can guarantee it will never be killed.

- **Android 17:** an app targeting it needs a foreground service with [while-in-use capability](https://developer.android.com/about/versions/17/changes/bg-audio) for background audio, and failures can be silent. Google recommends `MediaSessionService`.
- **Long pauses:** after more than 10 minutes paused, the service [leaves the foreground](https://developer.android.com/media/media3/session/background-playback) and may be destroyed. Saved position and resumption (step 12) cover this.
- **Swiping the app away:** by default the service keeps running if audio is playing, so don't override `onTaskRemoved`.
- **Manufacturer battery managers:** if playback still dies on a phone, set the app's battery use to Unrestricted.

## Testing

Unit test the ViewModel with a fake repository and controller. Instrument the Room DAOs.

Device checks:

- [ ] 60 minutes with the screen off, on battery
- [ ] Swipe from recents while playing
- [ ] Phone call, another media app, headphones unplugged
- [ ] Pause for 15 minutes, then resume from the headset
- [ ] Android 17: run `adb shell cmd audio set-enable-hardening throw`, repeat the above, then set it to `disable`
- [ ] Import and playback in airplane mode with `ACCESS_NETWORK_STATE` removed
