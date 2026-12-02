# Step 3: Add a side menu that opens the Data Hub

| | |
|---|---|
| **Branch** | `datahub/03-navigation-drawer` |
| **Start from** | `origin/datahub/02-matchdata-model` |
| **New files** | `NavDrawer.java`, `res/layout/nav_drawer.xml`, `res/layout/nav_header.xml`, `res/menu/nav_menu.xml` |
| **Changed files** | `ActivityCompetitionSelection.java`, `activityPreMatch.java`, `activityDataShowing.java`, `AndroidManifest.xml`, `strings.xml`, `themes.xml` |
| **You'll learn** | `DrawerLayout`, `NavigationView`, menu resources, inflating layouts from code, the manifest, handling Back |

## What you're building

Right now there's no way to reach the Data Hub screen. In this step you add a **navigation drawer**: a ☰ button in the top bar that slides a menu in from the left with two items, **Scout Match** and **Data Hub**.

The menu goes on the two screens a scout sees when they aren't in the middle of a match:

- **Competition selection** (the first screen),
- **Pre-match**. The app skips straight here if a competition was already picked today, so for most of an event this is the "home" screen.

The Data Hub gets the menu too, so you can get back to scouting. The Data Hub itself is still the old 2025 placeholder after this step. You'll replace it in step 4.

When you're done:

```
┌──────────────────────────────┐        ┌─────────────┬────────────────┐
│ ☰  RoboticsScoutingMatchApp   │  tap ☰ │ Robotics    │                │
├──────────────────────────────┤  ───►  │ Scouting    │   (page,       │
│                              │        │ REBUILT 2026│    dimmed)     │
│   Choose competition …       │        ├─────────────┤                │
│                              │        │ ✎ Scout Match│               │
│                              │        │ ≡ Data Hub  │                │
└──────────────────────────────┘        └─────────────┴────────────────┘
```

## Before you start

**How a drawer works.** Android's `DrawerLayout` is a container with (usually) two children:

1. the page itself, filling the screen, and
2. the menu, marked with `android:layout_gravity="start"`, which `DrawerLayout` keeps hidden off the left edge until you open it.

The menu is a `NavigationView`, a ready-made Material component that draws a header and a list of items from a **menu resource** (an XML file in `res/menu/`).

**The plan: write the drawer once.** The original Data Hub PR wrapped each screen's layout file in a `DrawerLayout` and pasted about 40 lines of drawer code into each activity. That meant re-indenting two big layout files and keeping three copies of the same Java code in sync. Here you'll write the drawer **once**:

- one layout, `nav_drawer.xml`, that holds a `DrawerLayout`, an empty slot for the page, and the menu;
- one helper class, `NavDrawer`, with a method that loads that layout and puts the screen's normal layout into the empty slot.

Then adding the menu to a screen is a **one-line change**: replace `setContentView(R.layout.x)` with `NavDrawer.setContentView(this, R.layout.x)`. The existing layout files don't change at all.

**Why not a `Toolbar`?** Our theme (`Theme.MaterialComponents.DayNight.DarkActionBar`) already gives every screen a top bar, called the **action bar**. The ☰ button can live there. The original PR switched to a `NoActionBar` theme and added a `Toolbar` to each layout instead. That also works, but it changes every screen in the app, and it caused a crash: the PR changed the day theme but forgot the night (dark mode) theme, so in dark mode the app had *two* action bars and Android threw `IllegalStateException: This Activity already has an action bar supplied by the window decor`. Keeping the action bar avoids that whole problem.

Make your branch:

```
git fetch
git switch -c my-step-3 origin/datahub/02-matchdata-model
```

## Step by step

### 1. Add the two accessibility strings

The ☰ button needs a description for screen readers ("Open navigation drawer"). Android wants these as string resources. Open `app/src/main/res/values/strings.xml`, scroll to the bottom, and add two lines above `</resources>`:

```xml
    <string name="data">Data</string>
    <string name="navigation_drawer_open">Open navigation drawer</string>
    <string name="navigation_drawer_close">Close navigation drawer</string>

</resources>
```

### 2. Create the menu resource

Right-click `app/src/main/res` → **New → Android Resource Directory**. Set *Resource type* to **menu** and click OK. You now have `res/menu/`.

Right-click `res/menu` → **New → Menu Resource File** → name it `nav_menu`. Replace its contents with:

```xml
<?xml version="1.0" encoding="utf-8"?>
<menu xmlns:android="http://schemas.android.com/apk/res/android">
    <item
        android:id="@+id/nav_scout"
        android:icon="@android:drawable/ic_menu_edit"
        android:title="Scout Match" />
    <item
        android:id="@+id/nav_dashboard"
        android:icon="@android:drawable/ic_menu_sort_by_size"
        android:title="Data Hub" />
</menu>
```

Each `<item>` becomes one row in the drawer. The `android:id` is how your Java code will tell which row was tapped. `@+id/` means "create this ID if it doesn't exist." The icons are built into Android (`@android:drawable/…`), so you don't need to add image files.

### 3. Create the drawer header

The colored block at the top of the drawer is a normal layout. Right-click `res/layout` → **New → Layout Resource File** → name it `nav_header`, root element `LinearLayout`. Replace its contents with:

```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- fitsSystemWindows: Android sets this view's top padding to the height of whatever covers the
     top of the screen (status bar + action bar), so the text below starts where the bar ends. -->
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:background="@color/aztech_blue"
    android:fitsSystemWindows="true"
    android:orientation="vertical">

    <TextView
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:layout_marginStart="16dp"
        android:layout_marginTop="16dp"
        android:text="Robotics Scouting"
        android:textColor="@color/aztech_yellow"
        android:textSize="20sp"
        android:textStyle="bold" />

    <TextView
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:layout_marginStart="16dp"
        android:layout_marginBottom="16dp"
        android:text="REBUILT 2026"
        android:textColor="@color/aztech_yellow_accent" />

</LinearLayout>
```

`aztech_blue`, `aztech_yellow` and `aztech_yellow_accent` are already defined in `res/values/colors.xml`.

**Why `fitsSystemWindows`?** On Android 15 every app draws **edge to edge**: the page starts at the very top of the screen, and the status bar and action bar float on top of it. (That's why each activity already has a `setOnApplyWindowInsetsListener` block that pads its page.) The drawer also starts at the top of the screen, so without help its header would be hidden behind the action bar. `fitsSystemWindows="true"` tells Android to set this view's padding to the size of whatever covers that edge, which pushes the text down to just below the bar.

There's a catch: that padding *replaces* any padding you set yourself. That's why the spacing around the text uses `layout_margin…` on the `TextView`s instead of `padding` on the `LinearLayout`. Try moving it to `android:padding="16dp"` on the `LinearLayout` and you'll see the text jump back under the bar.

### 4. Create the drawer shell layout

This is the layout every screen with a menu will use. Create `res/layout/nav_drawer.xml` (root element: `androidx.drawerlayout.widget.DrawerLayout`) and fill it in:

```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- The "shell" that adds a side menu to a screen. NavDrawer.setContentView() puts the
     screen's own layout inside nav_content, so that layout file doesn't need to change. -->
<androidx.drawerlayout.widget.DrawerLayout xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:app="http://schemas.android.com/apk/res-auto"
    android:id="@+id/drawer_layout"
    android:layout_width="match_parent"
    android:layout_height="match_parent">

    <!-- 1st child = the page itself -->
    <FrameLayout
        android:id="@+id/nav_content"
        android:layout_width="match_parent"
        android:layout_height="match_parent" />

    <!-- 2nd child = the menu that slides in from the left (layout_gravity="start") -->
    <com.google.android.material.navigation.NavigationView
        android:id="@+id/nav_view"
        android:layout_width="wrap_content"
        android:layout_height="match_parent"
        android:layout_gravity="start"
        android:background="@color/aztech_blue"
        app:itemIconTint="@color/aztech_yellow"
        app:itemTextColor="@color/aztech_yellow"
        app:headerLayout="@layout/nav_header"
        app:menu="@menu/nav_menu" />

</androidx.drawerlayout.widget.DrawerLayout>
```

Things to notice:

- The `FrameLayout` is an **empty slot**. It has an ID so the Java code can find it and put the real page inside.
- **Order matters.** `DrawerLayout` draws its children in order, so the menu must come *second* to slide in on top of the page.
- `layout_gravity="start"` is what makes the `NavigationView` a drawer. "Start" means left in left-to-right languages.
- `app:headerLayout` and `app:menu` point at the two files you just made. Attributes in the `app:` namespace belong to a library (here, Material Components) rather than to Android itself. That's why the root tag declares `xmlns:app`.

Switch to the **Design** or **Split** tab to preview it. You'll see the drawer drawn open.

### 5. Write the `NavDrawer` helper

Create a new Java class `NavDrawer` in the same folder as the activities. You'll build it in four parts. Start with the shell:

```java
package com.example.roboticsscoutingmatchapp;

/**
 * Adds the ☰ side menu (navigation drawer) to a screen.
 * Use it instead of setContentView:  NavDrawer.setContentView(this, R.layout.my_screen);
 * All the drawer code lives here once, instead of being copied into every activity.
 */
public final class NavDrawer {

    private NavDrawer() {} // only static methods; nobody needs to create a NavDrawer

    public static void setContentView(AppCompatActivity activity, @LayoutRes int layoutRes) {
        // parts 1-4 go here
    }
}
```

The method is `static` because it doesn't need any data of its own. You call it as `NavDrawer.setContentView(...)`, the same way you call `Math.round(...)`. The `private` constructor stops anyone from writing `new NavDrawer()`, which would be pointless. `@LayoutRes` is a hint to Android Studio: it warns you if you pass something that isn't a layout ID.

Android Studio will underline unknown class names in red as you type. Click each one and press **Alt+Enter → Import class**. (The full import list is at the end of this section.)

**Part 1: build the screen.**

```java
        // 1. Build the screen: the drawer shell, with the screen's own layout inside it
        LayoutInflater inflater = activity.getLayoutInflater();
        DrawerLayout drawer = (DrawerLayout) inflater.inflate(R.layout.nav_drawer, null);
        FrameLayout content = drawer.findViewById(R.id.nav_content);
        inflater.inflate(layoutRes, content, true);
        activity.setContentView(drawer);
```

To **inflate** a layout means to read the XML and create the real `View` objects it describes. That's what `setContentView(R.layout.x)` does for you behind the scenes. Here you do it by hand, in two steps:

1. Inflate `nav_drawer.xml`. The result is the `DrawerLayout` with its empty `FrameLayout` and the menu.
2. Inflate the screen's own layout **into** the `FrameLayout`. The third argument, `true`, means "attach it as a child of `content`."

Finally, `activity.setContentView(drawer)` shows the whole thing.

**Part 2: the ☰ button.**

```java
        // 2. The ☰ button in the action bar: opens and closes the drawer
        ActionBarDrawerToggle toggle = new ActionBarDrawerToggle(activity, drawer,
                R.string.navigation_drawer_open, R.string.navigation_drawer_close);
        drawer.addDrawerListener(toggle);
        ActionBar actionBar = activity.getSupportActionBar();
        if (actionBar != null) actionBar.setDisplayHomeAsUpEnabled(true); // show the button
        toggle.syncState(); // draw it as ☰ (closed) to start with

        // A tap on the ☰ button arrives as a menu click, so pass menu clicks to the toggle
        activity.addMenuProvider(new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {}

            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem item) {
                return toggle.onOptionsItemSelected(item);
            }
        });
```

`ActionBarDrawerToggle` is the piece that connects the action bar's left button to the drawer:

- `setDisplayHomeAsUpEnabled(true)` makes the action bar show a button on the left (normally a ← "up" arrow).
- Adding the toggle as a **drawer listener** lets it animate that button between ☰ and ← as the drawer slides.
- `syncState()` sets the starting icon to ☰.

The odd part is the `MenuProvider`. Android treats the action bar's left button as a **menu item** (its ID is `android.R.id.home`). When it's tapped, Android asks the activity's menu providers "does anyone handle this?" Ours passes the question to `toggle.onOptionsItemSelected(item)`, which opens or closes the drawer and returns `true` ("handled") for the home button, or `false` for anything else. `onCreateMenu` is empty because we aren't adding any items of our own.

**Part 3: what the menu items do.**

```java
        // 3. What each menu item does
        NavigationView navigationView = drawer.findViewById(R.id.nav_view);
        navigationView.setNavigationItemSelectedListener(item -> {
            drawer.closeDrawer(GravityCompat.START);
            int id = item.getItemId();
            if (id == R.id.nav_scout && !(activity instanceof ActivityCompetitionSelection)) {
                // Back to the start of scouting. The extra makes it show the competition list
                // even if a competition was already picked today.
                Intent intent = new Intent(activity, ActivityCompetitionSelection.class);
                intent.putExtra("chooseNewCompetition", true);
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                activity.startActivity(intent);
            } else if (id == R.id.nav_dashboard && !(activity instanceof activityDataShowing)) {
                activity.startActivity(new Intent(activity, activityDataShowing.class));
            }
            return true;
        });
```

- `item.getItemId()` is the `android:id` from `nav_menu.xml`.
- `instanceof` checks which screen we're on, so tapping **Data Hub** while you're already in the Data Hub doesn't open a second copy.
- `chooseNewCompetition` is an extra that `ActivityCompetitionSelection` already understands. Without it, that screen sees "a competition was already picked today" and jumps straight back to pre-match.
- `FLAG_ACTIVITY_CLEAR_TOP` means: if the competition screen is already open further back in the history, go back to it and close everything above it, instead of piling a new copy on top.

**Part 4: let Back close the drawer.**

If the drawer is open and the user presses Back (or swipes back), they expect the drawer to close, not the whole screen.

```java
        // 4. While the drawer is open, Back closes it instead of leaving the screen
        OnBackPressedCallback closeDrawerOnBack = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                drawer.closeDrawer(GravityCompat.START);
            }
        };
        activity.getOnBackPressedDispatcher().addCallback(activity, closeDrawerOnBack);
        drawer.addDrawerListener(new DrawerLayout.SimpleDrawerListener() {
            @Override
            public void onDrawerOpened(@NonNull View drawerView) {
                closeDrawerOnBack.setEnabled(true);
            }

            @Override
            public void onDrawerClosed(@NonNull View drawerView) {
                closeDrawerOnBack.setEnabled(false);
            }
        });
```

An `OnBackPressedCallback` "claims" the Back button **while it's enabled**. It starts disabled (`false`), the drawer listener turns it on when the drawer opens and off when it closes. When it's off, Back behaves normally.

> You'll see older code override `onBackPressed()` in the activity for this. That method is deprecated on new Android versions because it doesn't work with the predictive back gesture. `OnBackPressedCallback` is the replacement.

**The full import list**, if Alt+Enter misses any:

```java
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.widget.FrameLayout;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.LayoutRes;
import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.core.view.MenuProvider;
import androidx.drawerlayout.widget.DrawerLayout;

import com.google.android.material.navigation.NavigationView;
```

Watch out for `MenuProvider`: pick `androidx.core.view.MenuProvider`. For `ActionBar`, pick `androidx.appcompat.app.ActionBar`, not `android.app.ActionBar`.

### 6. Use the helper on three screens

Open `ActivityCompetitionSelection.java` and find this line in `onCreate`:

```java
        setContentView(R.layout.activity_competition_selection);
```

Replace it with:

```java
        NavDrawer.setContentView(this, R.layout.activity_competition_selection); // the layout, plus the side menu
```

Do the same in `activityPreMatch.java` (`R.layout.activity_pre_match`) and `activityDataShowing.java` (`R.layout.activity_data_showing`).

That's the whole change to each screen. Everything after that line, like `findViewById(R.id.save_button)`, still works, because the screen's views are still there. They're just one level deeper, inside the drawer.

### 7. Register the Data Hub in the manifest

Every activity must be listed in `app/src/main/AndroidManifest.xml`, or Android refuses to open it (`ActivityNotFoundException`) and the app crashes. The Data Hub class exists but was never registered. Add it after the pre-match entry:

```xml
        <activity
            android:name=".activityPreMatch"
            android:exported="false" >
        </activity>
        <activity
            android:name=".activityDataShowing"
            android:label="Data Hub"
            android:exported="false" />
```

- `android:label` is the title shown in the action bar on that screen.
- `exported="false"` means other apps can't open this screen. Only our own app can.

### 8. Fix the theme background

Open `res/values/themes.xml` and find:

```xml
        <item name="android:background">?attr/colorPrimaryVariant</item>
```

Change `android:background` to `android:windowBackground`:

```xml
        <item name="android:windowBackground">?attr/colorPrimaryVariant</item>
```

Why: `android:background` in a theme is applied to **every view** that doesn't set its own background. On the scouting screens you can't tell, because every view gets the same light blue as the page. In the drawer you can: the menu list turns light blue, the yellow text on it becomes nearly unreadable, each header label gets its own light-blue box, and the action bar turns light blue too. `android:windowBackground` colors only the window behind everything, which gives the same page color without painting each view.

> **Try it:** after the checkpoint below, change it back to `android:background`, run the app and open the drawer. Seeing the problem once makes the fix stick. Then change it back.

## Checkpoint: build and test

Run the app.

1. On the competition screen (or pre-match, if you picked a competition today) you should see a **☰** at the top left. Tap it and the drawer slides in, with the header and two items.
2. Press Back (or swipe back from the edge). The drawer should close and you should **stay on the screen**.
3. Open the drawer and tap **Data Hub**. The old placeholder screen opens with "Data Hub" in the top bar, and it has a ☰ too.
4. From the Data Hub, open the drawer and tap **Scout Match**. You should land on the **competition list**, even if you picked one today.
5. Turn on dark mode (*Settings → Display → Dark theme*) and repeat 1–4. Nothing should crash.
6. Scout a match all the way through. The Auto, TeleOp and After-Match screens are unchanged: no ☰, same look as before.

## Compare with the reference

```
git diff origin/datahub/03-navigation-drawer my-step-3 -- app
```

## Common mistakes

- **The ☰ appears but tapping it does nothing.** The `MenuProvider` is missing, or it returns `false` without calling `toggle.onOptionsItemSelected(item)`.
- **The drawer opens behind the page.** The `NavigationView` is first in `nav_drawer.xml`. It has to be the second child.
- **Crash: `ActivityNotFoundException … activityDataShowing`.** You skipped the manifest entry (part 7).
- **Crash: `ClassCastException … cannot be cast to DrawerLayout`.** The root tag of `nav_drawer.xml` isn't a `DrawerLayout`.
- **`NullPointerException` on `findViewById(...)` in an activity.** You called `NavDrawer.setContentView` *after* the `findViewById` lines. It must replace the original `setContentView`, which comes first.

## Exercises

1. Add a third menu item, **About**, that shows a `Toast` with the app version. Where does the new code go?
2. Make the current screen's item appear highlighted in the drawer. (Look up `NavigationView.setCheckedItem`. Which activity should call it, and with which ID?)
3. Add the drawer to `activityAutonomous` with one line. Then decide whether you *should*: what could go wrong if a scout opens the menu in the middle of a match?
