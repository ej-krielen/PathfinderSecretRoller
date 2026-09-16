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
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import nl.rekijan.pathfindersecretroller.AppExtension;
import nl.rekijan.pathfindersecretroller.MainActivity;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.models.PlayerModel;
import nl.rekijan.pathfindersecretroller.ui.fragments.EditPlayerFragment;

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
     * Updates the player list using DiffUtil for better performance and animations.
     *
     * @param newPlayers The new list of players.
     */
    public void setPlayers(List<PlayerModel> newPlayers) {
        DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return mPlayers.size();
            }

            @Override
            public int getNewListSize() {
                return newPlayers.size();
            }

            @Override
            public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                return mPlayers.get(oldItemPosition).getName().equals(newPlayers.get(newItemPosition).getName());
            }

            @Override
            public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                PlayerModel oldP = mPlayers.get(oldItemPosition);
                PlayerModel newP = newPlayers.get(newItemPosition);
                return oldP.getName().equals(newP.getName()) &&
                        oldP.getSkillModels().size() == newP.getSkillModels().size();
            }
        });
        this.mPlayers = new ArrayList<>(newPlayers);
        diffResult.dispatchUpdatesTo(this);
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