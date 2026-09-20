package nl.rekijan.pathfindersecretroller.ui.adapter;

import static nl.rekijan.pathfindersecretroller.utilities.ContextUtils.findActivity;

import android.app.Activity;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.cardview.widget.CardView;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import nl.rekijan.pathfindersecretroller.AppExtension;
import nl.rekijan.pathfindersecretroller.MainActivity;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.models.PlayerModel;
import nl.rekijan.pathfindersecretroller.ui.fragments.EditPlayerFragment;
import nl.rekijan.pathfindersecretroller.ui.fragments.ViewPlayerFragment;

/**
 * Custom RecyclerView.Adapter for the PlayerModel class.
 *
 * @author Erik-Jan Krielen ej.krielen@gmail.com
 * @see AppExtension
 * @since 3-3-2019
 */
public class PlayerAdapter extends RecyclerView.Adapter<PlayerAdapter.PlayerViewHolder> {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private ArrayList<PlayerModel> mPlayers = new ArrayList<>();

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Adds a single player to the list and notifies the adapter.
     *
     * @param player The player to add.
     */
    public void add(PlayerModel player) {
        mPlayers.add(player);
        notifyItemInserted(mPlayers.size() - 1);
    }

    /**
     * Adds a list of players to the existing list and notifies the adapter.
     *
     * @param players The players to add.
     */
    public void addAll(List<PlayerModel> players) {
        int startPos = mPlayers.size();
        mPlayers.addAll(players);
        notifyItemRangeInserted(startPos, players.size());
    }

    /**
     * Remove all players, e.g. right before loading a fresh session.
     */
    public void clear() {
        int size = mPlayers.size();
        if (size > 0) {
            mPlayers.clear();
            notifyItemRangeRemoved(0, size);
        }
    }

    /**
     * Removes a player at a specific position and notifies the adapter.
     *
     * @param position The index of the player to remove.
     */
    public void remove(int position) {
        if (position >= 0 && position < mPlayers.size()) {
            mPlayers.remove(position);
            notifyItemRemoved(position);
        }
    }

    /**
     * Removes a specific player from the list and notifies the adapter.
     *
     * @param player The player object to remove.
     */
    public void remove(PlayerModel player) {
        int index = mPlayers.indexOf(player);
        if (index != -1) {
            remove(index);
        }
    }

    /**
     * Returns the current list of players.
     *
     * @return An ArrayList of PlayerModel.
     */
    public ArrayList<PlayerModel> getPlayers() {
        return mPlayers;
    }

    /**
     * Replaces the current player list and refreshes the adapter.
     *
     * @param newPlayers The new list of players.
     */
    public void setPlayers(List<PlayerModel> newPlayers) {
        mPlayers = new ArrayList<>(newPlayers);
        notifyDataSetChanged();
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Override methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    @Override
    public int getItemCount() {
        return mPlayers.size();
    }

    @NonNull
    @Override
    public PlayerViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.card_player, parent, false);
        return new PlayerViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull PlayerViewHolder holder, final int position) {
        final PlayerModel player = mPlayers.get(position);

        String displayName = player.isManual()
                ? player.getName() + " " + holder.itemView.getContext().getString(R.string.player_manual_suffix)
                : player.getName();
        holder.playerNameTextView.setText(displayName);

        Activity activity = findActivity(holder.itemView.getContext());
        boolean sessionActive = activity instanceof MainActivity
                && ((AppExtension) activity.getApplicationContext()).getCurrentSessionCode() != null;
        // Players who joined the session are view-only; manual players stay editable
        boolean viewOnly = sessionActive && !player.isManual();
        holder.editPlayerButton.setText(viewOnly ? R.string.button_view : R.string.button_edit);

        holder.editPlayerButton.setOnClickListener(v -> {
            Activity clickActivity = findActivity(v.getContext());
            if (!(clickActivity instanceof MainActivity)) {
                Log.w("PlayerAdapter", "Host activity is not MainActivity: " +
                        (clickActivity == null ? "null" : clickActivity.getClass().getSimpleName()));
                return;
            }

            int pos = holder.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) {
                return;
            }

            AppExtension app = (AppExtension) clickActivity.getApplicationContext();
            boolean viewOnlyNow = app.getCurrentSessionCode() != null && !mPlayers.get(pos).isManual();
            Fragment target = viewOnlyNow
                    ? ViewPlayerFragment.newInstance(pos)
                    : EditPlayerFragment.newInstance(pos);
            ((MainActivity) clickActivity).replaceFragment(target);
        });
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Public helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** ViewHolder for player rows. */
    public static class PlayerViewHolder extends RecyclerView.ViewHolder {
        final CardView playerCardView;
        final TextView playerNameTextView;
        final Button editPlayerButton;

        PlayerViewHolder(View itemView) {
            super(itemView);
            playerCardView = itemView.findViewById(R.id.player_cardView);
            playerNameTextView = itemView.findViewById(R.id.player_name_textView);
            editPlayerButton = itemView.findViewById(R.id.edit_player_button);
        }
    }
}