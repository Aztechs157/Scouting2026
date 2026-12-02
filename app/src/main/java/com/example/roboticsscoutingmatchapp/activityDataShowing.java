package com.example.roboticsscoutingmatchapp;

import android.os.Bundle;
import android.os.Environment;
import android.util.Log;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.github.mikephil.charting.charts.HorizontalBarChart;
import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * The Data Hub: reads every match file on the tablet and shows the top 5 teams, plus one
 * team's averages, scoring trend and matches.
 */
public class activityDataShowing extends AppCompatActivity {

    private final List<MatchData> allMatches = new ArrayList<>(); // every match we could read
    private final Set<String> teamNumbers = new TreeSet<>();      // each team once, sorted

    private TextView avgAutoText, avgTeleopText, avgPassingText, climbRateText;
    private MatchHistoryAdapter historyAdapter;
    private LineChart scoringChart;
    private HorizontalBarChart leaderboardChart;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        NavDrawer.setContentView(this, R.layout.activity_data_showing); // the layout, plus the side menu
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        avgAutoText = findViewById(R.id.avg_auto_scored);
        avgTeleopText = findViewById(R.id.avg_teleop_scored);
        avgPassingText = findViewById(R.id.avg_passing);
        climbRateText = findViewById(R.id.climb_success_rate);

        loadLocalData();

        TextView matchCountText = findViewById(R.id.match_count_text);
        matchCountText.setText(allMatches.size() + " matches loaded");

        setupTeamSearch();
        setupMatchList();
        setupTrendChart();
        setupLeaderboard();
        showLeaderboard();
    }

    /**
     * Reads every match_scouting_*.csv in the public Documents folder into allMatches.
     */
    private void loadLocalData() {
        File docDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS);
        File[] files = docDir.listFiles((dir, name) -> name.startsWith("match_scouting_") && name.endsWith(".csv"));
        if (files == null) return; // the folder doesn't exist or can't be read

        for (File file : files) {
            try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
                String line = reader.readLine(); // each file holds one match on one line
                if (line == null) continue;      // empty file

                // -1 keeps empty values at the end of the line (see MatchDataTest)
                MatchData match = new MatchData(line.split(",", -1));
                if (match.teamNum == null || match.teamNum.isEmpty()) continue; // too few columns

                allMatches.add(match);
                teamNumbers.add(match.teamNum);
            } catch (Exception e) {
                // One bad file shouldn't stop the rest from loading
                Log.e("DataShowing", "Error loading file: " + file.getName(), e);
            }
        }
    }

    /**
     * Fills the search box's dropdown with every team number, and shows a team when one is picked.
     */
    private void setupTeamSearch() {
        AutoCompleteTextView searchView = findViewById(R.id.team_search_view);
        ArrayAdapter<String> teamAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, new ArrayList<>(teamNumbers));
        searchView.setAdapter(teamAdapter);

        searchView.setOnItemClickListener((parent, view, position, id) -> {
            String selectedTeam = (String) parent.getItemAtPosition(position);
            showTeam(selectedTeam);
        });
    }

    /**
     * Sets up the match history list. It starts empty; showTeam() fills it.
     */
    private void setupMatchList() {
        RecyclerView recyclerView = findViewById(R.id.match_history_recycler);
        recyclerView.setLayoutManager(new LinearLayoutManager(this)); // rows stacked top to bottom
        historyAdapter = new MatchHistoryAdapter(this::showMatchDetails); // tap a row -> details popup
        recyclerView.setAdapter(historyAdapter);
    }

    /**
     * Styles the trend chart once. It has no data until a team is picked (see updateTrendChart).
     */
    private void setupTrendChart() {
        scoringChart = findViewById(R.id.scoring_line_chart);
        scoringChart.setNoDataText("Pick a team to see its scoring trend");
        scoringChart.getDescription().setEnabled(false); // no small caption in the corner
        scoringChart.getLegend().setEnabled(false);      // only one line, so no legend needed
        scoringChart.getAxisRight().setEnabled(false);   // one Y axis (on the left) is enough
        scoringChart.getAxisLeft().setAxisMinimum(0f);   // scores start at 0
        scoringChart.setExtraOffsets(16f, 16f, 16f, 8f); // room so the first/last value labels aren't cut off
        XAxis xAxis = scoringChart.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setGranularity(1f); // one label per match, never in between
    }

    /**
     * Styles the leaderboard chart once. showLeaderboard() fills it.
     */
    private void setupLeaderboard() {
        leaderboardChart = findViewById(R.id.leaderboard_bar_chart);
        leaderboardChart.setNoDataText("No matches loaded yet");
        leaderboardChart.getDescription().setEnabled(false);
        leaderboardChart.getLegend().setEnabled(false);
        leaderboardChart.getAxisRight().setEnabled(false);
        leaderboardChart.getAxisLeft().setAxisMinimum(0f);
        leaderboardChart.setExtraOffsets(0f, 0f, 40f, 0f); // room for the number past the longest bar

        // In a HorizontalBarChart the X axis is the one down the left side, one label per bar
        XAxis teamAxis = leaderboardChart.getXAxis();
        teamAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        teamAxis.setDrawGridLines(false);
        teamAxis.setGranularity(1f);
    }

    /**
     * Averages every team's total score and draws the 5 best, #1 at the top.
     */
    private void showLeaderboard() {
        // 1. Add up each team's total score, and count its matches
        Map<String, Double> scoreSums = new HashMap<>();
        Map<String, Integer> matchCounts = new HashMap<>();
        for (MatchData m : allMatches) {
            scoreSums.put(m.teamNum, scoreSums.getOrDefault(m.teamNum, 0.0) + m.getTotalScore());
            matchCounts.put(m.teamNum, matchCounts.getOrDefault(m.teamNum, 0) + 1);
        }

        // 2. Divide to get each team's average
        Map<String, Double> averages = new HashMap<>();
        for (String team : scoreSums.keySet()) {
            averages.put(team, scoreSums.get(team) / matchCounts.get(team));
        }

        // 3. Sort the teams, highest average first
        List<String> ranked = new ArrayList<>(averages.keySet());
        ranked.sort((a, b) -> Double.compare(averages.get(b), averages.get(a)));
        if (ranked.isEmpty()) return; // no matches: the chart keeps showing its "no data" text

        // 4. Keep the top 5 (or fewer, if there aren't 5 teams yet)
        List<String> top = ranked.subList(0, Math.min(5, ranked.size()));

        // 5. One bar per team. A HorizontalBarChart draws bar 0 at the BOTTOM,
        //    so add them from last place up to first place to put #1 on top.
        List<BarEntry> bars = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (int i = top.size() - 1; i >= 0; i--) {
            String team = top.get(i);
            bars.add(new BarEntry(bars.size(), averages.get(team).floatValue()));
            labels.add("#" + (i + 1) + " Team " + team);
        }

        BarDataSet barSet = new BarDataSet(bars, "Average Total Score");
        barSet.setColor(ContextCompat.getColor(this, R.color.aztech_blue));
        barSet.setValueTextSize(12f);

        leaderboardChart.setData(new BarData(barSet));
        leaderboardChart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(labels));
        leaderboardChart.getXAxis().setLabelCount(labels.size()); // a label on every bar
        leaderboardChart.invalidate();
    }

    /**
     * Finds every match for one team and shows its averages, trend and match list.
     */
    private void showTeam(String teamNum) {
        List<MatchData> teamMatches = new ArrayList<>();
        for (MatchData m : allMatches) {
            if (m.teamNum.equals(teamNum)) {
                teamMatches.add(m);
            }
        }
        if (teamMatches.isEmpty()) return;

        // Sort by match number. Compare as numbers: as text, "10" would come before "9".
        teamMatches.sort((m1, m2) -> {
            try {
                return Integer.compare(Integer.parseInt(m1.matchNum), Integer.parseInt(m2.matchNum));
            } catch (NumberFormatException e) {
                return m1.matchNum.compareTo(m2.matchNum); // not a number: fall back to text order
            }
        });

        double totalAuto = 0;
        double totalTeleop = 0;
        double totalPassing = 0;
        int climbs = 0;
        for (MatchData m : teamMatches) {
            totalAuto += m.getCalculatedAutoScoredWhole();
            totalTeleop += m.getCalculatedTeleopScoredWhole();
            totalPassing += m.autoPassed + m.teleopPassed;
            if (m.getClimbPoints() > 0) climbs++; // Level 1, 2 or 3
        }

        int count = teamMatches.size();
        avgAutoText.setText(String.format(Locale.getDefault(), "%.1f", totalAuto / count));
        avgTeleopText.setText(String.format(Locale.getDefault(), "%.1f", totalTeleop / count));
        avgPassingText.setText(String.format(Locale.getDefault(), "%.1f", totalPassing / count));
        climbRateText.setText(String.format(Locale.getDefault(), "%.0f%%", 100.0 * climbs / count));

        historyAdapter.updateData(teamMatches);
        updateTrendChart(teamMatches);
    }

    /**
     * Draws one point per match: x = the match's place in the sorted list, y = its total score.
     */
    private void updateTrendChart(List<MatchData> teamMatches) {
        List<Entry> points = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < teamMatches.size(); i++) {
            MatchData m = teamMatches.get(i);
            points.add(new Entry(i, (float) m.getTotalScore()));
            labels.add("M" + m.matchNum);
        }

        LineDataSet line = new LineDataSet(points, "Total Score");
        line.setColor(ContextCompat.getColor(this, R.color.aztech_blue));
        line.setCircleColor(ContextCompat.getColor(this, R.color.aztech_blue));
        line.setLineWidth(3f);
        line.setCircleRadius(5f);
        line.setValueTextSize(12f);

        scoringChart.setData(new LineData(line));
        scoringChart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(labels)); // 0 -> "M3", ...
        scoringChart.invalidate(); // redraw now
    }

    /**
     * Pops up everything that was scouted in one match.
     */
    private void showMatchDetails(MatchData match) {
        StringBuilder details = new StringBuilder();
        details.append("Scout: ").append(match.scout).append("\n");
        details.append("Competition: ").append(match.competition).append("\n");
        details.append("Alliance: ").append(match.teamColor).append("\n\n");

        details.append("--- Autonomous ---\n");
        details.append("Fuel shots: ").append(match.autoScored)
                .append(" at ").append(match.autoAccuracy)
                .append(" = ").append(match.getCalculatedAutoScoredWhole()).append(" scored\n");
        details.append("Fuel passed: ").append(match.autoPassed).append("\n");
        details.append("Climbed: ").append(match.autoHang ? "Yes (+15 pts)" : "No").append("\n\n");

        details.append("--- TeleOp ---\n");
        details.append("Fuel shots: ").append(match.teleopScored)
                .append(" at ").append(match.teleopAccuracy)
                .append(" = ").append(match.getCalculatedTeleopScoredWhole()).append(" scored\n");
        details.append("Fuel passed: ").append(match.teleopPassed).append("\n");
        details.append("Climb: ").append(match.hangStatus)
                .append(" (+").append(match.getClimbPoints()).append(" pts)\n");
        details.append("Climb time: ").append(match.hangTime).append("s\n\n");

        details.append("--- After the match ---\n");
        details.append("Best accuracy: ").append(match.accuracyPos).append("\n");
        details.append("Played defense: ").append(match.playedDefense ? "Yes" : "No").append("\n");
        details.append("Defense received: ").append(match.defense).append("\n");
        details.append("Stop reason: ").append(match.stopReason).append("\n");
        details.append("Comments: ").append(match.comments);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Team " + match.teamNum + ", Match " + match.matchNum)
                .setMessage(details.toString())
                .setPositiveButton("Close", null)
                .show();
    }
}
