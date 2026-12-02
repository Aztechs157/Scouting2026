# AGENTS.md

This file provides guidance to AI coding agents (and new contributors) working with code in this repository.

## Project

FRC match-scouting Android app (Java, single `:app` module) for the 2026 game **REBUILT** (fuel scoring, passing, Level 1–3 climbs, bump/trench). Package/namespace: `com.example.roboticsscoutingmatchapp`. minSdk 24, target/compile SDK 35, Java 11, AGP 8.8. Dependencies are in `gradle/libs.versions.toml`; MPAndroidChart comes from JitPack (repo declared in `settings.gradle.kts`).

## Commands

The dev machine runs Windows, so use `.\gradlew` from PowerShell (`./gradlew` in Git Bash).

```
.\gradlew assembleDebug            # build debug APK
.\gradlew installDebug             # install on connected device/emulator
.\gradlew assembleRelease          # release APK (a built copy is committed at app/release/app-release.apk)
.\gradlew lint
.\gradlew test                     # JVM unit tests (app/src/test)
.\gradlew test --tests "com.example.roboticsscoutingmatchapp.ExampleUnitTest"   # single test class
.\gradlew connectedAndroidTest     # instrumented tests, needs a device
```

The JVM tests are `MatchDataTest` (scoring and CSV parsing) plus the template `ExampleUnitTest`/`ExampleInstrumentedTest`. For UI changes, build and exercise the change on a device.

## Architecture

### Scouting flow and "save strings"

Each screen is a plain `AppCompatActivity`. There are no fragments, ViewModels or database. Most class names start lowercase (`activityPreMatch`, etc.); `ActivityCompetitionSelection` is the exception.

```
ActivityCompetitionSelection → activityPreMatch → activityAutonomous → activityTeleOp → activityAfterMatch → (save) → ActivityCompetitionSelection
```

Match state travels between screens as four comma-delimited strings in Intent extras: `"preMatch"`, `"auto"`, `"teleOp"`, `"postMatch"`. Every activity receives all four and forwards all four, both forward (Save/Next) and backward (Back). A screen rebuilds only its own string from its widgets. When a screen has a saved string, it restores its widgets by walking that string with `U.untilNextComma` / `U.nextCommaOn`. Each field ends with a trailing comma.

On save, `activityAfterMatch` concatenates the four strings and writes **one line with no header** to `match_scouting_<competition>_<team>_<match>.csv`, saved twice by `saveCsv()`: in the app-specific folder (`getExternalFilesDir(DIRECTORY_DOCUMENTS)`, i.e. `Android/data/<package>/files/Documents/`) and in public `Documents/`. `saveCsv()` returns success instead of throwing, so one failed copy can't stop the other, and the toast says which copies worked. Data leaves the tablets by copying the public files off.

### CSV column contract

The column order is an implicit contract shared by four places:
1. The string-building code in each activity's Save and Back handlers.
2. The restore/parse code at the top of each activity's `onCreate`.
3. `MatchData`'s constructor, which maps column indices. It needs ≥ 29 columns and silently skips shorter rows.
4. `activityAfterMatch`, which pulls team, match, competition and scout out of `preMatch` by comma position to build the filename.

Current layout (29 columns):
- 0–6 pre-match: competition, data version (`U.DATA_VERSION`), scout, team #, alliance color, match #, preloaded fuel
- 7–11 auto: starting position, fuel scored, accuracy, fuel passed, auto hang
- 12–17 teleop: fuel scored, accuracy, fuel passed, climb level, climb time, accuracy position
- 18–28 post-match: over bump, under trench, played defense, collected fuel, passed fuel, did nothing ("inactive" checkbox), other, defense received, stop reason, rank, comments

If you add, remove or reorder a field, update all four places and bump `U.DATA_VERSION`. Run free text through `U.stripText(..., U.DELIMITER)` so commas can't break the CSV. Restore code compares against the radio buttons' display text (e.g. `"Position 1"`, `"More Than 95%"`), so renaming a radio button's text in a layout breaks restoring that field.

### Other pieces

- **`U`**: a utility class that only uses its instance methods. It extends `AppCompatActivity` but is never started; it's created with `new U()`. Its methods read widget values as strings, strip delimiters, walk comma-delimited strings and step counter fields up or down.
- **Competition persistence**: `ActivityCompetitionSelection` stores `"<date>,<competition>"` in the internal file `matchAndDate`. If that date is today, it skips straight to pre-match. The `chooseNewCompetition` extra forces the picker to show.
- **Data Hub** (`activityDataShowing` + `MatchHistoryAdapter`): reads every `match_scouting_*.csv` in the app-specific and public Documents folders into `MatchData`, counting each filename once (a name is only marked as read after a successful read, so a bad copy can't hide a good one). On Android 11+ the app can't list shared files it didn't create (scoped storage), and no storage permission fixes that for CSVs, so other tablets' files come in through **Import CSVs**: the system file picker (`OpenMultipleDocuments`) hands back `Uri`s, `match_scouting_*.csv` files are copied into the app-specific folder, and `recreate()` reloads the screen. The manifest has no storage permissions; don't add `MANAGE_EXTERNAL_STORAGE`. It shows per-team averages, an MPAndroidChart line chart of scoring over matches, and a paginated bar-chart leaderboard filterable by competition and metric.
- **Scoring rules** live in `MatchData`. Fuel counts are multiplied by the accuracy bucket (e.g. "25%" → 0.25, ">95%" → 0.97) and rounded. Auto climb is +15; teleop climb L1/L2/L3 is 10/20/30. The dashboard and match history both use these calculated scores, so change the game's scoring rules here.
- **Navigation drawer**: `NavDrawer.setContentView(this, R.layout.x)` replaces `setContentView` and wraps the screen's layout in `res/layout/nav_drawer.xml` (DrawerLayout + NavigationView with `nav_header.xml` and `res/menu/nav_menu.xml`). It uses the theme's action bar (no Toolbar) with an `ActionBarDrawerToggle`, and Back closes the drawer first. Used on competition selection, pre-match and the Data Hub; the in-match screens (auto, teleop, after match) don't have it. The theme sets `android:windowBackground`, not `android:background`, or the action bar and drawer pick up the page color. With edge-to-edge on Android 15 the action bar overlays content, so screens pad `R.id.main` by the system-bar insets.
- `activityHumanScouting` is a stub that nothing links to.
- `docs/data-hub-guide/` is a 10-step student guide; step N matches branch `datahub/NN-…` (the stack also has `datahub/11-agents-md` for this file). Each guide quotes the code it adds, so keep the guide in step if you change that code.

### Python tooling (repo root)

`file_aggregator.py`/`.ipynb` and `Alliance Optimizer.ipynb` are off-device analysis scripts. They merge the per-match CSVs with pandas and do radar-chart alliance selection. **They are still written for the 2025 game** (coral/algae column names, hard-coded Windows paths and team lists). They have not been updated for the 2026 CSV layout above.
