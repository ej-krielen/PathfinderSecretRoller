package nl.rekijan.pathfindersecretroller.core.prefs;

import static nl.rekijan.pathfindersecretroller.app.AppConstants.ADS_REMOVED_TAG;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.CURRENT_SESSION_CODE_TAG;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.DC_VALUE;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.PREF_LAST_SESSION_CODE;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.ROLE_PREF_TAG;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.SHARED_PREF_TAG;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Class for reading and writing application preferences
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 16-9-2026
 */
public class AppPreferences {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private final SharedPreferences prefs;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constructor
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public AppPreferences(Context context) {
        this.prefs = context.getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE);
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public String getUserRole() {
        return prefs.getString(ROLE_PREF_TAG, null);
    }

    public void setUserRole(String role) {
        prefs.edit().putString(ROLE_PREF_TAG, role).apply();
    }

    public String getCurrentSessionCode() {
        return prefs.getString(CURRENT_SESSION_CODE_TAG, null);
    }

    /**
     * Stores the current session code. A non-null code is also remembered as the last session
     * code, which survives stopping the session.
     *
     * @param code The current session code, or null when there is no session.
     */
    public void setCurrentSessionCode(String code) {
        SharedPreferences.Editor editor = prefs.edit().putString(CURRENT_SESSION_CODE_TAG, code);
        if (code != null) {
            editor.putString(PREF_LAST_SESSION_CODE, code);
        }
        editor.apply();
    }

    /**
     * @return The code of the most recently started or joined session, or null if there has been
     * none. Unlike the current session code, this survives stopping a session.
     */
    public String getLastSessionCode() {
        return prefs.getString(PREF_LAST_SESSION_CODE, null);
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
            prefs.edit().remove(PREF_LAST_SESSION_CODE).apply();
        }
    }

    public int getDCValue() {
        return prefs.getInt(DC_VALUE, 13);
    }

    public void setDCValue(int dcValue) {
        prefs.edit().putInt(DC_VALUE, dcValue).apply();
    }

    public boolean isAdsRemoved() {
        return prefs.getBoolean(ADS_REMOVED_TAG, false);
    }

    public void setAdsRemoved(boolean adsRemoved) {
        prefs.edit().putBoolean(ADS_REMOVED_TAG, adsRemoved).apply();
    }
}