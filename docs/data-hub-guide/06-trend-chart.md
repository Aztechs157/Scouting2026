# Step 6: Chart a team's score match by match

| | |
|---|---|
| **Branch** | `datahub/06-trend-chart` |
| **Start from** | `origin/datahub/05-match-history-list` |
| **Files** | `settings.gradle.kts`, `gradle/libs.versions.toml`, `app/build.gradle.kts`, `activity_data_showing.xml`, `activityDataShowing.java` |
| **You'll learn** | Adding a third-party library with Gradle, repositories and the version catalog, drawing a `LineChart` with MPAndroidChart |

## What you're building

A line chart under the summary cards, with one point per match showing the team's total score. A team that's improving across the event looks very different from one that's consistent, even when their averages are the same.

```
 Scoring Trend
┌──────────────────────────────────────────────────────────────┐
│ 60 ┤  ●55                                                     │
│ 40 ┤      ╲                                                   │
│ 20 ┤        ╲                                                 │
│  0 ┤          ●17                                             │
│     M1        M2                                              │
└──────────────────────────────────────────────────────────────┘
```

## Before you start

Android has no chart widget built in. Instead of drawing lines and axes ourselves, we'll use a free library, **MPAndroidChart**, which thousands of apps use.

**How Gradle gets a library.** To use someone else's code, Gradle needs to know two things:

1. **Where to download it from**, a *repository*. Android libraries usually live in `google()` or `mavenCentral()`, which this project already lists. MPAndroidChart is published on a third one, **JitPack**, which builds libraries straight from GitHub. So we add JitPack to the list.
2. **Which library and version**, a *dependency*. Every library has a coordinate in the form `group:name:version`. MPAndroidChart's is `com.github.PhilJay:MPAndroidChart:v3.1.0`.

**The version catalog.** This project keeps every library's version in one file, `gradle/libs.versions.toml`, and the app's `build.gradle.kts` refers to libraries by short names like `libs.material`. The point is to have one place to see and update versions. You'll add MPAndroidChart the same way.

Make your branch:

```
git fetch
git switch -c my-step-6 origin/datahub/05-match-history-list
```

## Step by step

### 1. Add JitPack as a repository

Open `settings.gradle.kts` (at the root of the project, not inside `app/`). Find the `dependencyResolutionManagement` block and add one line to its `repositories`:

```kotlin
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}
```

Be careful to add it to `dependencyResolutionManagement`, **not** to the `pluginManagement` block at the top of the file. `pluginManagement` is only for Gradle plugins.

(These `.kts` files are written in Kotlin, a different language from our Java app code. You only need to copy the pattern.)

### 2. Add the library to the version catalog

Open `gradle/libs.versions.toml`. It has sections in square brackets. Add a line to `[versions]`:

```toml
[versions]
...
constraintlayout = "2.2.0"
mpandroidchart = "v3.1.0"
```

And one to `[libraries]`:

```toml
[libraries]
...
constraintlayout = { group = "androidx.constraintlayout", name = "constraintlayout", version.ref = "constraintlayout" }
mpandroidchart = { group = "com.github.PhilJay", name = "MPAndroidChart", version.ref = "mpandroidchart" }
```

`version.ref = "mpandroidchart"` points at the version you just added. If you ever upgrade, you change only the `[versions]` line. (The `v` in `v3.1.0` is part of the version name on JitPack. Leaving it off is a common reason the download fails.)

### 3. Use it in the app

Open `app/build.gradle.kts`, find the `dependencies` block, and add:

```kotlin
    implementation(libs.constraintlayout)
    implementation(libs.mpandroidchart)
```

The name `libs.mpandroidchart` comes from the left side of the line you added to `[libraries]`.

### 4. Sync

Android Studio shows a bar at the top of the editor: *"Gradle files have changed since last project sync."* Click **Sync Now**. Gradle downloads the library, which takes a minute the first time.

## Checkpoint: did the library download?

Build the app (`.\gradlew assembleDebug`). If it fails with **`Could not find com.github.PhilJay:MPAndroidChart:v3.1.0`**, then:

- JitPack is missing, or was added to the wrong block in `settings.gradle.kts`, or
- the version is missing its `v`, or
- you're offline.

### 5. Add the chart to the layout

Open `activity_data_showing.xml`. Put this **between** the row of four cards and the "Match History" heading:

```xml
        <!-- The selected team's total score in each match, as a line chart -->
        <TextView
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:layout_marginTop="16dp"
            android:text="Scoring Trend"
            android:textSize="18sp"
            android:textStyle="bold" />

        <com.github.mikephil.charting.charts.LineChart
            android:id="@+id/scoring_line_chart"
            android:layout_width="match_parent"
            android:layout_height="250dp"
            android:background="@color/white"
            android:layout_marginTop="8dp"
            android:padding="8dp" />
```

A view from a library is used like any built-in view, except you write its **full class name** as the tag: `com.github.mikephil.charting.charts.LineChart`. (Built-in views like `TextView` don't need the package.)

The chart needs a fixed height (`250dp`). With `wrap_content` it has no idea how tall to be and collapses to almost nothing.

### 6. Style the chart once

Open `activityDataShowing.java`. Add a field:

```java
    private LineChart scoringChart;
```

Add a setup method. It runs once, when the screen opens:

```java
    /**
     * Styles the trend chart once. It has no data until a team is picked (see updateTrendChart).
     */
    private void setupTrendChart() {
        scoringChart = findViewById(R.id.scoring_line_chart);
        scoringChart.setNoDataText("Pick a team to see its scoring trend");
        scoringChart.getDescription().setEnabled(false); // no small caption in the corner
        scoringChart.getLegend().setEnabled(false);      // only one line, so no legend needed
        scoringChart.getAxisRight().setEnabled(false);   // one Y axis (on the left) is enough
        scoringChart.getAxisLeft().setAxisMinimum(0f);   // scores start at 0
        scoringChart.setExtraOffsets(16f, 16f, 16f, 8f); // room so the first/last value labels aren't cut off
        XAxis xAxis = scoringChart.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setGranularity(1f); // one label per match, never in between
    }
```

MPAndroidChart turns a lot of things on by default: a description label, a legend, a Y axis on **both** sides, and the X axis labels at the **top**. Each line here turns off or changes one thing. A good way to learn the library: comment out one line at a time and see what changes.

- **`setAxisMinimum(0f)`.** Without it, the Y axis starts just below the lowest point. A drop from 58 to 55 could then look like a crash. Starting at 0 keeps the picture honest.
- **`setGranularity(1f)`.** The X values are 0, 1, 2… When zoomed, the chart may want to put labels at 0.5. Granularity 1 stops that.
- The `f` in `0f` and `16f` makes the number a `float`, which is what the chart library uses instead of `double`.

Call it at the end of `onCreate`:

```java
        setupTrendChart();
```

### 7. Draw the team's points

Add this method:

```java
    /**
     * Draws one point per match: x = the match's place in the sorted list, y = its total score.
     */
    private void updateTrendChart(List<MatchData> teamMatches) {
        List<Entry> points = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < teamMatches.size(); i++) {
            MatchData m = teamMatches.get(i);
            points.add(new Entry(i, (float) m.getTotalScore()));
            labels.add("M" + m.matchNum);
        }

        LineDataSet line = new LineDataSet(points, "Total Score");
        line.setColor(ContextCompat.getColor(this, R.color.aztech_blue));
        line.setCircleColor(ContextCompat.getColor(this, R.color.aztech_blue));
        line.setLineWidth(3f);
        line.setCircleRadius(5f);
        line.setValueTextSize(12f);

        scoringChart.setData(new LineData(line));
        scoringChart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(labels)); // 0 -> "M3", ...
        scoringChart.invalidate(); // redraw now
    }
```

MPAndroidChart builds a chart in layers:

```
Entry (one point: x, y)  →  LineDataSet (one line: points + color, width…)  →  LineData (all lines)  →  chart.setData(...)
```

**Why is x the position (0, 1, 2…) and not the match number?** Team 9999 played matches 1, 2 and 10. If x were the match number, there would be a big empty stretch between 2 and 10, and the chart would suggest something happened there. Using the position puts the matches evenly spaced, in order. The `IndexAxisValueFormatter` then labels position 0 as `M1`, position 1 as `M2`, and so on, using the `labels` list. That's why the two lists are filled in the same loop: `labels.get(i)` is the label for `points.get(i)`.

This only works if `teamMatches` is **already sorted**. You did that in step 5, and that's why `updateTrendChart` is called from `showTeam` *after* the sort.

**`ContextCompat.getColor(this, R.color.aztech_blue)`** turns a color *resource ID* (just an `int` that names the color) into the actual color value. Passing `R.color.aztech_blue` straight to `setColor` compiles, because both are `int`s, but draws the wrong color. A classic Android bug.

**`invalidate()`** tells the view "your picture is out of date, draw yourself again." Without it, the chart may not update until something else makes it redraw.

Call it at the end of `showTeam`, after `historyAdapter.updateData(teamMatches);`:

```java
        updateTrendChart(teamMatches);
```

### 8. Imports

```java
import androidx.core.content.ContextCompat;

import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
```

If Alt+Enter offers two `Entry` classes, pick the one from `com.github.mikephil.charting.data`, not `java.util.Map.Entry`.

## Checkpoint: build and test

1. Open the Data Hub. The chart area shows "Pick a team to see its scoring trend."
2. Pick team **9999**. You should see two points, **55** at `M1` and **17** at `M2`, joined by a line. (55 = 5 auto fuel + 15 auto climb + 15 teleop fuel + 20 for Level 2. 17 = 2 + 15.)
3. If you scouted match 10 in step 5, it appears as a third point labeled `M10`, right after `M2` with no gap.
4. Pick a different team. The chart should switch to that team's points.

## Compare with the reference

```
git diff origin/datahub/06-trend-chart my-step-6
```

(No `-- app` this time: this step also changes files outside `app/`.)

## Common mistakes

- **`Could not find com.github.PhilJay:MPAndroidChart`.** See the checkpoint after part 4.
- **`ClassNotFoundException … LineChart` when the screen opens.** The XML tag is misspelled. It must be the exact full class name.
- **The chart is a thin strip.** Its height is `wrap_content`. Give it a fixed height.
- **The line is the wrong color (often black or transparent).** You passed `R.color.…` directly instead of `ContextCompat.getColor(...)`.
- **Labels don't match the points.** The match list wasn't sorted before the chart was drawn, or `points` and `labels` were filled in different loops.

## Exercises

1. Add a second line for **auto points only** (`getCalculatedAutoScore()`), in yellow. You'll need a second `LineDataSet` and `new LineData(line1, line2)`. Turn the legend back on so you can tell the lines apart.
2. Draw a dashed horizontal line at the team's average total score. Look up `LimitLine` in MPAndroidChart.
3. Tap a point on the chart to open that match's details popup from step 5. (Hint: `setOnChartValueSelectedListener`. The selected `Entry`'s x value is the index into `teamMatches`.)
