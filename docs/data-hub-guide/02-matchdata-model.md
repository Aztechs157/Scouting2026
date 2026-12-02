# Step 2: `MatchData`, one CSV line as a Java object

**Branch:** `hub/02-matchdata-model` (starts from `hub/01-scouting-flow-fixes`)
**Files:** new `MatchData.java`, new `app/src/test/.../MatchDataTest.java`, `U.java`

## Why

The Data Hub needs to ask questions like *"what's team 157's average auto score?"* Answering that from raw text means counting commas, `split(",")[8]`, everywhere. That's hard to read and easy to get wrong. A **data model** class does the counting once:

```java
MatchData m = new MatchData(line.split(",", -1));
m.teamNum            // "157"
m.getTotalScore()    // 70.0
```

Everything after this step works with `MatchData` objects, never with column numbers.

## What's in `MatchData.java`

1. **One public field per CSV column** (29 of them), named for what they mean: `autoScored`, `hangStatus`, `overBump`…
2. **A constructor that maps column index → field.** Text becomes `int` with `tryParseInt` (bad numbers become 0 instead of crashing) and `boolean` with `Boolean.parseBoolean`. If the row has fewer than 29 values, the constructor returns early and leaves the fields `null`. The loader in step 4 uses that to skip bad files.
3. **Scoring rules for REBUILT**, in one place:

   | Thing | Points |
   |---|---|
   | Fuel scored | shots × accuracy multiplier, rounded to a whole number |
   | Auto climb | +15 |
   | Endgame climb | Level 1 = 10, Level 2 = 20, Level 3 = 30, anything else = 0 |

   Scouts don't count *made* shots, only shots and an accuracy bucket. The accuracy multiplier turns the bucket into an estimate:

   | Button text contains | Multiplier | Why |
   |---|---|---|
   | `10%` (Less Than 10%) | 0.05 | "less than 10" → assume about half of 10 |
   | `25%` / `50%` / `75%` | 0.25 / 0.50 / 0.75 | as labeled |
   | `95%` (More than 95%) | 0.97 | "more than 95" → assume a few misses |

   If the game's point values change, this is the **only** file to edit.

`U.DATA_VERSION` also goes from `1` to `2`. Column 1 of every CSV stores this number. Bumping it marks files written in the 2026 29-column layout, so a script can tell them apart from 2025 files.

## Why `split(",", -1)`?

The last column is free-text comments, and it's often empty. A line that ends in `…,Rank 1,,` has empty values at the end, and Java's plain `split(",")` **throws trailing empty strings away**. The row then looks 28 columns long and gets rejected. `split(",", -1)` keeps them. The test `emptyCommentsNeedSplitWithMinusOne` shows both behaviors.

## Unit tests

`MatchData` uses no Android classes. That means JUnit can test it on your laptop, with no tablet or emulator:

```
.\gradlew test
```

Each test in `MatchDataTest` feeds in a CSV line and checks the result. Read them as examples of how the model behaves. One of them answers a question from the original PR review: *"if Did Not Climb is selected, what does it return?"* The button's text is `None`, which hits `default: return 0`.

In Android Studio, you can also click the green ▶ next to the class name.

## Reproduce it yourself

1. `git switch -c my-step-2 hub/01-scouting-flow-fixes`
2. Create `MatchData.java` next to the activities. Write the fields first, copying the column list from the README. Then write the constructor, then the score methods.
3. Change `DATA_VERSION` in `U.java` to 2.
4. Create `app/src/test/java/com/example/roboticsscoutingmatchapp/MatchDataTest.java`. Write **one** test first (`fuelScoredIsShotsTimesAccuracy`), run it, then add more.
5. `git diff hub/02-matchdata-model my-step-2`

## Check your work

- `.\gradlew test` → all tests pass. The report is in `app/build/reports/tests/testDebugUnitTest/index.html`.
- The app looks exactly the same as in step 1. Nothing uses `MatchData` yet. That's fine: you built and tested the engine before the dashboard.

## Exercises

1. Write a test for a Level 3 climb with no auto climb, and work out the expected total by hand first.
2. The TeleOp/Auto button text is `More than 95%` (lowercase *than*, see `strings.xml`). The restore code in `activityAutonomous`/`activityTeleOp` compares against `"More Than 95%"`. What happens to that radio button when a scout presses Back? How would you fix it so this can't happen again? (Hint: compare against `getString(R.string.over_ninetyfive)`.)
3. `getAccuracyMultiplier` checks `contains("10%")` first. Would anything break if it checked `contains("95%")` first? Write a test to prove your answer.
