# Building the Data Hub, one step at a time

The Data Hub is the screen in our scouting app that reads every match file on a tablet and turns it into averages, charts and a leaderboard. It was first written as one huge pull request (#2). That PR was merged and then reverted (#5) because nobody could review or test that much at once.

This folder rebuilds the same feature in **10 small steps**. Each step is its own branch and its own pull request, and each one:

- does one job you can describe in a sentence,
- compiles and runs on its own,
- has a guide page here that walks you through writing the code yourself.

## The steps

The branches are stacked. Each one starts where the one before it ended.

| Step | Branch | What you build | What you learn |
|---|---|---|---|
| 1 | `datahub/01-scouting-flow-fixes` | Fix three bugs in the screens that write match files | Save strings, `if` vs `else if`, logging errors |
| 2 | `datahub/02-matchdata-model` | A `MatchData` class that turns one CSV line into an object and scores it | Model classes, parsing, JUnit tests |
| 3 | `datahub/03-navigation-drawer` | A ☰ menu that opens an (empty) Data Hub screen | Themes, `Toolbar`, `DrawerLayout`, `<include>`, menus |
| 4 | `datahub/04-data-hub-load-and-search` | Read every CSV, search for a team, show its averages | Reading files, `AutoCompleteTextView`, averaging |
| 5 | `datahub/05-match-history-list` | A scrolling list of that team's matches, with a details popup | `RecyclerView`, adapters, click callbacks, dialogs |
| 6 | `datahub/06-trend-chart` | A line chart of the team's score match by match | Adding a library with Gradle, `LineChart` |
| 7 | `datahub/07-leaderboard-chart` | A bar chart of the top 5 teams | Grouping and averaging with a `Map`, sorting, `HorizontalBarChart` |
| 8 | `datahub/08-leaderboard-filters` | Metric and competition filters, plus Prev/Next pages | `Spinner`, listeners, paging through a list |
| 9 | `datahub/09-save-to-app-folder` | Save every match a second time, in the app's own folder | App-specific storage, one `try` per job |
| 10 | `datahub/10-import-csvs` | An **Import CSVs** button that brings in other tablets' files | Scoped storage, the system file picker, copying streams |

A final PR adds `AGENTS.md` at the repo root, a reference page that describes how the whole app fits together. It isn't a step you write.

## How to work through a step

You need Android Studio, a clone of this repo, and a tablet or an emulator.

**1. Make your own branch from the previous step.** For step 4 you start from step 3:

```
git fetch
git switch -c my-step-4 origin/datahub/03-navigation-drawer
```

(For step 1, start from `origin/rebuilt2026`.)

**2. Open the guide for the step and follow it.** Each guide is laid out the same way:

- *What you're building*: the goal in a few sentences.
- *Before you start*: the ideas you need, explained once.
- *Step by step*: numbered instructions. Each one tells you which file to open, what to look for, and what to type, then explains why. Type the code yourself instead of pasting it. You'll remember it much better.
- *Checkpoints*: places to stop, build and run, and what you should see.
- *Common mistakes*: the errors people usually hit, and what they mean.
- *Exercises*: small extra changes to try on your own.

**3. Build and run often.** From the repo root (use `./gradlew` on Mac or Linux):

```
.\gradlew assembleDebug     # compile the app
.\gradlew installDebug      # install it on the connected tablet or emulator
.\gradlew test              # run the unit tests (step 2 and later)
```

Or press the green ▶ Run button in Android Studio.

**4. Compare with the reference branch when you're done** (or when you're stuck):

```
git diff origin/datahub/04-data-hub-load-and-search my-step-4
```

In Android Studio: right-click the project, *Git → Compare with Branch…*. Your code doesn't have to match line for line. It does have to behave the same.

**To just read a step** without writing it, look at what it changed:

```
git diff origin/datahub/03-navigation-drawer origin/datahub/04-data-hub-load-and-search
```

or open its pull request on GitHub and read the *Files changed* tab.

## Read this first: how match data moves through the app

Almost every step touches this, so it's worth understanding before you start.

The scouting screens are separate `Activity` classes:

```
ActivityCompetitionSelection → activityPreMatch → activityAutonomous → activityTeleOp → activityAfterMatch
```

Each screen collects some fields. Instead of a database, the app passes the data along as four text strings called **save strings**, one per part of the match:

| Intent extra | Built by | Example |
|---|---|---|
| `"preMatch"` | `activityPreMatch` | `NERD,2,Leo,157,Blue,3,True,` |
| `"auto"` | `activityAutonomous` | `Position 1,10,75%,1,True,` |
| `"teleOp"` | `activityTeleOp` | `30,50%,2,Level 2,10,When moving,` |
| `"postMatch"` | `activityAfterMatch` | `True,False,False,True,False,False,False,Light Defense,Not Stopped,Rank 1,fast cycler,` |

Things to notice:

- Every field ends with a comma, including the last one.
- Every screen receives all four strings and passes all four on, whether you press **Next** or **Back**. A screen only rebuilds its own string.
- When a screen opens with a string already filled in (you came back to it), it puts the values back into its checkboxes and text fields. That's the **restore** code at the top of `onCreate`. It walks the string one comma at a time with `U.untilNextComma()` (get the next field) and `U.nextCommaOn()` (drop it).

When the scout presses **Save** on the last screen, the app glues the four strings together and writes them as **one line** to a file called `match_scouting_<competition>_<team>_<match>.csv`. That line has **29 columns**. Code that writes a column and code that reads it must agree on its position. If they don't, data silently ends up in the wrong place. Step 1 fixes two bugs of exactly this kind.

## A note on the original PR

Most of the original Data Hub code was generated with an AI assistant (Gemini) and reviewed by a mentor. It worked, but it also had bugs, a lot of unrelated reformatting, and documentation that didn't always match the code. While rebuilding it we:

- fixed the bugs (each guide points them out where they come up),
- left out reformatting that didn't change behavior,
- checked every claim against the actual code.

That last habit is worth keeping: an explanation of code, from a person or an AI, is a claim. `git diff` and running the app are how you check it.
