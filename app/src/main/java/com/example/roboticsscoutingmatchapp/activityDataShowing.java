package com.example.roboticsscoutingmatchapp;

import android.os.Bundle;
import android.os.Environment;
import android.util.Log;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/**
 * The Data Hub: reads every match file on the tablet and shows one team's averages.
 */
public class activityDataShowing extends AppCompatActivity {

    private final List<MatchData> allMatches = new ArrayList<>(); // every match we could read
    private final Set<String> teamNumbers = new TreeSet<>();      // each team once, sorted

    private TextView avgAutoText, avgTeleopText, avgPassingText, climbRateText;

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
     * Finds every match for one team and shows its averages.
     */
    private void showTeam(String teamNum) {
        List<MatchData> teamMatches = new ArrayList<>();
        for (MatchData m : allMatches) {
            if (m.teamNum.equals(teamNum)) {
                teamMatches.add(m);
            }
        }
        if (teamMatches.isEmpty()) return;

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
    }
}
