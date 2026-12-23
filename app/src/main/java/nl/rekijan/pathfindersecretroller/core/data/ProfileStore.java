package nl.rekijan.pathfindersecretroller.core.data;

import static nl.rekijan.pathfindersecretroller.app.AppConstants.CURRENT_SESSION_CODE_TAG;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.DC_VALUE;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.GSON_TAG_LOCAL_PLAYERS_BACKUP;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.GSON_TAG_MY_PLAYER;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.GSON_TAG_PLAYER_LIST;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.GSON_TAG_SKILL_LIST;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.PREF_LAST_SESSION_CODE;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.ROLE_GM;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.ROLE_PLAYER;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.ROLE_PREF_TAG;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.SHARED_PREF_TAG;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import nl.rekijan.pathfindersecretroller.core.model.PlayerModel;
import nl.rekijan.pathfindersecretroller.core.model.ProfileModel;

/**
 * Owns the list of profiles on this device, which one is active, and how many may be made.
 * <p>
 * The profile list, the active profile and the bought profile upgrades live in the global
 * preferences file. Everything else belongs to a profile and lives in that profile's own file
 * (see {@link #prefsNameFor}), under the same keys the app used before profiles existed. That
 * keeps the existing data code unchanged: it only reads from a different file.
 * <p>
 * Older versions kept all data in the global file. {@link #migrateIfNeeded} copies it into one
 * GM profile and/or one player profile, once. The old keys are left in place as a safety net.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 13-10-2026
 */
public class ProfileStore {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constants
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Session code a player profile last sent its character to. Lives in the profile's file. */
    public static final String KEY_PLAYER_LAST_CODE = "player_last_session_code";

    /** Profiles everyone gets for free. */
    public static final int FREE_PROFILES = 5;
    /** Extra profiles per Spacious Pouch type. */
    public static final int PROFILES_PER_POUCH = 5;
    /** Highest Spacious Pouch type that can be bought. */
    public static final int MAX_POUCH_LEVEL = 4;

    private static final String KEY_PROFILES = "profiles";
    private static final String KEY_ACTIVE_PROFILE_ID = "active_profile_id";
    private static final String KEY_POUCH_LEVEL = "profile_pouch_level";
    private static final String KEY_PROFILES_MIGRATED = "profiles_migrated";
    private static final String PROFILE_PREFS_PREFIX = "_profile_";
    /**
     * File used when no profile is active. Nothing should write here in normal use (every data
     * screen belongs to a profile); it only keeps such a write from landing in another profile.
     */
    private static final String NO_PROFILE_SUFFIX = "_no_profile";

    private static final String MIGRATED_GM_NAME = "GM";
    private static final String MIGRATED_PLAYER_NAME = "My character";

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private final Context mContext;
    private final Gson mGson = new Gson();
    private final List<ProfileModel> mProfiles = new ArrayList<>();

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constructor
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Loads the profiles, after moving data from an older app version into profiles if needed.
     * Create this before {@link LocalDataRepository}, which reads from the active profile.
     */
    public ProfileStore(@NonNull Context context) {
        mContext = context.getApplicationContext();
        migrateIfNeeded();
        loadProfiles();
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Profiles
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** @return The profiles in the order they were made. Read-only. */
    @NonNull
    public List<ProfileModel> getProfiles() {
        return Collections.unmodifiableList(mProfiles);
    }

    @Nullable
    public ProfileModel getProfile(@Nullable String id) {
        if (id == null) {
            return null;
        }
        for (ProfileModel p : mProfiles) {
            if (id.equals(p.getId())) {
                return p;
            }
        }
        return null;
    }

    /**
     * Makes a new profile, if the limit allows it. Does not make it active.
     *
     * @return The new profile, or null when the limit has been reached.
     */
    @Nullable
    public ProfileModel createProfile(@NonNull String name, @NonNull String role) {
        if (!canCreateProfile()) {
            return null;
        }
        ProfileModel profile = new ProfileModel(name, role);
        mProfiles.add(profile);
        saveProfiles();
        return profile;
    }

    public void renameProfile(@NonNull String id, @NonNull String newName) {
        ProfileModel profile = getProfile(id);
        if (profile != null) {
            profile.setName(newName);
            saveProfiles();
        }
    }

    /**
     * Deletes a profile and all its data on this device. If it was the active profile, no profile
     * is active afterwards.
     * <p>
     * This does not touch Firestore or the session listener; use the app's deleteProfile, which
     * also takes care of those.
     */
    public void deleteProfile(@NonNull String id) {
        ProfileModel profile = getProfile(id);
        if (profile == null) {
            return;
        }
        mProfiles.remove(profile);
        saveProfiles();
        if (id.equals(getActiveProfileId())) {
            globalPrefs().edit().remove(KEY_ACTIVE_PROFILE_ID).apply();
        }
        mContext.deleteSharedPreferences(prefsNameFor(id));
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Active profile
    ////////////////////////////////////////////////////////////////////////////////////////////////
    @Nullable
    public String getActiveProfileId() {
        String id = globalPrefs().getString(KEY_ACTIVE_PROFILE_ID, null);
        // Guards against an id whose profile no longer exists
        return getProfile(id) != null ? id : null;
    }

    @Nullable
    public ProfileModel getActiveProfile() {
        return getProfile(getActiveProfileId());
    }

    /**
     * Only stores which profile is active. Use the app's switchProfile, which also reloads the
     * data and moves the session listener over, instead of calling this directly.
     */
    public void setActiveProfileId(@Nullable String id) {
        globalPrefs().edit().putString(KEY_ACTIVE_PROFILE_ID, id).apply();
    }

    /** @return True if the active profile is a GM profile. */
    public boolean isActiveGm() {
        ProfileModel active = getActiveProfile();
        return active != null && ROLE_GM.equals(active.getRole());
    }

    /** @return The preferences file of the active profile, or a scratch file if none is active. */
    @NonNull
    public String activePrefsName() {
        String id = getActiveProfileId();
        return id != null ? prefsNameFor(id) : SHARED_PREF_TAG + NO_PROFILE_SUFFIX;
    }

    @NonNull
    public SharedPreferences activePrefs() {
        return mContext.getSharedPreferences(activePrefsName(), Context.MODE_PRIVATE);
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Limit (Spacious Pouch)
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** @return The highest Spacious Pouch type owned, 0 for none. */
    public int getPouchLevel() {
        return globalPrefs().getInt(KEY_POUCH_LEVEL, 0);
    }

    /**
     * Stores the highest Spacious Pouch type owned. Call it with what Google Play reports, so a
     * refund lowers it again. Only the highest type counts, so owning type III without type II
     * still gives the type III limit.
     */
    public void setPouchLevel(int level) {
        int clamped = Math.max(0, Math.min(MAX_POUCH_LEVEL, level));
        globalPrefs().edit().putInt(KEY_POUCH_LEVEL, clamped).apply();
    }

    public int getProfileLimit() {
        return FREE_PROFILES + PROFILES_PER_POUCH * getPouchLevel();
    }

    /**
     * The limit only blocks making new profiles. Profiles over the limit (after a refund, say)
     * stay usable, so nobody loses data.
     */
    public boolean canCreateProfile() {
        return mProfiles.size() < getProfileLimit();
    }

    /**
     * @return The running session code of the given GM profile, or null. Used by the start screen
     * to show which profiles have a session, and when deleting a profile.
     */
    @Nullable
    public String getSessionCode(@NonNull String profileId) {
        return mContext.getSharedPreferences(prefsNameFor(profileId), Context.MODE_PRIVATE)
                .getString(CURRENT_SESSION_CODE_TAG, null);
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Player profile helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Finds another player profile on this device that last sent its character to the given
     * session. All profiles share one Firebase uid, so sending a second character to the same
     * session replaces the first one there.
     *
     * @return The other profile, or null if there is none.
     */
    @Nullable
    public ProfileModel findOtherPlayerProfileInSession(@NonNull String sessionCode, @Nullable String excludeId) {
        for (ProfileModel p : mProfiles) {
            if (!ROLE_PLAYER.equals(p.getRole()) || p.getId().equals(excludeId)) {
                continue;
            }
            String code = mContext.getSharedPreferences(prefsNameFor(p.getId()), Context.MODE_PRIVATE)
                    .getString(KEY_PLAYER_LAST_CODE, null);
            if (sessionCode.equals(code)) {
                return p;
            }
        }
        return null;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    @NonNull
    private static String prefsNameFor(@NonNull String profileId) {
        return SHARED_PREF_TAG + PROFILE_PREFS_PREFIX + profileId;
    }

    private SharedPreferences globalPrefs() {
        return mContext.getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE);
    }

    private void loadProfiles() {
        mProfiles.clear();
        String json = globalPrefs().getString(KEY_PROFILES, null);
        Type type = new TypeToken<ArrayList<ProfileModel>>() {
        }.getType();
        List<ProfileModel> saved = json != null ? mGson.<List<ProfileModel>>fromJson(json, type) : null;
        if (saved != null) {
            mProfiles.addAll(saved);
        }
    }

    private void saveProfiles() {
        globalPrefs().edit().putString(KEY_PROFILES, mGson.toJson(mProfiles)).apply();
    }

    /**
     * Moves data from before profiles existed into profiles, once.
     * <p>
     * The old app had one data set but let the user switch role, so a device can hold both GM
     * data and a player character. GM data becomes a GM profile, a player character becomes a
     * player profile, and the profile matching the old role becomes active. A fresh install has
     * no old data and gets no profiles.
     * <p>
     * The profile files are written with commit() before the "migrated" flag, so a crash halfway
     * just runs the migration again on the next start. The old keys stay where they are.
     */
    private void migrateIfNeeded() {
        SharedPreferences global = globalPrefs();
        if (global.getBoolean(KEY_PROFILES_MIGRATED, false)) {
            return;
        }
        String oldRole = global.getString(ROLE_PREF_TAG, null);

        boolean hasGmData = global.contains(GSON_TAG_PLAYER_LIST)
                || global.contains(GSON_TAG_LOCAL_PLAYERS_BACKUP)
                || global.contains(CURRENT_SESSION_CODE_TAG)
                || global.contains(PREF_LAST_SESSION_CODE)
                || ROLE_GM.equals(oldRole);
        boolean hasPlayerData = global.contains(GSON_TAG_MY_PLAYER)
                || global.contains(KEY_PLAYER_LAST_CODE)
                || ROLE_PLAYER.equals(oldRole);

        List<ProfileModel> profiles = new ArrayList<>();
        String activeId = null;
        Map<String, ?> all = global.getAll();

        if (hasGmData) {
            ProfileModel gm = new ProfileModel(MIGRATED_GM_NAME, ROLE_GM);
            copyKeys(all, gm.getId(), GSON_TAG_SKILL_LIST, GSON_TAG_PLAYER_LIST, GSON_TAG_LOCAL_PLAYERS_BACKUP,
                    CURRENT_SESSION_CODE_TAG, PREF_LAST_SESSION_CODE, DC_VALUE);
            profiles.add(gm);
            if (!ROLE_PLAYER.equals(oldRole)) {
                activeId = gm.getId();
            }
        }
        if (hasPlayerData) {
            ProfileModel player = new ProfileModel(migratedPlayerName(global), ROLE_PLAYER);
            // The skill list is copied too: a player profile uses it as the defaults for a new character
            copyKeys(all, player.getId(), GSON_TAG_SKILL_LIST, GSON_TAG_MY_PLAYER, KEY_PLAYER_LAST_CODE);
            profiles.add(player);
            if (activeId == null) {
                activeId = player.getId();
            }
        }

        SharedPreferences.Editor editor = global.edit()
                .putString(KEY_PROFILES, mGson.toJson(profiles))
                .putBoolean(KEY_PROFILES_MIGRATED, true);
        if (activeId != null) {
            editor.putString(KEY_ACTIVE_PROFILE_ID, activeId);
        }
        editor.commit();
    }

    /** Uses the existing character's name, so the player recognises the migrated profile. */
    @NonNull
    private String migratedPlayerName(@NonNull SharedPreferences global) {
        String json = global.getString(GSON_TAG_MY_PLAYER, null);
        if (json != null) {
            try {
                PlayerModel myPlayer = mGson.fromJson(json, PlayerModel.class);
                if (myPlayer != null && myPlayer.getName() != null && !myPlayer.getName().trim().isEmpty()) {
                    return myPlayer.getName().trim();
                }
            } catch (RuntimeException ignored) {
                // Unreadable old data: fall back to the default name
            }
        }
        return MIGRATED_PLAYER_NAME;
    }

    /** Copies the given keys, with their types, from the old global values into a profile's file. */
    private void copyKeys(@NonNull Map<String, ?> from, @NonNull String profileId, @NonNull String... keys) {
        SharedPreferences.Editor to = mContext.getSharedPreferences(prefsNameFor(profileId), Context.MODE_PRIVATE).edit();
        for (String key : keys) {
            Object value = from.get(key);
            if (value instanceof String) {
                to.putString(key, (String) value);
            } else if (value instanceof Integer) {
                to.putInt(key, (Integer) value);
            } else if (value instanceof Boolean) {
                to.putBoolean(key, (Boolean) value);
            } else if (value instanceof Long) {
                to.putLong(key, (Long) value);
            } else if (value instanceof Float) {
                to.putFloat(key, (Float) value);
            }
        }
        to.commit();
    }
}
