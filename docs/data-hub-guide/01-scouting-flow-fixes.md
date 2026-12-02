# Step 1: Fix the scouting flow before building on it

**Branch:** `hub/01-scouting-flow-fixes` (starts from `rebuilt2026`)
**Files:** `activityTeleOp.java`, `activityAfterMatch.java`

The Data Hub will only be as good as the CSV files it reads. Before building anything new, fix three bugs in the screens that *write* those files.

## Bug 1: TeleOp lets you continue with fields missing

In `activityTeleOp.java` the Save button checks the required fields like this:

```java
if (accuracyGroup is empty)        response = "Please give accuracy";
if (accuracyRadioGroup is empty)   response = "Please give accuracy position";
if (parkRadioGroup is empty)       response = "Please select an endgame position";
else if (endgameTimeGroup is empty) response = "Please select park time";
else { ...go to the next screen... }
```

**Why it's wrong:** these are three *separate* `if` statements. Only the last one is attached to the `else` that moves to the next screen. Leave **accuracy** blank but fill in the climb fields, and `response` gets set, but the final `else` still runs and the scout moves on with a blank accuracy.

**Fix:** make it one chain, `if … else if … else if … else`. The first missing field produces the message, and `else` runs only when every check passed.

## Bug 2: Back on Post-Match swaps two checkboxes

The post-match save string is read back (restored) in this order:

```
overBump, underTrench, playedDefense, ...
```

The **Save** button writes in that order. The **Back** button wrote `underTrench` first, then `overBump`. So if a scout went back to TeleOp and then forward again, the *Over Bump* and *Under Trench* checkboxes swapped.

**Fix:** write `overBump` first in the Back handler, too.

> **Rule of thumb:** for every save string there are *three* places that must agree on field order: the Save handler, the Back handler, and the restore code at the top of `onCreate`. Whenever you touch one, check the other two.

## Bug 3: Save errors were never logged

```java
} catch (IOException e) {
    Log.d("Error thrown:", "+==========+Error Thrown+==========+");
    Log.getStackTraceString(e);
}
```

`Log.getStackTraceString(e)` **returns** a `String`. It doesn't print anything, and the result was thrown away. If the file failed to save, Logcat showed a banner but never said why.

**Fix:** use `Log.e("activityAfterMatch", "File save failed", e);`. Passing the exception as the third argument prints the message *and* the full stack trace.

This step also simplifies what the scout sees: instead of "has been created" / "has not been created" toasts, they get one `File … Saved` toast after the write succeeds.

## Reproduce it yourself

1. `git switch -c my-step-1 rebuilt2026`
2. In `activityTeleOp.java`, find `saveButton.setOnClickListener`. Turn the validation into one `if / else if` chain.
3. In `activityAfterMatch.java`, find `backButton.setOnClickListener` and fix the order of the first two lines.
4. In the `catch (IOException e)` block of the Save handler, replace the two log lines with `Log.e(...)`.
5. `git diff hub/01-scouting-flow-fixes my-step-1`

## Check your work

- `.\gradlew assembleDebug` succeeds.
- On a tablet, in TeleOp, leave accuracy empty, fill in the rest and press Next. You should get *"Please give accuracy"* and stay on the page.
- On Post-Match, tick **Over Bump** only, press Back, then Next. Over Bump should still be the box that's ticked.

## Exercises: bugs this step did *not* fix

The original PR didn't touch these, so they're still in `activityAutonomous.java`. Each is a good first fix of your own:

1. **The restore order doesn't match the save order.** Save writes `position, fuelScored, accuracy, fuelPassed, autoHang`. The restore code reads `position, accuracy, fuelScored` and never restores passed fuel or the hang checkbox.
2. **The Back button has no commas.** It builds `autoInfo` with `+= u.getData(...)` but no `+ ","`, so every field runs together into one value.
3. **The starting-position check can be skipped.** The two checks use `if` / `if … else`. That's Bug 1 again.
