# AI-use log

Append-only log of AI use on this project, one section per team member. One row per meaningful AI
interaction: what I was trying to do, what I prompted, what the model produced, and what I accepted
or rejected.

## Member A (alexiastfn)

| Date | What you were trying to do | What you prompted (short) | What the model produced | What you accepted or rejected, and WHY |
|---|---|---|---|---|
| 2026-10-31 | Start the M1 prototype on exactly the same Android toolchain as the course labs | Read the handout and the spec, inspect `lab2-compose` (read-only) and report the Gradle/AGP/Kotlin/SDK versions and the dependency style before writing any code; then build the prototype in small steps, asking me at each decision point | A summary of the lab setup: Gradle 9.7.0, AGP 9.4.1, Kotlin 2.4.21, Compose BOM 2026.09.00, Navigation 2.10.2, compileSdk 37 / minSdk 26, JVM 17, a version catalog. It also pointed out what was missing (ViewModel, test libraries, Coil) and two conflicts between my plan and the PDFs (Hilt and the `m1` tag are both deferred for now) | Accepted: the lab2 catalog plus the lifecycle/coroutines/junit versions from the lab4 catalog; add Coil 3.6.0 now; package `mobile.caloriecounter`; branch `feature/m1-prototype` |
| 2026-10-31 | An empty app that builds before any screens exist | Scaffold the project from the lab toolchain | The wrapper and Gradle files copied from the lab, the extended version catalog, `app/build.gradle.kts`, the manifest, a placeholder `MainActivity`, `.gitignore`, README | Kept all of it |
| 2026-10-31 | Domain interfaces, sample data and the calorie math, before any UI | Domain layer with in-memory fakes and manual dependency wiring | `domain/` (models, `FoodRepository`, `MealRepository`, `SettingsRepository`, `FoodRecognizer`, `NutritionCalculator`), in-memory fakes in `data/fake/` seeded with real Open Food Facts products, `FakeFoodRecognizer`, `AppContainer` + `CalorieApp`, `NutritionCalculatorTest` | Chose "AppContainer in Application" rather than a global service locator, because it maps directly onto Hilt in M3. From this point I commit the changes myself |
| 2026-10-31 | All screens and the two list→detail flows, with state that survives process death | Navigation graph, screens and ViewModels | `@Serializable` routes and the `AppNavHost` with a bottom bar; for each screen a ViewModel with one `StateFlow<UiState>` plus a stateful `XxxScreen` and a stateless `XxxContent`; user input in `SavedStateHandle`; Coil `FoodImage`; `TodayViewModelTest` | Chose "One data class" per screen for UI state, instead of a sealed Loading/Content |
| 2026-11-01 | Open the project in my Android Studio | Pasted the error: Studio 2025.3.2 supports AGP only up to 9.1.x, and the lab pins 9.4.1 | Two options: update Android Studio, or lower AGP | First chose to update Studio, then went with lowering AGP so I could keep my current IDE. I set it to 9.1.1 myself |
| 2026-11-01 | The Lab 3 documents for M1 | Put this log in the Lab 3 table format and fill in `app-idea.md` and `reflection.md` from the Lab 3 templates | This table, `app-idea.md` from the spec, and `reflection.md` based on stress checks it ran on the emulator (rotation, kill/reopen, airplane mode) | To review and edit in my own words before submitting |

## Prompts worth remembering

- Asking it to inspect the lab project and report the versions before writing any code, so the
  project reused the exact course toolchain instead of guessed versions.
- Asking it to stop at each decision point and offer options, so the choices (dependency versions,
  DI wiring, UI state shape) stayed mine.

## One thing AI got wrong, or could not tell me, on this project

_Draft, to rewrite in my own words:_ At the start, the AI said my installed JDK 21 was fine, based
only on `java -version`. That installation turned out to be a JRE without `javac`, and the first
build failed. Later, while testing on the emulator, it blamed the Settings screen for losing a digit
when the real cause was its own `adb` tap hitting the on-screen keyboard. Both times, building and
running the app caught the mistake, not the AI's explanation.


-----------

## M2

### Member A (Alexia)

1. feature/ui-on-room (PR #3)
   - I wanted the UI strictly offline-first before the real database even existed. I set the rule that screens only read from the local store and never wait on a network response directly. To stay under Open Food Facts' 10-searches-a-minute limit, I designed a Flow pipeline with a 400ms debounce and a 2-character minimum, plus sync badges so users see local saves immediately. Once I locked that flow in, I had the agent wire up the ConnectivityManager observer, update the in-memory fakes and scaffold the Compose state handling.

2. feature/m2-contract (PR #4)
   - Before either of us wrote real persistence or networking code, I designed the shared contract my teammate would build against. I defined the uuid and updatedAt fields for idempotent Last-Write-Wins syncs and split the error contract so BackupUnavailableException triggers a worker retry while rejected marks a row failed permanently. The agent generated the data classes, built FakeMealBackupApi with toggleable offline and rejection switches so my teammate could test his worker immediately and wrote 5 SearchViewModelTest cases.

3. feature/off-network (PR #5)
   - Open Food Facts data is crowd-sourced and messy. Nutrients show up as numbers, strings with commas, nulls or straight garbage. I specified a custom LenientDoubleSerializer, domain validation rules to drop impossible calorie values, typed error states and a custom User-Agent with 10s/15s timeouts. The agent implemented the Retrofit interfaces, wrote FoodMapper, bundled the 28-item generic_foods.json fallback and generated MockWebServer tests for malformed responses and 429 rate limits.

4. feature/food-repository (PR #11)
   - Once my teammate merged Room, I designed the caching and eviction policy. Stale refreshes only touch foods logged in the last 30 days that are over 7 days old, capped at 50 items spaced 4 seconds apart so we stay under 15 barcode lookups a minute, followed by a 90-day cleanup of unused entries. I also switched our endpoint to search.openfoodfacts.org after noticing the legacy endpoint throwing 503s and spotted that brand tags needed language prefixes like xx: stripped. The agent implemented OfflineFirstFoodRepository, swapped the fakes in AppContainer and wrote 9 repository tests.

5. feature/notification-permission (PR #12)
   - Asking for notification permissions on cold launch gets an instant denial. I decided to trigger the Android 13+ prompt right after the user logs their first meal when the backup notification actually makes sense, with a fallback to system settings if permanently denied. The agent wrote the LifecycleResumeEffect permission helper, added the rationale card and updated TodayViewModelTest and SettingsViewModelTest.



### Member B (sabin)

1. **feature/room-schema (PR #6)**

I mapped out a 4-entity Room schema with ON DELETE RESTRICT so cached foods can't get evicted while a meal still references them. I also set up soft-delete badges(PENDING, SYNCED, FAILED) and fixed-width converters so SQLite substr() day-grouping wouldn't break. Once I had those constraints locked down I had the agent generate the entities, the four Flow DAOs, the SQL SUM queries and the 35-item JSON seed transaction. It also wrote 9 tests. I reviewed the SQL, tweaked an index and merged it.

2. **feature/offline-repositories (PR #7)**
   
I wanted the repositories completely decoupled from WorkManager so we could run fast JVM unit tests without Android framework glue. I wrote the SyncScheduler interface and defined the state reset rules so editing a SYNCED row flips it back to PENDING. From there the agent wired up OfflineFirstMealRepository and DataStoreSettingsRepository, added the IOException fallbacks and generated 7 unit tests using TemporaryFolder and fake DAOs.

3. **feature/sync-workers (PR #8)**
   
Firestore caps batch writes at 500, and rapid user edits shouldn't cancel a sync that is already running. I specified ExistingWorkPolicy.KEEP with a 30-second exponential backoff, <= 500 chunking and a split between transient retries and permanent rejections. The agent wrote UploadEntriesWorker, RefreshFoodCacheWorker and the API 33+ notification channel boilerplate. I also had it write a 505-entry boundary test to make sure the chunking logic actually worked.

4. **feature/firestore-backup (PR #9)**
   
The biggest trap with Firestore and Room is letting Firestore's local disk cache fight Room for offline authority. I disabled it using MemoryCacheSettings, enforced transaction-based Last-Write-Wins on updatedAtEpochMillis and isolated error codes into a pure Kotlin enum so JVM tests wouldn't choke on Android SparseArray stubs. The agent implemented FirestoreMealBackupApi, made the Gradle plugin conditional so CI still builds without google-services.json and generated 8 unit tests for partial rejections and NOT_FOUND idempotency.

5. **feature/wire-backup (PR #10)**

I set the fallback rule to check FirebaseApp.getApps() at runtime and drop down to FakeMealBackupApi if credentials are missing so fresh clones don't crash on boot. The agent wired AppContainer and ran the test suite across 49 JVM tests, lint and 13 emulator tests.