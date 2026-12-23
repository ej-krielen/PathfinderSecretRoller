package nl.rekijan.pathfindersecretroller.app;

import android.app.Application;
import android.util.Log;

import androidx.annotation.NonNull;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import nl.rekijan.pathfindersecretroller.AppCheckInstaller;
import nl.rekijan.pathfindersecretroller.core.data.LocalDataRepository;
import nl.rekijan.pathfindersecretroller.core.data.ProfileStore;
import nl.rekijan.pathfindersecretroller.core.prefs.AppPreferences;
import nl.rekijan.pathfindersecretroller.feature.session.SessionManager;
import nl.rekijan.pathfindersecretroller.feature.session.SessionRepository;

/**
 * App-wide entry point. Creates the shared objects on startup: the profiles live in
 * {@link ProfileStore}, the active profile's local data in {@link LocalDataRepository}, the
 * session logic in {@link SessionManager}.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 3-3-2019
 */
public class AppExtension extends Application {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private ProfileStore mProfileStore;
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
        // First: moves data from older versions into profiles and knows which profile is active
        mProfileStore = new ProfileStore(this);
        mPreferences = new AppPreferences(this, mProfileStore);
        mLocalData = new LocalDataRepository(this, mProfileStore);
        initializeFirebaseAuth();
        mSessionManager = new SessionManager(this, new SessionRepository());
        mSessionManager.resumeOnStartup();
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Profiles
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Makes another profile the active one. The order matters: the old profile's session listener
     * is removed before the new profile's data is loaded, so no late update lands in the wrong
     * profile. The old profile's session stays online and picks up again when switching back.
     *
     * @param profileId The id of the profile to switch to.
     */
    public void switchProfile(@NonNull String profileId) {
        if (profileId.equals(mProfileStore.getActiveProfileId())) {
            return;
        }
        mLocalData.save();
        mSessionManager.detachForProfileSwitch();
        mProfileStore.setActiveProfileId(profileId);
        mLocalData.reload();
        mSessionManager.resumeOnStartup();
        mSessionManager.notifyProfileSwitched();
    }

    /**
     * Deletes a profile with all its data on this device. A GM profile's running session is also
     * closed online (best effort), so its players' characters don't linger there.
     *
     * @param profileId The id of the profile to delete.
     */
    public void deleteProfile(@NonNull String profileId) {
        String sessionCode = mProfileStore.getSessionCode(profileId);
        boolean wasActive = profileId.equals(mProfileStore.getActiveProfileId());

        if (wasActive) {
            mSessionManager.detachForProfileSwitch();
        }
        mProfileStore.deleteProfile(profileId);
        if (wasActive) {
            mLocalData.reload();
            mSessionManager.notifyProfileSwitched();
        }

        if (sessionCode != null) {
            new SessionRepository().deleteSession(sessionCode, new SessionRepository.CompletionCallback() {
                @Override
                public void onSuccess() {
                    // Nothing to do
                }

                @Override
                public void onFailure(Exception e) {
                    // Already logged; the session expires on its own after 30 days
                }
            });
        }
    }

    public ProfileStore getProfileStore() {
        return mProfileStore;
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

    /** @return The role of the active profile (ROLE_GM or ROLE_PLAYER), or null if none is active. */
    public String getUserRole() {
        return mPreferences.getUserRole();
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

    public boolean isManualSeen() {
        return mPreferences.isManualSeen();
    }

    public void setManualSeen() {
        mPreferences.setManualSeen();
    }
}
