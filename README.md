# Calorie Counter (mc-calorie-counting)

Mobile Computing project, MSc PDCS, UPB, 2026–2027.

An **offline-first Android calorie counter**. You log meals by searching for a food, by scanning a
barcode in a photo, or by recognizing the food in a photo, and **every log works with no network**:
the network only refreshes food data and backs up the meal log.

**The systems decision:** where food recognition runs. Meal photos are personal data and logging
must work offline, so recognition runs **on-device by default**. A cloud model is only an **opt-in
fallback** for low-confidence results, and the confidence threshold is chosen from measured latency
and accuracy of both engines.

AI use is logged in [`AI_USE_LOG.md`](AI_USE_LOG.md).

**Goals**
- Logging a meal works fully offline.
- Food recognition from a gallery photo, with an explicit, measured on-device vs. cloud placement decision.
- Every item of the handout's technical floor is met.

**Non-goals:** UI polish and animations, medical-grade nutrition accuracy, diet plans, accounts with
passwords, social features.

## How the app works

| Screen | What it does |
|---|---|
| **Today** (start) | Today's meals grouped by breakfast / lunch / dinner / snack; total kcal vs. daily goal |
| **Search** | Search foods (cached locally, refreshed from Open Food Facts) |
| **FoodDetail** | Nutrition per 100 g, product image, grams input, "Log" |
| **MealDetail** | Edit grams / meal type, delete, sync status |
| **AddFromPhoto** | Pick a photo → barcode match or food recognition → confirm |
| **History** | Past days with totals; tap a day to open it |
| **Settings** | Daily goal, "allow cloud recognition", notification permission |

There are two list→detail flows: Search → FoodDetail and Today → MealDetail. Everything the user
types or selects survives process death. Calories are always derived (`kcal = grams × kcalPer100g / 100`),
never stored.

**Architecture:** Kotlin, Jetpack Compose + Material 3, MVVM with unidirectional data flow. ViewModels
expose `StateFlow<UiState>` and depend only on repository interfaces in `domain/`. Only the
repositories and workers touch Room, Retrofit, Firebase or ML Kit.

```
UI (Compose) ──events──▶ ViewModel ──▶ Repository interfaces (domain/)
     ▲                       │                 │
     └──── StateFlow ◀───────┘        Room (source of truth) ◀── WorkManager sync ──▶ remote
```

**External data:** [Open Food Facts](https://world.openfoodfacts.org) (read-only food data and images,
no API key, rate-limited: 10 searches/min and 15 barcode lookups/min per user) and **Cloud Firestore**
as the backup store for the meal log, used only behind the `MealBackupApi` interface.

## Milestone plan

### M1: Prototype (due 1 Nov 2026)

An app skeleton that can grow into the full spec without a rewrite.

- [x] All screens on one type-safe Navigation Compose graph, with a bottom bar (Today, History, Settings)
- [x] Both list→detail flows working; logging a meal from FoodDetail updates Today's total vs. goal
- [x] MVVM + UDF: one `UiState` per screen, stateless composables, user input in `SavedStateHandle`
- [x] Process-death demo works: typed grams and the back stack come back after `adb shell am kill`
- [x] Domain interfaces (`MealRepository`, `FoodRepository`, `FoodRecognizer`, `SettingsRepository`)
      with **in-memory fakes**, wired by hand in `di/AppContainer`
- [x] Pure `NutritionCalculator` with JVM unit tests, plus a `TodayViewModel` test with fakes
- [x] Product images with Coil (placeholder / error states)
- [x] `AI_USE_LOG.md` and this README
- AddFromPhoto is a placeholder. Meals live in memory, so they are lost when the process dies
  (Room fixes this in M2).

### M2: Data layer (due 13 Dec 2026), current state

Make the app genuinely offline-first. Tag: `m2`.

#### M2 owners

Each owner answers for their area in the defence. Every PR was reviewed by the other member, so each
of us can also explain the other's code.

| Area | Owner       |
|---|-------------|
| **Architecture** | alexiastfn  |
| **Networking** | alexiastfn  |
| **Persistence** | sabinpocris |

**alexiastfn: Architecture + Networking**

- **Architecture:** MVVM with unidirectional data flow (one `UiState` per screen, stateless
  `XxxContent` composables, user input in `SavedStateHandle`), the repository boundary in `domain/`,
  manual DI in `AppContainer`, and the process-death behaviour.
- **The shared contract for M2** (PR #4 `feature/m2-contract`): the sync fields on `MealEntry`
  (`uuid`, `updatedAt`, `syncState`), the `MealBackupApi` interface with `BackupEntry`,
  `BackupResult` and `BackupUnavailableException`, `FakeMealBackupApi`, and
  `FoodRepository.refreshSearch` / `refreshStale`. This is what Persistence was built against.
- **Offline-first UI** (PR #3 `feature/ui-on-room`): search reads Room on every keystroke and
  refreshes from the network 400 ms after typing stops (`SearchViewModel`), the "Searching online" /
  "Offline" status, the Pending / Synced / Sync failed badges, and "incomplete" foods that can still
  be logged.
- **Networking: Open Food Facts** (PR #5, then PR #11 `feature/food-repository`): Retrofit API,
  client with a custom User-Agent and timeouts, DTOs that tolerate missing or badly typed nutrients,
  `FoodMapper`, error mapping (`RateLimited` / `Unavailable` / `BadResponse`), the switch to the
  `search.openfoodfacts.org` endpoint, the generic-foods seed file, and `OfflineFirstFoodRepository`
  (search through Room, caching results, barcode lookup, the stale refresh with 4 s between lookups,
  deleting old unused results).
- **The caching policy** below: its rules and their trade-offs.
- **Notification permission** (PR #12 `feature/notification-permission`): rationale card after the
  first logged meal, graceful denial, the "Notifications: on/off" row in Settings, falling back to the
  system settings when the permission is permanently denied.
- **UI restyle** (PR #13 `feature/ui`): dark theme and shared components.
- Answers in the defence for: why the UI never shows a network response directly, what happens on
  the 11th search in a minute or with missing nutrients, where typed grams live and why they survive
  `am kill`, what is cached on a fresh install with no signal, and when a food gets refreshed.

**sabinpocris: Persistence**

- **Room** (PR #6 `feature/room-schema`): `AppDatabase`, the entities (`FoodItemEntity`,
  `MealEntryEntity` with unique `uuid`, `updatedAt`, `deleted` tombstone and `syncState`,
  `DailyGoalEntity`, `RecognitionJobEntity`), the DAOs (every read a `Flow`, daily totals computed in
  SQL, the stale-food and cleanup queries), type converters, schema export, the first-launch seed,
  and the instrumented `MealDaoTest`.
- **Repositories and DataStore** (PR #7 `feature/offline-repositories`): `OfflineFirstMealRepository`
  (a write goes to Room as Pending immediately, an edit goes back to Pending, a delete is a soft
  delete), `DataStoreSettingsRepository` (daily goal with its history in `DailyGoalEntity`, the
  cloud-recognition opt-in, the "notification permission asked" flag), and swapping the fakes out
  of `AppContainer`.
- **WorkManager sync** (PR #8 `feature/sync-workers`): `SyncScheduler` / `WorkManagerSyncScheduler`,
  `UploadEntriesWorker` (unique `upload`, `KEEP`, `CONNECTED`, exponential backoff from 30 s, batches
  of at most 500, purging synced tombstones, the "N meals backed up" notification) and
  `RefreshFoodCacheWorker` (periodic 24 h, unique `refresh`, unmetered network and battery not low),
  with worker tests.
- **Firestore backup** (PR #9 `feature/firestore-backup`, PR #10 `feature/wire-backup`): the Firebase
  project (Anonymous Auth, Cloud Firestore, per-user security rules), `FirestoreMealBackupApi`
  (documents at `users/{uid}/entries/{uuid}`, last write wins in a transaction, idempotent deletes,
  Firestore's offline cache disabled, error mapping to retry vs. `rejected`) and wiring it into
  `AppContainer` with a fallback to the fake when `google-services.json` is missing.
- Answers in the defence for: why every entry has a `uuid` when Room already has an id, what happens
  when two phones edit the same meal offline, why a delete is a tombstone, why `KEEP` and not
  `REPLACE`, what Doze does to the sync, and what survives `adb shell am kill`.

- [x] **Room as the single source of truth:** `FoodItem`, `MealEntry` (client uuid, `syncState`
      PENDING / SYNCED / FAILED, soft-delete tombstone), `DailyGoal`, `RecognitionJob`; every read is
      a `Flow`, and the UI observes only Room. Schema exported to `app/schemas/` (version 1);
      every later schema change ships a migration.
- [x] **Open Food Facts via Retrofit:** text search (debounced 400 ms, Room first, network results
      upserted into Room) and barcode lookup; custom User-Agent; missing nutrients shown as "incomplete".
      Barcode lookup is used by the cache refresh; scanning a barcode from a photo comes in M3.
- [x] **Meal backup remote:** Firestore behind `MealBackupApi`, idempotent uploads by uuid,
      last-write-wins on `updatedAt`.
- [x] **WorkManager sync:** `UploadEntriesWorker` (unique, `CONNECTED`, retry with backoff) and
      `RefreshFoodCacheWorker` (periodic 24 h, `UNMETERED` + battery not low).
- [x] **POST_NOTIFICATIONS:** rationale after the first log, graceful denial (sync badge instead),
      re-request from Settings; the "N meals backed up" notification after a sync.
- [x] Settings stored in DataStore; process-death demo still works with real data.

#### How offline-first works

- **Reads** always come from Room. Search shows saved foods on every keystroke; 400 ms after typing
  stops, Open Food Facts is queried and the results are written into Room, so the list updates
  through the same `Flow`. Offline, the cached results stay and the screen says "Offline".
- **Writes** go to Room immediately as `PENDING` and never wait for the network. Logging, editing and
  deleting all work in airplane mode. A delete is a soft delete (tombstone) so it can still reach the
  backup later.
- **Upload:** every write enqueues the unique `upload` work (`ExistingWorkPolicy.KEEP`, network
  `CONNECTED`, exponential backoff). The worker sends pending entries in batches of at most 500
  (Firestore's batch limit), marks them `SYNCED`, and purges synced tombstones.
- **Backup rules** (`FirestoreMealBackupApi`): anonymous sign-in, one document per entry at
  `users/{uid}/entries/{uuid}`, so re-uploading the same entry overwrites it instead of duplicating it.
  A transaction keeps the version with the newer `updatedAt` (last write wins). Deleting a missing
  document counts as success. Network problems throw `BackupUnavailableException` (the worker retries);
  permanent errors come back as `rejected` (the entry is marked `FAILED`, no retry). Firestore's own
  offline cache is disabled, because Room is already the offline store.

#### Open Food Facts caching policy

| Question | Decision |
|---|---|
| What is pre-cached? | A seed written into Room on first launch: the sample foods plus 28 common generic foods (`assets/generic_foods.json`). The app is usable offline from the first start. |
| What is cached on use? | Every search result from Open Food Facts is saved in Room. Product images are cached by Coil. |
| When is it refreshed? | A food is refreshed whenever it shows up in a new search. `RefreshFoodCacheWorker` runs every 24 h on an unmetered network with battery not low, and re-fetches foods logged in the last 30 days whose data is older than 7 days (at most 50 per run). |
| What is never deleted? | A food that any meal entry uses, and the manual/generic seed foods. Open Food Facts foods that no meal uses and that were not refreshed for 90 days are deleted by the same worker. |
| What if a refresh fails? | The cached copy stays. A failed search shows "Offline: showing saved foods only"; a failed refresh retries on the next run. |
| Rate limits | 10 searches/min, 15 barcode lookups/min. The 400 ms debounce and the 2-character minimum keep search under the limit, and the refresh waits 4 s between barcode lookups. A 429 stops the refresh and keeps the cache. |

### M3: Final (due 11 Jan 2027)

DI, tests/CI and the integrated concept with its placement decision.

- [ ] **Hilt everywhere:** `AppContainer` is replaced by modules (database, network, repositories,
      recognition with `@OnDevice` / `@Cloud`, dispatchers); `@HiltWorker` for the workers.
- [ ] **Photo pipeline:** Photo Picker (no permission) → copy and downscale to app storage → ML Kit
      barcode scan first → otherwise food recognition → user picks a label → FoodDetail.
- [ ] **Two recognizers behind `FoodRecognizer`:** on-device (ML Kit / LiteRT with a food model) and
      cloud (Gemini via Firebase AI Logic), selected by a unit-tested `RecognitionPolicy`. Cloud only
      if the user opted in **and** on-device confidence < threshold (starting at 0.6) **and** the user
      taps "Try cloud". Offline → queued `RecognitionJob` handled by `CloudRecognitionWorker`.
- [ ] **Measurements** on ~30 food photos: latency (median, p90), top-1 / top-3 accuracy and bytes
      uploaded per engine; the threshold is chosen from these numbers.
- [ ] **Tests + CI:** JVM tests with fakes (calculator, policy, repositories, ViewModels, worker),
      an instrumented `MealDaoTest`, and GitHub Actions (`lint testDebugUnitTest assembleDebug`) required on every PR.
- [ ] **`SYSTEMS.md`** (the five questions: what binds, what will you do, what are you giving up,
      what breaks, what would change your mind), contribution statements, peer evaluations.

## Build and run

Toolchain (from the course labs): Gradle 9.7.0, Kotlin 2.4.21, Compose BOM 2026.09.00 (Material 3),
Navigation Compose 2.10.2, compileSdk/targetSdk 37, minSdk 26, JVM 17. AGP is 9.1.1 (the labs use
9.4.1) so that Android Studio 2025.3.2 can open the project. All versions are in `gradle/libs.versions.toml`.

You need a full **JDK 17** (a JRE is not enough) and **Android SDK Platform 37**. Open the folder in
Android Studio and press Run, or from a terminal:

```bash
./gradlew assembleDebug                # build the debug APK
./gradlew testDebugUnitTest            # JVM unit tests
./gradlew connectedDebugAndroidTest    # instrumented tests (needs a running emulator)
./gradlew installDebug                 # install on a running emulator/device
```

**Firebase (optional):** to back up meals to Firestore, put the project's `google-services.json` in
`app/`. It is not committed (it is in `.gitignore`). Without it the app builds and runs normally, and
the backup uses `FakeMealBackupApi` instead. The Firebase project has Anonymous Auth and Cloud
Firestore enabled, with security rules that let each user read and write only `users/{uid}/...`.

### Offline and sync demo

1. Turn on airplane mode, then log, edit and delete a meal. Everything works, and new entries show **Pending**.
2. Turn airplane mode off. The upload runs, the badges turn **Synced**, and the entries appear in the
   Firestore console under `users/{uid}/entries`.
3. To show Doze: `adb shell dumpsys deviceidle force-idle` keeps the upload waiting (entries stay
   Pending). Android Studio's **Background Task Inspector** shows `upload` (`CONNECTED`) and
   `refresh` (`UNMETERED`, battery not low).

### Process-death demo

1. Today → Add food → search "nut" → Nutella → type `150` in Grams.
2. Press Home, then run:
   ```bash
   adb shell am kill mobile.caloriecounter
   ```
3. Reopen the app from recents: FoodDetail shows 150 g again, and Back returns to Search with "nut"
   (the back stack Today → Search → FoodDetail is restored). Logged meals are in Room, so they come
   back too.

## File map (`app/src/main/kotlin/mobile/caloriecounter/`)

| Path | What it is |
|---|---|
| `CalorieApp.kt` | `Application`; creates the `AppContainer`, registers the backup notification channel, and schedules the periodic food refresh |
| `MainActivity.kt` | Single activity; hosts `AppNavHost` |
| `di/AppContainer.kt` | Manual DI: wires Room, Retrofit, Firestore and WorkManager behind the interfaces (becomes Hilt modules in M3) |
| `domain/` | Models, repository interfaces, `MealBackupApi`, `FoodRecognizer`, `NutritionCalculator` |
| `data/local/` | Room: `AppDatabase`, entities, DAOs, converters, first-launch seed |
| `data/repository/` | `OfflineFirstMealRepository`, `OfflineFirstFoodRepository`, `DataStoreSettingsRepository` |
| `data/remote/off/` | Open Food Facts: Retrofit API, client with User-Agent, DTOs, `FoodMapper`, `OpenFoodFactsDataSource` |
| `data/remote/backup/` | `FirestoreMealBackupApi` and its error mapping |
| `data/sync/` | `SyncScheduler`, `UploadEntriesWorker`, `RefreshFoodCacheWorker`, the backup notification |
| `data/seed/` | Generic foods loaded from `assets/generic_foods.json` |
| `data/fake/` | In-memory fakes used by the JVM tests, and the fallback `FakeMealBackupApi` |
| `recognition/FakeFoodRecognizer.kt` | Fixed-result recognizer (real engines in M3) |
| `ui/navigation/` | `Routes.kt` (`@Serializable` routes), `AppNavHost.kt` (graph + bottom bar with the add button) |
| `ui/<screen>/` | `XxxViewModel` + `XxxScreen` (stateful) / `XxxContent` (stateless) |
| `ui/common/` | Shared components (cards, buttons, calorie ring), `FoodImage` (Coil), the notification permission helper |
| `ui/theme/AppTheme.kt` | Dark theme: colours, type and shapes |

JVM tests (`app/src/test/`): `NutritionCalculatorTest`, `TodayViewModelTest`, `SearchViewModelTest`,
`SettingsViewModelTest`, `OfflineFirstMealRepositoryTest`, `OfflineFirstFoodRepositoryTest`,
`DataStoreSettingsRepositoryTest`, `FoodMapperTest`, `OpenFoodFactsDataSourceTest`, `GenericFoodsTest`,
`FirestoreMealBackupApiTest`, `RoomConvertersTest`.
Instrumented tests (`app/src/androidTest/`): `MealDaoTest`, `UploadEntriesWorkerTest`, `RefreshFoodCacheWorkerTest`.

Food data and images: Open Food Facts, under the Open Database License.
