package com.example.roboticsscoutingmatchapp;

import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.OpenableColumns;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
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
import com.github.mikephil.charting.formatter.DefaultValueFormatter;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * The Data Hub: reads every match file the app can see and shows a leaderboard of teams, plus
 * one team's averages, scoring trend and matches.
 */
public class activityDataShowing extends AppCompatActivity {

    private final List<MatchData> allMatches = new ArrayList<>(); // every match we could read
    private final Set<String> teamNumbers = new TreeSet<>();      // each team once, sorted
    private final Set<String> competitions = new TreeSet<>();     // each competition once, sorted

    // The leaderboard's dropdown choices. "All Competitions" means don't filter.
    private static final String ALL_COMPETITIONS = "All Competitions";
    private static final String[] METRICS = {"Total Score", "Auto Fuel", "TeleOp Fuel", "Fuel Passed", "Climb Points"};
    private static final int PAGE_SIZE = 5; // teams per leaderboard page

    private TextView avgAutoText, avgTeleopText, avgPassingText, climbRateText;
    private MatchHistoryAdapter historyAdapter;
    private LineChart scoringChart;
    private HorizontalBarChart leaderboardChart;
    private Spinner metricSpinner, compSpinner;
    private TextView pageText;
    private int leaderboardPage = 0; // 0 = ranks 1-5, 1 = ranks 6-10, ...

    // Opens the system file picker. When the user is done, it calls importFiles with what they picked.
    private final ActivityResultLauncher<String[]> filePicker =
            registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments(), this::importFiles);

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

        // "*/*" = any type of file. Tablets label .csv files inconsistently, so importFiles checks names instead.
        Button importButton = findViewById(R.id.import_button);
        importButton.setOnClickListener(v -> filePicker.launch(new String[]{"*/*"}));

        setupTeamSearch();
        setupMatchList();
        setupTrendChart();
        setupLeaderboard();
        showLeaderboard();
    }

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

        // The two dropdowns
        metricSpinner = findViewById(R.id.leaderboard_metric_spinner);
        fillSpinner(metricSpinner, Arrays.asList(METRICS));

        compSpinner = findViewById(R.id.comp_filter_spinner);
        List<String> compChoices = new ArrayList<>();
        compChoices.add(ALL_COMPETITIONS);
        compChoices.addAll(competitions);
        fillSpinner(compSpinner, compChoices);

        // Picking anything in either dropdown starts over at rank 1 and redraws
        AdapterView.OnItemSelectedListener onFilterChanged = new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                leaderboardPage = 0;
                showLeaderboard();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        };
        metricSpinner.setOnItemSelectedListener(onFilterChanged);
        compSpinner.setOnItemSelectedListener(onFilterChanged);

        // Paging
        pageText = findViewById(R.id.leaderboard_page_text);
        Button prevButton = findViewById(R.id.prev_leaderboard_button);
        Button nextButton = findViewById(R.id.next_leaderboard_button);
        prevButton.setOnClickListener(v -> {
            if (leaderboardPage > 0) {
                leaderboardPage--;
                showLeaderboard();
            }
        });
        nextButton.setOnClickListener(v -> {
            leaderboardPage++;
            showLeaderboard(); // steps back again if there is no next page
        });
    }

    /**
     * Puts a list of choices into a dropdown, using Android's built-in row layouts.
     */
    private void fillSpinner(Spinner spinner, List<String> choices) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, choices);       // the closed dropdown
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item); // the open list
        spinner.setAdapter(adapter);
    }

    /**
     * One match's value for the stat chosen in the metric dropdown.
     */
    private double metricValue(MatchData m, String metric) {
        switch (metric) {
            case "Auto Fuel":
                return m.getCalculatedAutoScoredWhole();
            case "TeleOp Fuel":
                return m.getCalculatedTeleopScoredWhole();
            case "Fuel Passed":
                return m.autoPassed + m.teleopPassed;
            case "Climb Points":
                return m.getClimbPoints();
            default: // "Total Score"
                return m.getTotalScore();
        }
    }

    /**
     * Averages every team's value for the chosen stat and competition, and draws one page
     * of PAGE_SIZE teams, best at the top.
     */
    private void showLeaderboard() {
        String metric = (String) metricSpinner.getSelectedItem();
        String comp = (String) compSpinner.getSelectedItem();

        // 1. Add up each team's value for the chosen stat, and count its matches
        Map<String, Double> scoreSums = new HashMap<>();
        Map<String, Integer> matchCounts = new HashMap<>();
        for (MatchData m : allMatches) {
            if (!comp.equals(ALL_COMPETITIONS) && !comp.equals(m.competition)) continue; // other competition
            scoreSums.put(m.teamNum, scoreSums.getOrDefault(m.teamNum, 0.0) + metricValue(m, metric));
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
        if (ranked.isEmpty()) {
            leaderboardChart.clear(); // shows the "no data" text
            pageText.setText("No data");
            return;
        }

        // 4. Cut out this page: ranks start+1 to end
        int start = leaderboardPage * PAGE_SIZE;
        if (start >= ranked.size()) { // pressed Next on the last page
            leaderboardPage--;        // undo it; the chart still shows the last page
            return;
        }
        int end = Math.min(start + PAGE_SIZE, ranked.size());
        List<String> page = ranked.subList(start, end);
        pageText.setText(String.format(Locale.getDefault(), "Rank %d-%d of %d", start + 1, end, ranked.size()));

        // 5. One bar per team. A HorizontalBarChart draws bar 0 at the BOTTOM,
        //    so add them from last place up to first place to put the best on top.
        List<BarEntry> bars = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (int i = page.size() - 1; i >= 0; i--) {
            String team = page.get(i);
            bars.add(new BarEntry(bars.size(), averages.get(team).floatValue()));
            labels.add("#" + (start + i + 1) + " Team " + team);
        }

        BarDataSet barSet = new BarDataSet(bars, metric);
        barSet.setColor(ContextCompat.getColor(this, R.color.aztech_blue));
        barSet.setValueTextSize(12f);
        barSet.setValueFormatter(new DefaultValueFormatter(1)); // always 1 decimal: 6.0, not 6.00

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
