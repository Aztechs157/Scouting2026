# Step 6: The leaderboard (top teams, filters and paging)

**Branch:** `hub/06-leaderboard` (starts from `hub/05-trend-chart`)
**Files:** `activity_data_showing.xml`, `activityDataShowing.java`

## What you'll build

A **Leaderboard** card at the top of the Data Hub:

- a horizontal bar chart of the **top 5 teams**, ranked by average,
- a **metric** dropdown: Total Score, Auto Fuel, Tele Fuel, Passing, Accuracy %,
- a **competition** dropdown: All Competitions, or one event,
- **← Prev / Next →** buttons to page through ranks 6–10, 11–15…

This is the view drive coaches will use most during alliance selection.

## The algorithm: group → average → sort → page

`displayTopTeams(competitionFilter, metric)` does it in four steps:

1. **Group.** Go through every `MatchData`, skipping other competitions when a filter is set. Work out the chosen metric for that match and append it to that team's list:
   ```java
   teamValues.computeIfAbsent(m.teamNum, k -> new ArrayList<>()).add(val);
   ```
   `computeIfAbsent` means "get this team's list, creating an empty one the first time".
2. **Average** each list with a stream: `list.stream().mapToDouble(d -> d).average().orElse(0.0)`.
3. **Sort** highest first: `sorted((a, b) -> Double.compare(b.getValue(), a.getValue()))`. Swapping `a` and `b` makes it descending.
4. **Page.** `start = page * PAGE_SIZE`, `end = min(start + PAGE_SIZE, size)`, then `subList(start, end)`.

If **Next** goes past the last page, `start >= size`, so the code puts `page` back and does nothing.

## Drawing it: `HorizontalBarChart`

Same idea as the line chart in step 5: `BarEntry(i, value)` → `BarDataSet` → `BarData` → `setData` → `invalidate()`. Two things are new:

- In a *horizontal* bar chart, bar 0 is drawn at the **bottom**. To put #1 on top, the page's list is **reversed** before building the entries, and the rank label is worked out backwards: `startRank + size - i`.
- The "X axis" runs down the **left** side, so `IndexAxisValueFormatter` puts the `#1 Team 190` labels there.

## Spinners (drop-downs)

A `Spinner` takes an `ArrayAdapter<String>`, just like the search box. `setOnItemSelectedListener` is called **when the screen first appears** (item 0 is selected automatically) and again on every change. That's what draws the leaderboard the first time: no extra call needed. Changing a filter resets to page 0, so you never land on "Rank 11-15" of a list with only 4 teams.

The competition list comes from a `Set<String> competitions` filled in `loadLocalData()`. A `Set` keeps each name only once.

## Changes from the original PR

- A small guard in `refreshLeaderboard()` returns early if either spinner has nothing selected yet.
- An empty, hidden `top_teams_list` layout from the original was dropped. Nothing used it.

## Reproduce it yourself

1. `git switch -c my-step-6 hub/05-trend-chart`
2. Add the Leaderboard card above the search box: two `Spinner`s, the `HorizontalBarChart`, and Prev / page text / Next.
3. Write `displayTopTeams` with the metric **hard-coded** to Total Score, and call it at the end of `onCreate`. Get the bars right first.
4. Add the metric spinner, then the competition spinner, then paging.
5. `git diff hub/06-leaderboard my-step-6`

## Check your work

- With 3+ teams, the bars are in descending order and team averages match the step 4 cards (Total Score = auto + teleop fuel + climb points).
- Picking a single competition changes the numbers for teams that played at more than one event.
- With more than 5 teams, **Next →** shows *Rank 6-10*, and pressing it again on the last page does nothing.

## Exercises

1. "Auto Fuel" and "Tele Fuel" rank by **shots** (`autoScored`), but the team cards in step 4 show **accuracy-adjusted** fuel. Pick one meaning and make both match.
2. "Accuracy %" is just the accuracy bucket turned back into a number (shots × 0.75 / shots = 75%). Is it worth a leaderboard slot? What would you show instead?
3. A team with one great match can beat a team with ten good ones. Show the match count next to each bar, or require at least N matches.
