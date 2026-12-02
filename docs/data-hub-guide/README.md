# Data Hub: a step-by-step rebuild

The Data Hub was first written as one big pull request (#2, *Adding Data Hub*). It was merged into `rebuilt2026` and then reverted (#5), because it was too much to review and test at once.

This guide rebuilds the same feature as **seven small branches**. Each branch:

- does **one** job you can describe in a sentence,
- **builds** and **runs** on its own,
- adds a page to this folder explaining *what* changed, *why*, and *how to do it yourself*.

The branches are **stacked**: each one starts where the previous one ended.

```
rebuilt2026
 └─ hub/01-scouting-flow-fixes   Fix three bugs in the existing scouting screens
     └─ hub/02-matchdata-model   Turn one CSV line into a Java object + scoring math (with unit tests)
         └─ hub/03-navigation-drawer   Toolbar + sandwich menu to reach the (still empty) Data Hub
             └─ hub/04-data-hub-team-lookup   Read every CSV, search a team, show averages + match list
                 └─ hub/05-trend-chart   Add the MPAndroidChart library and a line chart
                     └─ hub/06-leaderboard   Bar chart of top teams, filters and paging
                         └─ hub/07-shared-storage   Import other tablets' CSVs with the file picker (NERD fix)
```

| Step | Guide | What you'll learn |
|------|-------|-------------------|
| 1 | [01-scouting-flow-fixes.md](01-scouting-flow-fixes.md) | Reading "save strings", `if` vs `else if`, logging errors properly |
| 2 | [02-matchdata-model.md](02-matchdata-model.md) | Data models, parsing, JUnit tests that run without a tablet |
| 3 | [03-navigation-drawer.md](03-navigation-drawer.md) | Themes, `Toolbar`, `DrawerLayout`, menus, the manifest |
| 4 | [04-data-hub-team-lookup.md](04-data-hub-team-lookup.md) | File I/O, `RecyclerView` + adapters, dialogs |
| 5 | [05-trend-chart.md](05-trend-chart.md) | Adding a Gradle dependency, drawing a `LineChart` |
| 6 | [06-leaderboard.md](06-leaderboard.md) | Grouping + averaging with streams, `Spinner`s, pagination |
| 7 | [07-shared-storage.md](07-shared-storage.md) | Scoped storage, why the first NERD fix failed, and importing with the file picker (SAF) |

## How to use this guide

You'll need Android Studio, a clone of this repo, and a tablet or emulator.

**To study a step**, look at exactly what it changed:

```
git diff hub/01-scouting-flow-fixes hub/02-matchdata-model
```

In Android Studio, use *Git → Compare with Branch…*.

**To reproduce a step yourself** (the best way to learn it):

1. Start from the previous step's branch on a branch of your own:
   ```
   git switch -c my-step-2 hub/01-scouting-flow-fixes
   ```
2. Follow the step's guide page and write the code yourself. Peek at the real branch only when you're stuck.
3. Build and run it. Each page has a **Check your work** section.
4. Compare your version with the reference:
   ```
   git diff hub/02-matchdata-model my-step-2
   ```
   Your code doesn't have to match line for line. It does have to behave the same.

**Build commands** (from the repo root; use `./gradlew` on Mac/Linux):

```
.\gradlew assembleDebug     # compile the app
.\gradlew installDebug      # put it on the connected tablet
.\gradlew test              # run the JUnit tests (from step 2 on)
```

## How the app passes match data around (read this first)

Every scouting screen is its own `Activity`. Match data travels between them as four comma-separated **save strings** in `Intent` extras: `"preMatch"`, `"auto"`, `"teleOp"` and `"postMatch"`. Every screen receives all four and passes all four on, both forward (**Next/Save**) and backward (**Back**). A screen only rebuilds its own string.

When the scout presses Save on the last screen, the four strings are glued together and written as **one line** to `Documents/match_scouting_<comp>_<team>_<match>.csv`. That line has 29 columns, and their order is a contract. Code that writes a column and code that reads it must agree on where it is. Several bugs in this guide come from breaking that contract.

## About the original PR and the AI-written notes

Much of the original PR code was generated with Gemini, guided and reviewed by a mentor. The branch also had a `docs/PR_DEEP_DIVE.md` written the same way. That file isn't carried over here, because parts of it don't match the code:

- It says a Pre-Match crash was fixed by renaming a `coral` ID to `fuel`. The code before the PR already used `checkBox_preloaded_fuel`.
- It says data now goes to `Documents` instead of the app-data folder. That also happened before the PR.

**Lesson:** an AI summary of code is a claim, not proof. Check it against `git diff`, as these steps do.

Two other things were left out on purpose:

- Formatting-only churn in the scouting screens, such as collapsed `switch` statements and rewritten comments. It made the diff about 3× bigger without changing behavior.
- Built files (`app-release.apk`), Android Studio `.idea` settings and saved notebook output. Those aren't code you write.
