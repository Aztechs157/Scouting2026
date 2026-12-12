package com.example.roboticsscoutingmatchapp;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.Toast;


import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class activityPreMatch extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Defines an object for the utility file because of weird compat with static methods
        ScoutingApp scoutingApp = new ScoutingApp();

        /*
         Checks for if there is any data sent over with the intent when switching to current
         activity, save strings will be compiled and saved as csv in final activity page
         */
        String preMatchSaveString, autoSaveString,
                teleOpSaveString, postMatchSaveString, competitionString, scoutNameString;
        Bundle extras = getIntent().getExtras();
        if(extras != null){
            preMatchSaveString = extras.getString("preMatch", "");
            autoSaveString = extras.getString("auto", "");
            teleOpSaveString = extras.getString("teleOp", "");
            postMatchSaveString = extras.getString("postMatch", "");
            competitionString = extras.getString("competition", "Test");
            scoutNameString = extras.getString("scoutName", "");
        } else {
            preMatchSaveString = "";
            autoSaveString = "";
            teleOpSaveString = "";
            postMatchSaveString = "";
            competitionString = "Test";
            scoutNameString = "";
        }

        // Checks for insets changing (screen rotation) -- Auto-generated
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_pre_match);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Defining all the relevant components in the activity
        EditText scoutName = findViewById(R.id.scout_name);
        EditText matchNumber = findViewById(R.id.match_number);
        EditText teamNumber = findViewById(R.id.team_number);
        RadioGroup teamColorRadioGroup = findViewById(R.id.team_color_radio_group);
        Button saveButton = findViewById(R.id.save_button);
        CheckBox preloadedFuel = findViewById(R.id.checkBox_preloaded_fuel);
        Button backButton = findViewById(R.id.back_button);
        if(!scoutNameString.isEmpty()){
            scoutName.setText(scoutNameString);
        }

        if(!preMatchSaveString.isEmpty()){
            competitionString = scoutingApp.untilNextComma(preMatchSaveString);
            preMatchSaveString = scoutingApp.nextCommaOn(preMatchSaveString); // remove competition
            preMatchSaveString = scoutingApp.nextCommaOn(preMatchSaveString); // remove data version
            scoutName.setText(scoutingApp.untilNextComma(preMatchSaveString));
            preMatchSaveString = scoutingApp.nextCommaOn(preMatchSaveString); // remove scout name
            teamNumber.setText(scoutingApp.untilNextComma(preMatchSaveString));
            preMatchSaveString = scoutingApp.nextCommaOn(preMatchSaveString); // remove team number
            if(scoutingApp.untilNextComma(preMatchSaveString).equalsIgnoreCase("red")){
                teamColorRadioGroup.check(R.id.team_color_red);
            }else{
                teamColorRadioGroup.check(R.id.team_color_blue);
            }
            preMatchSaveString = scoutingApp.nextCommaOn(preMatchSaveString); // remove team color
            matchNumber.setText(scoutingApp.untilNextComma(preMatchSaveString));
            preMatchSaveString = scoutingApp.nextCommaOn(preMatchSaveString); // remove match number
            preloadedFuel.setChecked(Boolean.parseBoolean(scoutingApp.untilNextComma(preMatchSaveString)));
            preMatchSaveString = scoutingApp.nextCommaOn(preMatchSaveString); // Remove Checked

        }

        // Defines a toast (pop-up) to be used when a field is left unfilled
        Toast unfilledMessage = new Toast(this);
        unfilledMessage.setDuration(Toast.LENGTH_SHORT);

        String finalCompetitionString = competitionString;
        saveButton.setOnClickListener((l) -> {
            // Check if all fields are full
//            findViewById(R.id.scroll_view);
            String response = "";

            if(scoutingApp.getData(scoutName).isEmpty()){
                response = getResources().getString(R.string.prompt_scout_name) + " " + getResources().getString(R.string.is_empty_identifier);
            }else if(scoutingApp.getData(matchNumber).isEmpty()){
                response = getResources().getString(R.string.prompt_match_number) + " " + getResources().getString(R.string.is_empty_identifier);
            }else if(scoutingApp.getData(teamNumber).isEmpty()){
                response = getResources().getString(R.string.prompt_team_number) + " " + getResources().getString(R.string.is_empty_identifier);
            }else if(scoutingApp.getData(teamColorRadioGroup).isEmpty()){
                response = "Please choose a team color";
            }else{
                // Utilizes "savestrings"
                Intent i = new Intent(this, activityAutonomous.class);
                String preMatchInfo = "";
                preMatchInfo += finalCompetitionString + ","; //TODO: Add competition
                preMatchInfo += scoutingApp.DATA_VERSION + ",";
                preMatchInfo += scoutingApp.stripText(scoutingApp.getData(scoutName), scoutingApp.DELIMITER_AND_WHITESPACE) + ",";
                preMatchInfo += scoutingApp.stripText(scoutingApp.getData(teamNumber)) + ",";
                preMatchInfo += scoutingApp.stripText(scoutingApp.getData(teamColorRadioGroup)) + ",";
                preMatchInfo += scoutingApp.stripText(scoutingApp.getData(matchNumber)) + ",";
                preMatchInfo += scoutingApp.stripText(scoutingApp.getData(preloadedFuel)) + ",";

                i.putExtra("preMatch", preMatchInfo);
                i.putExtra("auto", autoSaveString);
                i.putExtra("teleOp", teleOpSaveString);
                i.putExtra("postMatch", postMatchSaveString);

                this.startActivity(i);
            }

            if(!response.isBlank()){
                unfilledMessage.setText(response);
                unfilledMessage.show();
            }
        });

        backButton.setOnClickListener((l)->{
           Intent i = new Intent(this, ActivityCompetitionSelection.class);
           i.putExtra("chooseNewCompetition", true);
           this.startActivity(i);
        });

    }
}