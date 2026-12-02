package com.example.roboticsscoutingmatchapp;

import android.content.Intent;
import android.os.Bundle;
import android.os.Environment;
import android.util.Log;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.GravityCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.navigation.NavigationView;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Activity for the Data Hub Dashboard.
 * Reads every match CSV on the tablet and lets you look up one team's averages and match history.
 */
public class activityDataShowing extends AppCompatActivity {

    private final List<MatchData> allMatches = new ArrayList<>();
    private final Set<String> teamNumbers = new HashSet<>();

    private MatchHistoryAdapter adapter;
    private TextView avgAutoText, avgTeleopText, avgPassingText, climbRateText;
    private LineChart scoringChart;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_data_showing);

        // UI Initialization
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        DrawerLayout drawer = findViewById(R.id.drawer_layout);
        NavigationView navigationView = findViewById(R.id.nav_view);

        // Fix status bar overlap for the AppBar and the Navigation Drawer
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.app_bar), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(0, systemBars.top, 0, 0);
            return insets;
        });

        // Setup Sidebar Toggle
        ActionBarDrawerToggle toggle = new ActionBarDrawerToggle(
                this, drawer, toolbar, R.string.navigation_drawer_open, R.string.navigation_drawer_close);
        drawer.addDrawerListener(toggle);
        toggle.syncState();

        // Handle Sidebar Navigation (we're already on the dashboard, so only "Scout Match" does anything)
        navigationView.setNavigationItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_scout) {
                Intent intent = new Intent(this, ActivityCompetitionSelection.class);
                intent.putExtra("chooseNewCompetition", true);
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(intent);
            }
            drawer.closeDrawer(GravityCompat.START);
            return true;
        });

        // Bind UI Components
        avgAutoText = findViewById(R.id.avg_auto_scored);
        avgTeleopText = findViewById(R.id.avg_teleop_scored);
        avgPassingText = findViewById(R.id.avg_passing);
        climbRateText = findViewById(R.id.climb_success_rate);
        scoringChart = findViewById(R.id.scoring_line_chart);

        // Data Lifecycle: Load -> Setup UI
        setupCharts();
        loadLocalData();
        setupDashboard();
    }

    private void setupCharts() {
        // Configure visual styles for MPAndroidChart components (done once; data comes later)
        scoringChart.getDescription().setEnabled(false);
        scoringChart.setDrawGridBackground(false);
        scoringChart.getAxisRight().setEnabled(false);
        scoringChart.getXAxis().setPosition(XAxis.XAxisPosition.BOTTOM);
        scoringChart.getLegend().setEnabled(false);
        scoringChart.setNoDataText("Select a team to view scoring trend");
    }

    /**
     * Scans the public Documents directory for match_scouting_*.csv files.
     * Parses each file into a MatchData object for aggregation.
     */
    private void loadLocalData() {
        File docDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS);
        File[] files = docDir.listFiles((dir, name) -> name.startsWith("match_scouting_") && name.endsWith(".csv"));

        if (files == null) return; // folder missing or not readable

        for (File file : files) {
            try (BufferedReader br = new BufferedReader(new FileReader(file))) {
                String line = br.readLine();
                if (line != null) {
                    // split with -1 to preserve empty trailing fields (like comments)
                    String[] data = line.split(",", -1);
                    MatchData match = new MatchData(data);
                    // MatchData leaves teamNum null when the row is too short: skip those files
                    if (match.teamNum != null && !match.teamNum.isEmpty()) {
                        allMatches.add(match);
                        teamNumbers.add(match.teamNum);
                    }
                }
            } catch (Exception e) {
                Log.e("DataShowing", "Error loading file: " + file.getName(), e);
            }
        }
    }

    private void setupDashboard() {
        // Setup Search/Autocomplete for team selection
        AutoCompleteTextView searchView = findViewById(R.id.team_search_view);
        ArrayAdapter<String> teamAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, new ArrayList<>(teamNumbers));
        searchView.setAdapter(teamAdapter);

        // Setup Match History List
        RecyclerView recyclerView = findViewById(R.id.match_history_recycler);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new MatchHistoryAdapter(new ArrayList<>(), this::showMatchDetails);
        recyclerView.setAdapter(adapter);

        searchView.setOnItemClickListener((parent, view, position, id) -> {
            String selectedTeam = (String) parent.getItemAtPosition(position);
            updateDashboard(selectedTeam);
        });
    }

    /**
     * Displays a detailed breakdown of a single match in an AlertDialog.
     */
    private void showMatchDetails(MatchData match) {
        StringBuilder details = new StringBuilder();
        details.append("Scout: ").append(match.scout).append("\n");
        details.append("Competition: ").append(match.competition).append("\n");
        details.append("Team Color: ").append(match.teamColor).append("\n\n");

        details.append("--- Autonomous ---\n");
        details.append("Fuel Scored: ").append(match.autoScored).append("\n");
        details.append("Fuel Passed: ").append(match.autoPassed).append("\n");
        details.append("Accuracy: ").append(match.autoAccuracy).append("\n");
        details.append("Auto Climb (L1): ").append(match.autoHang ? "Yes (+15 pts)" : "No").append("\n\n");

        details.append("--- TeleOp ---\n");
        details.append("Fuel Scored: ").append(match.teleopScored).append("\n");
        details.append("Fuel Passed: ").append(match.teleopPassed).append("\n");
        details.append("Accuracy: ").append(match.teleopAccuracy).append("\n");
        details.append("Climb Level: ").append(match.hangStatus).append(" (+").append(match.getClimbPoints()).append(" pts)\n");
        details.append("Climb Time: ").append(match.hangTime).append("s\n\n");

        details.append("--- Performance & Notes ---\n");
        details.append("Accuracy Pos: ").append(match.accuracyPos).append("\n");
        details.append("Played Defense: ").append(match.playedDefense ? "Yes" : "No").append("\n");
        details.append("Defense Notes: ").append(match.defense).append("\n");
        details.append("Stop Reason: ").append(match.stopReason).append("\n");
        details.append("Notes: ").append(match.comments);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Match #" + match.matchNum + " Details")
                .setMessage(details.toString())
                .setPositiveButton("Close", null)
                .show();
    }

    /**
     * Filters all data for a specific team and updates the summary metrics and match list.
     */
    private void updateDashboard(String teamNum) {
        List<MatchData> teamMatches = new ArrayList<>();
        double totalAuto = 0;
        double totalTeleop = 0;
        double totalPassing = 0;
        int climbs = 0;

        for (MatchData m : allMatches) {
            if (m.teamNum.equals(teamNum)) {
                teamMatches.add(m);
            }
        }

        // Sort matches chronologically by match number ("10" must come after "9", so compare as numbers)
        teamMatches.sort((m1, m2) -> {
            try {
                return Integer.compare(Integer.parseInt(m1.matchNum), Integer.parseInt(m2.matchNum));
            } catch (Exception e) {
                return m1.matchNum.compareTo(m2.matchNum);
            }
        });

        for (MatchData m : teamMatches) {
            totalAuto += m.getCalculatedAutoScoredWhole();
            totalTeleop += m.getCalculatedTeleopScoredWhole();
            totalPassing += (m.autoPassed + m.teleopPassed);
            if (m.hangStatus != null && !m.hangStatus.equalsIgnoreCase("None") && !m.hangStatus.equalsIgnoreCase("Nothing")) {
                climbs++;
            }
        }

        if (teamMatches.isEmpty()) return;

        double avgAuto = totalAuto / teamMatches.size();
        double avgTele = totalTeleop / teamMatches.size();
        double avgPassing = totalPassing / teamMatches.size();
        double climbRate = (double) climbs / teamMatches.size() * 100;

        // Update Summary Cards
        avgAutoText.setText(String.format(Locale.getDefault(), "%.1f", avgAuto));
        avgTeleopText.setText(String.format(Locale.getDefault(), "%.1f", avgTele));
        avgPassingText.setText(String.format(Locale.getDefault(), "%.1f", avgPassing));
        climbRateText.setText(String.format(Locale.getDefault(), "%.0f%%", climbRate));

        updateTrendChart(teamMatches);
        adapter.updateData(teamMatches);
    }

    /**
     * Updates the scoring trend line chart with the robot's match-by-match total score.
     */
    private void updateTrendChart(List<MatchData> teamMatches) {
        List<Entry> entries = new ArrayList<>();
        List<String> labels = new ArrayList<>();

        // x = position in the (sorted) list, y = total points; the label shows the real match number
        for (int i = 0; i < teamMatches.size(); i++) {
            MatchData m = teamMatches.get(i);
            entries.add(new Entry(i, (float) m.getTotalScore()));
            labels.add("M" + m.matchNum);
        }

        LineDataSet dataSet = new LineDataSet(entries, "Total Score");
        dataSet.setColor(ContextCompat.getColor(this, R.color.aztech_blue));
        dataSet.setCircleColor(ContextCompat.getColor(this, R.color.aztech_yellow));
        dataSet.setLineWidth(3f);
        dataSet.setCircleRadius(5f);
        dataSet.setDrawCircleHole(true);
        dataSet.setValueTextSize(10f);
        dataSet.setDrawFilled(true);
        dataSet.setFillColor(ContextCompat.getColor(this, R.color.aztech_blue_accent));
        dataSet.setMode(LineDataSet.Mode.CUBIC_BEZIER);

        LineData lineData = new LineData(dataSet);
        scoringChart.setData(lineData);

        scoringChart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(labels));
        scoringChart.animateX(800);
        scoringChart.invalidate(); // redraw with the new data
    }

    @Override
    public void onBackPressed() {
        DrawerLayout drawer = findViewById(R.id.drawer_layout);
        if (drawer != null && drawer.isDrawerOpen(GravityCompat.START)) {
            drawer.closeDrawer(GravityCompat.START);
        } else {
            super.onBackPressed();
        }
    }
}
