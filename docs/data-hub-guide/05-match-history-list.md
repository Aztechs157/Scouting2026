# Step 5: List the team's matches

| | |
|---|---|
| **Branch** | `datahub/05-match-history-list` |
| **Start from** | `origin/datahub/04-data-hub-load-and-search` |
| **New files** | `MatchHistoryAdapter.java`, `res/layout/item_match_history.xml` |
| **Changed files** | `activityDataShowing.java`, `res/layout/activity_data_showing.xml` |
| **You'll learn** | `RecyclerView`, writing an adapter and a `ViewHolder`, interfaces as callbacks, method references, sorting with a comparator, dialogs |

## What you're building

Averages hide a lot. A team that averages 20 points might score 40 in one match and 0 in the next. So under the cards you'll add a list of the selected team's matches, one row each, sorted by match number. Tapping a row pops up everything the scout recorded for that match.

```
 Match History
┌──────────────────────────────────────────────────────────────┐
│ M #1   Auto: 5 | Tele: 15                              Alex   │
│        Climb: Level 2                                         │
├──────────────────────────────────────────────────────────────┤
│ M #2   Auto: 2 | Tele: 15                              Alex   │
│        Climb: None                                            │
└──────────────────────────────────────────────────────────────┘
          tap a row ──►  ┌ Team 9999, Match 1 ─────────┐
                         │ Scout: Alex                  │
                         │ --- Autonomous ---           │
                         │ Fuel shots: 10 at 50% = 5 …  │
                         │                      CLOSE   │
                         └──────────────────────────────┘
```

## Before you start

**`RecyclerView`** is Android's standard scrolling list. It's built from three pieces, and you'll write two of them:

| Piece | Job | Who writes it |
|---|---|---|
| **`RecyclerView`** | The list on screen. Asks "how many rows?" and "fill in row 5." | Android (you put it in the layout) |
| **Adapter** | Answers those questions from your data: count the matches, and copy match #5's values into a row's text views. | You: `MatchHistoryAdapter` |
| **`ViewHolder`** | Holds one row's views, so `findViewById` runs once per row, not every time the row is filled. | You: inside the adapter |

Why "recycler"? If a team had 500 matches, creating 500 rows would be slow. A `RecyclerView` creates only as many rows as fit on screen, plus a couple. As you scroll, a row that slides off the top is **recycled**: the adapter refills it with the next match's values and it reappears at the bottom.

You already met a simpler adapter in step 4: `ArrayAdapter` for the search dropdown. This is the same idea with your own row layout.

**Callbacks.** When a row is tapped, who decides what happens? Not the adapter. Its job is showing rows. The *activity* should decide (here, show a popup). So the adapter declares an **interface** that means "someone who wants to hear about taps," and the activity passes one in. This is the same pattern as `setOnClickListener`.

Make your branch:

```
git fetch
git switch -c my-step-5 origin/datahub/04-data-hub-load-and-search
```

## Step by step

### 1. Design one row

Create `res/layout/item_match_history.xml` (root element `com.google.android.material.card.MaterialCardView`):

```xml
<?xml version="1.0" encoding="utf-8"?>
<com.google.android.material.card.MaterialCardView xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:app="http://schemas.android.com/apk/res-auto"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:layout_margin="4dp"
    app:cardCornerRadius="4dp"
    app:cardElevation="2dp">

    <LinearLayout
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:orientation="horizontal"
        android:padding="12dp"
        android:gravity="center_vertical">

        <TextView
            android:id="@+id/match_num_text"
            android:layout_width="60dp"
            android:layout_height="wrap_content"
            android:text="M #1"
            android:textStyle="bold"
            android:textSize="16sp"/>

        <LinearLayout
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:layout_weight="1"
            android:orientation="vertical"
            android:paddingHorizontal="8dp">

            <TextView
                android:id="@+id/score_summary_text"
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:text="Auto: 5 | Tele: 12"
                android:textSize="14sp"/>

            <TextView
                android:id="@+id/hang_status_text"
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:text="Climb: Level 2"
                android:textSize="12sp"
                android:textColor="@color/aztech_blue"/>
        </LinearLayout>

        <TextView
            android:id="@+id/scout_name_text"
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:text="Scout"
            android:textSize="12sp"
            android:alpha="0.6"/>

    </LinearLayout>

</com.google.android.material.card.MaterialCardView>
```

It's a horizontal row with three parts:

- the match number on the left, with a fixed width (`60dp`) so the rows line up;
- a middle column with two lines, which takes all the leftover space (`layout_width="0dp"` with `layout_weight="1"`, the same trick as the cards in step 4);
- the scout's name on the right, faded with `alpha="0.6"`.

The `android:text` values are **sample text** so the preview looks realistic. The adapter replaces them with real values.

### 2. Write the adapter

Create a new Java class, `MatchHistoryAdapter`. Build it top to bottom.

**The class line.**

```java
/**
 * Shows a list of matches in a RecyclerView: one row (item_match_history.xml) per match.
 */
public class MatchHistoryAdapter extends RecyclerView.Adapter<MatchHistoryAdapter.ViewHolder> {
```

`RecyclerView.Adapter<…>` takes the type of `ViewHolder` you'll use. Ours is a class you'll write *inside* this one, so its name is `MatchHistoryAdapter.ViewHolder`. Android Studio will show red until it exists. That's expected.

**The click interface.** Inside the class:

```java
    /** What to do when a row is tapped. The activity decides; the adapter just reports it. */
    public interface OnMatchClickListener {
        void onMatchClick(MatchData match);
    }
```

An interface is a promise: "anything that calls itself an `OnMatchClickListener` has an `onMatchClick(MatchData)` method." The adapter doesn't know or care what that method does.

**The data and the constructor.**

```java
    private List<MatchData> matches = new ArrayList<>();
    private final OnMatchClickListener listener;

    public MatchHistoryAdapter(OnMatchClickListener listener) {
        this.listener = listener;
    }

    /** Replaces the list and redraws it. */
    public void updateData(List<MatchData> newMatches) {
        this.matches = newMatches;
        notifyDataSetChanged();
    }
```

The list starts empty, because no team is selected yet. `updateData` swaps in a new list, then calls `notifyDataSetChanged()` to tell the `RecyclerView` "everything changed, redraw." Forget that call and the screen keeps showing the old rows.

**The three methods every adapter must have.** Click on the red class name, press **Alt+Enter → Implement methods**, and Android Studio creates empty versions. Fill them in:

```java
    /** How many rows the list has. */
    @Override
    public int getItemCount() {
        return matches.size();
    }

    /** Builds a new, empty row. RecyclerView only calls this for the few rows that fit on screen. */
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_match_history, parent, false);
        return new ViewHolder(view);
    }

    /** Fills a row (new or recycled) with the match at this position. */
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        MatchData match = matches.get(position);

        holder.matchNum.setText("M #" + match.matchNum);
        holder.scoreSummary.setText(String.format(Locale.getDefault(), "Auto: %d | Tele: %d",
                match.getCalculatedAutoScoredWhole(),
                match.getCalculatedTeleopScoredWhole()));
        holder.hangStatus.setText("Climb: " + match.hangStatus);
        holder.scouterName.setText(match.scout);

        holder.itemView.setOnClickListener(v -> listener.onMatchClick(match));
    }
```

- **`onCreateViewHolder`** inflates the row XML into views (you did the same in step 3's `NavDrawer`). The last argument is `false` this time: "don't attach it to `parent` yourself." The `RecyclerView` attaches rows itself when it's ready, and throws an exception if a row arrives already attached.
- **`onBindViewHolder`** is called *a lot*, every time a row scrolls into view. Keep it to setting text: no file reading and no heavy math.
- `%d` in `String.format` means "a whole number."
- **`holder.itemView`** is the whole row (the card). Tapping anywhere on it calls the listener with this row's match.

**The `ViewHolder`.** At the bottom, still inside the adapter class:

```java
    /** Holds one row's views, so findViewById runs once per row instead of every time it's filled. */
    public static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView matchNum, scoreSummary, hangStatus, scouterName;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            matchNum = itemView.findViewById(R.id.match_num_text);
            scoreSummary = itemView.findViewById(R.id.score_summary_text);
            hangStatus = itemView.findViewById(R.id.hang_status_text);
            scouterName = itemView.findViewById(R.id.scout_name_text);
        }
    }
}
```

`findViewById` searches through views, which is slow if you do it hundreds of times while scrolling. The holder does it **once**, when the row is created, and keeps the results in fields. `static` means the holder doesn't need a reference to the adapter around it.

Imports for the adapter:

```java
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
```

### 3. Add the list to the Data Hub layout

Open `activity_data_showing.xml`. After the row of four cards, and before the closing tag of the inner `LinearLayout`, add a heading and the list:

```xml
        <!-- The selected team's matches, one row each (rows come from item_match_history.xml) -->
        <TextView
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:layout_marginTop="16dp"
            android:text="Match History"
            android:textSize="18sp"
            android:textStyle="bold" />

        <androidx.recyclerview.widget.RecyclerView
            android:id="@+id/match_history_recycler"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:nestedScrollingEnabled="false"
            tools:listitem="@layout/item_match_history" />
```

- `tools:listitem` makes the Android Studio preview show a few sample rows. It has no effect on the real app.
- The list sits inside the page's `ScrollView`. Normally a `RecyclerView` scrolls by itself. `nestedScrollingEnabled="false"` with `wrap_content` height makes it lay out every row and let the outer `ScrollView` do the scrolling, so the whole page scrolls as one. (That gives up the recycling benefit, but a team plays about 12 matches at an event, so it doesn't matter here.)

### 4. Connect the list in the activity

Open `activityDataShowing.java`.

Add a field next to the four `TextView`s:

```java
    private MatchHistoryAdapter historyAdapter;
```

Add this method:

```java
    /**
     * Sets up the match history list. It starts empty; showTeam() fills it.
     */
    private void setupMatchList() {
        RecyclerView recyclerView = findViewById(R.id.match_history_recycler);
        recyclerView.setLayoutManager(new LinearLayoutManager(this)); // rows stacked top to bottom
        historyAdapter = new MatchHistoryAdapter(this::showMatchDetails); // tap a row -> details popup
        recyclerView.setAdapter(historyAdapter);
    }
```

- A **layout manager** decides how rows are arranged. `LinearLayoutManager` stacks them in a vertical list. (`GridLayoutManager` would make a grid.) A `RecyclerView` with no layout manager shows nothing at all.
- **`this::showMatchDetails`** is a *method reference*. The adapter wants an `OnMatchClickListener`, an object with an `onMatchClick(MatchData)` method. Our activity has a method `showMatchDetails(MatchData)` with the same shape, so Java turns `this::showMatchDetails` into a listener that calls it. It's shorthand for `match -> showMatchDetails(match)`.

Call it at the end of `onCreate`, after `setupTeamSearch();`:

```java
        setupMatchList();
```

### 5. Sort the matches and fill the list

In `showTeam`, right after the `if (teamMatches.isEmpty()) return;` line, sort the matches:

```java
        // Sort by match number. Compare as numbers: as text, "10" would come before "9".
        teamMatches.sort((m1, m2) -> {
            try {
                return Integer.compare(Integer.parseInt(m1.matchNum), Integer.parseInt(m2.matchNum));
            } catch (NumberFormatException e) {
                return m1.matchNum.compareTo(m2.matchNum); // not a number: fall back to text order
            }
        });
```

`sort` takes a **comparator**: a lambda that gets two items and returns a negative number if the first goes first, positive if the second goes first, or 0 if they're equal. `Integer.compare` does exactly that for two `int`s.

Why not just sort the `matchNum` strings? Text is compared character by character, so `"10"` comes before `"9"` (because `1` < `9`). Match numbers have to be compared as numbers. The `catch` handles a match number that isn't a number at all (someone typed `Q3`), so one odd file can't crash the sort.

Then at the very end of `showTeam`, after the four `setText` lines:

```java
        historyAdapter.updateData(teamMatches);
```

### 6. Show the details popup

Add the method the adapter calls when a row is tapped:

```java
    /**
     * Pops up everything that was scouted in one match.
     */
    private void showMatchDetails(MatchData match) {
        StringBuilder details = new StringBuilder();
        details.append("Scout: ").append(match.scout).append("\n");
        details.append("Competition: ").append(match.competition).append("\n");
        details.append("Alliance: ").append(match.teamColor).append("\n\n");

        details.append("--- Autonomous ---\n");
        details.append("Fuel shots: ").append(match.autoScored)
                .append(" at ").append(match.autoAccuracy)
                .append(" = ").append(match.getCalculatedAutoScoredWhole()).append(" scored\n");
        details.append("Fuel passed: ").append(match.autoPassed).append("\n");
        details.append("Climbed: ").append(match.autoHang ? "Yes (+15 pts)" : "No").append("\n\n");

        details.append("--- TeleOp ---\n");
        details.append("Fuel shots: ").append(match.teleopScored)
                .append(" at ").append(match.teleopAccuracy)
                .append(" = ").append(match.getCalculatedTeleopScoredWhole()).append(" scored\n");
        details.append("Fuel passed: ").append(match.teleopPassed).append("\n");
        details.append("Climb: ").append(match.hangStatus)
                .append(" (+").append(match.getClimbPoints()).append(" pts)\n");
        details.append("Climb time: ").append(match.hangTime).append("s\n\n");

        details.append("--- After the match ---\n");
        details.append("Best accuracy: ").append(match.accuracyPos).append("\n");
        details.append("Played defense: ").append(match.playedDefense ? "Yes" : "No").append("\n");
        details.append("Defense received: ").append(match.defense).append("\n");
        details.append("Stop reason: ").append(match.stopReason).append("\n");
        details.append("Comments: ").append(match.comments);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Team " + match.teamNum + ", Match " + match.matchNum)
                .setMessage(details.toString())
                .setPositiveButton("Close", null)
                .show();
    }
```

- **`StringBuilder`** builds a long string piece by piece. Joining with `+` inside a long sequence creates a new string object every time. `append` adds to one buffer. Each `append` returns the builder itself, which is why they can be chained: `.append(a).append(b)`.
- `"\n"` is a line break, `"\n\n"` a blank line between sections.
- The fuel lines show the working (`10 at 50% = 5 scored`), so a strategy lead can see where a number came from.
- **`MaterialAlertDialogBuilder`** builds a popup step by step: title, message, buttons, then `.show()`. Passing `null` as the button's click listener means "just close the dialog."

New imports for the activity:

```java
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
```

## Checkpoint: build and test

Using the two practice matches from step 4:

1. Open the Data Hub and pick team **9999**. Under the cards you should see two rows:
   - `M #1   Auto: 5 | Tele: 15   Climb: Level 2`
   - `M #2   Auto: 2 | Tele: 15   Climb: None`
2. Tap the first row. The popup should say `Fuel shots: 10 at 50% = 5 scored` under Autonomous and `Climb: Level 2 (+20 pts)` under TeleOp. **Close** dismisses it.
3. **Test the sort.** Scout a third match for 9999 with match number **10**. It must appear *after* match 2, not between 1 and 2.

## Compare with the reference

```
git diff origin/datahub/05-match-history-list my-step-5 -- app
```

## Common mistakes

- **The list stays empty.** Check, in order: is `setupMatchList()` called? Is there a `setLayoutManager`? Does `showTeam` call `historyAdapter.updateData(...)`? Does `updateData` call `notifyDataSetChanged()`?
- **Crash: `ViewHolder views must not be attached when created`.** You passed `true` as the last argument of `inflate` in `onCreateViewHolder`. It must be `false`.
- **Crash: `NullPointerException` in `onBindViewHolder`.** A `findViewById` in the `ViewHolder` uses an ID that isn't in `item_match_history.xml`, so it returned `null`.
- **Match 10 sorts before match 2.** You're comparing `matchNum` as strings.
- **Only the first row responds to taps.** The click listener is set somewhere that isn't run for every row. It belongs in `onBindViewHolder`.

## Exercises

1. Color each row's climb text: green for Level 3, blue for Level 1 or 2, gray for None. Where's the right place to do that?
2. Add the total score (`getTotalScore()`) to each row. For team 9999 the rows should show 55 and 17.
3. Long-press a row to show a `Toast` with the scout's comments. (Hint: `setOnLongClickListener` must return `true`.)
4. Why is `onBindViewHolder` the wrong place to *read a file*? Explain it in terms of recycling.
