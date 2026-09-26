package nl.rekijan.pathfindersecretroller;

import static nl.rekijan.pathfindersecretroller.AppConstants.GSON_TAG_LOCAL_PLAYERS_BACKUP;
import static nl.rekijan.pathfindersecretroller.AppConstants.GSON_TAG_MY_PLAYER;
import static nl.rekijan.pathfindersecretroller.AppConstants.GSON_TAG_PLAYER_LIST;
import static nl.rekijan.pathfindersecretroller.AppConstants.GSON_TAG_SKILL_LIST;
import static nl.rekijan.pathfindersecretroller.AppConstants.PREF_LAST_SESSION_CODE;
import static nl.rekijan.pathfindersecretroller.AppConstants.SHARED_PREF_TAG;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import android.widget.Toast;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

import nl.rekijan.pathfindersecretroller.data.AppPreferences;
import nl.rekijan.pathfindersecretroller.data.SessionRepository;
import nl.rekijan.pathfindersecretroller.models.PlayerModel;
import nl.rekijan.pathfindersecretroller.models.SkillModel;
import nl.rekijan.pathfindersecretroller.ui.adapter.PlayerAdapter;
import nl.rekijan.pathfindersecretroller.ui.adapter.SkillListAdapter;

/**
 * Class for methods and variables that need to be app-wide.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 3-3-2019
 */
public class AppExtension extends Application {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private SkillListAdapter mSkillListAdapter;
    private PlayerAdapter mPlayerAdapter;
    private FirebaseAuth mAuth;
    private String mTitle;
    private boolean mShowBackNavigation;
    private SessionRepository mSessionRepository;
    private ListenerRegistration mSessionListener;
    private AppPreferences mPreferences;
    private final List<PlayerDataListener> mPlayerDataListeners = new ArrayList<>();
    private SessionManager mSessionManager;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Callback interface
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Callback interface for player data changes. */
    public interface PlayerDataListener {
        void onPlayerDataChanged();
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Session listener
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Attaches a live players listener for the given session, so player
     * updates keep arriving no matter which screen the GM is currently on.
     * Any previous listener is detached first.
     *
     * @param sessionCode The code of the session to listen to.
     */
    public void attachSessionListener(String sessionCode) {
        detachSessionListener();

        mSessionListener = mSessionRepository.listenToPlayers(sessionCode, new SessionRepository.PlayersUpdateListener() {
            @Override
            public void onPlayersUpdated(List<PlayerModel> players) {
                // Manual players come first and are kept as they are; the players who joined the
                // session replace the previous session players. Manual players first keeps their
                // positions stable, because the edit screens work on a list position.
                ArrayList<PlayerModel> merged = new ArrayList<>();
                for (PlayerModel existing : getPlayerAdapter().getPlayers()) {
                    if (existing.isManual()) {
                        merged.add(existing);
                    }
                }
                for (PlayerModel sessionPlayer : players) {
                    // Never trust the flag for players that came from Firestore
                    sessionPlayer.setManual(false);
                    merged.add(sessionPlayer);
                }
                getPlayerAdapter().setPlayers(merged);
                saveData();
                notifyPlayerDataChanged();
            }

            @Override
            public void onError (FirebaseFirestoreException error) {
                Log.w("AppExtension", "session listener error for " + sessionCode + ": " + error.getCode(), error);
            }
        });
    }

    /** Detaches the live players listener, if one is attached. */
    public void detachSessionListener() {
        if (mSessionListener != null) {
            mSessionListener.remove();
            mSessionListener = null;
        }
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Player data listeners
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Adds a listener for player data changes.
     *
     * @param listener The listener to add.
     */
    public void addPlayerDataListener(PlayerDataListener listener) {
        mPlayerDataListeners.add(listener);
    }

    /**
     * Removes a listener for player data changes.
     *
     * @param listener The listener to remove.
     */
    public void removePlayerDataListener(PlayerDataListener listener) {
        mPlayerDataListeners.remove(listener);
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Save and load data
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Saves skill and player list data to SharedPreferences. */
    public void saveData() {
        SharedPreferences sharedPreferences = this.getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();

        Gson gsonSkillList = new Gson();
        ArrayList<SkillModel> skills = mSkillListAdapter.getSkills();
        String jsonSkillList = gsonSkillList.toJson(skills);
        editor.putString(GSON_TAG_SKILL_LIST, jsonSkillList);

        Gson gsonPlayerList = new Gson();
        ArrayList<PlayerModel> players = mPlayerAdapter.getPlayers();
        String jsonPlayerList = gsonPlayerList.toJson(players);
        editor.putString(GSON_TAG_PLAYER_LIST, jsonPlayerList);

        editor.apply();
    }

    /**
     * Load this device's own player profile (name + skills), or null if
     * the player hasn't filled one in yet.
     *
     * @return The PlayerModel of the local player, or null.
     */
    public PlayerModel getMyPlayer() {
        SharedPreferences sharedPreferences = this.getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE);
        Gson gson = new Gson();
        String json = sharedPreferences.getString(GSON_TAG_MY_PLAYER, null);
        return json != null ? gson.fromJson(json, PlayerModel.class) : null;
    }

    /**
     * Save this device's own player profile locally.
     *
     * @param player The PlayerModel to save.
     */
    public void saveMyPlayer(PlayerModel player) {
        SharedPreferences sharedPreferences = this.getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString(GSON_TAG_MY_PLAYER, new Gson().toJson(player));
        editor.apply();
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Override methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    @Override
    public void onCreate() {
        super.onCreate();
        AppCheckInstaller.install(this);
        mSkillListAdapter = new SkillListAdapter();
        mPlayerAdapter = new PlayerAdapter();
        mShowBackNavigation = false;
        mPreferences = new AppPreferences(this);
        initializeData();
        initializeFirebaseAuth();
        mSessionRepository = new SessionRepository();
        mSessionManager = new SessionManager(this, mSessionRepository);

        String activeSessionCode = getCurrentSessionCode();
        if (activeSessionCode != null) {
            attachSessionListener(activeSessionCode);
            verifyActiveSession(activeSessionCode);
        }
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * If data has been saved from previous usage use that, otherwise use default data.
     */
    private void initializeData() {
        SharedPreferences sharedPreferences = this.getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE);
        Gson gsonSkillList = new Gson();
        String jsonSkillList = sharedPreferences.getString(GSON_TAG_SKILL_LIST, null);
        Type typeSkill = new TypeToken<ArrayList<SkillModel>>() {
        }.getType();
        ArrayList<SkillModel> skills;
        skills = gsonSkillList.fromJson(jsonSkillList, typeSkill);
        if (skills != null) {
            getSkillAdapter().addAll(skills);
        } else {
            //Skills that have secret rolls you will often need to roll for
            getSkillAdapter().add(new SkillModel(getString(R.string.default_skill_perception)));
            getSkillAdapter().add(new SkillModel(getString(R.string.default_skill_arcana)));
            getSkillAdapter().add(new SkillModel(getString(R.string.default_skill_crafting)));
            getSkillAdapter().add(new SkillModel(getString(R.string.default_skill_deception)));
            getSkillAdapter().add(new SkillModel(getString(R.string.default_skill_nature)));
            getSkillAdapter().add(new SkillModel(getString(R.string.default_skill_occultism)));
            getSkillAdapter().add(new SkillModel(getString(R.string.default_skill_religion)));
            getSkillAdapter().add(new SkillModel(getString(R.string.default_skill_society)));
            getSkillAdapter().add(new SkillModel(getString(R.string.default_skill_stealth)));
        }

        Gson gsonPlayerList = new Gson();
        String jsonPlayerList = sharedPreferences.getString(GSON_TAG_PLAYER_LIST, null);
        Type typePlayer = new TypeToken<ArrayList<PlayerModel>>() {
        }.getType();
        ArrayList<PlayerModel> players;
        players = gsonPlayerList.fromJson(jsonPlayerList, typePlayer);
        if (players != null) {
            getPlayerAdapter().addAll(players);
        } else {
            //Default to making 4 PCs
            getPlayerAdapter().add(new PlayerModel("Player 1"));
            getPlayerAdapter().add(new PlayerModel("Player 2"));
            getPlayerAdapter().add(new PlayerModel("Player 3"));
            getPlayerAdapter().add(new PlayerModel("Player 4"));

            for (PlayerModel p : getPlayerAdapter().getPlayers()) {
                for (SkillModel s : getSkillAdapter().getSkills()) {
                    p.getSkillModels().add(new SkillModel(s.getName()));
                }
            }
        }
    }

    /**
     * Sign in anonymously if there is no existing Firebase session.
     * Firebase remembers the signed-in user locally between app launches,
     * so this only actually creates a new account the very first time.
     */
    private void initializeFirebaseAuth() {
        mAuth = FirebaseAuth.getInstance();
        if (mAuth.getCurrentUser() == null) {
            mAuth.signInAnonymously()
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            FirebaseUser user = mAuth.getCurrentUser();
                            Log.d("AppExtension", "signInAnonymously:success uid=" +
                                    (user != null ? user.getUid() : "null"));
                        } else {
                            Log.w("AppExtension", "signInAnonymously:failure", task.getException());
                        }
                    });
        }
    }

    /**
     * Notifies all registered listeners that player data has changed.
     */
    private void notifyPlayerDataChanged() {
        for (PlayerDataListener listener : new ArrayList<>(mPlayerDataListeners)) {
            listener.onPlayerDataChanged();
        }
    }

    /** Stores a copy of the current (local) players so they survive a session. */
    public void backupLocalPlayers() {
        SharedPreferences sharedPreferences = this.getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE);
        String json = new Gson().toJson(mPlayerAdapter.getPlayers());
        sharedPreferences.edit().putString(GSON_TAG_LOCAL_PLAYERS_BACKUP, json).apply();
    }

    /**
     * Removes every player except the manual ones, right before a new session loads its players.
     * Manual players stay in the list, so the GM keeps the players who don't use the app.
     */
    public void clearNonManualPlayers() {
        ArrayList<PlayerModel> keep = new ArrayList<>();
        for (PlayerModel p : mPlayerAdapter.getPlayers()) {
            if (p.isManual()) {
                keep.add(p);
            }
        }
        mPlayerAdapter.setPlayers(keep);
    }

    /**
     * Puts the backed-up local players back and removes the backup. Manual players are not taken
     * from the backup but from the current list, because they may have been added, edited or
     * removed during the session. They are listed first.
     *
     * @return True if a backup was restored, false if there was none.
     */
    public boolean restoreLocalPlayers() {
        SharedPreferences sharedPreferences = this.getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE);
        String json = sharedPreferences.getString(GSON_TAG_LOCAL_PLAYERS_BACKUP, null);
        if (json == null) {
            return false;
        }
        Type type = new TypeToken<ArrayList<PlayerModel>>() {
        }.getType();
        ArrayList<PlayerModel> backup = new Gson().fromJson(json, type);
        if (backup == null) {
            return false;
        }

        ArrayList<PlayerModel> restored = new ArrayList<>();
        for (PlayerModel current : mPlayerAdapter.getPlayers()) {
            if (current.isManual()) {
                restored.add(current);
            }
        }
        for (PlayerModel saved : backup) {
            if (!saved.isManual()) {
                restored.add(saved);
            }
        }

        mPlayerAdapter.setPlayers(restored);
        sharedPreferences.edit().remove(GSON_TAG_LOCAL_PLAYERS_BACKUP).apply();
        saveData();
        notifyPlayerDataChanged();
        return true;
    }

    /**
     * Checks on startup that the stored session still exists. Only a definite "does not exist"
     * ends the session. If the check itself fails (offline, not signed in yet) the session is kept,
     * so a bad connection never costs the GM a running session.
     *
     * @param sessionCode The stored session code to verify.
     */
    private void verifyActiveSession(String sessionCode) {
        mSessionRepository.sessionExists(sessionCode, new SessionRepository.SessionExistsCallback() {
            @Override
            public void onResult(boolean exists) {
                // Ignore a late answer if the GM has stopped or changed session in the meantime
                if (!sessionCode.equals(getCurrentSessionCode())) {
                    return;
                }
                if (exists) {
                    // The GM is using the session again, so renew its expiry
                    mSessionRepository.extendSessionIfNeeded(sessionCode);
                } else {
                    endMissingSession(sessionCode);
                }
            }

            @Override
            public void onFailure(Exception e) {
            }
        });
    }

    /** Leaves a session that no longer exists and puts the local players back. */
    private void endMissingSession(String sessionCode) {
        boolean restored = mSessionManager.stop();
        forgetSessionCode(sessionCode);
        Log.i("AppExtension", "endMissingSession: session gone, local players restored=" + restored);
        Toast.makeText(this, R.string.status_session_no_longer_exists, Toast.LENGTH_LONG).show();

        // Whatever is left of this GM's expired sessions can go
        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null) {
            mSessionRepository.cleanupExpiredSessions(user.getUid());
        }
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Getters and setters
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public void setCurrentSessionCode(String code) {
        mPreferences.setCurrentSessionCode(code);
        if (code != null) {
            getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE)
                    .edit().putString(PREF_LAST_SESSION_CODE, code).apply();
        }
    }

    /**
     * Returns the code of the most recently started or joined session.
     * Unlike the current session code, this survives stopping a session.
     *
     * @return The last session code, or null if there has been none.
     */
    public String getLastSessionCode() {
        return getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE)
                .getString(PREF_LAST_SESSION_CODE, null);
    }

    /**
     * Forgets the last session code, but only if it is the given one. Used when that session was
     * closed or has expired, so the reconnect dialog doesn't offer a code that no longer works.
     * A newer session code is left alone.
     */
    public void forgetSessionCode(String code) {
        if (code != null && code.equals(getLastSessionCode())) {
            getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE)
                    .edit().remove(PREF_LAST_SESSION_CODE).apply();
        }
    }

    public SkillListAdapter getSkillAdapter() {
        return mSkillListAdapter;
    }

    public void setSkillAdapter(SkillListAdapter skillListAdapter) {
        this.mSkillListAdapter = skillListAdapter;
    }

    public PlayerAdapter getPlayerAdapter() {
        return mPlayerAdapter;
    }

    public void setPlayerAdapter(PlayerAdapter playerAdapter) {
        this.mPlayerAdapter = playerAdapter;
    }

    public FirebaseAuth getAuth() {
        return mAuth;
    }

    public String getActionBarTitle() {
        return mTitle;
    }

    public void setActionBarTitle(String title) {
        this.mTitle = title;
    }

    public boolean showBackNavigation() {
        return mShowBackNavigation;
    }

    public void setShowBackNavigation(boolean showBackNavigation) {
        this.mShowBackNavigation = showBackNavigation;
    }

    public String getUserRole() {
        return mPreferences.getUserRole();
    }

    public void setUserRole(String role) {
        mPreferences.setUserRole(role);
    }

    public String getCurrentSessionCode() {
        return mPreferences.getCurrentSessionCode();
    }

    public int getDCValue() {
        return mPreferences.getDCValue();
    }

    public void setDCValue(int dc) {
        mPreferences.setDCValue(dc);
    }

    public int getDCLevel() {
        return mPreferences.getDCLevel();
    }

    public void setDCLevel(int level) {
        mPreferences.setDCLevel(level);
    }

    public int getDCDifficulty() {
        return mPreferences.getDCDifficulty();
    }

    public void setDCDifficulty(int dc) {
        mPreferences.setDCDifficulty(dc);
    }

    public SessionManager getSessionManager() {
        return mSessionManager;
    }

    public boolean isAdsRemoved() {
        return mPreferences.isAdsRemoved();
    }

    public void setAdsRemoved(boolean adsRemoved) {
        mPreferences.setAdsRemoved(adsRemoved);
    }
}