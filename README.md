# MediaVault

MediaVault is a single-activity Android library for videos, music and audiobooks. Discover media online, organize it in a personal Vault, and play downloaded items offline. Firebase Authentication selects the library and Room keeps the interface usable without a connection.

---

## Features

- **Firebase Authentication**: Email/password sign-up (with display name), sign-in, sign-out, inline field validation, and persistent sessions across app restarts.
- **YouTube Section & Embedded In-App Player**:
  - Live YouTube search with **16:9 HD thumbnails**, video duration badges, view counts, and channel avatars powered by YouTube InnerTube REST search (works out of the box with zero API key, plus optional YouTube Data API v3 support).
  - **Embedded In-App YouTube Player** (`android-youtube-player` inside Jetpack Compose `AndroidView`) on `VideoPlayerScreen` so videos play directly inside MediaVault with full playback controls and an "Up Next" feed.
  - Paste any YouTube link (`youtube.com/watch?v=...`, `youtu.be/...`, `youtube.com/shorts/...`) to resolve metadata via **YouTube oEmbed**, play immediately in-app, and save to the Vault.
- **Playlists** — In Vault, create separate music or video playlists. Add media from the library or discovery screens. Share a playlist from its detail screen. The recipient opens the `mediavault://` link with MediaVault installed and confirms import. Links contain a copy of supported YouTube items. Anyone with a link can read those titles and IDs.
- **Music Studio** — Search YouTube Music, choose a mood, shuffle a mix or play a queue. The mini player stays available during navigation.
- **Audiobooks Section**: Search audiobooks from the iTunes Search API (`entity=audiobook`), save to Vault, and download `.m4a` audiobook samples for offline playback.
- **My Vault & Offline Downloads (Full CRUD)**:
  - **Create**: Save from Videos/Audiobooks/Music or tap `+` to add a custom media item with validation.
  - **Read**: Search or browse All, Videos, Music, Books and Playlists and sort by Newest or Title A–Z.
  - **Update**: Edit title, creator, notes, and favorite status on the Vault Detail screen.
  - **Delete**: Remove from Room, Cloud Firestore, and local storage.
  - **Offline Playback**: Play downloaded `.m4a`/`.mp3` audio locally via `MediaPlayer`.
- **Background Download Service**: `MediaDownloadService` (registered in `AndroidManifest.xml`) downloads files via OkHttp on `Dispatchers.IO`, updates Room status, and posts a completion notification.
- **Offline Caching**: API responses for Songs, Videos, and Audiobooks are cached in Room and served offline when the network is unavailable.
- **Personalization (DataStore)**: Dark mode toggle, custom accent color schemes, and Vault sort order persisted in Jetpack DataStore Preferences.
- **Download alerts** — In Settings, enable completion alerts. On Android 13 and later, denying notification permission leaves downloads available.

### Account boundaries and sync

Each Firebase UID gets a separate Room database, download directory, playback history and settings keys. Firestore stores Vault metadata in `users/{uid}/vault_items`, playlists, favorites and subscriptions in `users/{uid}/library`, and appearance and sorting in `users/{uid}/preferences`. The app restores library records at sign-in and sends local edits while signed in. Reopen the session to refresh playlists changed on another device. Local changes since the last acknowledged sync take precedence on the same record. Downloaded files stay on the device.

Older installations used a shared `mediavault.db` without ownership records. That database stays untouched and is excluded from automatic import. Previously synced Vault metadata can be restored by signing in. Download media again for offline use.

---

## Setup Instructions

1. **Clone and open in Android Studio** (JDK 17 or newer, preferably Android Studio’s bundled JDK, Android SDK 37).
2. **Firebase Setup**:
   - Ensure `app/google-services.json` is present for your Firebase project (`com.example.mediavaultapp`).
   - In the [Firebase Console](https://console.firebase.google.com/), enable **Authentication → Sign-in method → Email/Password**.
   - Enable **Cloud Firestore** and publish the owner-only security rules from [`firestore.rules`](firestore.rules) (no test mode):
     ```
     match /users/{userId}/{document=**} {
       allow read, write: if request.auth != null && request.auth.uid == userId;
     }
     ```
3. **YouTube Data API v3 Key (Optional)**:
   - To enable live YouTube Data API v3 search, add your key to `local.properties` (never committed to Git):
     ```properties
     YOUTUBE_API_KEY=your_youtube_data_api_v3_key
     ```
   - Without a key, the Video section still works using YouTube oEmbed URL import, InnerTube search and cached results.
4. **Build & Run**:
   ```bash
   ./gradlew :app:assembleDebug
   ./gradlew :app:testDebugUnitTest
   ./gradlew :app:lintDebug
   ```

---

## Libraries Used

| Library | Purpose |
| --- | --- |
| Jetpack Compose & Material 3 | Declarative UI, custom theme, navigation, animations |
| Navigation Compose | Single-Activity multi-screen navigation with typed arguments |
| Hilt (`dagger.hilt`) | Dependency injection across all layers |
| Retrofit 2 + Gson + OkHttp | REST API calls (iTunes Search, YouTube Data v3, YouTube oEmbed) and file downloads |
| Room (`room-runtime`, `room-ktx`) | Local SQLite database with `Flow` DAOs and offline API caching |
| Jetpack DataStore Preferences | Persistent theme, accent color, and sort order settings |
| Firebase Auth & Cloud Firestore | User authentication and per-user cloud sync (`users/{uid}`) |
| Coil 3 | Asynchronous image loading for thumbnails and album art |
| Kotlin Coroutines & Flow | Structured concurrency (`viewModelScope`, `Dispatchers.IO`, `StateFlow`) |

---

## Architecture

```mermaid
flowchart TB
    UI["Presentation Layer\n(Compose Screens + ViewModels + StateFlow<UiState>)"]
    Domain["Domain Layer (Pure Kotlin)\n(Models + Use Cases + Repository Interfaces)"]
    Data["Data Layer\n(Repository Impls + Room DAOs + DataStore + Retrofit APIs + Firebase + MediaDownloadService)"]
    DI["DI Layer\n(Hilt @Module classes)"]

    UI --> Domain
    Data --> Domain
    DI -.-> UI
    DI -.-> Domain
    DI -.-> Data
```

### Package Tree

```text
app/src/main/java/com/example/mediavaultapp/
├── MainActivity.kt
├── MediaVaultApp.kt
├── data/
│   ├── LibrarySync.kt
│   ├── local/db/
│   │   ├── Daos.kt
│   │   ├── Entities.kt
│   │   ├── EntityMappers.kt
│   │   └── MediaVaultDatabase.kt
│   ├── remote/
│   │   ├── MusicApi.kt
│   │   ├── TrackDto.kt
│   │   └── YouTubeApi.kt
│   ├── repository/
│   │   ├── AudiobookRepositoryImpl.kt
│   │   ├── AuthRepositoryImpl.kt
│   │   ├── SettingsRepositoryImpl.kt
│   │   ├── SongRepositoryImpl.kt
│   │   ├── VaultRepositoryImpl.kt
│   │   └── VideoRepositoryImpl.kt
│   └── service/
│       └── MediaDownloadService.kt
├── di/
│   ├── AccountDatabases.kt
│   ├── DataModule.kt
│   ├── DatabaseModule.kt
│   ├── FirebaseModule.kt
│   └── NetworkModule.kt
├── domain/
│   ├── model/
│   │   ├── MediaModels.kt
│   │   └── Song.kt
│   ├── repository/
│   │   ├── AudiobookRepository.kt
│   │   ├── AuthRepository.kt
│   │   ├── SettingsRepository.kt
│   │   ├── SongRepository.kt
│   │   ├── VaultRepository.kt
│   │   └── VideoRepository.kt
│   └── usecase/
│       ├── GetFavoriteSongsUseCase.kt
│       ├── GetFilteredSongsUseCase.kt
│       ├── MediaSearchUseCases.kt
│       └── VaultUseCases.kt
└── presentation/
    ├── AppNavigation.kt
    ├── Components.kt
    ├── MainViewModel.kt
    ├── Routes.kt
    ├── audiobooks/
    ├── auth/
    ├── detail/
    ├── favorites/
    ├── home/
    ├── list/
    ├── settings/
    ├── theme/
    ├── music/
    ├── player/
    ├── PlaylistLinks.kt
    ├── vault/
    └── videos/
```

---

## Requirements & Skills Mapping

| ID | Requirement | Implemented In |
| --- | --- | --- |
| AR-1 | `presentation/`, `domain/`, `data/`, `di/` packages | Project tree above |
| AR-2 | Clean `domain/` (no Android/Room/Retrofit/Firebase imports) | `domain/model/`, `domain/repository/`, `domain/usecase/` |
| AR-3 | Repository interfaces in `domain/`, impls in `data/` | `domain/repository/*.kt` & `data/repository/*Impl.kt` |
| AR-4 | Use cases hold business logic | `domain/usecase/VaultUseCases.kt`, `MediaSearchUseCases.kt`, `GetFavoriteSongsUseCase.kt`, `GetFilteredSongsUseCase.kt` |
| AR-5 | One ViewModel per screen exposing read-only `StateFlow<UiState>` | `AuthViewModel`, `HomeViewModel`, `VideosViewModel`, `AudiobooksViewModel`, `VaultViewModel`, `VaultDetailViewModel`, `LibraryViewModel`, `DetailViewModel`, `FavoritesViewModel`, `MusicStudioViewModel`, `PlaylistDetailViewModel`, `SettingsViewModel` |
| AR-6 | Unidirectional data flow (UDF) | All `*Route` / `*Screen` composables in `presentation/` |
| AR-7 | Hilt DI modules + `@HiltAndroidApp` | `di/DataModule.kt`, `DatabaseModule.kt`, `FirebaseModule.kt`, `NetworkModule.kt`, `MediaVaultApp.kt` |
| AR-8 | DTO & Room entity mappers | `data/local/db/EntityMappers.kt`, `data/remote/TrackDto.kt`, `YouTubeApi.kt` |
| AR-9 | Single-Activity app hosting only `NavHost` | `MainActivity.kt`, `presentation/AppNavigation.kt` |
| AR-10 | `Service` registered in manifest | `data/service/MediaDownloadService.kt`, `AndroidManifest.xml` |
| FN-1 | Install, sign in and follow the main flow | MainActivity → Home → Music Studio → Vault |
| FN-2 | Full CRUD (Create, Read, Update, Delete) | `VaultScreen.kt`, `VaultDetailScreen.kt`, `VaultRepositoryImpl.kt` |
| FN-3 | 4+ screens with Navigation Compose + route arguments | `presentation/AppNavigation.kt`, `Routes.kt` (`detail/{songId}`, `vault/{itemId}`) |
| FN-4 | REST API calls via Retrofit + Gson | `data/remote/MusicApi.kt`, `YouTubeApi.kt` |
| FN-5 | Loading, Empty, and Error + Retry states | `LibraryScreen.kt`, `VideosScreen.kt`, `AudiobooksScreen.kt`, `VaultScreen.kt`, `DetailScreen.kt` |
| FN-6 | Room local database with `Flow` DAOs | `data/local/db/MediaVaultDatabase.kt`, `Entities.kt`, `Daos.kt` |
| FN-7 | DataStore saves user settings | `data/repository/SettingsRepositoryImpl.kt` |
| FN-8 | Offline API caching in Room | `SongRepositoryImpl.kt`, `VideoRepositoryImpl.kt`, `AudiobookRepositoryImpl.kt` |
| FN-9 | Rotation & lifecycle state survival | ViewModels + `rememberSaveable` across forms/dialogs |
| FN-10/11 | `viewModelScope`, `Dispatchers.IO`, `stateIn`, `catch`/`try-catch` | All ViewModels and Repositories |
| FN-12 | Runtime permission (`POST_NOTIFICATIONS`) | `settings/SettingsScreen.kt` and `MediaDownloadService.kt` |
| FN-13 | Firebase Auth (sign up, sign in, sign out, persistent session) | `AuthRepositoryImpl.kt`, `AuthScreen.kt`, `SettingsScreen.kt` |
| FN-14 | Firestore under `users/{uid}` + owner-only rules | `VaultRepositoryImpl.kt`, `firestore.rules` |
| UI-1..10 | Compose Material 3 custom theme, dark mode, accessibility, animations | `presentation/theme/Theme.kt`, `AccentColor.kt`, `Components.kt` |
| CQ-1, CQ-2 | Kotlin data classes and nullable values | Domain models and entity mappers |
| CQ-3, CQ-4 | Class responsibilities and static checks | Repository interfaces and `:app:lintDebug` |
| DD-1, DD-2, DD-3 | Source history, setup and architecture | Git log and sections above |
| DD-4, DD-5, DD-6 | Screenshots, demo and debug build | Delivery section below |
| DD-7 | Skills mapping | This table |

## Defense walkthrough

1. Sign in, search for a video and save it. Explain how Room updates the UI immediately and Firestore stores the account copy.
2. Open Vault, edit a title, cancel the discard prompt and save. Create a playlist and preview its sharing dialog.
3. Download an item, disconnect and play it locally. Explain why the notification permission is optional.
4. Reconnect, allow pending sync to complete and sign out. Use a second test account to show a separate library. Return to the first account and confirm the original item remains.
5. See [the test plan](docs/verification.md) for expected results and recovery checks.

## Delivery

[Download MediaVault for Android](https://github.com/meirbai/MediaVaultApp/releases/download/defense-v1.0.1/MediaVault-debug.apk) · [Release and SHA-256 checksum](https://github.com/meirbai/MediaVaultApp/releases/tag/defense-v1.0.1)

Build the debug APK with `./gradlew :app:assembleDebug`. The output is `app/build/outputs/apk/debug/app-debug.apk`. See [GitHub Releases](https://github.com/meirbai/MediaVaultApp/releases) for published builds.
