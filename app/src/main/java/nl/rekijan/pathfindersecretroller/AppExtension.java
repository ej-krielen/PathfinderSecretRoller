package nl.rekijan.pathfindersecretroller;

import static nl.rekijan.pathfindersecretroller.AppConstants.CURRENT_SESSION_CODE_TAG;
import static nl.rekijan.pathfindersecretroller.AppConstants.DC_DIFFICULTY;
import static nl.rekijan.pathfindersecretroller.AppConstants.DC_LEVEL;
import static nl.rekijan.pathfindersecretroller.AppConstants.DC_VALUE;
import static nl.rekijan.pathfindersecretroller.AppConstants.GSON_TAG_MY_PLAYER;
import static nl.rekijan.pathfindersecretroller.AppConstants.GSON_TAG_PLAYER_LIST;
import static nl.rekijan.pathfindersecretroller.AppConstants.GSON_TAG_SKILL_LIST;
import static nl.rekijan.pathfindersecretroller.AppConstants.ROLE_PREF_TAG;
import static nl.rekijan.pathfindersecretroller.AppConstants.SHARED_PREF_TAG;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

import nl.rekijan.pathfindersecretroller.data.SessionRepository;
import nl.rekijan.pathfindersecretroller.models.PlayerModel;
import nl.rekijan.pathfindersecretroller.models.SkillModel;
import nl.rekijan.pathfindersecretroller.ui.adapter.PlayerAdapter;
import nl.rekijan.pathfindersecretroller.ui.adapter.SkillListAdapter;

/**
 * Class for methods and variables that need to be app-wide
 *
 * @author Erik-Jan Krielen ej.krielen@gmail.com
 * @since 3-3-2019
 */
public class AppExtension extends Application {

    private SkillListAdapter mSkillListAdapter;
    private PlayerAdapter mPlayerAdapter;
    private FirebaseAuth mAuth;
    private String title;
    private boolean showBackNavigation;
    private SessionRepository sessionRepository;
    private ListenerRegistration sessionListener;

    @Override
    public void onCreate() {
        super.onCreate();
        mSkillListAdapter = new SkillListAdapter();
        mPlayerAdapter = new PlayerAdapter();
        showBackNavigation = false;
        initializeData();
        initializeFirebaseAuth();
        sessionRepository = new SessionRepository();

        String activeSessionCode = getCurrentSessionCode();
        if (activeSessionCode != null) {
            attachSessionListener(activeSessionCode);
        }
    }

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
            getSkillAdapter().add(new SkillModel(getString(R.string.default_skill_lore)));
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

            for (PlayerModel p : getPlayerAdapter().getList()) {
                for (SkillModel s : getSkillAdapter().getList()) {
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
     * Attaches a live players listener for the given session, so player
     * updates keep arriving no matter which screen the GM is currently on.
     * Any previous listener is detached first. The player adapter is fully
     * rebuilt from Firestore on every change — no local merging.
     */
    public void attachSessionListener(String sessionCode) {
        detachSessionListener();

        sessionListener = sessionRepository.listenToPlayers(sessionCode, new SessionRepository.PlayersUpdateListener() {
            @Override
            public void onPlayersUpdated(List<PlayerModel> players) {
                getPlayerAdapter().clear();
                for (PlayerModel player : players) {
                    getPlayerAdapter().add(player);
                }
                getPlayerAdapter().notifyDataSetChanged();
                saveData();
                notifyPlayerDataChanged();
            }

            @Override
            public void onError(Exception e) {
                // Session-level errors surface via the GM screen's own UI when
                // it's visible; nothing actionable to show while backgrounded.
            }
        });
    }

    /** Detaches the live players listener, if one is attached. */
    public void detachSessionListener() {
        if (sessionListener != null) {
            sessionListener.remove();
            sessionListener = null;
        }
    }

    public interface PlayerDataListener {
        void onPlayerDataChanged();
    }

    private final List<PlayerDataListener> playerDataListeners = new ArrayList<>();

    public void addPlayerDataListener(PlayerDataListener listener) {
        playerDataListeners.add(listener);
    }

    public void removePlayerDataListener(PlayerDataListener listener) {
        playerDataListeners.remove(listener);
    }

    private void notifyPlayerDataChanged() {
        for (PlayerDataListener listener : new ArrayList<>(playerDataListeners)) {
            listener.onPlayerDataChanged();
        }
    }

    //////////////////////////////////////////////////////////////////
    // Save and load data in shared preferences
    //////////////////////////////////////////////////////////////////
    public void saveData() {
        SharedPreferences sharedPreferences = this.getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();

        Gson gsonSkillList = new Gson();
        ArrayList<SkillModel> skills = mSkillListAdapter.getList();
        String jsonSkillList = gsonSkillList.toJson(skills);
        editor.putString(GSON_TAG_SKILL_LIST, jsonSkillList);

        Gson gsonPlayerList = new Gson();
        ArrayList<PlayerModel> players = mPlayerAdapter.getList();
        String jsonPlayerList = gsonPlayerList.toJson(players);
        editor.putString(GSON_TAG_PLAYER_LIST, jsonPlayerList);

        editor.apply();
    }

    public void saveDCvalue(int dc) {
        SharedPreferences sharedPreferences = this.getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putInt(DC_VALUE, dc);
        editor.apply();
    }

    public int getDCvalue() {
        SharedPreferences sharedPreferences = this.getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE);
        return sharedPreferences.getInt(DC_VALUE, 13);
    }

    public void saveDClevel(int level) {
        SharedPreferences sharedPreferences = this.getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putInt(DC_LEVEL, level);
        editor.apply();
    }

    public int getDClevel() {
        SharedPreferences sharedPreferences = this.getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE);
        return sharedPreferences.getInt(DC_LEVEL, 1);
    }

    public void saveDCdifficulty(int dc) {
        SharedPreferences sharedPreferences = this.getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putInt(DC_DIFFICULTY, dc);
        editor.apply();
    }

    public void setActionBarTitle(String title) {
        this.title = title;
    }

    public int getDCdifficulty() {
        SharedPreferences sharedPreferences = this.getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE);
        return sharedPreferences.getInt(DC_DIFFICULTY, 1);
    }

    public String getUserRole() {
        SharedPreferences sharedPreferences = this.getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE);
        return sharedPreferences.getString(ROLE_PREF_TAG, null);
    }

    public void setUserRole(String role) {
        SharedPreferences sharedPreferences = this.getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString(ROLE_PREF_TAG, role);
        editor.apply();
    }

    /**
     * Load this device's own player profile (name + skills), or null if
     * the player hasn't filled one in yet.
     */
    public PlayerModel getMyPlayer() {
        SharedPreferences sharedPreferences = this.getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE);
        Gson gson = new Gson();
        String json = sharedPreferences.getString(GSON_TAG_MY_PLAYER, null);
        return json != null ? gson.fromJson(json, PlayerModel.class) : null;
    }

    /** Save this device's own player profile locally. */
    public void saveMyPlayer(PlayerModel player) {
        SharedPreferences sharedPreferences = this.getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString(GSON_TAG_MY_PLAYER, new Gson().toJson(player));
        editor.apply();
    }

    //////////////////////////////////////////////////////////////////
    // End of region
    //////////////////////////////////////////////////////////////////


    //////////////////////////////////////////////////////////////////
    // Getters and setters
    //////////////////////////////////////////////////////////////////
    public SkillListAdapter getSkillAdapter() {
        return mSkillListAdapter;
    }

    public void setSkillAdapter(SkillListAdapter mSkillListAdapter) {
        this.mSkillListAdapter = mSkillListAdapter;
    }

    public PlayerAdapter getPlayerAdapter() {
        return mPlayerAdapter;
    }

    public void setPlayerAdapter(PlayerAdapter mPlayerAdapter) {
        this.mPlayerAdapter = mPlayerAdapter;
    }

    public String getActionBarTitle() {
        return title;
    }

    public boolean showBackNavigation() {
        return showBackNavigation;
    }

    public void setShowBackNavigation(boolean showBackNavigation) {
        this.showBackNavigation = showBackNavigation;
    }

    public String getCurrentSessionCode() {
        SharedPreferences sharedPreferences = this.getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE);
        return sharedPreferences.getString(CURRENT_SESSION_CODE_TAG, null);
    }

    public void setCurrentSessionCode(String code) {
        SharedPreferences sharedPreferences = this.getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString(CURRENT_SESSION_CODE_TAG, code);
        editor.apply();
    }

    public FirebaseAuth getAuth() {
        return mAuth;
    }

}