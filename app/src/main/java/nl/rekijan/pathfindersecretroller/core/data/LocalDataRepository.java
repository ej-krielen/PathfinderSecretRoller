package nl.rekijan.pathfindersecretroller.core.data;

import static nl.rekijan.pathfindersecretroller.app.AppConstants.GSON_TAG_LOCAL_PLAYERS_BACKUP;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.GSON_TAG_MY_PLAYER;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.GSON_TAG_PLAYER_LIST;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.GSON_TAG_SKILL_LIST;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.SHARED_PREF_TAG;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.core.model.PlayerModel;
import nl.rekijan.pathfindersecretroller.core.model.SkillModel;

/**
 * Owns the data that lives only on this device: the master skill list, the players, and this
 * device's own player profile. Screens read and change the data through this class and show it
 * with their own adapters.
 * <p>
 * Every change made through this class notifies the {@link PlayerDataListener}s, so screens can
 * refresh themselves. Changing a player object directly (e.g. renaming it) does not; call
 * {@link #notifyPlayersChanged()} after such a change.
 * <p>
 * Stored as Gson JSON in SharedPreferences under the same keys as before, so data saved by older
 * app versions keeps loading.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 28-9-2026
 */
public class LocalDataRepository {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Callback interface
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Callback interface for player data changes. */
    public interface PlayerDataListener {
        void onPlayerDataChanged();
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private final Context mContext;
    private final ArrayList<SkillModel> mSkills = new ArrayList<>();
    private final ArrayList<PlayerModel> mPlayers = new ArrayList<>();
    private final List<PlayerDataListener> mPlayerDataListeners = new ArrayList<>();

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constructor
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public LocalDataRepository(@NonNull Context context) {
        mContext = context.getApplicationContext();
        loadSkills();
        // After the skills, because default players get the master skills
        loadPlayers();
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Skills
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * @return The live master skill list. Changes to it are kept in memory; call
     * {@link #save()} to store them.
     */
    @NonNull
    public ArrayList<SkillModel> getSkills() {
        return mSkills;
    }

    /**
     * Adds a skill to the end of the master skill list.
     *
     * @param skill The skill to add.
     */
    public void addSkill(@NonNull SkillModel skill) {
        mSkills.add(skill);
    }

    /**
     * Removes the skill at the given position, if that position exists.
     *
     * @param position The index of the skill to remove.
     */
    public void removeSkill(int position) {
        if (position >= 0 && position < mSkills.size()) {
            mSkills.remove(position);
        }
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Players
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * @return The live player list. Manual players are always at the front, so their positions
     * don't shift when session players come and go.
     */
    @NonNull
    public ArrayList<PlayerModel> getPlayers() {
        return mPlayers;
    }

    /**
     * Adds a player. A manual player goes right after the other manual players; any other player
     * goes at the end.
     *
     * @param player The player to add.
     */
    public void addPlayer(@NonNull PlayerModel player) {
        if (player.isManual()) {
            int index = 0;
            while (index < mPlayers.size() && mPlayers.get(index).isManual()) {
                index++;
            }
            mPlayers.add(index, player);
        } else {
            mPlayers.add(player);
        }
        notifyPlayersChanged();
    }

    /**
     * Removes the player at the given position, if that position exists.
     *
     * @param position The index of the player to remove.
     */
    public void removePlayer(int position) {
        if (position >= 0 && position < mPlayers.size()) {
            mPlayers.remove(position);
            notifyPlayersChanged();
        }
    }

    /**
     * Removes every player except the manual ones, right before a new session loads its players.
     * Manual players stay in the list, so the GM keeps the players who don't use the app.
     */
    public void clearNonManualPlayers() {
        ArrayList<PlayerModel> keep = new ArrayList<>();
        for (PlayerModel p : mPlayers) {
            if (p.isManual()) {
                keep.add(p);
            }
        }
        replacePlayers(keep);
        notifyPlayersChanged();
    }

    /**
     * Replaces the session players with the given list from the live session listener. Manual
     * players come first and are kept as they are, which keeps their positions stable, because the
     * edit screens work on a list position.
     *
     * @param sessionPlayers The current players of the session, as received from Firestore.
     */
    public void applySessionPlayers(@NonNull List<PlayerModel> sessionPlayers) {
        ArrayList<PlayerModel> merged = new ArrayList<>();
        for (PlayerModel existing : mPlayers) {
            if (existing.isManual()) {
                merged.add(existing);
            }
        }
        for (PlayerModel sessionPlayer : sessionPlayers) {
            // Never trust the flag for players that came from Firestore
            sessionPlayer.setManual(false);
            merged.add(sessionPlayer);
        }
        replacePlayers(merged);
        save();
        notifyPlayersChanged();
    }

    /** Stores a copy of the current (local) players so they survive a session. */
    public void backupLocalPlayers() {
        prefs().edit().putString(GSON_TAG_LOCAL_PLAYERS_BACKUP, new Gson().toJson(mPlayers)).apply();
    }

    /**
     * Puts the backed-up local players back and removes the backup. Manual players are not taken
     * from the backup but from the current list, because they may have been added, edited or
     * removed during the session. They are listed first.
     *
     * @return True if a backup was restored, false if there was none.
     */
    public boolean restoreLocalPlayers() {
        String json = prefs().getString(GSON_TAG_LOCAL_PLAYERS_BACKUP, null);
        if (json == null) {
            return false;
        }
        ArrayList<PlayerModel> backup = new Gson().fromJson(json, playerListType());
        if (backup == null) {
            return false;
        }

        ArrayList<PlayerModel> restored = new ArrayList<>();
        for (PlayerModel current : mPlayers) {
            if (current.isManual()) {
                restored.add(current);
            }
        }
        for (PlayerModel saved : backup) {
            if (!saved.isManual()) {
                restored.add(saved);
            }
        }

        replacePlayers(restored);
        prefs().edit().remove(GSON_TAG_LOCAL_PLAYERS_BACKUP).apply();
        save();
        notifyPlayersChanged();
        return true;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Own player profile
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Load this device's own player profile (name + skills), or null if the player hasn't filled
     * one in yet.
     *
     * @return The PlayerModel of the local player, or null.
     */
    @Nullable
    public PlayerModel getMyPlayer() {
        String json = prefs().getString(GSON_TAG_MY_PLAYER, null);
        return json != null ? new Gson().fromJson(json, PlayerModel.class) : null;
    }

    /**
     * Save this device's own player profile locally.
     *
     * @param player The PlayerModel to save.
     */
    public void saveMyPlayer(@NonNull PlayerModel player) {
        prefs().edit().putString(GSON_TAG_MY_PLAYER, new Gson().toJson(player)).apply();
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Saving and listeners
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Stores the master skill list and the player list. */
    public void save() {
        Gson gson = new Gson();
        prefs().edit()
                .putString(GSON_TAG_SKILL_LIST, gson.toJson(mSkills))
                .putString(GSON_TAG_PLAYER_LIST, gson.toJson(mPlayers))
                .apply();
    }

    public void addPlayerDataListener(@NonNull PlayerDataListener listener) {
        mPlayerDataListeners.add(listener);
    }

    public void removePlayerDataListener(@NonNull PlayerDataListener listener) {
        mPlayerDataListeners.remove(listener);
    }

    /**
     * Tells all listeners that the player data changed. Called automatically by the methods of
     * this class; call it yourself after changing a player object directly.
     */
    public void notifyPlayersChanged() {
        for (PlayerDataListener listener : new ArrayList<>(mPlayerDataListeners)) {
            listener.onPlayerDataChanged();
        }
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Loads the saved skills, or the default skills when nothing has been saved yet. */
    private void loadSkills() {
        String json = prefs().getString(GSON_TAG_SKILL_LIST, null);
        Type type = new TypeToken<ArrayList<SkillModel>>() {
        }.getType();
        ArrayList<SkillModel> saved = new Gson().fromJson(json, type);
        if (saved != null) {
            mSkills.addAll(saved);
            return;
        }
        // Skills that have secret rolls you will often need to roll for
        int[] defaults = {
                R.string.default_skill_perception,
                R.string.default_skill_arcana,
                R.string.default_skill_crafting,
                R.string.default_skill_deception,
                R.string.default_skill_nature,
                R.string.default_skill_occultism,
                R.string.default_skill_religion,
                R.string.default_skill_society,
                R.string.default_skill_stealth
        };
        for (int nameRes : defaults) {
            mSkills.add(new SkillModel(mContext.getString(nameRes)));
        }
    }

    /** Loads the saved players, or four default players with the master skills. */
    private void loadPlayers() {
        String json = prefs().getString(GSON_TAG_PLAYER_LIST, null);
        ArrayList<PlayerModel> saved = new Gson().fromJson(json, playerListType());
        if (saved != null) {
            mPlayers.addAll(saved);
            return;
        }
        for (int i = 1; i <= 4; i++) {
            PlayerModel player = new PlayerModel("Player " + i);
            for (SkillModel s : mSkills) {
                player.getSkillModels().add(new SkillModel(s.getName()));
            }
            mPlayers.add(player);
        }
    }

    /** Swaps the contents of the player list, keeping the same list object. */
    private void replacePlayers(@NonNull List<PlayerModel> players) {
        mPlayers.clear();
        mPlayers.addAll(players);
    }

    private Type playerListType() {
        return new TypeToken<ArrayList<PlayerModel>>() {
        }.getType();
    }

    private SharedPreferences prefs() {
        return mContext.getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE);
    }
}