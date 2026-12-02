# Step 4: Load the match files and look up a team

| | |
|---|---|
| **Branch** | `datahub/04-data-hub-load-and-search` |
| **Start from** | `origin/datahub/03-navigation-drawer` |
| **Files** | `activityDataShowing.java` and `res/layout/activity_data_showing.xml` (both rewritten) |
| **You'll learn** | Listing and reading files, `try`-with-resources, `Set` vs `List`, `AutoCompleteTextView` + `ArrayAdapter`, averaging, formatting numbers |

## What you're building

The first real version of the Data Hub:

```
┌──────────────────────────────────────────────────────────────┐
│ ☰  Data Hub                                                   │
├──────────────────────────────────────────────────────────────┤
│ 7 matches loaded                                              │
│ ┌ Search for a team ───────────────────────────────────────┐ │
│ │ 157                                                       │ │
│ └───────────────────────────────────────────────────────────┘ │
│ ┌────────────┐ ┌────────────┐ ┌────────────┐ ┌────────────┐   │
│ │Avg Auto Fuel│ │Avg TeleOp  │ │Avg Fuel    │ │ Climb Rate │   │
│ │    7.0     │ │   19.3     │ │   3.0      │ │    67%     │   │
│ └────────────┘ └────────────┘ └────────────┘ └────────────┘   │
└──────────────────────────────────────────────────────────────┘
```

When the screen opens, it reads every match file on the tablet into a list of `MatchData` objects (the class from step 2). Then you type a team number, pick it from the dropdown, and the four cards show that team's averages.

## Before you start

**Where the files are.** `activityAfterMatch` saves each match to the tablet's public **Documents** folder as `match_scouting_<competition>_<team>_<match>.csv`. Each file holds exactly one line.

**What the app is allowed to read.** On Android 11 and newer, an app can list and read files it created itself in Documents with no permission at all. Files that got there some other way (copied over USB, from another app) are invisible to it. That's fine for now, because we're reading matches this tablet scouted. Step 10 deals with files from other tablets.

**Test data.** You need a few matches on the tablet or emulator to see anything. Before you start coding, scout these two practice matches with the app (any competition, any scout name). We'll use them to check the math.

| | Match 1 | Match 2 |
|---|---|---|
| Team number | 9999 | 9999 |
| Match number | 1 | 2 |
| Auto: scoring (shots) | 10 | 8 |
| Auto: accuracy | 50% | 25% |
| Auto: passing | 2 | 0 |
| Auto: did the robot hang? | yes | no |
| TeleOp: scoring (shots) | 20 | 30 |
| TeleOp: accuracy | 75% | 50% |
| TeleOp: passing | 4 | 2 |
| TeleOp: climb | Level 2 | None |

Work out the expected answers now, by hand, using the rules from step 2 (fuel scored = shots × accuracy, rounded):

| | Match 1 | Match 2 | Average |
|---|---|---|---|
| Auto fuel scored | 10 × 0.50 = **5** | 8 × 0.25 = **2** | (5 + 2) / 2 = **3.5** |
| TeleOp fuel scored | 20 × 0.75 = **15** | 30 × 0.50 = **15** | **15.0** |
| Fuel passed (auto + teleop) | 2 + 4 = **6** | 0 + 2 = **2** | **4.0** |
| Climbed? | Level 2: yes | None: no | 1 of 2 = **50%** |

Make your branch:

```
git fetch
git switch -c my-step-4 origin/datahub/03-navigation-drawer
```

## Step by step

### 1. Replace the layout

`res/layout/activity_data_showing.xml` still holds a placeholder from the 2025 app. Open it, switch to the **Code** tab, delete everything, and build the new layout in three pieces.

**The outside: a scrolling column.**

```xml
<?xml version="1.0" encoding="utf-8"?>
<ScrollView xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:app="http://schemas.android.com/apk/res-auto"
    xmlns:tools="http://schemas.android.com/tools"
    android:id="@+id/main"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    tools:context=".activityDataShowing">

    <!-- A ScrollView can only have one child, so everything goes inside this LinearLayout -->
    <LinearLayout
        android:id="@+id/dashboard_content"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:orientation="vertical"
        android:padding="16dp">

        <!-- the pieces below go here -->

    </LinearLayout>
</ScrollView>
```

- The root keeps the ID `main`. The activity's `setOnApplyWindowInsetsListener(findViewById(R.id.main), …)` block pads this view so the page starts below the action bar. If you rename it, that line crashes.
- A `ScrollView` scrolls its content when it's taller than the screen. It's allowed **exactly one** child, so we put a vertical `LinearLayout` inside and add everything to that. Later steps add a chart and a list here, so the page will need to scroll.
- `layout_height="wrap_content"` on the inner layout means "as tall as your contents," which is what lets the `ScrollView` scroll it.
- `tools:context` only helps Android Studio's preview pick the right theme. It does nothing when the app runs.

**Piece 1: the match count and the search box.** Add these inside the `LinearLayout`:

```xml
        <!-- How many match files were read -->
        <TextView
            android:id="@+id/match_count_text"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:layout_marginBottom="8dp"
            android:text="0 matches loaded"
            android:textSize="16sp" />

        <!-- Team search: type a few digits, pick a team from the dropdown -->
        <com.google.android.material.textfield.TextInputLayout
            style="@style/Widget.MaterialComponents.TextInputLayout.OutlinedBox"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:layout_marginBottom="8dp"
            android:hint="Search for a team">

            <AutoCompleteTextView
                android:id="@+id/team_search_view"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:completionThreshold="1"
                android:inputType="number"
                android:padding="16dp" />
        </com.google.android.material.textfield.TextInputLayout>
```

- The match count is a quick sanity check. If it says 0 when you know you've scouted matches, the problem is in loading, not in the math.
- `TextInputLayout` is the Material "box with a floating label" look. The actual text field goes inside it.
- An `AutoCompleteTextView` is a text field that shows a dropdown of suggestions as you type. `completionThreshold="1"` starts suggesting after one character (the default is 2). `inputType="number"` brings up the number keyboard.

**Piece 2: four summary cards.** Below the search box, add a horizontal row with the first card:

```xml
        <!-- The selected team's averages: four cards side by side, each 1/4 of the width -->
        <LinearLayout
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:orientation="horizontal">

            <com.google.android.material.card.MaterialCardView
                android:layout_width="0dp"
                android:layout_height="wrap_content"
                android:layout_weight="1"
                android:layout_margin="4dp"
                app:cardBackgroundColor="@color/white"
                app:cardCornerRadius="8dp">

                <LinearLayout
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:gravity="center"
                    android:orientation="vertical"
                    android:padding="8dp">

                    <TextView
                        android:layout_width="wrap_content"
                        android:layout_height="wrap_content"
                        android:text="Avg Auto Fuel" />

                    <TextView
                        android:id="@+id/avg_auto_scored"
                        android:layout_width="wrap_content"
                        android:layout_height="wrap_content"
                        android:text="-"
                        android:textColor="@color/aztech_blue"
                        android:textSize="24sp"
                        android:textStyle="bold" />
                </LinearLayout>
            </com.google.android.material.card.MaterialCardView>

            <!-- three more cards go here -->

        </LinearLayout>
```

The trick for "four equal columns" is `layout_width="0dp"` plus `layout_weight="1"` on each card. The `LinearLayout` shares its width between children in proportion to their weights. Four children with weight 1 each get a quarter each. (Width `0dp` means "don't measure me first, just use the weight.")

Each card holds a label (fixed text) and a value (with an ID, so the Java code can change it). The value starts as `-` until a team is picked.

Now **copy the whole `MaterialCardView` three times** and change only the label text and the value's ID:

| Card | Label `android:text` | Value `android:id` |
|---|---|---|
| 1 | `Avg Auto Fuel` | `@+id/avg_auto_scored` |
| 2 | `Avg TeleOp Fuel` | `@+id/avg_teleop_scored` |
| 3 | `Avg Fuel Passed` | `@+id/avg_passing` |
| 4 | `Climb Rate` | `@+id/climb_success_rate` |

Check the **Split** view. You should see the count, the search box and four white cards in a row.

### 2. Start the new activity code

Open `activityDataShowing.java`. Everything below the `setOnApplyWindowInsetsListener` block is placeholder code that reads 2025 files. Delete it, so the class looks like this:

```java
public class activityDataShowing extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        NavDrawer.setContentView(this, R.layout.activity_data_showing); // the layout, plus the side menu
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }
}
```

Now add the fields the screen needs, right after the class's opening line, plus a comment saying what the class is for:

```java
/**
 * The Data Hub: reads every match file on the tablet and shows one team's averages.
 */
public class activityDataShowing extends AppCompatActivity {

    private final List<MatchData> allMatches = new ArrayList<>(); // every match we could read
    private final Set<String> teamNumbers = new TreeSet<>();      // each team once, sorted

    private TextView avgAutoText, avgTeleopText, avgPassingText, climbRateText;
```

- `allMatches` is a **`List`**: it keeps everything in order, duplicates included. Team 157 will appear in it once per match.
- `teamNumbers` is a **`Set`**: adding a value that's already there does nothing, so each team appears once. That's exactly what the dropdown needs. A `TreeSet` also keeps its contents **sorted**. (A `HashSet` would work too, but the dropdown would be in random order.)
- They're `final` because the variable always points at the same list. We add to the list, but never replace it with a new one.
- The four `TextView`s are fields (not local variables in `onCreate`) because a different method, `showTeam`, will set their text.

Then find those `TextView`s at the end of `onCreate`:

```java
        avgAutoText = findViewById(R.id.avg_auto_scored);
        avgTeleopText = findViewById(R.id.avg_teleop_scored);
        avgPassingText = findViewById(R.id.avg_passing);
        climbRateText = findViewById(R.id.climb_success_rate);
```

### 3. Read the files

Add this method to the class:

```java
    /**
     * Reads every match_scouting_*.csv in the public Documents folder into allMatches.
     */
    private void loadLocalData() {
        File docDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS);
        File[] files = docDir.listFiles((dir, name) -> name.startsWith("match_scouting_") && name.endsWith(".csv"));
        if (files == null) return; // the folder doesn't exist or can't be read

        for (File file : files) {
            try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
                String line = reader.readLine(); // each file holds one match on one line
                if (line == null) continue;      // empty file

                // -1 keeps empty values at the end of the line (see MatchDataTest)
                MatchData match = new MatchData(line.split(",", -1));
                if (match.teamNum == null || match.teamNum.isEmpty()) continue; // too few columns

                allMatches.add(match);
                teamNumbers.add(match.teamNum);
            } catch (Exception e) {
                // One bad file shouldn't stop the rest from loading
                Log.e("DataShowing", "Error loading file: " + file.getName(), e);
            }
        }
    }
```

Line by line:

1. **`getExternalStoragePublicDirectory(DIRECTORY_DOCUMENTS)`** gives a `File` object for the Documents folder. This is the same call `activityAfterMatch` uses to save, so we're guaranteed to look in the same place.
2. **`listFiles(filter)`** returns every file in the folder that passes the filter. The filter is a lambda: for each file Android gives you its folder and name, and you return `true` to keep it. We keep only our match files, so a stray `notes.txt` is ignored.
3. **`if (files == null) return;`** `listFiles` returns `null` (not an empty array) when the folder doesn't exist or can't be read. Without this check, the `for` loop would crash with a `NullPointerException` on a fresh tablet.
4. **`try (BufferedReader reader = …)`** is a *try-with-resources*. Anything opened in the parentheses is closed automatically when the block ends, even if an exception is thrown. An open file you forget to close stays locked until the app exits.
5. **`readLine()`** reads one line of text, or `null` at the end of the file. Our files only have one line.
6. **`continue`** skips to the next file. We skip empty files and rows that `MatchData` rejected for having too few columns (remember, it leaves `teamNum` as `null` then).
7. **`catch (Exception e)`** catches anything that goes wrong with one file and logs it, so the loop carries on with the rest. One corrupted file shouldn't make the whole Data Hub empty.

Call it from `onCreate`, after the `findViewById` lines, and show the count:

```java
        loadLocalData();

        TextView matchCountText = findViewById(R.id.match_count_text);
        matchCountText.setText(allMatches.size() + " matches loaded");
```

## Checkpoint: does loading work?

Run the app and open the Data Hub from the ☰ menu. It should say **2 matches loaded** (or however many you've scouted). If it says 0:

- Did those matches save? Look for the `File … Saved` toast at the end of scouting.
- Open **Logcat**, filter by `DataShowing`, and look for red errors.

### 4. Fill the search dropdown

Add this method:

```java
    /**
     * Fills the search box's dropdown with every team number, and shows a team when one is picked.
     */
    private void setupTeamSearch() {
        AutoCompleteTextView searchView = findViewById(R.id.team_search_view);
        ArrayAdapter<String> teamAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, new ArrayList<>(teamNumbers));
        searchView.setAdapter(teamAdapter);

        searchView.setOnItemClickListener((parent, view, position, id) -> {
            String selectedTeam = (String) parent.getItemAtPosition(position);
            showTeam(selectedTeam);
        });
    }
```

An **adapter** is the piece that turns a list of data into views on screen. `ArrayAdapter` is the simplest one: give it a list of strings and a layout for one row, and it makes one row per string. The row layout `android.R.layout.simple_dropdown_item_1line` is built into Android, a single line of text.

`ArrayAdapter` wants a `List`, and `teamNumbers` is a `Set`, so `new ArrayList<>(teamNumbers)` copies it into a list (still sorted, because the `TreeSet` iterates in order).

`setOnItemClickListener` runs when the user taps a suggestion. `parent.getItemAtPosition(position)` gives back the string in the row they tapped. We pass it to `showTeam`, which you'll write next. (Android Studio shows `showTeam` in red until then.)

Call it at the very end of `onCreate`:

```java
        setupTeamSearch();
```

### 5. Calculate and show a team's averages

```java
    /**
     * Finds every match for one team and shows its averages.
     */
    private void showTeam(String teamNum) {
        List<MatchData> teamMatches = new ArrayList<>();
        for (MatchData m : allMatches) {
            if (m.teamNum.equals(teamNum)) {
                teamMatches.add(m);
            }
        }
        if (teamMatches.isEmpty()) return;

        double totalAuto = 0;
        double totalTeleop = 0;
        double totalPassing = 0;
        int climbs = 0;
        for (MatchData m : teamMatches) {
            totalAuto += m.getCalculatedAutoScoredWhole();
            totalTeleop += m.getCalculatedTeleopScoredWhole();
            totalPassing += m.autoPassed + m.teleopPassed;
            if (m.getClimbPoints() > 0) climbs++; // Level 1, 2 or 3
        }

        int count = teamMatches.size();
        avgAutoText.setText(String.format(Locale.getDefault(), "%.1f", totalAuto / count));
        avgTeleopText.setText(String.format(Locale.getDefault(), "%.1f", totalTeleop / count));
        avgPassingText.setText(String.format(Locale.getDefault(), "%.1f", totalPassing / count));
        climbRateText.setText(String.format(Locale.getDefault(), "%.0f%%", 100.0 * climbs / count));
    }
```

It works in three passes:

1. **Filter.** Pick out this team's matches. Compare with `.equals`, never `==` (see step 2's common mistakes).
2. **Total.** Add up each value. This is where `MatchData` pays off: no column numbers anywhere, and the scoring rules from step 2 are reused, not rewritten.
3. **Average and display.** Divide by the number of matches.

Details worth noticing:

- **The `isEmpty` check** prevents dividing by zero. It can't really happen when the team came from the dropdown, but it costs one line.
- **The totals are `double`**, so the division keeps decimals. If `totalAuto` were an `int`, `7 / 2` would give `3`, not `3.5`.
- **`100.0 * climbs / count`**: `climbs` and `count` are both `int`. Starting with `100.0` (a `double`) makes the whole calculation decimal. `climbs / count * 100` would be `1 / 2 = 0`, then `0 * 100 = 0`.
- **A climb** is any match with climb points. Using `getClimbPoints() > 0` instead of checking the text for `"None"` reuses the scoring rule. A blank or misspelled value counts as "no climb" automatically.
- **`String.format("%.1f", x)`** shows one decimal place (`3.5`). `"%.0f%%"` shows no decimals, and `%%` prints a literal `%` sign (a single `%` would start another format code). `Locale.getDefault()` uses the tablet's number style. Some countries write `3,5`.

### 6. Fix the imports

Press **Alt+Enter** on each red class name, or use **Code → Optimize Imports**. You should end up with:

```java
import android.os.Bundle;
import android.os.Environment;
import android.util.Log;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
```

## Checkpoint: build and test

Run the app, open the Data Hub, tap the search box and type `9`. The dropdown shows **9999**. Tap it. The cards should show exactly the numbers you worked out by hand:

| Avg Auto Fuel | Avg TeleOp Fuel | Avg Fuel Passed | Climb Rate |
|---|---|---|---|
| 3.5 | 15.0 | 4.0 | 50% |

If a number is off, change one input at a time. Scout a third match with zero shots, for example, and see which average moves.

## Compare with the reference

```
git diff origin/datahub/04-data-hub-load-and-search my-step-4 -- app
```

## Common mistakes

- **Crash on open: `NullPointerException … setOnApplyWindowInsetsListener`.** The root of the layout lost its `android:id="@+id/main"`.
- **Crash: `ScrollView can host only one direct child`.** Something got added outside the inner `LinearLayout`.
- **"0 matches loaded" but files exist.** Were they made by this app on this tablet? Files copied in from elsewhere are invisible on Android 11+ (step 10 fixes that). Also check the filter: the names must start with `match_scouting_` and end with `.csv`.
- **Averages show whole numbers only (3.0 instead of 3.5).** A total is declared as `int`.
- **Climb rate always 0%.** Integer division: `climbs / count * 100`.
- **The dropdown never appears.** `setupTeamSearch()` is called *before* `loadLocalData()`, so the adapter was built from an empty set.

## Exercises

1. Add a fifth card, **Avg Total Score**, using `MatchData.getTotalScore()`. For team 9999 it should show 36.0. (Check: match 1 = 5 + 15 + 15 + 20 = 55, match 2 = 2 + 15 = 17.)
2. Show how many matches the selected team has, for example `Team 9999: 2 matches`. Where would you put it?
3. Right now you have to pick from the dropdown. Make the cards update when the user types a full team number and presses Enter. (Look up `setOnEditorActionListener`.)
