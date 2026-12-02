package com.example.roboticsscoutingmatchapp;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Shows a list of matches in a RecyclerView: one row (item_match_history.xml) per match.
 */
public class MatchHistoryAdapter extends RecyclerView.Adapter<MatchHistoryAdapter.ViewHolder> {

    /** What to do when a row is tapped. The activity decides; the adapter just reports it. */
    public interface OnMatchClickListener {
        void onMatchClick(MatchData match);
    }

    private List<MatchData> matches = new ArrayList<>();
    private final OnMatchClickListener listener;

    public MatchHistoryAdapter(OnMatchClickListener listener) {
        this.listener = listener;
    }

    /** Replaces the list and redraws it. */
    public void updateData(List<MatchData> newMatches) {
        this.matches = newMatches;
        notifyDataSetChanged();
    }

    /** How many rows the list has. */
    @Override
    public int getItemCount() {
        return matches.size();
    }

    /** Builds a new, empty row. RecyclerView only calls this for the few rows that fit on screen. */
    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_match_history, parent, false);
        return new ViewHolder(view);
    }

    /** Fills a row (new or recycled) with the match at this position. */
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        MatchData match = matches.get(position);

        holder.matchNum.setText("M #" + match.matchNum);
        holder.scoreSummary.setText(String.format(Locale.getDefault(), "Auto: %d | Tele: %d",
                match.getCalculatedAutoScoredWhole(),
                match.getCalculatedTeleopScoredWhole()));
        holder.hangStatus.setText("Climb: " + match.hangStatus);
        holder.scouterName.setText(match.scout);

        holder.itemView.setOnClickListener(v -> listener.onMatchClick(match));
    }

    /** Holds one row's views, so findViewById runs once per row instead of every time it's filled. */
    public static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView matchNum, scoreSummary, hangStatus, scouterName;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            matchNum = itemView.findViewById(R.id.match_num_text);
            scoreSummary = itemView.findViewById(R.id.score_summary_text);
            hangStatus = itemView.findViewById(R.id.hang_status_text);
            scouterName = itemView.findViewById(R.id.scout_name_text);
        }
    }
}
