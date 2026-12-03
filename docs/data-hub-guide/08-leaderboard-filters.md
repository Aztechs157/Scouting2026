# Step 8: Leaderboard filters and paging

| | |
|---|---|
| **Branch** | `datahub/08-leaderboard-filters` |
| **Start from** | `origin/datahub/07-leaderboard-chart` |
| **Files** | `activity_data_showing.xml`, `activityDataShowing.java` |
| **You'll learn** | `Spinner` dropdowns and their adapters, one listener shared by two views, `switch` on a `String`, paging through a list |

## What you're building

The step 7 leaderboard always ranks by total score, across every competition, top 5 only. Now the scout picks:

- **what to rank by**: Total Score, Auto Fuel, TeleOp Fuel, Fuel Passed or Climb Points,
- **which competition** to count, or all of them,
- **which page**: Prev and Next step through the teams 5 at a time.

```
┌──────────────────── Leaderboard (team averages) ────────────────────┐
│  [ Climb Points        ▾ ]        [ BEAST                ▾ ]        │
│                                                                     │
│  #1 Team 118  ██████████████████████████████████  30.0              │
│  #2 Team 157  ███████████  10.0                                     │
│  #3 Team 3015 0.0                                                   │
│                                                                     │
│                 PREV      Rank 1-3 of 3      NEXT                   │
└─────────────────────────────────────────────────────────────────────┘
```

## Before you start

**Most of the work is already done.** `showLeaderboard` from step 7 already groups, averages, sorts and draws. This step changes three things inside it:

| Step 7 | Step 8 |
|---|---|
| adds up `m.getTotalScore()` | adds up `metricValue(m, metric)`, whichever stat was picked |
| uses every match | skips matches from other competitions |
| keeps `subList(0, 5)` | keeps `subList(start, end)` for the current page |

Everything else is new views and the code that reacts to them.

### What's a `Spinner`?

A `Spinner` is Android's dropdown: it shows the current choice, and tapping it opens a list. It gets its choices the same way the search box got its team numbers in step 4, from an `ArrayAdapter`. The difference is that a spinner uses **two** row layouts: one for the closed box and one for each row of the open list. Android has a built-in layout for each, so we don't need to write any XML for the rows.

When the user picks something, the spinner calls an `OnItemSelectedListener`. One Android quirk you need to know: **a spinner also calls it once by itself when the screen first appears**, with the first item "selected", even though nobody tapped anything. Here that's harmless, since it just draws the leaderboard one extra time. But it surprises people who put a Toast in there.

### How paging works

The teams are already in one sorted list. A **page** is a slice of it. With `PAGE_SIZE = 5`:

| `leaderboardPage` | `start = page × 5` | `end` | Ranks shown |
|---|---|---|---|
| 0 | 0 | 5 | 1–5 |
| 1 | 5 | 10 | 6–10 |
| 2 | 10 | 15 | 11–15 |

`end` can't go past the end of the list. With 9 teams, page 1 is `start = 5`, `end = min(10, 9) = 9`, which shows ranks 6–9.

The only thing we store is the page number. Prev and Next change it by one and redraw.

Make your branch:

```
git fetch
git switch -c my-step-8 origin/datahub/07-leaderboard-chart
```

## Step by step

### 1. Layout: the dropdowns

In `activity_data_showing.xml`, inside the leaderboard card, change the title:

```xml
                    android:text="Leaderboard (team averages)"
```

Then, **right after the title's `TextView`** and before the `HorizontalBarChart`, add a row with two spinners:

```xml
                <!-- What to rank by, and which competition's matches to count -->
                <LinearLayout
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:layout_marginTop="8dp"
                    android:orientation="horizontal">

                    <Spinner
                        android:id="@+id/leaderboard_metric_spinner"
                        android:layout_width="0dp"
                        android:layout_height="wrap_content"
                        android:layout_weight="1"
                        android:minHeight="48dp" />

                    <Spinner
                        android:id="@+id/comp_filter_spinner"
                        android:layout_width="0dp"
                        android:layout_height="wrap_content"
                        android:layout_marginStart="8dp"
                        android:layout_weight="1"
                        android:minHeight="48dp" />
                </LinearLayout>
```

You've seen `width="0dp"` + `weight="1"` before, with the four cards in step 4: the two spinners split the row in half. `minHeight="48dp"` follows Android's guideline that anything you tap should be at least 48dp tall, about the size of a fingertip.

### 2. Layout: the paging row

**After the `HorizontalBarChart`**, still inside the card's `LinearLayout`, add:

```xml
                <!-- Paging: 5 teams at a time -->
                <LinearLayout
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:gravity="center"
                    android:orientation="horizontal">

                    <Button
                        android:id="@+id/prev_leaderboard_button"
                        style="@style/Widget.MaterialComponents.Button.TextButton"
                        android:layout_width="wrap_content"
                        android:layout_height="wrap_content"
                        android:text="Prev" />

                    <TextView
                        android:id="@+id/leaderboard_page_text"
                        android:layout_width="wrap_content"
                        android:layout_height="wrap_content"
                        android:layout_marginHorizontal="16dp"
                        android:text="Rank 1-5"
                        android:textStyle="bold" />

                    <Button
                        android:id="@+id/next_leaderboard_button"
                        style="@style/Widget.MaterialComponents.Button.TextButton"
                        android:layout_width="wrap_content"
                        android:layout_height="wrap_content"
                        android:text="Next" />
                </LinearLayout>
```

`gravity="center"` centers the three views in the row. The `TextButton` style draws a button with no background, just colored text. It's lighter than a filled button, which fits small controls like these. (Material buttons show their text in capitals, so you'll see PREV and NEXT on screen.)

Here's how the whole card is nested now:

```
MaterialCardView
└── LinearLayout (vertical)
    ├── TextView           "Leaderboard (team averages)"
    ├── LinearLayout (horizontal)
    │   ├── Spinner        leaderboard_metric_spinner
    │   └── Spinner        comp_filter_spinner
    ├── HorizontalBarChart leaderboard_bar_chart
    └── LinearLayout (horizontal)
        ├── Button         prev_leaderboard_button
        ├── TextView       leaderboard_page_text
        └── Button         next_leaderboard_button
```

### 3. Remember which competitions exist

The competition dropdown needs every competition name, each once. That's the same problem as team numbers in step 4, so use the same solution. Next to `teamNumbers`:

```java
    private final Set<String> competitions = new TreeSet<>();     // each competition once, sorted
```

And in `loadLocalData`, right after `teamNumbers.add(match.teamNum);`:

```java
                competitions.add(match.competition);
```

### 4. Constants and fields

Under the two sets, add:

```java
    // The leaderboard's dropdown choices. "All Competitions" means don't filter.
    private static final String ALL_COMPETITIONS = "All Competitions";
    private static final String[] METRICS = {"Total Score", "Auto Fuel", "TeleOp Fuel", "Fuel Passed", "Climb Points"};
    private static final int PAGE_SIZE = 5; // teams per leaderboard page
```

`static final` makes a **constant**: one value, shared by the whole class, that never changes. By convention constants are written in `UPPER_CASE`. Why use one instead of typing `"All Competitions"` in two places? If you misspell the text in one of them, nothing warns you, and the filter quietly stops working. If you misspell a constant's *name*, the code doesn't compile.

Next to `leaderboardChart`:

```java
    private Spinner metricSpinner, compSpinner;
    private TextView pageText;
    private int leaderboardPage = 0; // 0 = ranks 1-5, 1 = ranks 6-10, ...
```

### 5. A helper to fill a spinner

We have two spinners, and filling one takes three lines, so put them in a method:

```java
    /**
     * Puts a list of choices into a dropdown, using Android's built-in row layouts.
     */
    private void fillSpinner(Spinner spinner, List<String> choices) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, choices);       // the closed dropdown
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item); // the open list
        spinner.setAdapter(adapter);
    }
```

`android.R.layout.…` (note the `android.` in front) are layouts built into Android, not ones in our `res/` folder.

### 6. Turn a stat name into a number

```java
    /**
     * One match's value for the stat chosen in the metric dropdown.
     */
    private double metricValue(MatchData m, String metric) {
        switch (metric) {
            case "Auto Fuel":
                return m.getCalculatedAutoScoredWhole();
            case "TeleOp Fuel":
                return m.getCalculatedTeleopScoredWhole();
            case "Fuel Passed":
                return m.autoPassed + m.teleopPassed;
            case "Climb Points":
                return m.getClimbPoints();
            default: // "Total Score"
                return m.getTotalScore();
        }
    }
```

A `switch` compares one value against several `case`s and jumps to the one that matches. It does the same job as a chain of `if (metric.equals("Auto Fuel")) … else if …`, but it's easier to read. Each `case` **returns**, so there's no need for the `break` you'll see in other switches. `default` catches everything else, which here is only "Total Score".

These labels must match the `METRICS` array **exactly**, including capitals and spaces. If you rename one, rename it in both places.

Auto and TeleOp Fuel use the accuracy-adjusted counts from step 2, the same numbers as the cards, not the raw shot counts.

### 7. Set up the dropdowns and buttons

Add this to the **end** of `setupLeaderboard()`, after the `teamAxis` lines:

```java
        // The two dropdowns
        metricSpinner = findViewById(R.id.leaderboard_metric_spinner);
        fillSpinner(metricSpinner, Arrays.asList(METRICS));

        compSpinner = findViewById(R.id.comp_filter_spinner);
        List<String> compChoices = new ArrayList<>();
        compChoices.add(ALL_COMPETITIONS);
        compChoices.addAll(competitions);
        fillSpinner(compSpinner, compChoices);
```

`Arrays.asList(METRICS)` turns the array into a `List`, which is what `fillSpinner` takes. The competition list puts "All Competitions" first (so it's selected when the screen opens), then every competition name in sorted order.

Then the listener. Both spinners should do the same thing when changed, so we build **one** listener and give it to both:

```java
        // Picking anything in either dropdown starts over at rank 1 and redraws
        AdapterView.OnItemSelectedListener onFilterChanged = new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                leaderboardPage = 0;
                showLeaderboard();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        };
        metricSpinner.setOnItemSelectedListener(onFilterChanged);
        compSpinner.setOnItemSelectedListener(onFilterChanged);
```

**Why not a lambda, like the buttons?** A lambda (`v -> { … }`) can only stand in for an interface with **one** method. `OnItemSelectedListener` has two: `onItemSelected` and `onNothingSelected`. So we write an *anonymous class*, `new Interface() { … }` with both methods filled in. We have nothing to do in `onNothingSelected`, but it still has to be there, even if empty.

**Why reset to page 0?** If you were looking at ranks 6–10 and then switch to a competition with only 3 teams, page 1 doesn't exist. Starting over at rank 1 after a filter change is also what people expect.

Finally, the paging buttons:

```java
        // Paging
        pageText = findViewById(R.id.leaderboard_page_text);
        Button prevButton = findViewById(R.id.prev_leaderboard_button);
        Button nextButton = findViewById(R.id.next_leaderboard_button);
        prevButton.setOnClickListener(v -> {
            if (leaderboardPage > 0) {
                leaderboardPage--;
                showLeaderboard();
            }
        });
        nextButton.setOnClickListener(v -> {
            leaderboardPage++;
            showLeaderboard(); // steps back again if there is no next page
        });
```

Prev checks for the first page itself. Next can't check for the last page as easily, because only `showLeaderboard` knows how many teams pass the filter. So Next always moves forward, and `showLeaderboard` undoes the move if it went too far (see part 8).

Imports:

```java
import android.view.View;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.Spinner;

import java.util.Arrays;
```

### 8. Update `showLeaderboard`

Make these edits to the method from step 7.

**a) Read the dropdowns** at the top of the method:

```java
        String metric = (String) metricSpinner.getSelectedItem();
        String comp = (String) compSpinner.getSelectedItem();
```

`getSelectedItem()` returns an `Object`, because a spinner can hold any type. We know ours hold `String`s, so we *cast* with `(String)`.

**b) Filter and use the chosen stat** in the first loop. Add the `if` line and replace `m.getTotalScore()` with `metricValue(m, metric)`:

```java
        for (MatchData m : allMatches) {
            if (!comp.equals(ALL_COMPETITIONS) && !comp.equals(m.competition)) continue; // other competition
            scoreSums.put(m.teamNum, scoreSums.getOrDefault(m.teamNum, 0.0) + metricValue(m, metric));
            matchCounts.put(m.teamNum, matchCounts.getOrDefault(m.teamNum, 0) + 1);
        }
```

Read the `if` out loud: "if a competition is chosen **and** this match isn't from it, skip it." `continue` jumps straight to the next match.

**c) Handle "no teams".** A filter could leave nothing to show, so replace step 7's `if (ranked.isEmpty()) return;` with:

```java
        if (ranked.isEmpty()) {
            leaderboardChart.clear(); // shows the "no data" text
            pageText.setText("No data");
            return;
        }
```

In step 7, an empty list meant the chart had never been drawn, so returning was enough. Now the chart might still show bars from the last filter, so we `clear()` it.

**d) Replace the top-5 cut with a page.** Replace the `List<String> top = ranked.subList(0, Math.min(5, ranked.size()));` line (and its comment) with:

```java
        // 4. Cut out this page: ranks start+1 to end
        int start = leaderboardPage * PAGE_SIZE;
        if (start >= ranked.size()) { // pressed Next on the last page
            leaderboardPage--;        // undo it; the chart still shows the last page
            return;
        }
        int end = Math.min(start + PAGE_SIZE, ranked.size());
        List<String> page = ranked.subList(start, end);
        pageText.setText(String.format(Locale.getDefault(), "Rank %d-%d of %d", start + 1, end, ranked.size()));
```

Walk through pressing Next with 9 teams. On page 1, `start = 5`, so ranks 6–9 are shown. Press Next: the page becomes 2, so `start = 10`. 10 ≥ 9, so there's nothing to show. We put the page back to 1 and return without touching the chart, which still shows ranks 6–9. To the user, Next just does nothing on the last page.

`start + 1` in the text is because `start` is an index (counting from 0) and ranks count from 1. `end` doesn't need `+ 1` because `subList`'s `end` is already *exclusive*: index 4 is the last item before `end = 5`, which is rank 5.

**e) Draw the page instead of `top`.** In the bar loop, rename `top` to `page`, and fix the rank in the label. On page 2 the first bar is rank 6, not rank 1, so add `start`:

```java
        for (int i = page.size() - 1; i >= 0; i--) {
            String team = page.get(i);
            bars.add(new BarEntry(bars.size(), averages.get(team).floatValue()));
            labels.add("#" + (start + i + 1) + " Team " + team);
        }
```

**f) Name the data set after the metric, and fix the decimals.** Change `new BarDataSet(bars, "Average Total Score")` to:

```java
        BarDataSet barSet = new BarDataSet(bars, metric);
```

And after `barSet.setValueTextSize(12f);` add:

```java
        barSet.setValueFormatter(new DefaultValueFormatter(1)); // always 1 decimal: 6.0, not 6.00
```

MPAndroidChart picks how many decimals to show based on how big the numbers are. With small values like climb points it switches to two (`6.00`), which looks odd next to the cards. `DefaultValueFormatter(1)` fixes it at one decimal.

```java
import com.github.mikephil.charting.formatter.DefaultValueFormatter;
```

Because `showLeaderboard` now reads the spinners, it has to run **after** they're filled. `onCreate` calls `setupLeaderboard()` and then `showLeaderboard()`, so that order already works.

## Checkpoint: build and test

You'll need a few teams, and ideally two competitions. If you've only scouted at one, scout one quick match and pick a **different competition** on the first screen (open the side menu → Scout Match to get the picker).

1. The leaderboard opens on **Total Score / All Competitions**, with the same bars as step 7.
2. Switch the metric to **Climb Points**. A team that climbed Level 3 every match shows **30.0**, and a team that never climbed shows **0.0**.
3. Switch the competition. Only teams with a match at that competition remain, and their averages count only those matches.
4. With 6 or more teams in the list, press **Next**: the text says `Rank 6-…` and the labels start at `#6`. Press Next again: nothing changes. Press **Prev**: back to `Rank 1-5`.
5. Go to page 2, then change a dropdown. You should land back on `Rank 1-…`.

If you have fewer than 6 teams, test paging by temporarily setting `PAGE_SIZE = 2`.

## Compare with the reference

```
git diff origin/datahub/08-leaderboard-filters my-step-8 -- app
```

## Common mistakes

- **Picking a metric shows the same bars as Total Score.** Its text in `METRICS` doesn't exactly match its `case` in `metricValue`, so no case matches and `default` runs. Compare the two strings letter by letter.
- **Picking a competition shows every team anyway.** The `if` uses `||` instead of `&&`, or `ALL_COMPETITIONS` is spelled differently in the two places. That's what the constant is for.
- **Page 2 labels start at #1.** You forgot `start +` in the label.
- **Next on the last page empties the chart.** The `start >= ranked.size()` check is missing, or it comes after `subList`, which would also crash.
- **`NullPointerException` in `showLeaderboard` on startup.** It ran before `setupLeaderboard()` filled the spinners. Check the order in `onCreate`.
- **"Lambda expressions not expected here" / "is not a functional interface".** You tried a lambda for `OnItemSelectedListener`. It has two methods, so use the anonymous class.

## Exercises

1. Add **Accuracy** as a metric: the fraction of teleop shots that scored, as a percentage. (`getCalculatedTeleopScoredWhole()` ÷ `teleopScored` × 100.) What should it be when `teleopScored` is 0?
2. Disable the Prev button on the first page and Next on the last (`setEnabled(false)`), instead of quietly ignoring the press.
3. Remember the chosen metric when you leave the Data Hub and come back. (Look up `SharedPreferences`.)
