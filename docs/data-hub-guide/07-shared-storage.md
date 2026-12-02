# Step 7: Sharing files between tablets (Import CSVs)

**Branch:** `hub/07-shared-storage` (starts from `hub/06-leaderboard`)
**Files:** `AndroidManifest.xml`, `activity_data_showing.xml`, `activityAfterMatch.java`, `activityDataShowing.java`

## The problem we hit at NERD

Each tablet scouts different robots. To see *all* the data in one Data Hub, we copied every tablet's CSVs onto one tablet. The Data Hub **didn't show the copied matches**. It only showed the ones scouted on that tablet.

Nothing was wrong with the files or the parsing code. **Android itself hid them.**

## Why: scoped storage

Since Android 10/11, apps can't freely read each other's files. For shared folders like `Documents` and `Download`:

| Who made the file? | Can our app see it with `File.listFiles()`? (Android 11+) |
|---|---|
| Our app | ✅ Yes |
| Another app, a USB copy, `adb push`, Files app | ❌ No. `listFiles()` silently leaves it out |

The `READ_EXTERNAL_STORAGE` permission from step 4 **does nothing** on Android 13+, so it can't help.

> **Reproduce it:** on the step 6 build, `adb push` a CSV into `/sdcard/Documents/` and open the Data Hub. It won't show up.

## Why the first fix didn't work

After NERD, the `data-hub` branch tried to fix this with the **"All files access"** permission (`MANAGE_EXTERNAL_STORAGE`) plus a scan of more folders. It never worked on our tablets. There were three reasons, and each one is worth remembering:

1. **The code didn't compile.** It called a method, `saveCsvToFile`, that was never written.
2. **The APK on the tablets didn't contain the fix.** We checked the `app-release.apk` committed after NERD: its manifest has *no* storage permissions at all, and its code has none of the new methods. An old build got copied out. *Lesson: build the APK from the commit you mean to ship, then check what's inside it.* (`aapt2 dump xmltree --file AndroidManifest.xml app.apk` prints its manifest.)
3. **Even when it works, it's awkward.** That permission can't be granted from a pop-up. Someone has to find a switch in Settings on every tablet, and Google Play only allows it for file-manager-type apps.

So this step takes a different route that needs **no special permission at all**.

## The fix: let the user pick the files

Android has a built-in file picker, the **Storage Access Framework (SAF)**. When the *user* picks a file in it, Android lends our app access to **that file**, whoever created it. That's a privacy rule we can work with: the user is choosing what to share.

The plan:

1. A new **Import CSVs** button opens the picker, with multi-select on.
2. Each picked file is **copied** into the app's own folder, `Android/data/com.example.roboticsscoutingmatchapp/files/Documents/`.
3. The Data Hub reloads. That folder is **always** readable by our app, on every Android version, with no permission, so the imported matches stay there for every later launch.

### 1. The button (`activity_data_showing.xml`)

A row above the leaderboard holds a `match_count_text` TextView ("7 matches loaded") and the `import_button`. The count gives instant feedback: if it doesn't go up after an import, something went wrong.

### 2. Opening the picker (`activityDataShowing`)

```java
private final ActivityResultLauncher<String[]> importLauncher =
        registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments(), this::importFiles);
...
importButton.setOnClickListener(v -> importLauncher.launch(new String[]{"*/*"}));
```

- `registerForActivityResult` is the modern way to "start another screen and get an answer back." It **must be a field** (or be called in `onCreate`), not inside the click listener. Android needs to know about it before the activity is fully created.
- `OpenMultipleDocuments` is the picker with multi-select. Long-press the first file, then tap the rest.
- `"*/*"` means "any type." CSVs are labelled inconsistently (`text/csv`, `text/comma-separated-values`, `application/octet-stream`…), so filtering on type would hide some of them. We check the **name** ourselves instead.
- When the user taps **Select**, Android calls `importFiles(List<Uri>)`.

### 3. Copying the files in (`importFiles`)

A picked file arrives as a `content://` **Uri**, not a `File`. You can't `new FileReader()` it. You ask the `ContentResolver` for a stream:

```java
try (InputStream in = getContentResolver().openInputStream(uri)) {
    try (OutputStream out = new FileOutputStream(new File(destDir, name), false)) {
        byte[] buffer = new byte[8192];
        int n;
        while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
    }
}
```

That's the classic copy loop: read up to 8 KB, write what you read, repeat until `read` returns `-1` (end of file).

A Uri doesn't contain the file's name either, so `getDisplayName(uri)` asks for it with a small `query` on `OpenableColumns.DISPLAY_NAME`. The name matters for two reasons:

- We **skip** anything that isn't `match_scouting_*.csv`, so picking a stray file can't break anything. The toast reports how many were skipped.
- `new File(name).getName()` strips any folder part, so a weird name like `../../x.csv` can't write outside our folder.

Importing a file we already have (same name = same team and match) simply **replaces** it, so importing twice never double-counts.

Why copy instead of reading the Uri every time? The picker's access is a **loan**. It can expire after a restart. Once the copy is in our own folder, nothing can take it away.

### 4. Reloading everything (`reloadData`)

Before this step, data loaded once in `onCreate`. Now it can change while the screen is open, so the loading moved into one method that refreshes **every** view that shows data:

```
loadLocalData() → match count → team search list → competition spinner (redraws leaderboard) → current team, if one is shown
```

`onCreate` sets the views up once and then calls `reloadData()`, and so does `importFiles()`. One method, one source of truth.

### 5. Saving every match in two places (`activityAfterMatch`)

```
Android/data/com.example.roboticsscoutingmatchapp/files/Documents/   ← app folder: the Data Hub reads this
Documents/                                                          ← public: easy to find over USB
```

Each save has its **own `try`**. If the public copy fails, the scout is still told the match saved (and where). If both fail, the toast says **SAVE FAILED** instead of failing silently. The write itself is one helper, `saveCsvToFile(...)`, using **try-with-resources** so the file is always closed.

`loadLocalData()` reads both folders and keeps a `Set` of filenames, so a match saved in both places is counted **once**.

## How to move data at a competition

1. On each scouting tablet, copy its `Documents/match_scouting_*.csv` files to the hub tablet's **Download** folder: by USB from a laptop, a USB stick, Nearby Share, or Drive.
2. On the hub tablet: **Data Hub → Import CSVs** → select them → **Select**.
3. Re-import whenever new files arrive. Duplicates just get replaced.

## Check your work

Tested on an Android 15 tablet emulator (`adb push`ed files behave like USB copies):

| Test | Result |
|---|---|
| 7 match CSVs pushed into `Download`, then open the Data Hub | **0 matches loaded** (the NERD bug, reproduced) |
| Import 6 match files + `notes.csv` | Toast: *Imported 6 files, skipped 1*. **6 matches loaded**; leaderboard shows 3 teams |
| Import again: one duplicate + one new file | **7 matches loaded**; Team 190 averages 96.5, matching the hand calculation |
| Force-stop the app and reopen the Data Hub | Still **7 matches loaded** |
| Installed permissions | No `MANAGE_EXTERNAL_STORAGE`; nothing to grant in Settings |

## Exercises

1. **Share instead of copy.** Add an intent filter so the hub tablet appears in Android's **Share** sheet for `.csv` files (`ACTION_SEND` / `ACTION_SEND_MULTIPLE`), and import them with the same `importFiles` code.
2. **Show what was imported.** After an import, list the new team/match pairs in a dialog instead of only a count.
3. **Validate before copying.** A file named `match_scouting_*.csv` could still have too few columns. Read the first line, check it has ≥ 29 fields and the right `DATA_VERSION`, and skip it if not.
4. **Export the other way.** Use `ActivityResultContracts.CreateDocument` to write one combined CSV of every loaded match, so the scouting laptop gets a single file instead of hundreds.
5. Research: `ACTION_OPEN_DOCUMENT_TREE` lets the user pick a whole **folder** once, and `takePersistableUriPermission` keeps that access across restarts. When would that beat importing copies?
