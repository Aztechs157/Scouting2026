# Step 9: Save each match to the app's own folder too

| | |
|---|---|
| **Branch** | `datahub/09-save-to-app-folder` |
| **Start from** | `origin/datahub/08-leaderboard-filters` |
| **Files** | `activityAfterMatch.java`, `activityDataShowing.java` |
| **You'll learn** | Where an Android app is allowed to keep files, `getExternalFilesDir`, writing a helper that reports success instead of throwing, removing duplicates with a `Set` |

## What you're building

Nothing new on screen. This step makes saving and loading **more reliable**, and it sets up step 10.

- When a match is saved, it's written to **two** places: the public `Documents` folder like before, and the app's **own** folder.
- The Data Hub reads **both** folders, and reads each match only once.
- The "Saved" toast now tells the truth: it says if one copy failed, or both.

## Before you start: where can an app put files?

This is the most important background in the whole guide. It also explains why the original PR's "shared storage" fix never worked.

A tablet's storage is split into areas with different rules:

| Area | Path on the tablet | Who can read it | Survives uninstalling the app? |
|---|---|---|---|
| **Public Documents** | `/sdcard/Documents` | You over USB, file manager apps. **Our app: only the files *this install* created** (Android 11+) | Yes |
| **App's own folder** | `/sdcard/Android/data/com.example.roboticsscoutingmatchapp/files/Documents` | **Our app, always**, with no permission. You over USB, sometimes. | **No**, it's deleted with the app |

The rule in bold in the first row is called **scoped storage**. It arrived with Android 10 and 11. Before it, any app with the storage permission could read every file in `Documents`. Now an app sees only the files **it** created there. A file copied over USB, or made by another tablet, or even made by *an earlier install of our own app* (before an uninstall), is invisible to it.

That's why the Data Hub on the "hub" tablet couldn't see the other tablets' files when someone dragged them into `Documents`. Asking for more storage permissions doesn't help on modern Android: the old `READ_EXTERNAL_STORAGE` permission no longer grants this. Step 10 solves it the supported way, by letting the user pick files with the system's file picker.

**So why save two copies?**

- The **public** copy is the one people know about. It's easy to find over USB and it survives an uninstall, so a reinstall can't wipe a competition's data.
- The **app folder** copy is the one the app can always read, on every Android version, with no permission at all. It's also where step 10 will put imported files, so the Data Hub has one folder it can trust.

On Android 10 and older, writing to public `Documents` needs a permission this app doesn't ask for, so that copy fails there. With this step, the app copy still works, and the toast says so instead of claiming success.

Make your branch:

```
git fetch
git switch -c my-step-9 origin/datahub/08-leaderboard-filters
```

## Step by step

### 1. Look at the current save code

Open `activityAfterMatch.java` and find the `try { File file = new File(Environment.getExternalStoragePublicDirectory(...` block near the end. Today it:

1. makes a `File` in public Documents,
2. writes the four save strings to it,
3. shows "File … Saved".

To save to two places we'd copy this block. Copying code is a sign it should become a **method**, so we'll write one method that saves to *any* folder and call it twice.

### 2. Write the helper

Add this method at the **bottom** of the class, after the end of `onCreate` and before the last `}`:

```java
    /**
     * Writes one match as a single line to folder/fileName, replacing any old copy.
     * Returns whether it worked. It never throws, so one failed copy can't stop the other.
     */
    private boolean saveCsv(File folder, String fileName, String matchLine) {
        if (folder == null) return false; // getExternalFilesDir returns null if storage isn't available
        folder.mkdirs(); // create the folder if it isn't there yet
        // try-with-resources closes (and so flushes) the writer, even if write() throws
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(new File(folder, fileName)))) {
            bw.write(matchLine);
            return true;
        } catch (IOException e) {
            // Log.e(tag, message, throwable) writes the error and its stack trace to Logcat
            Log.e("activityAfterMatch", "Save to " + folder + " failed", e);
            return false;
        }
    }
```

Line by line:

- **`File folder`** is the folder to save in, so the same method works for both places.
- **`if (folder == null) return false;`** — `getExternalFilesDir` (part 3) returns `null` when storage isn't available, for example while the tablet is mounted as a USB drive on some devices. Without this check, `folder.mkdirs()` would crash with a `NullPointerException`.
- **`folder.mkdirs()`** creates the folder, and any missing parent folders, if needed. It does nothing if they already exist. The app folder doesn't exist until something is saved in it, so this matters the first time.
- **`try ( … )`** is a *try-with-resources*. Whatever you open inside the parentheses is **closed automatically** when the block ends, whether it ended normally, returned early or threw. The old code called `bw.close()` itself at the end, and if `write` threw first, that line never ran and the file could stay locked or half-written. Closing a `BufferedWriter` also *flushes* it (writes out whatever it's still holding), so we don't need `flush()`.
- **`new FileWriter(file)`** creates the file if it doesn't exist, and **replaces** it if it does. So the old `if (!file.exists()) file.createNewFile();` wasn't needed. Re-scouting the same team and match overwrites the old file, which is what we want.
- **`return true` / `return false`** instead of throwing. The caller gets a simple yes/no for each copy and can decide what to tell the user.

### 3. Replace the old save block

Back in the Save button's code, **delete** the whole `try { … } catch (IOException e) { … }` block (from `try {` down to the `}` after `Log.e(...)`). Put this in its place, right after the `Log.d("File Name: ", fileName);` line:

```java
                // Pre + Auto + Tele + Post = 29 columns on one line
                String matchLine = preMatchSaveString + autoSaveString + teleOpSaveString + postMatchInfo;

                // Save two copies:
                // 1. The app's own folder (Android/data/<our package>/files/Documents). The app can always
                //    read and write it, with no permission, on every Android version. The Data Hub reads it.
                // 2. The public Documents folder, where people find the files over USB.
                boolean savedToApp = saveCsv(getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), fileName, matchLine);
                boolean savedToPublic = saveCsv(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), fileName, matchLine);

                if (savedToApp && savedToPublic) {
                    Toast.makeText(this, "File " + fileName + " Saved", Toast.LENGTH_SHORT).show();
                } else if (savedToApp || savedToPublic) {
                    String where = savedToApp ? "the app folder" : "Documents";
                    Toast.makeText(this, "File " + fileName + " saved, but only to " + where, Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(this, "SAVE FAILED for " + fileName + ". Tell a lead!", Toast.LENGTH_LONG).show();
                }
```

- **`matchLine`** joins the four strings once. Each string already ends with a comma, so joining them gives the full 29-column line. (This is the CSV contract from the README. Nothing about the columns changes in this step.)
- **`getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)`** is the app's own `Documents` folder. Compare it with `Environment.getExternalStoragePublicDirectory(...)` on the next line: same folder *name*, very different place and rules (see the table above).
- Each copy is saved separately, so a failure in one can't stop the other. In the old code there was one `try`, and an exception skipped everything after it, including the toast.
- **Three toasts for three outcomes.** `condition ? a : b` (the *ternary operator*) is a one-line if/else that produces a value: if `savedToApp` is true, `where` is `"the app folder"`, otherwise `"Documents"`. The failure toasts use `LENGTH_LONG` so a scout has time to read them.

Note that after saving, the code still goes back to the competition screen even if both copies failed. The old code did the same. Changing that is one of the exercises.

`FileWriter` and `BufferedWriter` are still used (now inside `saveCsv`), so the imports stay as they are.

## Checkpoint: is the match saved twice?

1. Run the app and scout a quick match. You should see **"File match_scouting_… Saved"**.
2. In Android Studio, open **View → Tool Windows → Device Explorer**. Browse to `sdcard/Documents`: your file is there, as before.
3. Now browse to `sdcard/Android/data/com.example.roboticsscoutingmatchapp/files/Documents`. The **same file** is there too. Double-click it to open it. It should be one line with your data.

The Data Hub doesn't read the app folder yet, so it should look the same as before. That's next.

### 4. Make the Data Hub read both folders

Open `activityDataShowing.java`. `loadLocalData` reads one folder, and it does two jobs at once: finding files and reading one file. With two folders, it's cleaner to split those jobs. First, move the reading part into its own method. Add this **below** `loadLocalData`:

```java
    /**
     * Reads one match file and adds it to allMatches. Returns false if the file couldn't be used.
     */
    private boolean readMatchFile(File file) {
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line = reader.readLine(); // each file holds one match on one line
            if (line == null) return false;  // empty file

            // -1 keeps empty values at the end of the line (see MatchDataTest)
            MatchData match = new MatchData(line.split(",", -1));
            if (match.teamNum == null || match.teamNum.isEmpty()) return false; // too few columns

            allMatches.add(match);
            teamNumbers.add(match.teamNum);
            competitions.add(match.competition);
            return true;
        } catch (Exception e) {
            // One bad file shouldn't stop the rest from loading
            Log.e("DataShowing", "Error loading file: " + file.getName(), e);
            return false;
        }
    }
```

This is the body of the old `for` loop, nearly unchanged. Two things differ: `continue` became `return false` (we're in a method now, not a loop), and it returns `true` when the match was added. Part 5 shows why we need that answer.

### 5. Rewrite `loadLocalData`

Replace the whole old `loadLocalData` method (and its comment) with:

```java
    /**
     * Reads every match_scouting_*.csv into allMatches, from the app's own folder and from the
     * public Documents folder. A match saved in both is read once.
     */
    private void loadLocalData() {
        File[] folders = {
                getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS),                         // always readable
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS) // older saves
        };
        Set<String> fileNamesRead = new HashSet<>();

        for (File folder : folders) {
            if (folder == null) continue; // storage isn't available
            File[] files = folder.listFiles((dir, name) -> name.startsWith("match_scouting_") && name.endsWith(".csv"));
            if (files == null) continue;  // the folder doesn't exist or can't be read

            for (File file : files) {
                if (fileNamesRead.contains(file.getName())) continue; // same match, already read from the other folder
                if (readMatchFile(file)) {
                    fileNamesRead.add(file.getName()); // only once it worked, so a bad copy doesn't hide a good one
                }
            }
        }
    }
```

And add the import:

```java
import java.util.HashSet;
```

How it works:

- **`File[] folders = { … };`** is a two-item array, so one loop handles both folders. To scan a third folder some day, you'd add one line. The app folder comes **first** because the app can always read it.
- **`return` became `continue`.** The old method gave up (`return`) if the folder was missing. Now a missing app folder (nothing saved yet) must not stop us from checking public Documents, so we skip to the next folder instead.
- **Why the `Set`?** Every match saved after this step exists in **both** folders. Without a check it would be counted twice, which doubles its weight in every average. The file name identifies the match (`match_scouting_<competition>_<team>_<match>.csv`), so we remember the names we've read. A `HashSet` answers "have I seen this?" (`contains`) instantly, however many names are in it.
- **Why add the name only after a successful read?** Picture an app-folder copy that's damaged and can't be read. If we marked its name as read anyway, we'd skip the good public copy too, and the match would silently disappear. Marking it only when `readMatchFile` returns `true` means a bad copy can't hide a good one.

Files saved *before* this step exist only in public Documents. They're still read, as long as this install of the app created them.

## Checkpoint: build and test

1. Open the Data Hub. The match count should be **the same as before this step**, not higher. If it went up by the number of matches you scouted in part 3's checkpoint, the duplicate check isn't working.
2. Scout one more match and open the Data Hub. The count goes up by **exactly one**.
3. Optional, to see the reason for this step: in Device Explorer, delete your new file from `sdcard/Documents` only. The Data Hub still shows the match, because it's read from the app folder.

## Compare with the reference

```
git diff origin/datahub/09-save-to-app-folder my-step-9 -- app
```

## Common mistakes

- **Every match counts twice.** The `fileNamesRead` check is missing, or you made a new `HashSet` inside the folder loop, so it's empty again for the second folder. Create it once, before the loop.
- **`NullPointerException` at `folder.mkdirs()` or `folder.listFiles`.** You left out the `folder == null` check.
- **The app folder file is empty.** You wrote with a `BufferedWriter` and never closed it, so the text was still in its buffer. Use try-with-resources.
- **The toast always says Saved, even when saving fails.** You show the toast before checking `savedToApp` / `savedToPublic`, or you ignore their values.
- **"Missing return statement" in `readMatchFile`.** Every path through the method has to return something: the `try` ends with `return true` and the `catch` with `return false`.

## Exercises

1. If **both** copies fail, stay on this screen instead of going back to the competition picker, so the data isn't lost. Which lines have to move inside an `if`?
2. Show where each match came from: count how many were read from each folder and show it under the match count, for example `14 matches loaded (12 app folder, 2 Documents)`.
3. Uninstall the app and install it again. How many matches does the Data Hub show? Explain why, using the table at the top of this guide. (Your files are still in `sdcard/Documents`; you'll bring them back in step 10.)
