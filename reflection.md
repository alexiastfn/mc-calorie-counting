# Prototype reflection: where AI stopped

## M1

## What AI did well

- Reproduced the exact course toolchain by reading the lab project first (Gradle, AGP, Kotlin,
  Compose BOM, version catalog), so the prototype started from known-good versions.
- Generated the boilerplate fast: the type-safe navigation graph with a bottom bar, seven screens,
  a ViewModel per screen, and the stateless/stateful composable split.
- Produced believable sample data, including real Open Food Facts products with images (and one
  product with missing nutrition data, which exercises the "incomplete" path).
- Wrote the pure `NutritionCalculator` with unit tests and a ViewModel test that uses fake repositories.
- Drove the app on the emulator with `adb` to check the flows and the process-death demo.

## What broke when you stressed it

- **Rotate the device:** state survived. Typed grams in Food detail and the logged meals are still
  there after rotating, because state lives in ViewModels and `SavedStateHandle`. But the layout is
  not adapted to landscape: on Food detail the image and the bottom bar take the whole screen height,
  so the grams field and the "Log" button are only reachable by scrolling.
- **Kill and reopen the app:** partly. After `adb shell am kill`, the typed grams, the selected meal
  type and the back stack (Today → Search → Food detail) come back. Every meal logged during the
  session is gone and the seed data reappears, because the repositories are in-memory fakes: nothing
  is saved to disk.
- **Airplane mode:** graceful. Search, logging and Today keep working because all data is local;
  product images that are not cached show the error placeholder instead of crashing. But this only
  works because there is no network code at all: there is no real food search, no backup, and no
  notion of "pending, not yet synced".
- **500 items in a list:** not tested; the seed data has only 7 foods and 6 meals. All lists use
  `LazyColumn` with stable keys, so it should scroll fine, but search filters the whole list in
  memory on every keystroke, which will not hold for a real food database.
- **Two people editing the same data:** there is no sync and no conflict handling. Each phone has its
  own in-memory log, so two devices would simply disagree and nothing would be backed up.

## What is missing for production

| Gap in the prototype | Lab that fixes it |
|---|---|
| UI and logic are separated (ViewModels, `StateFlow<UiState>`, `SavedStateHandle`), but the data layer is only fakes | Lab 4 (architecture) |
| No data from a real server: food search and barcode lookup must come from Open Food Facts | Lab 5 (networking) |
| Nothing is saved on the device: logged meals are lost when the process dies | Lab 6 (persistence) |
| Does not work offline in the real sense: no "pending" state, no upload, no background sync | Lab 7 (offline-first, WorkManager) |
| Dependencies wired by hand in `AppContainer` | Lab 8 (dependency injection) |
| Only two test classes and no CI; nothing stops a broken change | Lab 9 (testing, CI) |
| No mobile-computing concept yet: photo recognition is a placeholder | Lab 10 (integrated concept) |

Gaps specific to this app:

| Gap | Where it is addressed |
|---|---|
| Open Food Facts limits search to 10 requests/min per user: search must be debounced and served from Room first | M2 (networking + persistence) |
| Crowd-sourced nutrition data can be missing or wrong; the app must show "incomplete" rather than crash | M2 (`FoodMapper`, null nutrients) |
| Deletes are hard deletes; offline deletes would never reach the backup, so they need soft-delete tombstones and a client uuid per entry | M2 (Room + sync) |
| Doze can delay uploads for hours; the UI must show a "pending" badge instead of waiting for the network | M2 (WorkManager) |
| Notification permission flow (rationale after the first log, graceful denial, re-request from Settings) | M2 (POST_NOTIFICATIONS) |
| The recognition threshold (0.6 to start) must come from measuring both engines on ~30 photos (latency, top-1/top-3 accuracy, bytes uploaded) | M3 (integrated concept, SYSTEMS.md) |
| Landscape layout of Food detail hides the grams field | Later polish (not graded) |

## One sentence

AI gave me a prototype that looks and navigates like the real app, but not the decisions about where
meal data lives, what happens with no signal, and where food recognition runs, because those depend
on my users' privacy and connectivity constraints and have to be measured and defended by me, not
pattern-matched.


## M2 Emulator Stress Checks

Run on `Medium_Phone_API_37.0` (Android API 37) against the current build (`README.md` + PRs #1–#13 + local `app/google-services.json`).



## 1. Rotate on FoodDetail

- **Observed:**
  - Opened **Nutella**, typed `150` in Grams where portrait (`1080×2400`) showed `150`, `809 kcal`, `P 9 g / C 86 g / F 46 g`, and the **Log** button all visible on screen.
  - Rotated to landscape (`2400×1080`): the top bar, hero image and bottom nav bar filled the entire screen height. `Per 100 g`, `Grams`, meal chips, portion totals and **Log** were completely below the fold until scrolling. Even after scrolling down once, the `Grams` field sat right behind the floating center FAB requiring a second scroll to reach **Log**.
  - Rotating again to portrait preserved `150` and `809 kcal` with zero data loss.
- **Conclusion:** **State survival passes** (`SavedStateHandle` and ViewModel works across config changes). However, the M1 landscape layout issue is still here.






## 2. Process death (`adb shell am kill mobile.caloriecounter`)

- **Observed:**
  - First logged **Nutella 150 g** (`809 / 2000 kcal`) and 5s it took to sync to Firestore and also showed the **`Synced`** badge. The notification permission rationale card (`"Know when your meals are backed up"`) appeared right after the first log; tapped **`Not now`**.
  - Navigated `Today to Search ("nut") to FoodDetail ("Nut", which was fetched on the spot from search.openfoodfacts.org)` and typed `150` in Grams (`1020 kcal`), after that the button was pressed **Home**.
  - Verified process alive (`PID 2502`), with `adb shell am kill mobile.caloriecounter` was verified dead (`PID NONE`), reopened from Recents, with a new process (`PID 5271`).
  - Reopened directly on **FoodDetail** with `150` g (`1020 kcal`) intact.
  - After pressing **Back** to return to **Search**, there `"nut"` was still in the search field and the cached Open Food Facts results (`Nut`, `Nut Butter Nuts`, `Nutella`, `Nutella Biscuits`, `Nuts`) still present in Room.
  - Pressed **Back** again to return to **Today** showing `809 / 2000 kcal`, **Nutella 150 g (`Synced`)** and the notification rationale card was not visible (since DataStore persisted `notificationPermissionAsked = true`).
- **Conclusion:** **Fully passes.** If in M1, where logged meals vanished on `am kill`, now **everything survives process kill**: UI input (`SavedStateHandle`), navigation back stack, cached OFF foods (Room), logged meals, sync state (Room), settings/permission flag (DataStore).






## 3. Airplane mode (offline search, log, edit, delete + reconnect sync)

- **Observed:**
  - Enabled Airplane mode.
  - **Cached search (`"ban"`):**  showed **`Banana (89 kcal/100 g)`** from the local Room alongside the banner **`"Offline: showing saved foods only."`**.
  - **Uncached search (`"boeuf"`):** showed **`"Offline: showing saved foods only."`** and **`"No saved foods match, and you are offline."`** without a crash or error dialog.
  - **Offline log:** logged **Banana 100 g**, Today page was immediately updated to `898 / 2000 kcal` with Banana showing the **`Pending`** badge (Nutella remained `Synced`). Opening Banana showed `"Saved on this phone; it will be backed up when online."`.
  - **Offline delete:** deleted Banana disapeared from Today (`898 to 809 kcal`).
  - **Offline edit:** edited Nutella `150 g to 100 g`, Today page updated to `539 / 2000 kcal` and Nutella's badge changed from **`Synced`** to **`Pending`**.
  - **Reconnect:** disabled Airplane mode; after 10 seconds, Nutella changed from **`Pending`** to **`Synced`** (verfied in Firestore); also the deleted Banana synced too and disappeared from the db.
- **Conclusion:** **It works.** The offline-first behavior is working: reads/writes never block on network, deletes use badges, edits re-queue as `Pending` and reconnection syncs to Firestore.





## 4. Doze (`dumpsys deviceidle force-idle`). Settings notification re-request.

- **Observed:**
  - Forced deep Doze (`dumpsys battery unplug`, `dumpsys deviceidle force-idle`: verified by `deep state: IDLE`).
  - Edited Nutella `100 g to 120 g` **while the app stayed open in the foreground**; Nutella turned **`Synced`** fast instead of staying `Pending`.
  - Checked **Settings** after tapping `"Not now"` earlier; can be seen **`Notifications: off`** with a **`Turn on`** button (`"Only used for the 'meals backed up' message. Backup works either way."`).
- **Conclusion**
  - Settings flow works


## Overall conclusion

- **Fixed since M1:** real Open Food Facts search (`search.openfoodfacts.org`), Room persistence across `am kill`, DataStore settings and notification permission flow, offline log/edit/delete with `Pending`/`Synced` badges, live Cloud Firestore backup via WorkManager all work on the emulator (_it works on my machine_ quote).
- **Still open:** FoodDetail landscape layout and M3 items.