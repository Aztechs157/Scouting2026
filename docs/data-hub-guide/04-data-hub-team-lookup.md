# Step 4: Data Hub, look up a team

**Branch:** `hub/04-data-hub-team-lookup` (starts from `hub/03-navigation-drawer`)
**Files:** `activityDataShowing.java` (rewritten), `activity_data_showing.xml` (rewritten), new `MatchHistoryAdapter.java`, new `item_match_history.xml`, `AndroidManifest.xml`

## What you'll build

The Data Hub page from step 3 becomes useful. Type a team number, pick it, and see:

- four **summary cards**: average auto fuel, average teleop fuel, average passing, and climb rate,
- a **match history** list, one row per match, sorted by match number,
- a **details pop-up** when you tap a row, with everything the scout recorded.

No charts yet. Those come in steps 5 and 6.

## How the data flows

```
Documents/match_scouting_*.csv ──loadLocalData()──▶ List<MatchData> allMatches
                                                    Set<String>      teamNumbers ──▶ search box suggestions
pick a team ──updateDashboard(team)──▶ filter allMatches ──▶ averages ──▶ summary cards
                                                         └─▶ adapter.updateData(...) ──▶ RecyclerView rows
tap a row ──showMatchDetails(match)──▶ MaterialAlertDialog
```

### `loadLocalData()`: reading the files

1. `Environment.getExternalStoragePublicDirectory(DIRECTORY_DOCUMENTS)` is the same folder `activityAfterMatch` saves to.
2. `listFiles(filter)` returns only names that start with `match_scouting_` and end with `.csv`.
3. For each file, read the first line, `split(",", -1)`, and build a `MatchData` (step 2).
4. Skip rows where `teamNum` is null (too short or from an older version).

The `try (BufferedReader br = …)` form is **try-with-resources**: Java closes the file for you, even if an exception happens.

### The search box

An `AutoCompleteTextView` with an `ArrayAdapter<String>` of every team number seen. Suggestions start after **two** typed characters (that's the default threshold). Picking one calls `updateDashboard(team)`.

### `RecyclerView` + `MatchHistoryAdapter`

A `RecyclerView` doesn't create one view per match. It creates enough rows to fill the screen and **recycles** them as you scroll. To do that, it needs an *adapter* with three jobs:

| Method | Job |
|---|---|
| `onCreateViewHolder` | Inflate `item_match_history.xml` once per *visible* row |
| `onBindViewHolder(holder, position)` | Fill that row with `matches.get(position)` |
| `getItemCount` | How many rows there are |

The `ViewHolder` keeps the `findViewById` results, so they're looked up once per row, not on every scroll. The adapter takes an `OnMatchClickListener`, an interface the activity implements with `this::showMatchDetails`. That way the adapter never needs to know about dialogs.

### Sorting matches

Match numbers are stored as text, and as text `"10"` sorts before `"9"`. The comparator parses them to `int`s first and falls back to text comparison if that fails.

### Manifest: storage permissions

```xml
<uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE" android:maxSdkVersion="32" />
<uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE" android:maxSdkVersion="32" />
android:requestLegacyExternalStorage="true"
```

These help only on **older** Android versions. On Android 11+ the app can always see the CSVs **it wrote itself**, but **not** CSVs that came from another tablet or a USB copy. That's the problem the team hit at NERD, and step 7 deals with it. For now, test with matches scouted on the same tablet.

> The original PR also added `READ_MEDIA_IMAGES` / `VIDEO` / `AUDIO`. Those cover photos, videos and music only and do nothing for `.csv` files, so this branch leaves them out.

## Reproduce it yourself

1. `git switch -c my-step-4 hub/03-navigation-drawer`
2. Build the layout first: drawer + toolbar (copy from step 3), then a search box, four cards and a `RecyclerView`. Run the app to check it.
3. Write `item_match_history.xml`, then `MatchHistoryAdapter`. Test it with a hard-coded list of two `MatchData`s before reading any files.
4. Write `loadLocalData()` and `updateDashboard()`.
5. Add the details dialog.
6. `git diff hub/04-data-hub-team-lookup my-step-4`

## Check your work

Scout two or three matches for the same team on the tablet (any values), then open **View Dashboard**:

- Typing the first two digits of the team suggests it.
- The cards show averages you can check by hand. Remember fuel is `shots × accuracy`, rounded.
- Rows are sorted by match number, and tapping one opens the details.

## Exercises

1. The details dialog says *Fuel Scored: 10*, but that's the number of **shots**. The list row shows the accuracy-adjusted number. Make the labels honest.
2. Show a friendly *"No match files found"* message when `allMatches` is empty.
3. Climb rate checks for `"None"` and `"Nothing"`. Which of those can actually appear in a CSV? (Look at `strings.xml`.)
