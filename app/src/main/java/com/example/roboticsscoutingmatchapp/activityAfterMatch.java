package com.example.roboticsscoutingmatchapp;

import android.content.Intent;
import android.os.Bundle;
import android.os.Environment;
import android.util.Log;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;

public class activityAfterMatch extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState); // Default code start
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_after_match);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        }); // Default code end

        U u = new U(); // defines new utilities object to be used

        // *---Defines all the components on the current page as variables---*

        CheckBox overBump = findViewById(R.id.over_bump);
        CheckBox underTrench = findViewById(R.id.under_trench);
        CheckBox playedDefense = findViewById(R.id.played_defense);
        CheckBox collectedFuel = findViewById(R.id.collected_fuel);
        CheckBox passedFuel = findViewById(R.id.passed_fuel);
        CheckBox inactive = findViewById(R.id.inactive);
        CheckBox other = findViewById(R.id.other);

        RadioGroup stopReasonGroup = findViewById(R.id.why_robot_stopped);
        RadioButton diedButton = findViewById(R.id.died);
        RadioButton tippedButton = findViewById(R.id.tipped);
        RadioButton physicallyBrokeButton = findViewById(R.id.robot_break);
        RadioButton eStoppedButton = findViewById(R.id.e_stopped);
        RadioButton notStoppedButton = findViewById(R.id.never_stopped);

        RadioGroup defenseReceivedGroup = findViewById(R.id.defense_received);
        RadioButton noDefenseButton = findViewById(R.id.defense_none);
        RadioButton lightDefenseButton = findViewById(R.id.defense_light);
        RadioButton heavyDefenseButton = findViewById(R.id.defense_heavy);

        RadioGroup rankGroup = findViewById(R.id.ranking_of_teams);
        RadioButton rank1Button = findViewById(R.id.rank1);
        RadioButton rank2Button = findViewById(R.id.rank2);
        RadioButton rank3Button = findViewById(R.id.rank3);

        EditText finalText = findViewById(R.id.End_of_app_text);
        Button saveButton = findViewById(R.id.save_button);
        Button backButton = findViewById(R.id.back_button);
        Toast unfilledMessage = new Toast(this); // Creates a Toast (pop-up message object)
        unfilledMessage.setDuration(Toast.LENGTH_SHORT); // Sets it to only be angry a short while

        String preMatchSaveString, autoSaveString,  // Define savestring String objects
                teleOpSaveString, postMatchSaveString;
        Bundle extras = getIntent().getExtras(); // Gets the savestrings and stores them to extras
        if(extras != null){ // If savestrings exist, set individual strings to values
            preMatchSaveString = extras.getString("preMatch", "");
            autoSaveString = extras.getString("auto", "");
            teleOpSaveString = extras.getString("teleOp", "");
            postMatchSaveString = extras.getString("postMatch", "");
        } else { // If savestrings don't exist, no value
            preMatchSaveString = "";
            autoSaveString = "";
            teleOpSaveString = "";
            postMatchSaveString = "";
        }

        if(!postMatchSaveString.isEmpty()){ // Sets all the components to the values within the savestring
            overBump.setChecked(Boolean.parseBoolean(u.untilNextComma(postMatchSaveString))); // Sets the value to the parsed value in the savestring
            postMatchSaveString = u.nextCommaOn(postMatchSaveString); // removes the value from the savestring
            // So on an so forth
            underTrench.setChecked(Boolean.parseBoolean(u.untilNextComma(postMatchSaveString)));
            postMatchSaveString = u.nextCommaOn(postMatchSaveString);
            playedDefense.setChecked(Boolean.parseBoolean(u.untilNextComma(postMatchSaveString)));
            postMatchSaveString = u.nextCommaOn(postMatchSaveString);
            collectedFuel.setChecked(Boolean.parseBoolean(u.untilNextComma(postMatchSaveString)));
            postMatchSaveString = u.nextCommaOn(postMatchSaveString);
            passedFuel.setChecked(Boolean.parseBoolean(u.untilNextComma(postMatchSaveString)));
            postMatchSaveString = u.nextCommaOn(postMatchSaveString);
            inactive.setChecked(Boolean.parseBoolean(u.untilNextComma(postMatchSaveString)));
            postMatchSaveString = u.nextCommaOn(postMatchSaveString);
            other.setChecked(Boolean.parseBoolean(u.untilNextComma(postMatchSaveString)));
            postMatchSaveString = u.nextCommaOn(postMatchSaveString);

            if(u.untilNextComma(postMatchSaveString).equals("No Defense")){
                noDefenseButton.toggle();
            }else if(u.untilNextComma(postMatchSaveString).equals("Light Defense")){
                lightDefenseButton.toggle();
            }else if(u.untilNextComma(postMatchSaveString).equals("Heavy Defense")){
                heavyDefenseButton.toggle();
            }
            postMatchSaveString = u.nextCommaOn(postMatchSaveString);

            String stopReasonString = u.untilNextComma(postMatchSaveString);
            switch (stopReasonString) {
                case "Died":
                    diedButton.toggle();
                    break;
                case "Tipped":
                    tippedButton.toggle();
                    break;
                case "Physically Broke":
                    physicallyBrokeButton.toggle();
                    break;
                case "E-stopped":
                    eStoppedButton.toggle();
                    break;
                case "Not Stopped":
                    notStoppedButton.toggle();
                    break;
            }
            postMatchSaveString = u.nextCommaOn(postMatchSaveString);

            String teamRank = u.untilNextComma(postMatchSaveString);
            switch(teamRank){
                case "Rank 1":
                    rank1Button.toggle();
                    break;
                case "Rank 2":
                    rank2Button.toggle();
                    break;
                case "Rank 3":
                    rank3Button.toggle();
                    break;
            }
            postMatchSaveString = u.nextCommaOn(postMatchSaveString);

            finalText.setText(u.untilNextComma(postMatchSaveString));
            postMatchSaveString = u.nextCommaOn(postMatchSaveString);
        }

        backButton.setOnClickListener((l)->{ // Sets current savestring to current values of components
            // Because it's the back button, these values can have no value
            String afterMatchInfo = "";

            // Must be the same order the restore code at the top of onCreate reads
            // (and the same order the Save button writes): overBump first, then underTrench.
            afterMatchInfo += u.getData(overBump) + ",";
            afterMatchInfo += u.getData(underTrench) + ",";
            afterMatchInfo += u.getData(playedDefense) + ",";
            afterMatchInfo += u.getData(collectedFuel) + ",";
            afterMatchInfo += u.getData(passedFuel) + ",";
            afterMatchInfo += u.getData(inactive) + ",";
            afterMatchInfo += u.getData(other) + ",";
            afterMatchInfo += u.getData(defenseReceivedGroup) + ",";
            afterMatchInfo += u.getData(stopReasonGroup) + ",";
            afterMatchInfo += u.getData(rankGroup) + ",";
            afterMatchInfo += u.stripText(finalText.getText().toString(), U.DELIMITER) + ",";

            Intent i = new Intent(this, activityTeleOp.class);
            i.putExtra("preMatch", preMatchSaveString);
            i.putExtra("auto", autoSaveString);
            i.putExtra("teleOp", teleOpSaveString);
            i.putExtra("postMatch", afterMatchInfo);

            this.startActivity(i);
        });

        saveButton.setOnClickListener((l)->{ // Sets current savestring to current component values
            // Checks that components that need to be filled in are filled in
            String response = "";
            if(u.getData(defenseReceivedGroup).isEmpty()) // If a component is not filled in
                response = "Please fill in defense received"; // Sets the toast message to error message
            else if(u.getData(rankGroup).isEmpty())
                response = "Please fill in rank";
            else if(u.getData(stopReasonGroup).isEmpty())
                response = "Please fill in stop reason";
            else{ // If nothing is wrong, keep filling everything in
                String postMatchInfo = "";
                postMatchInfo += u.getData(overBump) + ",";
                postMatchInfo += u.getData(underTrench) + ",";
                postMatchInfo += u.getData(playedDefense) + ",";
                postMatchInfo += u.getData(collectedFuel) + ",";
                postMatchInfo += u.getData(passedFuel) + ",";
                postMatchInfo += u.getData(inactive) + ",";
                postMatchInfo += u.getData(other) + ",";
                postMatchInfo += u.getData(defenseReceivedGroup) + ",";
                postMatchInfo += u.getData(stopReasonGroup) + ",";
                postMatchInfo += u.getData(rankGroup) + ",";
                postMatchInfo += u.stripText(u.getData(finalText), u.DELIMITER) + ",";

                // Competition Location | Save Version | Scout Name | Team # | Team Color |
                // Match Number | Preloaded coral ||
                // Filename format: "match_scouting_" + [team_number] + [match number]
                String teamNumber = u.untilNextComma(u.nextCommaOn(u.nextCommaOn(u.nextCommaOn(preMatchSaveString))));
                String matchNumber = u.untilNextComma(u.nextCommaOn(u.nextCommaOn(u.nextCommaOn(u.nextCommaOn(u.nextCommaOn(preMatchSaveString))))));
                String competitionLocation = u.untilNextComma(preMatchSaveString);
                String scoutName = u.untilNextComma(u.nextCommaOn(u.nextCommaOn(preMatchSaveString)));
                String fileName = "match_scouting_"+ competitionLocation + "_" + teamNumber + "_" + matchNumber + ".csv";
                Log.d("File Name: ", fileName);

                // Each copy gets its own try, so one failing can't hide that the other worked.
                boolean savedToApp = false;
                boolean savedToPublic = false;

                // 1. App-specific folder: Android/data/com.example.roboticsscoutingmatchapp/files/Documents
                //    The app can always read and write here, on every Android version, with no permission.
                //    The Data Hub reads this folder, and "Import CSVs" copies other tablets' files into it.
                try {
                    File appDocDir = getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS);
                    if (appDocDir != null) {
                        appDocDir.mkdirs();
                        saveCsvToFile(new File(appDocDir, fileName),
                                preMatchSaveString, autoSaveString, teleOpSaveString, postMatchInfo);
                        savedToApp = true;
                    }
                } catch (IOException e) {
                    // Log.getStackTraceString(e) only *returns* a String; it never printed anything.
                    // Log.e(tag, message, throwable) actually writes the error + stack trace to Logcat.
                    Log.e("activityAfterMatch", "Save to app folder failed", e);
                }

                // 2. Public Documents folder (/storage/emulated/0/Documents)
                //    The copy people find over USB and drag to the scouting laptop, or share to the hub tablet.
                try {
                    File publicDocDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS);
                    publicDocDir.mkdirs();
                    saveCsvToFile(new File(publicDocDir, fileName),
                            preMatchSaveString, autoSaveString, teleOpSaveString, postMatchInfo);
                    savedToPublic = true;
                } catch (IOException e) {
                    Log.e("activityAfterMatch", "Save to public Documents failed", e);
                }

                if (savedToApp && savedToPublic) {
                    Toast.makeText(this, "File " + fileName + " Saved", Toast.LENGTH_SHORT).show();
                } else if (savedToApp || savedToPublic) {
                    Toast.makeText(this, "File " + fileName + " Saved (only to "
                            + (savedToApp ? "app folder" : "Documents") + ")", Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(this, "SAVE FAILED for " + fileName + ". Tell a lead!", Toast.LENGTH_LONG).show();
                }
                Intent i = new Intent(this, ActivityCompetitionSelection.class);
                i.putExtra("scoutName", scoutName);
                this.startActivity(i);
            }

            if(!response.isEmpty()){
                unfilledMessage.setText(response);
                unfilledMessage.show();
            }
        });
    }

    /**
     * Writes one match as a single CSV line: Pre + Auto + Tele + Post = 29 columns.
     * Overwrites the file if it already exists (re-scouting the same team/match replaces it).
     * (The original NERD commit called this method but never defined it, so it didn't compile.)
     */
    private void saveCsvToFile(File file, String preMatch, String auto, String teleOp, String postMatch)
            throws IOException {
        // try-with-resources closes (and flushes) the writer even if a write throws
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(file, false))) {
            bw.write(preMatch);
            bw.write(auto);
            bw.write(teleOp);
            bw.write(postMatch);
        }
    }
}