package nl.rekijan.pathfindersecretroller.app;

import android.app.Application;
import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import nl.rekijan.pathfindersecretroller.AppCheckInstaller;
import nl.rekijan.pathfindersecretroller.core.data.LocalDataRepository;
import nl.rekijan.pathfindersecretroller.core.prefs.AppPreferences;
import nl.rekijan.pathfindersecretroller.feature.session.SessionManager;
import nl.rekijan.pathfindersecretroller.feature.session.SessionRepository;

/**
 * App-wide entry point. Creates the shared objects on startup: the local data lives in
 * {@link LocalDataRepository}, the session logic in {@link SessionManager}.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 3-3-2019
 */
public class AppExtension extends Application {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private LocalDataRepository mLocalData;
    private FirebaseAuth mAuth;
    private AppPreferences mPreferences;
    private SessionManager mSessionManager;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Override methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    @Override
    public void onCreate() {
        super.onCreate();
        AppCheckInstaller.install(this);
        mPreferences = new AppPreferences(this);
        mLocalData = new LocalDataRepository(this);
        initializeFirebaseAuth();
        mSessionManager = new SessionManager(this, new SessionRepository());
        mSessionManager.resumeOnStartup();
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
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

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Getters and setters
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public LocalDataRepository getLocalData() {
        return mLocalData;
    }

    public void setCurrentSessionCode(String code) {
        mPreferences.setCurrentSessionCode(code);
    }

    public String getLastSessionCode() {
        return mPreferences.getLastSessionCode();
    }

    public void forgetSessionCode(String code) {
        mPreferences.forgetLastSessionCode(code);
    }

    public FirebaseAuth getAuth() {
        return mAuth;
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