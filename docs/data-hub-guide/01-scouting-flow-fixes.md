# Step 1: Fix the scouting screens before building on them

| | |
|---|---|
| **Branch** | `datahub/01-scouting-flow-fixes` |
| **Start from** | `origin/rebuilt2026` |
| **Files** | `activityTeleOp.java`, `activityAfterMatch.java` |
| **You'll learn** | How save strings are written and read back, `if` vs `else if`, logging an exception properly |

## What you're building

Nothing new yet. The Data Hub can only be as good as the CSV files it reads, so first we fix three bugs in the screens that write those files:

1. TeleOp lets the scout continue with the accuracy field blank.
2. Pressing **Back** on the After-Match screen swaps two checkboxes.
3. If saving the file fails, the app never logs why.

None of them crash the app. They quietly produce wrong or missing data, which is worse, because nobody notices until the data is needed.

## Before you start

Read the section *How match data moves through the app* in the [README](README.md). The short version:

- Each screen builds a **save string**: its fields joined with commas, like `True,False,False,`.
- When you come back to a screen, the **restore code** at the top of `onCreate` reads that string back, one comma at a time, in a fixed order.

So for every screen there are **three places that must list the fields in the same order**:

1. the **Save/Next** button handler (writes the string going forward),
2. the **Back** button handler (writes the string going backward),
3. the **restore** code in `onCreate` (reads it).

Keep that list in mind. Bug 2 is a case where one of the three disagreed.

Make your branch:

```
git fetch
git switch -c my-step-1 origin/rebuilt2026
```

## Step by step

### 1. Fix the TeleOp validation

Open `app/src/main/java/com/example/roboticsscoutingmatchapp/activityTeleOp.java` and find `saveButton.setOnClickListener` (Ctrl+F, or Ctrl+F12 to see the file structure). The start of the handler looks like this:

```java
saveButton.setOnClickListener((l) -> {
    String response = "";
    if (u.getData(FSField).isEmpty())
        FSField.setText("0");
    if(u.getData(FPField).isEmpty())
        FPField.setText("0");
    if ((u.getData(accuracyGroup).isEmpty()))
        response = "Please give accuracy";
    if ((u.getData(accuracyRadioGroup).isEmpty()))
        response = "Please give accuracy position";
    if(u.getData(parkRadioGroup).isEmpty())
        response = "Please select an endgame position";
    else if(u.getData(endgameTimeGroup).isEmpty())
        response = "Please select park time";
    else{
        String teleOpInfo = "";
        // ...builds the save string and moves on to the next screen...
    }

    if(!response.isEmpty()){
        unfilledMessage.setText(response);
        unfilledMessage.show();
    }
});
```

**Find the bug before we show you how to fix it.** Pretend the scout filled in everything except accuracy, then trace which lines run.

Here is what happens:

- `accuracyGroup` is empty, so `response = "Please give accuracy"`.
- `accuracyRadioGroup` is filled in, so nothing happens.
- `parkRadioGroup` is filled in, so Java moves to the `else if`.
- `endgameTimeGroup` is filled in, so Java runs the final `else`, **which moves to the next screen**.
- Then the toast "Please give accuracy" pops up, but the scout has already left the page, with a blank accuracy.

The problem is that these are **three separate `if` statements**. An `else` only belongs to the `if` directly before it, so the final `else` only cares about the park and endgame checks. The first two checks set a message but can't stop the screen from moving on.

The fix is to make all the checks **one chain**, so the `else` runs only when *none* of the checks matched. Change the second and third `if` to `else if`:

```java
    // One if/else-if chain: the first missing field wins, and the else{} below
    // (which moves on to the next screen) only runs when *every* check passed.
    if ((u.getData(accuracyGroup).isEmpty()))
        response = "Please give accuracy";
    else if ((u.getData(accuracyRadioGroup).isEmpty()))
        response = "Please give accuracy position";
    else if(u.getData(parkRadioGroup).isEmpty())
        response = "Please select an endgame position";
    else if(u.getData(endgameTimeGroup).isEmpty())
        response = "Please select park time";
    else{
```

Leave the first two `if` statements (the ones that put `"0"` into empty fuel fields) alone. Those *should* always run, so they are correctly separate.

> **Rule of thumb:** a list of "check this, else check that, else go ahead" must be one `if / else if / else` chain. If you see `if … if … if … else`, ask whether the `else` is meant to depend on *all* the checks or only the last one.

### 2. Fix the order in the After-Match Back button

Open `activityAfterMatch.java`. First look at the **restore** code near the top of `onCreate`, inside `if(!postMatchSaveString.isEmpty())`:

```java
overBump.setChecked(Boolean.parseBoolean(u.untilNextComma(postMatchSaveString)));
postMatchSaveString = u.nextCommaOn(postMatchSaveString);
underTrench.setChecked(Boolean.parseBoolean(u.untilNextComma(postMatchSaveString)));
postMatchSaveString = u.nextCommaOn(postMatchSaveString);
playedDefense.setChecked(...);
```

The order it reads is: **overBump, underTrench, playedDefense, …**

Now look at the **Save** handler (`saveButton.setOnClickListener`). It writes:

```java
postMatchInfo += u.getData(overBump) + ",";
postMatchInfo += u.getData(underTrench) + ",";
postMatchInfo += u.getData(playedDefense) + ",";
```

Same order, good. Now find `backButton.setOnClickListener`:

```java
String afterMatchInfo = "";

afterMatchInfo += u.getData(underTrench) + ",";
afterMatchInfo += u.getData(overBump) + ",";
afterMatchInfo += u.getData(playedDefense) + ",";
```

The first two lines are swapped. If a scout ticks **Over Bump**, presses Back to TeleOp, then Next again, the restore code reads the first value (which is really `underTrench`) into the Over Bump checkbox. The two boxes trade places.

Swap the two lines so all three places agree:

```java
// Must be the same order the restore code at the top of onCreate reads
// (and the same order the Save button writes): overBump first, then underTrench.
afterMatchInfo += u.getData(overBump) + ",";
afterMatchInfo += u.getData(underTrench) + ",";
afterMatchInfo += u.getData(playedDefense) + ",";
```

### 3. Log save errors properly

Still in `activityAfterMatch.java`, scroll down in the Save handler to the `try` block that writes the file. The end of it looks like this:

```java
} catch (IOException e) {
    Log.d("Error thrown:", "+==========+Error Thrown+==========+");
    Log.getStackTraceString(e);
}
```

`Log.getStackTraceString(e)` doesn't print anything. It **returns** the stack trace as a `String`, and here that string is thrown away. So if a save failed, Logcat showed a row of `=` signs and never said what went wrong.

Replace both lines with one `Log.e` call:

```java
} catch (IOException e) {
    // Log.getStackTraceString(e) only *returns* a String; it never printed anything.
    // Log.e(tag, message, throwable) actually writes the error + stack trace to Logcat.
    Log.e("activityAfterMatch", "File save failed", e);
}
```

The three arguments are:

| Argument | Meaning |
|---|---|
| `"activityAfterMatch"` | The **tag**. In Logcat you can filter by it to see only this screen's messages. |
| `"File save failed"` | A short message saying what happened. |
| `e` | The exception itself. Passing it as the third argument makes Android print its type, message and full stack trace. |

`Log.e` is "error" level, so it shows up red in Logcat. Use `Log.d` (debug) for "this is what's happening" messages and `Log.e` for "something went wrong."

### 4. Simplify the "file created" messages

At the top of the same `try` block there's a lot of code just to report whether the file was newly created:

```java
File file = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), fileName);
if (!file.exists()) {
    boolean fileCreated = file.createNewFile();
    if(!fileCreated) {
        Toast.makeText(this, "File " + fileName + " has not been created", Toast.LENGTH_SHORT).show();
        Log.d("File written: ", "File not created");
    }else {
        Toast.makeText(this, "File " + fileName + " has been created", Toast.LENGTH_SHORT).show();
        Log.d("File written: ", "File created");
    }
}else{
    Log.d("File already existed", "File already existed");
}
```

The scout doesn't care whether the file is new. They care whether **the save worked**. And this toast appears *before* anything is written, so "has been created" shows even if the write then fails.

Shorten it to:

```java
File file = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), fileName);
if (!file.exists()) {
    file.createNewFile();
}
```

Then add one toast **after** `bw.close()`, the last line that can fail:

```java
    // Final write: Pre + Auto + Tele + Post = 29 columns on one line
    bw.write(preMatchSaveString);
    bw.write(autoSaveString);
    bw.write(teleOpSaveString);
    bw.write(postMatchInfo);
    bw.flush();
    bw.close();
    Toast.makeText(this, "File " + fileName + " Saved", Toast.LENGTH_SHORT).show();
} catch (IOException e) {
```

Because it's the last line inside `try`, the toast only appears if every write before it succeeded. If anything throws, Java jumps to `catch` and the toast never shows.

## Checkpoint: build and test

1. Build: `.\gradlew assembleDebug` (or ▶ Run in Android Studio). It should compile with no errors.
2. **Test the TeleOp fix.** Scout a practice match. On TeleOp, fill in everything **except** accuracy and press Next. You should see *Please give accuracy* and stay on TeleOp. Fill it in and Next should work.
3. **Test the Back fix.** On After-Match, tick **Over Bump** only. Press Back, then Next. **Over Bump** should still be the ticked box, not Under Trench.
4. **Test the save message.** Finish the match. You should see `File match_scouting_… Saved`.
5. Optional: open **Logcat** in Android Studio and type `tag:activityAfterMatch` in the filter box. You won't see anything unless a save fails, but now you know where to look if one does.

## Compare with the reference

```
git diff origin/datahub/01-scouting-flow-fixes my-step-1 -- app
```

Comments can differ. The logic should be the same.

## Common mistakes

- **Changing the first two `if`s to `else if` too.** Then if the scored-fuel field is empty, Java sets it to `"0"` and skips *every* check below it. Those two "fill in a default" lines must stay separate `if` statements.
- **Putting the toast outside the `try`.** Then it shows even when saving failed.
- **Swapping the order in the Save handler instead of the Back handler.** Then Save and restore disagree, and every saved file has the two columns swapped. Always check which side matches the restore code.

## Exercises

`activityAutonomous.java` has the same kinds of bugs, and they aren't fixed in any step. Try them yourself:

1. **Restore order.** The Save handler writes `position, fuelScored, accuracy, fuelPassed, autoHang`. Compare that with the restore code at the top of `onCreate`. Which fields are read in the wrong order, and which are never restored at all?
2. **Missing commas.** Look at how the **Back** handler builds its string. What's missing compared to the Save handler, and what does the string look like when it reaches TeleOp?
3. **The skipped check.** The starting-position check uses `if` followed by `if … else`. Using what you learned in part 1, what can a scout get away with?
