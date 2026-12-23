package nl.rekijan.pathfindersecretroller.core.prefs;

import static nl.rekijan.pathfindersecretroller.app.AppConstants.ADS_REMOVED_TAG;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.CURRENT_SESSION_CODE_TAG;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.DC_VALUE;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.PREF_LAST_SESSION_CODE;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.SHARED_PREF_TAG;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.Nullable;

import nl.rekijan.pathfindersecretroller.core.data.ProfileStore;
import nl.rekijan.pathfindersecretroller.core.model.ProfileModel;

/**
 * Class for reading and writing application preferences.
 * <p>
 * Session codes and the DC belong to the active profile and are read from its file, so every GM
 * profile has its own session. Ad removal and other purchases are global. The role is no longer a
 * preference: it follows from the active profile.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 16-9-2026
 */
public class AppPreferences {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constants
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private static final String MANUAL_SEEN_TAG = "manual_seen";

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private final SharedPreferences globalPrefs;
    private final ProfileStore profiles;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constructor
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public AppPreferences(Context context, ProfileStore profiles) {
        this.globalPrefs = context.getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE);
        this.profiles = profiles;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Role (from the active profile)
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** @return The role of the active profile, or null when no profile is active. */
    @Nullable
    public String getUserRole() {
        ProfileModel active = profiles.getActiveProfile();
        return active != null ? active.getRole() : null;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Per profile
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public String getCurrentSessionCode() {
        return profilePrefs().getString(CURRENT_SESSION_CODE_TAG, null);
    }

    /**
     * Stores the current session code of the active profile. A non-null code is also remembered
     * as the last session code, which survives stopping the session.
     *
     * @param code The current session code, or null when there is no session.
     */
    public void setCurrentSessionCode(String code) {
        SharedPreferences.Editor editor = profilePrefs().edit().putString(CURRENT_SESSION_CODE_TAG, code);
        if (code != null) {
            editor.putString(PREF_LAST_SESSION_CODE, code);
        }
        editor.apply();
    }

    /**
     * @return The code of the active profile's most recently started or joined session, or null
     * if there has been none. Unlike the current session code, this survives stopping a session.
     */
    public String getLastSessionCode() {
        return profilePrefs().getString(PREF_LAST_SESSION_CODE, null);
    }

    /**
     * Forgets the last session code, but only if it is the given one. Used when that session was
     * closed or has expired, so the reconnect dialog doesn't offer a code that no longer works.
     * A newer session code is left alone.
     *
     * @param code The code to forget.
     */
    public void forgetLastSessionCode(String code) {
        if (code != null && code.equals(getLastSessionCode())) {
            profilePrefs().edit().remove(PREF_LAST_SESSION_CODE).apply();
        }
    }

    public int getDCValue() {
        return profilePrefs().getInt(DC_VALUE, 13);
    }

    public void setDCValue(int dcValue) {
        profilePrefs().edit().putInt(DC_VALUE, dcValue).apply();
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Global
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public boolean isAdsRemoved() {
        return globalPrefs.getBoolean(ADS_REMOVED_TAG, false);
    }

    public void setAdsRemoved(boolean adsRemoved) {
        globalPrefs.edit().putBoolean(ADS_REMOVED_TAG, adsRemoved).apply();
    }

    /** @return True once the how-to manual has been shown, so it opens by itself only once. */
    public boolean isManualSeen() {
        return globalPrefs.getBoolean(MANUAL_SEEN_TAG, false);
    }

    public void setManualSeen() {
        globalPrefs.edit().putBoolean(MANUAL_SEEN_TAG, true).apply();
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** The active profile's file; looked up on every call, so a profile switch takes effect at once. */
    private SharedPreferences profilePrefs() {
        return profiles.activePrefs();
    }
}
