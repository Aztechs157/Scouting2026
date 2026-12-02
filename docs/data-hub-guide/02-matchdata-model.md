# Step 2: Turn a CSV line into a `MatchData` object

| | |
|---|---|
| **Branch** | `datahub/02-matchdata-model` |
| **Start from** | `origin/datahub/01-scouting-flow-fixes` |
| **Files** | new `MatchData.java`, new `MatchDataTest.java`, `U.java` |
| **You'll learn** | Model classes, turning text into numbers safely, writing JUnit tests that run without a tablet |

## What you're building

The Data Hub needs to answer questions like "what's team 157's average auto score?" Every match is saved as one line of text:

```
NERD,2,Leo,157,Blue,12,True,Position 1,20,75%,3,True,40,50%,5,Level 2,10,When moving,True,False,False,True,False,False,False,Light Defense,Not Stopped,Rank 1,good driver,
```

You *could* answer questions straight from that text with `line.split(",")[8]` all over the code, but nobody can read `[8]`, and if a column ever moves, every one of those numbers breaks.

Instead, you'll write a **model class**: a plain Java class with one field per column and a constructor that does the counting once. After this step, the rest of the Data Hub says `m.autoScored` instead of `[8]`.

You'll also put the **scoring rules** for REBUILT in this class, and write **unit tests** that prove the math is right.

The app looks exactly the same after this step. Nothing uses `MatchData` yet. You're building the engine before the dashboard.

## Before you start

**The 29 columns.** This is the order `activityAfterMatch` writes them in (see the README for how the four save strings join up):

| Index | Column | Index | Column |
|---|---|---|---|
| 0 | competition | 15 | teleop climb level (`Level 1/2/3` or `None`) |
| 1 | data version | 16 | climb time |
| 2 | scout name | 17 | accuracy position |
| 3 | team number | 18 | over bump |
| 4 | alliance color | 19 | under trench |
| 5 | match number | 20 | played defense |
| 6 | preloaded fuel | 21 | collected fuel |
| 7 | auto starting position | 22 | passed fuel |
| 8 | auto fuel shots | 23 | did nothing ("inactive") |
| 9 | auto accuracy | 24 | other |
| 10 | auto fuel passed | 25 | defense received |
| 11 | auto climb | 26 | stop reason |
| 12 | teleop fuel shots | 27 | rank |
| 13 | teleop accuracy | 28 | comments |
| 14 | teleop fuel passed | | |

**The scoring rules** we'll use:

| What | Points |
|---|---|
| Each fuel scored | 1 |
| Climb during auto | 15 |
| Climb at the end: Level 1 / 2 / 3 | 10 / 20 / 30 |

Scouts don't count fuel that went *in*. They count **shots** and pick an **accuracy bucket**. So "fuel scored" is an estimate: shots × accuracy. For the buckets with a range we pick a sensible number:

| Button text | Multiplier | Reason |
|---|---|---|
| Less Than 10% | 0.05 | "under 10%", so assume about half of that |
| 25% / 50% / 75% | 0.25 / 0.50 / 0.75 | as labeled |
| More than 95% | 0.97 | "over 95%", so assume a few misses |

Make your branch:

```
git fetch
git switch -c my-step-2 origin/datahub/01-scouting-flow-fixes
```

## Step by step

### 1. Create the class

In Android Studio's Project panel, open `app/src/main/java/com/example/roboticsscoutingmatchapp/`. Right-click the folder → **New → Java Class** → name it `MatchData`.

You get an empty class. Add a comment saying what it's for. Future you will thank you:

```java
package com.example.roboticsscoutingmatchapp;

/**
 * Data model representing a single match scouting report for the 2026 REBUILT game.
 * Maps directly to the 29-column CSV schema used for data aggregation.
 */
public class MatchData {
}
```

Notice it does **not** extend `AppCompatActivity` or import anything from `android.*`. That's on purpose, and it's what lets us test it on a laptop in part 6.

### 2. Add one field per column

Go down the column table and add a field for each one. Pick the type by asking "what will I do with this value?"

- Things you'll **do math with** (shot counts, climb time) → `int`.
- Yes/no checkboxes → `boolean`.
- Everything else (names, radio button labels, comments) → `String`.

Team number and match number stay `String`. You never add team numbers together, and keeping them as text avoids surprises like a leading zero disappearing.

```java
    // Basic Match Info
    public String competition;
    public int dataVersion; // Incrementing version to track schema changes (e.g., 2026 = v2)
    public String scout;
    public String teamNum;
    public String teamColor;
    public String matchNum;

    // Pre-Match
    public boolean preloadedFuel;

    // Autonomous Period
    public String startingPos;
    public int autoScored; // Total fuel shots fired in Auto
    public String autoAccuracy; // Qualitative accuracy percentage (e.g., "75%")
    public int autoPassed; // Fuel passed to alliance partners
    public boolean autoHang; // Successful climb to Tower Level 1 during Auto

    // TeleOp Period
    public int teleopScored; // Total fuel shots fired in TeleOp
    public String teleopAccuracy;
    public int teleopPassed;
    public String hangStatus; // Endgame climb level (Level 1, 2, 3, or None)
    public int hangTime; // Time remaining when climb was completed
    public String accuracyPos; // Movement state with best accuracy

    // Field Navigation & Robot State (2026 specific)
    public boolean overBump;
    public boolean underTrench;
    public boolean playedDefense;
    public boolean collectedFuel;
    public boolean passedFuel;
    public boolean didNothing;
    public boolean other;

    // Post-Match Qualitative Data
    public String defense; // Description of defense received/given
    public String stopReason; // Reason if the robot stopped moving
    public String rank; // Relative rank in the alliance
    public String comments;
```

Count them: there should be 29.

> These fields are `public` so the Data Hub can read them directly (`m.teamNum`). In a bigger project you'd usually make them `private` with getter methods. For a small read-only model like this, public fields keep things simple.

### 3. Add a safe way to turn text into a number

`Integer.parseInt("12")` gives `12`, but `Integer.parseInt("")` or `Integer.parseInt("abc")` **throws an exception** and would crash the Data Hub. One bad file shouldn't take down the whole screen, so write a helper that returns 0 instead. Put it at the bottom of the class:

```java
    private int tryParseInt(String val) {
        try {
            return Integer.parseInt(val.trim());
        } catch (Exception e) {
            return 0;
        }
    }
```

`trim()` removes spaces, so `" 12 "` still works.

For booleans you don't need a helper: `Boolean.parseBoolean(text)` never throws. It returns `true` only for `"true"` (any capitalization, so `"True"` works too) and `false` for anything else.

### 4. Write the constructor

The constructor receives the line **already split** into a `String[]`, one entry per column, and copies each entry into its field. Add it below the fields:

```java
    /**
     * Constructs a MatchData object from a raw CSV row.
     * @param csvRow String array containing the 29 values in the schema order.
     */
    public MatchData(String[] csvRow) {
        if (csvRow.length < 29) return;

        this.competition = csvRow[0];
        this.dataVersion = tryParseInt(csvRow[1]);
        this.scout = csvRow[2];
        this.teamNum = csvRow[3];
        this.teamColor = csvRow[4];
        this.matchNum = csvRow[5];
        this.preloadedFuel = Boolean.parseBoolean(csvRow[6]);
        this.startingPos = csvRow[7];
        this.autoScored = tryParseInt(csvRow[8]);
        this.autoAccuracy = csvRow[9];
        this.autoPassed = tryParseInt(csvRow[10]);
        this.autoHang = Boolean.parseBoolean(csvRow[11]);
        this.teleopScored = tryParseInt(csvRow[12]);
        this.teleopAccuracy = csvRow[13];
        this.teleopPassed = tryParseInt(csvRow[14]);
        this.hangStatus = csvRow[15];
        this.hangTime = tryParseInt(csvRow[16]);
        this.accuracyPos = csvRow[17];
        this.overBump = Boolean.parseBoolean(csvRow[18]);
        this.underTrench = Boolean.parseBoolean(csvRow[19]);
        this.playedDefense = Boolean.parseBoolean(csvRow[20]);
        this.collectedFuel = Boolean.parseBoolean(csvRow[21]);
        this.passedFuel = Boolean.parseBoolean(csvRow[22]);
        this.didNothing = Boolean.parseBoolean(csvRow[23]);
        this.other = Boolean.parseBoolean(csvRow[24]);
        this.defense = csvRow[25];
        this.stopReason = csvRow[26];
        this.rank = csvRow[27];
        this.comments = csvRow[28];
    }
```

The first line is a **guard**. If the row has fewer than 29 values (an old 2025 file, or a half-written line), reading `csvRow[28]` would throw `ArrayIndexOutOfBoundsException`. So we `return` early and leave every field at its default. For a `String` the default is `null`. In step 4, the code that loads files will check `teamNum != null` to skip bad rows.

This is the one place in the whole app that knows column numbers. If the CSV layout ever changes, this is the code to update.

### 5. Add the scoring methods

Now the part that makes this class worth having. Add these between the constructor and `tryParseInt`.

First, turn an accuracy label into a multiplier. We use `contains` instead of `equals`, so it doesn't matter whether the label says `75%` or `About 75%`:

```java
    /**
     * Converts qualitative accuracy strings to numeric multipliers.
     * Note: "More than 95%" is treated as 0.97 to account for occasional misses.
     * Note: "Less than 10%" is treated as 0.05 to account for additional misses.
     */
    private double getAccuracyMultiplier(String accuracy) {
        if (accuracy == null) return 0;
        if (accuracy.contains("10%")) return 0.05;
        if (accuracy.contains("25%")) return 0.25;
        if (accuracy.contains("50%")) return 0.50;
        if (accuracy.contains("75%")) return 0.75;
        if (accuracy.contains("95%")) return 0.97;
        return 0;
    }
```

Next, the estimated fuel scored in each period. `Math.round` returns a `long`, so we cast it to `int`. You can't score 1.75 pieces of fuel:

```java
    /**
     * Estimates the number of fuel pieces scored in Auto.
     * Calculation: Total Shots * Accuracy Multiplier
     */
    public int getCalculatedAutoScoredWhole() {
        return (int) Math.round(autoScored * getAccuracyMultiplier(autoAccuracy));
    }

    /**
     * Estimates the number of fuel pieces scored in TeleOp.
     */
    public int getCalculatedTeleopScoredWhole() {
        return (int) Math.round(teleopScored * getAccuracyMultiplier(teleopAccuracy));
    }
```

Then climb points. A `switch` on a `String` compares the whole text. Anything that isn't one of the three levels (like `None`, or an empty string) falls through to `default`:

```java
    /**
     * Maps the hangStatus string to specific point values for the 2026 REBUILT game.
     */
    public int getClimbPoints() {
        if (hangStatus == null) return 0;
        switch (hangStatus) {
            case "Level 1": return 10;
            case "Level 2": return 20;
            case "Level 3": return 30;
            default: return 0;
        }
    }
```

Finally, combine them into period totals and a match total:

```java
    /**
     * Calculates total points earned in Autonomous.
     * Includes fuel points and the 15pt Auto Climb bonus.
     */
    public double getCalculatedAutoScore() {
        return (double) getCalculatedAutoScoredWhole() + (autoHang ? 15 : 0);
    }

    /**
     * Calculates total points earned in TeleOp/Endgame.
     * Includes fuel points and Tower climb points (10, 20, or 30).
     */
    public double getCalculatedTeleopScore() {
        return (double) getCalculatedTeleopScoredWhole() + getClimbPoints();
    }

    /**
     * Total match score contribution by this robot.
     */
    public double getTotalScore() {
        return getCalculatedAutoScore() + getCalculatedTeleopScore();
    }
```

`autoHang ? 15 : 0` is the **ternary operator**: "if `autoHang` is true, 15, otherwise 0." It's a one-line `if/else` that produces a value.

Notice each method does one small thing and calls the others. If the game manual changes the Level 2 climb to 25 points, you change one line in `getClimbPoints()` and every chart in the Data Hub picks it up.

### 6. Bump the data version

Open `U.java` and find:

```java
    public final int DATA_VERSION = 1;
```

Change it to `2`. This number is written into column 1 of every CSV. Bumping it marks files written in the 2026 29-column layout, so an analysis script can tell them apart from older files.

## Checkpoint: build

`.\gradlew assembleDebug` should succeed. The app runs exactly as before.

### 7. Write unit tests

How do you know the scoring math is right? You could scout a fake match on a tablet and look… but there's no screen that shows scores yet. **Unit tests** check one piece of code by itself. Because `MatchData` doesn't use any Android classes, JUnit can run it on your laptop in about a second.

Tests live in a different folder from the app code. In the Project panel, switch the view at the top from *Android* to *Project* and open `app/src/test/java/com/example/roboticsscoutingmatchapp/`. You'll see `ExampleUnitTest.java` already there. Create `MatchDataTest.java` next to it.

Start with the imports, a sample line, and a helper that parses it:

```java
package com.example.roboticsscoutingmatchapp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MatchDataTest {

    private static final String SAMPLE_LINE =
            "NERD,2,Leo,157,Blue,12,True,"
            + "Position 1,20,75%,3,True,"
            + "40,50%,5,Level 2,10,When moving,"
            + "True,False,False,True,False,False,False,Light Defense,Not Stopped,Rank 1,good driver,";

    private static MatchData parse(String line) {
        // Same split the Data Hub uses. The -1 keeps empty values at the end of the line.
        return new MatchData(line.split(",", -1));
    }
}
```

The sample line is split over four lines of code, one per save string, so you can find each column. Ignore the `-1` for now. Part 8 explains it.

Now write **one** test. A test is a method marked `@Test` that sets something up and then **asserts** what the answer should be. Work the answer out by hand *before* you write it. Auto: 20 shots × 0.75 = 15. TeleOp: 40 shots × 0.50 = 20.

```java
    @Test
    public void fuelScoredIsShotsTimesAccuracy() {
        MatchData m = parse(SAMPLE_LINE);
        assertEquals(15, m.getCalculatedAutoScoredWhole());   // 20 shots * 0.75
        assertEquals(20, m.getCalculatedTeleopScoredWhole()); // 40 shots * 0.50
    }
```

`assertEquals(expected, actual)` fails the test if the two differ. Put the expected value first, so the failure message reads correctly.

**Run it.** Click the green ▶ in the gutter next to `public class MatchDataTest` and choose *Run*. Or from a terminal:

```
.\gradlew test
```

You should see it pass. Now **break it on purpose**: change `0.75` to `0.7` in `MatchData`, run again, and read the failure message (`expected:<15> but was:<14>`). Change it back. A test you've never seen fail is a test you can't trust.

Add the rest one at a time, running after each:

```java
    @Test
    public void parsesEachColumnIntoTheRightField() {
        MatchData m = parse(SAMPLE_LINE);
        assertEquals("NERD", m.competition);
        assertEquals(2, m.dataVersion);
        assertEquals("157", m.teamNum);
        assertEquals("12", m.matchNum);
        assertTrue(m.preloadedFuel);           // "True" -> true (parseBoolean ignores case)
        assertEquals(20, m.autoScored);
        assertEquals("75%", m.autoAccuracy);
        assertTrue(m.autoHang);
        assertEquals("Level 2", m.hangStatus);
        assertTrue(m.overBump);
        assertFalse(m.underTrench);
        assertEquals("good driver", m.comments);
    }

    @Test
    public void scoreAddsClimbPoints() {
        MatchData m = parse(SAMPLE_LINE);
        assertEquals(15 + 15, m.getCalculatedAutoScore(), 0.001);   // fuel + auto climb bonus
        assertEquals(20 + 20, m.getCalculatedTeleopScore(), 0.001); // fuel + Level 2 climb
        assertEquals(70, m.getTotalScore(), 0.001);
    }
```

When comparing `double`s, `assertEquals` takes a third argument, the **tolerance**. Decimals can be off by a tiny amount (0.1 + 0.2 is 0.30000000000000004 in Java), so we say "within 0.001 is close enough."

Now test the edge cases, the inputs most likely to be wrong:

```java
    @Test
    public void didNotClimbIsWorthZero() {
        // The TeleOp "no climb" radio button's text is "None" (@string/nothing).
        // getClimbPoints() falls through to `default: return 0`.
        MatchData m = parse(SAMPLE_LINE.replace("Level 2", "None"));
        assertEquals(0, m.getClimbPoints());
    }

    @Test
    public void accuracyBucketsUseTheButtonLabels() {
        MatchData low = parse(SAMPLE_LINE.replace("75%", "Less Than 10%"));
        assertEquals(1, low.getCalculatedAutoScoredWhole());  // 20 * 0.05 = 1

        MatchData high = parse(SAMPLE_LINE.replace("75%", "More than 95%"));
        assertEquals(19, high.getCalculatedAutoScoredWhole()); // 20 * 0.97 = 19.4 -> 19
    }

    @Test
    public void roundsToTheNearestWholePiece() {
        // 7 shots * 0.25 = 1.75 -> 2
        MatchData m = parse(SAMPLE_LINE.replace("Position 1,20,75%", "Position 1,7,25%"));
        assertEquals(2, m.getCalculatedAutoScoredWhole());
    }

    @Test
    public void rowsThatAreTooShortAreIgnored() {
        // e.g. a 2025 file or a half-written line: fields are left null, and the loader skips it
        assertNull(parse("WPI,1,Akash,157,Red").teamNum);
    }
```

The trick `SAMPLE_LINE.replace("Level 2", "None")` makes a slightly different match without writing out all 29 columns again.

### 8. Why `split(",", -1)`? Prove it with a test

The last column is the comments box, and scouts often leave it empty. Then the line ends `…,Rank 1,,`.

Java's normal `split(",")` has a surprising rule: it **throws away empty strings at the end** of the result. So a line with an empty comment splits into 28 pieces, not 29, and the guard in the constructor rejects the whole match. Passing `-1` as the second argument tells `split` to keep them.

Write a test that shows both behaviors side by side:

```java
    @Test
    public void emptyCommentsNeedSplitWithMinusOne() {
        String noComment = SAMPLE_LINE.replace("good driver", "");

        // A plain split(",") silently DROPS empty strings at the end of the line,
        // so the row looks too short and MatchData rejects it.
        assertNull(new MatchData(noComment.split(",")).teamNum);

        // split(",", -1) keeps them, so the row is accepted.
        assertEquals("157", parse(noComment).teamNum);
    }
```

This test also works as documentation. Anyone who wonders why the Data Hub uses `-1` can read it and see exactly what goes wrong without it.

## Checkpoint: run all the tests

```
.\gradlew test
```

All 8 tests in `MatchDataTest` should pass. For a nicer report, open `app/build/reports/tests/testDebugUnitTest/index.html` in a browser.

## Compare with the reference

```
git diff origin/datahub/02-matchdata-model my-step-2 -- app
```

## Common mistakes

- **Off-by-one column numbers.** If `parsesEachColumnIntoTheRightField` fails with something like `expected:<157> but was:<Blue>`, one of your indexes is shifted. Check the constructor against the table.
- **Using `==` to compare strings** (`hangStatus == "Level 1"`). In Java, `==` asks whether two strings are the *same object*, not whether they have the same text. Use `.equals(...)` or a `switch`, as above.
- **Integer division.** If you ever write something like `autoScored * 3 / 4`, Java does whole-number math and drops the fraction. Multiplying by a `double` (0.75) avoids that.
- **`assertEquals(70, m.getTotalScore())` without a tolerance.** That calls the deprecated `(double, double)` version, which always fails. Add `, 0.001`.

## Exercises

1. Write a test for a robot that climbs to Level 3 but doesn't climb in auto. Work out the expected total by hand first.
2. The button label is `More than 95%` (lowercase "than", see `strings.xml`), but the restore code in `activityAutonomous` and `activityTeleOp` compares against `"More Than 95%"`. What happens to that radio button when a scout presses Back? How could you compare against `getString(R.string.over_ninetyfive)` so a label change can't break it again?
3. `getAccuracyMultiplier` checks `"10%"` before `"95%"`. Would anything change if the order were reversed? Write a test that proves your answer.
