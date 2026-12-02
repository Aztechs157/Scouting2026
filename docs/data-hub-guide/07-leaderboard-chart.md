# Step 7: Leaderboard of the top 5 teams

| | |
|---|---|
| **Branch** | `datahub/07-leaderboard-chart` |
| **Start from** | `origin/datahub/06-trend-chart` |
| **Files** | `activity_data_showing.xml`, `activityDataShowing.java` |
| **You'll learn** | Grouping data with a `HashMap`, sorting with a comparator, `subList`, drawing a `HorizontalBarChart` |

## What you're building

A card at the top of the Data Hub with the five teams that have the best **average total score**, best on top. It shows up as soon as the screen opens, before anyone searches.

```
┌───────────── Top 5 Teams (average total score) ─────────────┐
│ #1 Team 190  ████████████████████████████████████  96.5      │
│ #2 Team 118  ███████████████████████████████  86.0           │
│ #3 Team 2056 ██████████████████████████████  82.0            │
│ #4 Team 254  █████████████████  46.0                         │
│ #5 Team 157  ████████████████  45.5                          │
└──────────────────────────────────────────────────────────────┘
```

## Before you start

Up to now every number was about **one** team: filter the list to that team, then average. A leaderboard needs an average for **every** team at once. Here's the plan in plain words, before any code:

1. Go through every match once. For each team, keep a running **sum** of its total scores and a **count** of its matches.
2. For each team, average = sum ÷ count.
3. Sort the teams from highest average to lowest.
4. Keep the first five.
5. Turn those five into bars.

Work through it by hand with this small example before you write the code:

| Match file | Team | Total score |
|---|---|---|
| A | 190 | 109 |
| B | 157 | 58 |
| C | 190 | 84 |
| D | 157 | 69 |
| E | 1058 | 2 |

After part 1, the sums are `190 → 193`, `157 → 127`, `1058 → 2`, and the counts are `190 → 2`, `157 → 2`, `1058 → 1`. After part 2 the averages are 96.5, 63.5 and 2.0. Sorted: 190, 157, 1058.

### The tool for "one value per team": `HashMap`

A `Map` stores **key → value** pairs. Here the key is the team number and the value is that team's sum. Each key appears once: putting a value with a key that's already there **replaces** the old value.

```java
Map<String, Double> scoreSums = new HashMap<>();
scoreSums.put("190", 109.0);        // {190=109.0}
scoreSums.put("157", 58.0);         // {190=109.0, 157=58.0}
scoreSums.get("190");               // 109.0
scoreSums.get("9999");              // null: no such key
scoreSums.getOrDefault("9999", 0.0) // 0.0: no such key, so use the default
```

To **add** to a running sum, read the old value and put back the new one:

```java
scoreSums.put("190", scoreSums.getOrDefault("190", 0.0) + 84);   // {190=193.0, 157=58.0}
```

`getOrDefault` matters the first time a team shows up. Its sum doesn't exist yet, and `get` would return `null`, which crashes when you add to it. `getOrDefault(team, 0.0)` starts the sum at 0 instead.

A `HashMap` keeps **no order**. Printing it might show 157 before 190, or the other way round. That's why part 3 sorts the teams into a separate `List`.

Make your branch:

```
git fetch
git switch -c my-step-7 origin/datahub/06-trend-chart
```

## Step by step

### 1. Add the card to the layout

Open `activity_data_showing.xml`. Put this **between** the `match_count_text` TextView and the `<!-- Team search -->` comment, so the leaderboard is the first thing under the match count:

```xml
        <!-- The top 5 teams by average total score, as a sideways bar chart -->
        <com.google.android.material.card.MaterialCardView
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:layout_marginBottom="16dp"
            app:cardBackgroundColor="@color/white"
            app:cardCornerRadius="8dp">

            <LinearLayout
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:orientation="vertical"
                android:padding="12dp">

                <TextView
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:gravity="center"
                    android:text="Top 5 Teams (average total score)"
                    android:textColor="@color/aztech_blue"
                    android:textSize="20sp"
                    android:textStyle="bold" />

                <com.github.mikephil.charting.charts.HorizontalBarChart
                    android:id="@+id/leaderboard_bar_chart"
                    android:layout_width="match_parent"
                    android:layout_height="250dp"
                    android:layout_marginTop="8dp" />
            </LinearLayout>
        </com.google.android.material.card.MaterialCardView>
```

The structure is the same as the four small cards from step 4: a `MaterialCardView` can hold only one child, so a vertical `LinearLayout` holds the title and the chart. As with the line chart, the bar chart needs a fixed height.

In step 8 you'll add the filter dropdowns and the Prev/Next buttons inside this same `LinearLayout`.

### 2. Add the field and imports

In `activityDataShowing.java`, next to `scoringChart`:

```java
    private HorizontalBarChart leaderboardChart;
```

New imports:

```java
import com.github.mikephil.charting.charts.HorizontalBarChart;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;

import java.util.HashMap;
import java.util.Map;
```

### 3. Style the chart once

Add this method. It looks a lot like `setupTrendChart` from step 6:

```java
    /**
     * Styles the leaderboard chart once. showLeaderboard() fills it.
     */
    private void setupLeaderboard() {
        leaderboardChart = findViewById(R.id.leaderboard_bar_chart);
        leaderboardChart.setNoDataText("No matches loaded yet");
        leaderboardChart.getDescription().setEnabled(false);
        leaderboardChart.getLegend().setEnabled(false);
        leaderboardChart.getAxisRight().setEnabled(false);
        leaderboardChart.getAxisLeft().setAxisMinimum(0f);
        leaderboardChart.setExtraOffsets(0f, 0f, 40f, 0f); // room for the number past the longest bar

        // In a HorizontalBarChart the X axis is the one down the left side, one label per bar
        XAxis teamAxis = leaderboardChart.getXAxis();
        teamAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        teamAxis.setDrawGridLines(false);
        teamAxis.setGranularity(1f);
    }
```

**The confusing part: axes in a horizontal bar chart.** MPAndroidChart builds a `HorizontalBarChart` by taking a normal (vertical) bar chart and turning it on its side. The axis names stay with the data, not with the screen:

| | Normal bar chart | `HorizontalBarChart` |
|---|---|---|
| **X axis** (which bar) | along the bottom | **down the left side** |
| **Y axis** (how long) | up the left side | **along the top** (left axis) and bottom (right axis) |

So `getXAxis()` is the axis with the team labels, and `XAxisPosition.BOTTOM` puts those labels on the **left**. `getAxisLeft()` is the number scale across the top, which is why `setAxisMinimum(0f)` goes on it: bars should start at 0. `getAxisRight()` would draw the same scale a second time along the bottom, so we turn it off.

Don't try to memorize this. When a chart setting seems to do the wrong thing, try the other axis.

`setExtraOffsets(left, top, right, bottom)` adds empty space around the chart. 40 on the right leaves room for the value label at the end of the longest bar (the "96.5"). Without it, that number gets cut off at the edge.

### 4. Calculate and draw the leaderboard

Add this method. It follows the five parts of the plan, and the comments are numbered to match:

```java
    /**
     * Averages every team's total score and draws the 5 best, #1 at the top.
     */
    private void showLeaderboard() {
        // 1. Add up each team's total score, and count its matches
        Map<String, Double> scoreSums = new HashMap<>();
        Map<String, Integer> matchCounts = new HashMap<>();
        for (MatchData m : allMatches) {
            scoreSums.put(m.teamNum, scoreSums.getOrDefault(m.teamNum, 0.0) + m.getTotalScore());
            matchCounts.put(m.teamNum, matchCounts.getOrDefault(m.teamNum, 0) + 1);
        }

        // 2. Divide to get each team's average
        Map<String, Double> averages = new HashMap<>();
        for (String team : scoreSums.keySet()) {
            averages.put(team, scoreSums.get(team) / matchCounts.get(team));
        }

        // 3. Sort the teams, highest average first
        List<String> ranked = new ArrayList<>(averages.keySet());
        ranked.sort((a, b) -> Double.compare(averages.get(b), averages.get(a)));
        if (ranked.isEmpty()) return; // no matches: the chart keeps showing its "no data" text

        // 4. Keep the top 5 (or fewer, if there aren't 5 teams yet)
        List<String> top = ranked.subList(0, Math.min(5, ranked.size()));

        // 5. One bar per team. A HorizontalBarChart draws bar 0 at the BOTTOM,
        //    so add them from last place up to first place to put #1 on top.
        List<BarEntry> bars = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (int i = top.size() - 1; i >= 0; i--) {
            String team = top.get(i);
            bars.add(new BarEntry(bars.size(), averages.get(team).floatValue()));
            labels.add("#" + (i + 1) + " Team " + team);
        }

        BarDataSet barSet = new BarDataSet(bars, "Average Total Score");
        barSet.setColor(ContextCompat.getColor(this, R.color.aztech_blue));
        barSet.setValueTextSize(12f);

        leaderboardChart.setData(new BarData(barSet));
        leaderboardChart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(labels));
        leaderboardChart.getXAxis().setLabelCount(labels.size()); // a label on every bar
        leaderboardChart.invalidate();
    }
```

Let's go through it part by part.

**Part 1.** One loop over every match, with two maps updated side by side. `matchCounts` works the same way as `scoreSums`, except it adds 1 instead of a score. Notice there is no `if` here, unlike `showTeam`: we want **every** team.

**Part 2.** `keySet()` gives every team that appears in the map, each once. For each one, sum ÷ count. `scoreSums.get(team)` is a `Double` and `matchCounts.get(team)` is an `Integer`. Java divides them as decimals because one side is a `Double`, so 193 ÷ 2 gives 96.5, not 96.

**Part 3: sorting with a comparator.** `ranked` starts as a plain list of team numbers in no particular order. `sort` needs to know how to compare two teams, so we give it a lambda that takes two teams `a` and `b` and returns:

- a **negative** number if `a` should come first,
- a **positive** number if `b` should come first,
- **0** if they tie.

`Double.compare(x, y)` returns exactly that for "smallest first". To get **highest first**, swap the arguments: we pass `b`'s average first and `a`'s second. This is the same pattern as the match number sort in step 5, except here the arguments are reversed.

> If the swap feels like magic, try it with numbers. Say `a` = 157 (63.5) and `b` = 190 (96.5). `Double.compare(96.5, 63.5)` is positive, which means "b comes first". So 190 goes before 157. ✔

The lambda can use `averages` because `averages` is never reassigned after it's created. Java calls this *effectively final*. If you wrote `averages = ...` again later in the method, this line would stop compiling.

**Part 4.** `subList(from, to)` returns the items from index `from` up to, **but not including**, `to`. `subList(0, 5)` is items 0–4, the first five. If there are only 3 teams, `subList(0, 5)` crashes with `IndexOutOfBoundsException`, so `Math.min(5, ranked.size())` caps it at the number of teams we actually have.

**Part 5: why the loop runs backwards.** Like the line chart, a bar chart puts bar `x = 0` first. In a horizontal bar chart, "first" is at the **bottom**. We want #1 at the top, so #1 must be the **last** bar we add. The loop starts at the end of `top` (5th place) and counts down to index 0 (1st place):

| Loop `i` | Team | Bar x (`bars.size()` before adding) | Label | Drawn at |
|---|---|---|---|---|
| 4 | 5th place | 0 | `#5 Team …` | bottom |
| 3 | 4th place | 1 | `#4 Team …` | |
| 2 | 3rd place | 2 | `#3 Team …` | |
| 1 | 2nd place | 3 | `#2 Team …` | |
| 0 | 1st place | 4 | `#1 Team …` | top |

`bars.size()` is a neat trick for "the next x value": it's 0 for the first bar, 1 for the second, and so on. The rank is `i + 1`, because list indexes start at 0 and ranks start at 1.

`floatValue()` turns the `Double` into a `float`, the number type the chart library uses.

`setLabelCount(labels.size())`: by default the chart chooses how many axis labels fit, and sometimes it skips one. Telling it "one label per bar" stops that.

### 5. Call them from `onCreate`

At the end of `onCreate`, after `setupTrendChart();`:

```java
        setupLeaderboard();
        showLeaderboard();
```

This has to come **after** `loadLocalData()`, which fills `allMatches`. Before that, there's nothing to rank.

## Checkpoint: build and test

1. Open the Data Hub. The leaderboard card is at the top and shows a bar for every team you've scouted (up to 5), longest bar on top, labeled `#1 Team …`.
2. Check one number by hand. If team 9999's matches total 55 and 17, its bar should say **36.0**.
3. If you have fewer than two teams, scout a quick match for a made-up team such as **1111** with a high score (for example 30 teleop shots at 75%). Back in the Data Hub, it should appear **above** 9999 as #1.
4. **Test the top-5 cut** without scouting six teams: temporarily change `Math.min(5, ...)` to `Math.min(1, ...)`. Only #1 should be left. Change it back.

If the screen is blank and the app closes, read the crash in Logcat. `IndexOutOfBoundsException` points at part 4. `NullPointerException` in part 1 usually means `get` was used instead of `getOrDefault`.

## Compare with the reference

```
git diff origin/datahub/07-leaderboard-chart my-step-7 -- app
```

## Common mistakes

- **#1 is at the bottom.** The loop in part 5 runs forwards. Count down from `top.size() - 1` to `0`.
- **Lowest score is #1.** The comparator has `a` and `b` in the normal order. Swap them.
- **Every average is a whole number.** You made `scoreSums` a `Map<String, Integer>`, so 193 / 2 became 96. Keep the sums as `Double`.
- **The value on the longest bar is cut off.** You're missing `setExtraOffsets(0f, 0f, 40f, 0f)`.
- **Some team labels are missing.** You're missing `setLabelCount(labels.size())`.
- **`setAxisMinimum` seems to do nothing, or the labels end up in the wrong place.** You set it on the wrong axis. Re-read the axis table in part 3.

## Exercises

1. Label each bar with the number of matches it's based on, for example `#1 Team 190 (2)`. A team with one great match isn't the same as a team that's done it five times. (Hint: `matchCounts.get(team)`.)
2. Tap a bar to show that team below, as if you'd picked it in the search box. Look up `setOnChartValueSelectedListener`. The `Entry`'s x value tells you which bar was tapped. How do you turn that back into a team number?
3. Rewrite parts 1–3 with Java streams (`Collectors.groupingBy` and `Collectors.averagingDouble`). Which version is easier to read? (There's no right answer. The original PR used streams; this guide uses loops.)
