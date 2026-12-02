# Step 3: A navigation drawer (the ☰ "sandwich menu")

**Branch:** `hub/03-navigation-drawer` (starts from `hub/02-matchdata-model`)
**Files:** `themes.xml` (day + night), `colors.xml`, `strings.xml`, new `menu/nav_menu.xml`, new `layout/nav_header.xml`, `activity_competition_selection.xml`, `activity_pre_match.xml`, `ActivityCompetitionSelection.java`, `activityPreMatch.java`, `AndroidManifest.xml`

## Why

Until now, the only way into the app was the scouting flow. We need a way to reach the Data Hub, but scouts shouldn't be distracted by it mid-match. So the drawer appears only on the **landing** pages: Competition Selection and Pre-Match. Once a scout is past Pre-Match, it's gone.

At the end of this step, the drawer's **View Dashboard** item opens the *old, empty* Data Hub page. Making the page useful is steps 4–6. Building the doorway first lets you test it on its own.

## The pieces

### 1. Theme: turn off the built-in action bar

`themes.xml` changes the parent from `…DarkActionBar` to `…NoActionBar`. We're going to put our own `Toolbar` in each layout and call `setSupportActionBar(toolbar)`. If the theme *also* supplies an action bar, the app crashes with:

> `IllegalStateException: This Activity already has an action bar supplied by the window decor`

⚠️ There are **two** theme files: `values/themes.xml` and `values-night/themes.xml`. Android uses the night one when the tablet is in dark mode. The original PR only changed the day file, which crashes on any tablet set to dark mode. This branch fixes both.

The same commit also replaces `android:background` with `android:windowBackground` / `colorSurface` / `android:colorBackground`. A plain `android:background` in a theme applies to **every view**: every button, checkbox and text gets painted. That caused the "UI regressions" mentioned in the original commit history. `windowBackground` paints only the screen behind the views.

### 2. The menu and header (resources)

- `res/menu/nav_menu.xml` has two items, `nav_scout` and `nav_dashboard`. The `id`s are how the Java code tells them apart.
- `res/layout/nav_header.xml` is the blue banner at the top of the drawer.
- `strings.xml` gains `navigation_drawer_open` / `_close`. Screen readers announce these when the ☰ button is tapped.

### 3. The layouts: wrap the page in a `DrawerLayout`

```
DrawerLayout (id drawer_layout)
├── ConstraintLayout              ← the page you already had
│   ├── AppBarLayout (app_bar)
│   │   └── Toolbar (toolbar)     ← the new title bar with ☰
│   └── ScrollView …              ← old content, now constrained *below* app_bar
└── NavigationView (nav_view)     ← the drawer itself; points at nav_menu + nav_header
```

A `DrawerLayout` expects exactly this shape: the **first** child is the main content and the **second** (with `layout_gravity="start"`) slides in from the left.

### 4. The Java (same block in both activities)

1. `setSupportActionBar(toolbar)`: our Toolbar becomes the action bar.
2. `ActionBarDrawerToggle`: the ☰ icon. It opens and closes the drawer and animates.
3. `setNavigationItemSelectedListener`: when an item is tapped, check `item.getItemId()` and `startActivity(...)`.
4. The window-insets listener now pads **only the app bar's top**, so the toolbar isn't hidden under the status bar.
5. `onBackPressed()`: if the drawer is open, Back closes it instead of leaving the page.

### 5. The manifest

Android refuses to start any `Activity` that isn't listed in `AndroidManifest.xml`. `activityDataShowing` existed but was never listed, because nothing had opened it before. Add it, or **View Dashboard** crashes with `ActivityNotFoundException`.

### Smaller visual changes

`aztech_blue_accent` becomes a softer blue, and the Pre-Match header becomes `PRE-MATCH`.

## Reproduce it yourself

1. `git switch -c my-step-3 hub/02-matchdata-model`
2. Change both theme parents to `NoActionBar` and run the app. Pre-Match now has no title bar. That's expected.
3. Create `nav_menu.xml` and `nav_header.xml`, and add the two strings.
4. Wrap `activity_competition_selection.xml` in the `DrawerLayout` shape above. Get **one** screen working completely (Java included) before doing the second.
5. Repeat for Pre-Match.
6. Add `activityDataShowing` to the manifest.
7. `git diff hub/03-navigation-drawer my-step-3`

## Check your work

- Competition Selection and Pre-Match both show a blue toolbar with ☰. Tapping it slides the drawer out.
- **View Dashboard** opens a mostly empty page titled *Data* without crashing.
- With the drawer open, the system Back button closes the drawer.
- Autonomous, TeleOp and Post-Match have **no** ☰.
- Turn on dark mode in the tablet's settings and open the app. It must not crash.

## Exercises

1. `onBackPressed()` is deprecated (the build prints a warning). Rewrite it with `getOnBackPressedDispatcher().addCallback(...)`.
2. The drawer code is copy-pasted into two activities (three after step 4). Where could it live so it's written once? Look up "base activity" patterns.
