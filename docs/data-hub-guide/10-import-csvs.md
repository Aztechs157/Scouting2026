# Step 10: Import CSVs from other tablets

| | |
|---|---|
| **Branch** | `datahub/10-import-csvs` |
| **Start from** | `origin/datahub/09-save-to-app-folder` |
| **Files** | `activity_data_showing.xml`, `activityDataShowing.java` |
| **You'll learn** | The system file picker, `ActivityResultLauncher`, `Uri` and `ContentResolver`, copying a stream byte by byte, `recreate()` |

## What you're building

An **Import CSVs** button at the top of the Data Hub. It opens Android's own file picker. The scout picks match files (one, several, or a whole folder's worth with *Select all*), and the app copies them into its own folder and reloads. That's how one "hub" tablet ends up with every tablet's data.

```
 15 matches loaded                                         [ IMPORT CSVS ]
                                   │
                                   ▼  (system file picker: pick files, tap Select)
                  ┌──────────────────────────────────────┐
                  │ Imported 14 match file(s), skipped 1 │
                  └──────────────────────────────────────┘
```

## Before you start: why the old fix didn't work

Re-read the storage table at the top of step 9 if you need to. The short version: on Android 11 and later, our app can only see files in `Documents` that **this install of the app created**. Files copied there from a laptop or another tablet are invisible to `listFiles()`, even though you can see them in a file manager.

The original data-hub branch tried to fix this at NERD by adding storage permissions to the manifest. It never worked, for two reasons:

1. The commit called a method (`saveCsvToFile`) that was never written, so that version of the app **didn't compile**. The APK used at the event was built from older code without the fix.
2. Even if it had compiled, it wouldn't have helped. On modern Android, `READ_EXTERNAL_STORAGE` doesn't let an app read other apps' documents, and on Android 13+ it's ignored completely.

There **is** a way to read any file the user chooses, with no permissions at all: ask the **system file picker** to let the user pick it. Android trusts the user's choice and gives our app access to exactly those files. This is called the *Storage Access Framework*.

### Three new ideas

**1. Asking another screen for a result.** The file picker is a screen that belongs to Android, not to us. We start it, the user picks files, and the picker hands back a result. Modern Android code does this with an `ActivityResultLauncher`, which you create **once** with two things:

- a **contract**, meaning what kind of screen to open and what kind of result comes back. `ActivityResultContracts.OpenMultipleDocuments` opens the picker in multi-select mode and returns a `List<Uri>`;
- a **callback**, the method to call with the result.

Then `launcher.launch(...)` opens the screen whenever you want.

**2. `Uri` instead of `File`.** The picker doesn't give us file paths. A picked file might be on the tablet, on an SD card or in Google Drive. What we get is a **`Uri`**, an address like `content://com.android.externalstorage.documents/document/primary%3ADocuments%2Fmatch_scouting_NERD_157_3.csv`. You can't do `new File(uri)`. Instead, you ask the **`ContentResolver`** (Android's "go fetch this content" service) to open it, or to look things up about it, such as its name.

**3. Streams.** `getContentResolver().openInputStream(uri)` gives an `InputStream`: a source you read bytes from, a chunk at a time, until it says "no more" (`-1`). A `FileOutputStream` is the opposite, a destination you write bytes to. Copying a file means reading chunks from one and writing them to the other until the input runs out.

### The plan

```
Import button → filePicker.launch(...) → user picks files → importFiles(List<Uri>)
    for each Uri:
        name = getFileName(uri)                    // ask the ContentResolver
        not a match_scouting_*.csv? → skip it
        copyToFile(uri, appFolder/name)            // stream copy
    toast "Imported X, skipped Y"
    recreate()                                     // onCreate runs again and reloads everything
```

The files go into the app folder from step 9, which the Data Hub already reads. Once a file is in there, the app can always read it. That's why step 9 came first.

Make your branch:

```
git fetch
git switch -c my-step-10 origin/datahub/09-save-to-app-folder
```

## Step by step

### 1. Add the button to the layout

In `activity_data_showing.xml`, **replace** the `match_count_text` `TextView` (and its comment) with a row that holds the text and a button:

```xml
        <!-- How many match files were read, and a button to bring in other tablets' files -->
        <LinearLayout
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:layout_marginBottom="8dp"
            android:gravity="center_vertical"
            android:orientation="horizontal">

            <TextView
                android:id="@+id/match_count_text"
                android:layout_width="0dp"
                android:layout_height="wrap_content"
                android:layout_weight="1"
                android:text="0 matches loaded"
                android:textSize="16sp" />

            <Button
                android:id="@+id/import_button"
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:text="Import CSVs" />
        </LinearLayout>
```

The text gets `width="0dp"` + `weight="1"`, so it takes all the space the button doesn't need. That pushes the button to the right edge. `gravity="center_vertical"` lines the text up with the middle of the button. The `id` stays `match_count_text`, so the Java that sets the count doesn't change. The `marginBottom` moved from the text to the row.

### 2. Register the file picker

In `activityDataShowing.java`, add this **field** under `leaderboardPage`:

```java
    // Opens the system file picker. When the user is done, it calls importFiles with what they picked.
    private final ActivityResultLauncher<String[]> filePicker =
            registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments(), this::importFiles);
```

- **`ActivityResultLauncher<String[]>`**: the `<String[]>` is the type of what you pass to `launch`. For `OpenMultipleDocuments` that's a list of file types to show.
- **`this::importFiles`** is a *method reference*: "call `importFiles` on this activity with the result." It's shorthand for the lambda `uris -> importFiles(uris)`. You used the same thing with `this::showMatchDetails` in step 5.
- **Why a field, and not inside the button's click code?** Android requires you to register *before* the screen is fully started. Registering inside a click handler crashes with `IllegalStateException: … attempting to register while current state is RESUMED`. A field initializer runs when the activity object is created, which is early enough.

Imports:

```java
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
```

(It won't compile until part 4 adds `importFiles`. That's expected.)

### 3. Launch it from the button

In `onCreate`, right after the two lines that set `matchCountText`:

```java
        // "*/*" = any type of file. Tablets label .csv files inconsistently, so importFiles checks names instead.
        Button importButton = findViewById(R.id.import_button);
        importButton.setOnClickListener(v -> filePicker.launch(new String[]{"*/*"}));
```

The strings passed to `launch` are **MIME types**, the labels Android uses for kinds of files (`image/png`, `text/plain`, …). You'd expect `"text/csv"` to be right for us. But depending on how a file got onto the tablet, a CSV may be labeled `text/csv`, `text/comma-separated-values` or just `application/octet-stream` ("some bytes"). Filtering by type could hide perfectly good files, so we show everything (`"*/*"`) and check the **name** ourselves in the next part.

### 4. Copy the picked files: `importFiles`

Add this method above `setupTeamSearch`:

```java
    /**
     * Copies the match files the user picked into the app's own folder, then reloads the screen.
     */
    private void importFiles(List<Uri> pickedFiles) {
        if (pickedFiles.isEmpty()) return; // the user backed out of the picker

        File appFolder = getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS);
        if (appFolder == null) {
            Toast.makeText(this, "Storage isn't available right now", Toast.LENGTH_LONG).show();
            return;
        }
        appFolder.mkdirs();

        int imported = 0;
        int skipped = 0;
        for (Uri uri : pickedFiles) {
            String name = getFileName(uri);
            if (name == null || !name.startsWith("match_scouting_") || !name.endsWith(".csv")) {
                skipped++; // not one of our match files
                continue;
            }
            try {
                copyToFile(uri, new File(appFolder, name)); // same name = same match, so it replaces the old copy
                imported++;
            } catch (IOException e) {
                Log.e("DataShowing", "Import failed: " + name, e);
                skipped++;
            }
        }

        String message = "Imported " + imported + " match file(s)";
        if (skipped > 0) message += ", skipped " + skipped;
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();

        if (imported > 0) recreate(); // restart this screen so onCreate loads everything again
    }
```

- **An empty list means "cancelled".** If the user presses Back in the picker, the callback still runs, with no files. We just return.
- **The same folder as step 9's saves.** `getExternalFilesDir(...)` is where `saveCsv` writes and the first folder `loadLocalData` reads. Imported files are stored exactly like matches scouted on this tablet.
- **Checking the name** uses the same rule as `loadLocalData`'s filter. It stops a stray photo or PDF from being copied in. And because the file keeps its name, importing a match that's already here **replaces** it instead of adding a duplicate. Importing the same files twice is harmless.
- **One bad file doesn't stop the rest.** The `try` is *inside* the loop, so a failure is counted, logged and skipped, and the loop goes on to the next file. (Compare with `loadLocalData`, which does the same.)
- **`recreate()`** destroys this screen and builds it again, the same as rotating the tablet. `onCreate` runs from the top, so `loadLocalData` reads the new files and every list, chart and dropdown is rebuilt from them. That's one line instead of a hand-written "refresh" method that would need to update six different views. The cost is that the screen resets (the search box clears and the leaderboard goes back to page 1). For something you do a few times per event, that's fine. The toast was already shown, and toasts survive the restart.

Imports:

```java
import android.net.Uri;
import android.widget.Toast;
import java.io.IOException;
```

### 5. Get a picked file's name: `getFileName`

A `Uri` doesn't reliably contain the file's name, so we ask the `ContentResolver`:

```java
    /**
     * Asks Android for the name of a file the user picked, e.g. "match_scouting_NERD_157_3.csv".
     */
    private String getFileName(Uri uri) {
        try (Cursor cursor = getContentResolver().query(uri,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                return cursor.getString(0); // column 0 is the one we asked for: DISPLAY_NAME
            }
        }
        return null;
    }
```

`query` works like asking a small database a question, and the answer comes back as a **`Cursor`**, a table you step through one row at a time.

- We ask for one column, `OpenableColumns.DISPLAY_NAME`, the name a person would see. (The three `null`s mean "no filter, no filter arguments, no sort order", which we don't need for a single file.)
- For one file there's one row. `moveToFirst()` moves to it, and returns `false` if the table is empty.
- `getString(0)` reads column 0. We only asked for one column, so column 0 is the name.
- A `Cursor` must be closed when you're done, like a file. Try-with-resources does that for us, even when we `return` from inside it. It's fine if `cursor` is `null`: try-with-resources skips closing a `null`.

Imports:

```java
import android.database.Cursor;
import android.provider.OpenableColumns;
```

### 6. Copy the bytes: `copyToFile`

```java
    /**
     * Copies a picked file, byte for byte, into a file of our own.
     */
    private void copyToFile(Uri source, File target) throws IOException {
        InputStream opened = getContentResolver().openInputStream(source);
        if (opened == null) throw new IOException("Couldn't open " + source);

        try (InputStream in = opened; OutputStream out = new FileOutputStream(target)) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) != -1) { // read() returns -1 at the end of the file
                out.write(buffer, 0, count);
            }
        }
    }
```

**The copy loop** is a classic pattern. You'll see it in a lot of Java code:

1. `in.read(buffer)` fills `buffer` with up to 8192 bytes (8 KB) and returns **how many** it actually read. Near the end of the file that may be fewer than 8192. At the very end it returns `-1`.
2. `(count = in.read(buffer)) != -1` does two things in one line: it stores the count, then checks it.
3. `out.write(buffer, 0, count)` writes only the first `count` bytes. Writing the whole buffer would add leftover bytes from the previous chunk to the end of the file.

Our match files are about 170 bytes, so the loop runs once. But it's correct for any size, and you'll be able to reuse it.

**Why open the input first, outside the `try`?** `openInputStream` can return `null`. If we opened both streams in the `try (...)`, the `FileOutputStream` would already have **created (and emptied) the target file** before we found out the input was `null`. If a good copy of that match already existed, it would be wiped. Checking the input first means we never touch the target unless we have something to copy. Putting `opened` into the `try (...)` still makes sure it gets closed.

**`throws IOException`** passes errors up to the caller. That's `importFiles`, which catches them per file, counts the file as skipped and moves on.

Imports:

```java
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
```

## Checkpoint: build and test

You need match files the app **didn't create**, which is the whole point. The easiest way:

1. In Android Studio's **Device Explorer** (View → Tool Windows), find `sdcard/Android/data/com.example.roboticsscoutingmatchapp/files/Documents`. Right-click → **Save As** to copy a couple of your match files to your computer.
2. **Uninstall** the app from the tablet, then run it again from Android Studio. (Uninstalling deletes the app folder. And since this is a new install, the old files in `sdcard/Documents` no longer count as "ours".)
3. Open the Data Hub. It shows **0 matches loaded**, even though the files are still in `sdcard/Documents`. That's scoped storage.
4. Tap **Import CSVs**. In the picker, open the menu (☰) → your tablet → **Documents**. Long-press one file to start selecting, then tap the others (or ⋮ → **Select all**). Tap **Select**.
5. You should see **"Imported N match file(s)"**, and the screen reloads with all your matches.
6. Import the same files again. The count **doesn't** go up, because same name = same match.
7. Import a file that isn't a match file (any photo or text file). The toast says **skipped 1**.

At an event, the files usually come from other tablets. Copy their `Documents` folders to a laptop over USB, then copy them onto the hub tablet (or upload them to Google Drive, which the picker can also open).

## Compare with the reference

```
git diff origin/datahub/10-import-csvs my-step-10 -- app
```

## Common mistakes

- **`IllegalStateException: LifecycleOwner … is attempting to register while current state is RESUMED`.** You called `registerForActivityResult` inside the click listener. Make it a field.
- **The picker opens but your CSV files are grayed out or missing.** You passed `"text/csv"` instead of `"*/*"`.
- **Every file is "skipped".** Check `getFileName`: print the name with `Log.d`. A common mistake is reading the wrong column (`getString(1)` when you asked for only one column).
- **Imported files show up only after leaving and coming back.** You forgot `recreate()`.
- **Imported files are empty or cut off.** The copy loop writes `buffer` instead of `buffer, 0, count`, or the streams weren't closed (use try-with-resources).
- **"It worked in the emulator, but on the real tablet I can't find the files in the picker."** Some tablets hide internal storage in the picker by default. Open the picker's ⋮ menu → **Show internal storage**.

## Exercises

1. After importing, show **which** teams were added, for example `Imported 3 files: 157, 190, 1058`. (The team number is in the file name, or read it with `MatchData`.)
2. Add an **Export** button that does the reverse: let the user choose a folder (`ActivityResultContracts.OpenDocumentTree`) and copy every match file from the app folder into it. With import and export, two tablets could swap data through a USB stick.
3. Replace `recreate()` with a `reloadData()` method that clears `allMatches`, `teamNumbers` and `competitions`, calls `loadLocalData()` again, and refreshes the views without restarting the screen. Which views need refreshing? Is it worth the extra code?
