package nl.rekijan.pathfindersecretroller.core.data;

import static nl.rekijan.pathfindersecretroller.app.AppConstants.GSON_TAG_LOCAL_PLAYERS_BACKUP;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.GSON_TAG_MY_PLAYER;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.GSON_TAG_PLAYER_LIST;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.GSON_TAG_SKILL_LIST;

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
import nl.rekijan.pathfindersecretroller.core.model.SavesAndSpellAttack;
import nl.rekijan.pathfindersecretroller.core.model.SkillModel;

/**
 * Owns the data of the active profile that lives only on this device: the master skill list, the
 * players, and the profile's own player character. Screens read and change the data through this
 * class and show it with their own adapters.
 * <p>
 * Every change made through this class notifies the {@link PlayerDataListener}s, so screens can
 * refresh themselves. Changing a player object directly (e.g. renaming it) does not; call
 * {@link #notifyPlayersChanged()} after such a change.
 * <p>
 * Stored as Gson JSON in the active profile's SharedPreferences file, under the same keys older
 * app versions used in the global file (see {@link ProfileStore}). After switching profile, call
 * {@link #reload()}.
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
    /// Constants
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private static final String KEY_SAVES_EXPANDED = "saves_section_expanded";
    private static final String KEY_SPELL_ATTACK_AC = "spell_attack_ac";

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private final Context mContext;
    private final ProfileStore mProfiles;
    private final ArrayList<SkillModel> mSkills = new ArrayList<>();
    private final ArrayList<PlayerModel> mPlayers = new ArrayList<>();
    private final List<PlayerDataListener> mPlayerDataListeners = new ArrayList<>();

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constructor
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public LocalDataRepository(@NonNull Context context, @NonNull ProfileStore profiles) {
        mContext = context.getApplicationContext();
        mProfiles = profiles;
        loadAll();
    }

    /**
     * Loads the data of the (newly) active profile, keeping the same list objects, and tells the
     * listeners. Call this after switching profile, once the session listener of the previous
     * profile has been removed, so no late update lands in the new profile.
     */
    public void reload() {
        loadAll();
        notifyPlayersChanged();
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
            SavesAndSpellAttack.normalize(sessionPlayer.getSkillModels());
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
                SavesAndSpellAttack.normalize(saved.getSkillModels());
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
    /// Own player character (player profiles)
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Load this profile's own player character (name + skills), or null if the player hasn't
     * filled one in yet.
     *
     * @return The PlayerModel of the local player, or null.
     */
    @Nullable
    public PlayerModel getMyPlayer() {
        String json = prefs().getString(GSON_TAG_MY_PLAYER, null);
        PlayerModel player = json != null ? new Gson().fromJson(json, PlayerModel.class) : null;
        if (player != null) {
            SavesAndSpellAttack.normalize(player.getSkillModels());
        }
        return player;
    }

    /**
     * Save this profile's own player character locally.
     *
     * @param player The PlayerModel to save.
     */
    public void saveMyPlayer(@NonNull PlayerModel player) {
        prefs().edit().putString(GSON_TAG_MY_PLAYER, new Gson().toJson(player)).apply();
    }

    /** @return The session code this player profile last sent its character to, or null. */
    @Nullable
    public String getPlayerLastSessionCode() {
        return prefs().getString(ProfileStore.KEY_PLAYER_LAST_CODE, null);
    }

    public void setPlayerLastSessionCode(@NonNull String code) {
        prefs().edit().putString(ProfileStore.KEY_PLAYER_LAST_CODE, code).apply();
    }

    /**
     * Forgets the player's last session code, but only if it is the given one. Used when that
     * session turned out to be gone, so the field isn't pre-filled with a dead code.
     */
    public void forgetPlayerLastSessionCode(@NonNull String code) {
        if (code.equals(getPlayerLastSessionCode())) {
            prefs().edit().remove(ProfileStore.KEY_PLAYER_LAST_CODE).apply();
        }
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Saves and spell attack
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** @return Whether this profile has the saves and spell attack section open. */
    public boolean isSavesSectionExpanded() {
        return prefs().getBoolean(KEY_SAVES_EXPANDED, false);
    }

    public void setSavesSectionExpanded(boolean expanded) {
        prefs().edit().putBoolean(KEY_SAVES_EXPANDED, expanded).apply();
    }

    /** @return The last AC used for a spell attack, or 0 if none was entered yet. */
    public int getSpellAttackAc() {
        return prefs().getInt(KEY_SPELL_ATTACK_AC, 0);
    }

    public void setSpellAttackAc(int ac) {
        prefs().edit().putInt(KEY_SPELL_ATTACK_AC, ac).apply();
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
    private void loadAll() {
        mSkills.clear();
        mPlayers.clear();
        loadSkills();
        // After the skills, because default players get the master skills
        loadPlayers();
    }

    /** Loads the saved skills, or the default skills when nothing has been saved yet. */
    private void loadSkills() {
        String json = prefs().getString(GSON_TAG_SKILL_LIST, null);
        Type type = new TypeToken<ArrayList<SkillModel>>() {
        }.getType();
        ArrayList<SkillModel> saved = new Gson().fromJson(json, type);
        if (saved != null) {
            mSkills.addAll(saved);
            // A save or spell attack added by hand now lives in its own section
            mSkills.removeIf(s -> SavesAndSpellAttack.isReserved(s.getName()));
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

    /**
     * Loads the saved players. A new GM profile starts with four default players with the master
     * skills; a player profile starts empty, since it has no player list.
     */
    private void loadPlayers() {
        String json = prefs().getString(GSON_TAG_PLAYER_LIST, null);
        ArrayList<PlayerModel> saved = new Gson().fromJson(json, playerListType());
        if (saved != null) {
            for (PlayerModel p : saved) {
                SavesAndSpellAttack.normalize(p.getSkillModels());
            }
            mPlayers.addAll(saved);
            return;
        }
        if (!mProfiles.isActiveGm()) {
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

    /** The active profile's file; looked up on every call, so a profile switch takes effect at once. */
    private SharedPreferences prefs() {
        return mProfiles.activePrefs();
    }
}
