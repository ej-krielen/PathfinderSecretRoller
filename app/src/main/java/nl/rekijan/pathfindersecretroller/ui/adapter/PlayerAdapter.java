package nl.rekijan.pathfindersecretroller.ui.adapter;

import static nl.rekijan.pathfindersecretroller.utilities.ContextUtils.findActivity;

import android.app.Activity;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.cardview.widget.CardView;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import nl.rekijan.pathfindersecretroller.AppExtension;
import nl.rekijan.pathfindersecretroller.MainActivity;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.models.PlayerModel;
import nl.rekijan.pathfindersecretroller.ui.fragments.EditPlayerFragment;

/**
 * Custom RecyclerView.Adapter for the PlayerModel class
 *
 * @see AppExtension
 * @author Erik-Jan Krielen ej.krielen@gmail.com
 * @since 3-3-2019
 */
public class PlayerAdapter extends RecyclerView.Adapter<PlayerAdapter.SkillViewHolder> {

    private ArrayList<PlayerModel> players = new ArrayList<>();

    public void add(PlayerModel player) { players.add(player); }

    public void addAll(List<PlayerModel> players) {
        this.players.addAll(players);
    }

    /** Remove all players, e.g. right before loading a fresh session. */
    public void clear() {
        players.clear();
        notifyDataSetChanged();
    }

    public void remove(int position) {
        if (players.size() > position) {
            players.remove(position);
        }
        notifyDataSetChanged();
    }

    public void remove(PlayerModel player) {
        for (int i = 0; i < players.size(); i++) {
            if (players.get(i) == player) {
                remove(i);
            }
        }
    }

    public ArrayList<PlayerModel> getList() {
        return players;
    }

    @Override
    public int getItemCount() {
        return players.size();
    }

    /* ViewHolder region */
    public static class SkillViewHolder extends RecyclerView.ViewHolder {
        CardView playerCardView;
        TextView playerNameTextView;
        Button editPlayerButton;

        SkillViewHolder(View itemView) {
            super(itemView);
            playerCardView = itemView.findViewById(R.id.player_cardView);
            playerNameTextView = itemView.findViewById(R.id.player_name_textView);
            editPlayerButton = itemView.findViewById(R.id.edit_player_button);
        }
    }
    /* End of Viewholder region */

    @NonNull
    @Override
    public SkillViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.card_player, parent, false);
        return new SkillViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull PlayerAdapter.SkillViewHolder holder, final int position) {
        final PlayerModel player = players.get(position);
        holder.playerNameTextView.setText(player.getName());

        holder.editPlayerButton.setOnClickListener(v -> {
            Activity activity = findActivity(v.getContext());
            if (!(activity instanceof MainActivity)) {
                Log.w("PlayerAdapter", "Host activity is not MainActivity: " +
                        (activity == null ? "null" : activity.getClass().getSimpleName()));
                return;
            }

            AppExtension app = (AppExtension) activity.getApplicationContext();
            if (app.getCurrentSessionCode() != null) {
                Toast.makeText(app, R.string.error_edit_player_during_session, Toast.LENGTH_LONG).show();
                return;
            }

            int pos = holder.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_POSITION) {
                ((MainActivity) activity).replaceFragment(EditPlayerFragment.newInstance(pos));
            }
        });
    }
}