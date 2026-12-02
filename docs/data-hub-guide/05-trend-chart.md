# Step 5: Add a charting library and a scoring-trend line chart

**Branch:** `hub/05-trend-chart` (starts from `hub/04-data-hub-team-lookup`)
**Files:** `settings.gradle.kts`, `gradle/libs.versions.toml`, `app/build.gradle.kts`, `activity_data_showing.xml`, `activityDataShowing.java`

## What you'll build

When a team is selected, a line chart shows its **total score in each match**, in match order. Is the robot getting better, or falling apart?

## Part 1: adding a library with Gradle

Android doesn't come with charts, so we use [MPAndroidChart](https://github.com/PhilJay/MPAndroidChart). Adding *any* library takes three edits, and all three must agree:

1. **Where to download it from** (`settings.gradle.kts`). MPAndroidChart isn't on Google's or Maven Central's servers. It's published through **JitPack**:
   ```kotlin
   maven { url = uri("https://jitpack.io") }
   ```
2. **Its name and version** (`gradle/libs.versions.toml`, the *version catalog*):
   ```toml
   [versions]
   mpandroidchart = "v3.1.0"
   [libraries]
   mpandroidchart = { group = "com.github.PhilJay", name = "MPAndroidChart", version.ref = "mpandroidchart" }
   ```
3. **Use it in the app module** (`app/build.gradle.kts`):
   ```kotlin
   implementation(libs.mpandroidchart)
   ```
   `libs.mpandroidchart` is generated from the catalog entry in step 2.

Then **Sync Project with Gradle Files** in Android Studio, or just build. If the build says it *could not find com.github.PhilJay:MPAndroidChart*, step 1 is missing.

## Part 2: the chart

**Layout:** a `MaterialCardView` titled *Scoring Trend* containing
`<com.github.mikephil.charting.charts.LineChart android:id="@+id/scoring_line_chart" …/>`.
A library view is used by its **full class name** as the XML tag.

**Java has two parts:**

- `setupCharts()` runs **once** in `onCreate`. It sets the *style*: no description label, no right-hand axis, x-axis at the bottom, and the "Select a team…" message shown before any data exists.
- `updateTrendChart(teamMatches)` runs **every time a team is picked**. It sets the *data*:

  | MPAndroidChart class | What it is |
  |---|---|
  | `Entry(x, y)` | One point. x = position in the sorted list (0, 1, 2…), y = `getTotalScore()` |
  | `LineDataSet(entries, label)` | One line, plus its colors and width |
  | `LineData(dataSet)` | Everything the chart draws |
  | `IndexAxisValueFormatter(labels)` | Shows "M3", "M9"… under x = 0, 1… instead of the numbers |

  Finally `chart.invalidate()` tells the view to redraw. Without it, the old picture stays on screen.

Why use the position for x and not the match number? Matches 3, 9 and 14 would otherwise leave big empty gaps. Using the index spaces the points evenly, and the formatter still shows the real match numbers.

## Reproduce it yourself

1. `git switch -c my-step-5 hub/04-data-hub-team-lookup`
2. Do the three Gradle edits, then build. Stop here until the build is green.
3. Add the card + `LineChart` to the layout, below the summary cards.
4. Write `setupCharts()`. Run the app and confirm the chart shows its "no data" text.
5. Write `updateTrendChart()` and call it at the end of `updateDashboard()`.
6. `git diff hub/05-trend-chart my-step-5`

## Check your work

Pick a team with three or more matches. Each point's value should equal auto fuel + auto climb + teleop fuel + endgame climb for that match. Check one by hand against the details pop-up.

## Exercises

1. `Mode.CUBIC_BEZIER` draws a smooth curve, and it can **overshoot**: the line can bulge above the highest real point. Is that honest for data like this? Try `Mode.LINEAR` and compare.
2. Add a second `LineDataSet` with **auto-only** points in a different color. Then turn the legend back on.
