package com.example.roboticsscoutingmatchapp;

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

/**
 * Adds the ☰ side menu (navigation drawer) to a screen.
 * Use it instead of setContentView:  NavDrawer.setContentView(this, R.layout.my_screen);
 * All the drawer code lives here once, instead of being copied into every activity.
 */
public final class NavDrawer {

    private NavDrawer() {} // only static methods; nobody needs to create a NavDrawer

    public static void setContentView(AppCompatActivity activity, @LayoutRes int layoutRes) {
        // 1. Build the screen: the drawer shell, with the screen's own layout inside it
        LayoutInflater inflater = activity.getLayoutInflater();
        DrawerLayout drawer = (DrawerLayout) inflater.inflate(R.layout.nav_drawer, null);
        FrameLayout content = drawer.findViewById(R.id.nav_content);
        inflater.inflate(layoutRes, content, true);
        activity.setContentView(drawer);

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
    }
}
