package nl.rekijan.pathfindersecretroller.data;

import static nl.rekijan.pathfindersecretroller.AppConstants.ADS_REMOVED_TAG;
import static nl.rekijan.pathfindersecretroller.AppConstants.CURRENT_SESSION_CODE_TAG;
import static nl.rekijan.pathfindersecretroller.AppConstants.DC_DIFFICULTY;
import static nl.rekijan.pathfindersecretroller.AppConstants.DC_LEVEL;
import static nl.rekijan.pathfindersecretroller.AppConstants.DC_VALUE;
import static nl.rekijan.pathfindersecretroller.AppConstants.ROLE_PREF_TAG;
import static nl.rekijan.pathfindersecretroller.AppConstants.SHARED_PREF_TAG;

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

    public void setCurrentSessionCode(String code) {
        prefs.edit().putString(CURRENT_SESSION_CODE_TAG, code).apply();
    }

    public int getDCValue() {
        return prefs.getInt(DC_VALUE, 13);
    }

    public void setDCValue(int dcValue) {
        prefs.edit().putInt(DC_VALUE, dcValue).apply();
    }

    public int getDCLevel() {
        return prefs.getInt(DC_LEVEL, 1);
    }

    public void setDCLevel(int level) {
        prefs.edit().putInt(DC_LEVEL, level).apply();
    }

    public int getDCDifficulty() {
        return prefs.getInt(DC_DIFFICULTY, 1);
    }

    public void setDCDifficulty(int difficulty) {
        prefs.edit().putInt(DC_DIFFICULTY, difficulty).apply();
    }

    public boolean isAdsRemoved() {
        return prefs.getBoolean(ADS_REMOVED_TAG, false);
    }

    public void setAdsRemoved(boolean adsRemoved) {
        prefs.edit().putBoolean(ADS_REMOVED_TAG, adsRemoved).apply();
    }
}