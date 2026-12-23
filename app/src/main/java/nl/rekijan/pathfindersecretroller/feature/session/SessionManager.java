package nl.rekijan.pathfindersecretroller.feature.session;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.NonNull;

import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.app.AppExtension;
import nl.rekijan.pathfindersecretroller.core.model.PlayerModel;

/**
 * Owns the session lifecycle (start, connect, stop, resume on startup) and the live players
 * listener, and tells interested screens when the session state changes, so every screen shows
 * the same state.
 * <p>
 * Firestore removes a snapshot listener after an error. When that happens, this class checks
 * whether the session still exists: if it is gone the session is ended, otherwise the listener
 * is attached again after a delay that doubles on every failure.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 20-9-2026
 */
public class SessionManager {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constants
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private static final String TAG = "SessionManager";
    private static final long RETRY_DELAY_MIN_MS = TimeUnit.SECONDS.toMillis(5);
    private static final long RETRY_DELAY_MAX_MS = TimeUnit.MINUTES.toMillis(5);

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Callback interfaces
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Notified whenever a session is started, connected, stopped or found to be gone.
     */
    public interface StateListener {
        void onSessionStateChanged ();
    }

    /**
     * Result of trying to connect to an existing session.
     */
    public interface ConnectCallback {
        void onConnected (String sessionCode);

        void onNotFound ();

        void onFailure (Exception e);
    }

    /**
     * Result of trying to start a new session.
     */
    public interface StartCallback {
        void onStarted (String sessionCode);

        void onNotSignedIn ();

        void onFailure (Exception e);
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private final AppExtension mApp;
    private final SessionRepository mRepository;
    private final List<StateListener> mListeners = new ArrayList<>();
    private final Handler mMainHandler = new Handler(Looper.getMainLooper());
    private ListenerRegistration mPlayersListener;
    private long mRetryDelayMs = RETRY_DELAY_MIN_MS;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constructor
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public SessionManager (@NonNull AppExtension app, @NonNull SessionRepository repository) {
        mApp = app;
        mRepository = repository;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public void addStateListener (StateListener listener) {
        mListeners.add(listener);
    }

    public void removeStateListener (StateListener listener) {
        mListeners.remove(listener);
    }

    /**
     * @return True if a session is currently active.
     */
    public boolean isActive () {
        return mApp.getCurrentSessionCode() != null;
    }

    /**
     * Picks up a session that was active when the app was closed: attaches the players listener
     * right away, then checks on the server that the session still exists. Only a definite "does
     * not exist" ends the session; if the check fails (offline, not signed in yet) it is kept, so a
     * bad connection never costs the GM a running session.
     */
    public void resumeOnStartup () {
        String code = mApp.getCurrentSessionCode();
        if (code == null) {
            return;
        }
        attachPlayersListener(code);
        verifySession(code, false);
    }

    /**
     * Lets go of the active profile's session before switching to another profile: removes the
     * players listener and any pending retry, without stopping the session. The session stays
     * online and stays stored in that profile, so switching back resumes it with
     * {@link #resumeOnStartup()}. Call this before the new profile's data is loaded, so no late
     * update from this session lands in the other profile.
     */
    public void detachForProfileSwitch () {
        cancelRetry();
        detachPlayersListener();
        mRetryDelayMs = RETRY_DELAY_MIN_MS;
    }

    /** Tells the state listeners that the active profile changed, so screens and the drawer redraw. */
    public void notifyProfileSwitched () {
        notifyStateChanged();
    }

    /**
     * Creates a new session on Firestore, owned by the signed-in user. The local players are only
     * swapped out once that succeeded, so a failed start never costs the GM their local players.
     *
     * @param callback Reports the new session code, that nobody is signed in, or the failure.
     */
    public void startSession (@NonNull StartCallback callback) {
        FirebaseUser user = mApp.getAuth().getCurrentUser();
        if (user == null) {
            callback.onNotSignedIn();
            return;
        }
        mRepository.createSession(user.getUid(), new SessionRepository.SessionStartCallback() {
            @Override
            public void onSuccess (String sessionCode) {
                mApp.getLocalData().backupLocalPlayers();
                mApp.getLocalData().clearNonManualPlayers();
                mApp.setCurrentSessionCode(sessionCode);
                attachPlayersListener(sessionCode);
                notifyStateChanged();
                callback.onStarted(sessionCode);
            }

            @Override
            public void onFailure (Exception e) {
                callback.onFailure(e);
            }
        });
    }

    /**
     * Connects to an existing session, after checking on the server that it exists.
     *
     * @param rawCode  The code as typed; it is trimmed and upper-cased here.
     * @param callback Reports success, "not found", or a failure to check.
     */
    public void connect (@NonNull String rawCode, @NonNull ConnectCallback callback) {
        final String sessionCode = rawCode.trim().toUpperCase(Locale.ROOT);
        mRepository.sessionExists(sessionCode, new SessionRepository.SessionExistsCallback() {
            @Override
            public void onResult (boolean exists) {
                if (!exists) {
                    callback.onNotFound();
                    return;
                }
                if (!isActive()) {
                    mApp.getLocalData().backupLocalPlayers();
                }
                mApp.setCurrentSessionCode(sessionCode);
                attachPlayersListener(sessionCode);
                mRepository.extendSessionIfNeeded(sessionCode);
                notifyStateChanged();
                callback.onConnected(sessionCode);
            }

            @Override
            public void onFailure (Exception e) {
                callback.onFailure(e);
            }
        });
    }

    /**
     * Leaves the current session, clears the code and puts the local players back.
     *
     * @return True if local players were restored, false if there was no backup.
     */
    public boolean stop () {
        cancelRetry();
        detachPlayersListener();
        mApp.setCurrentSessionCode(null);
        boolean restored = mApp.getLocalData().restoreLocalPlayers();
        notifyStateChanged();
        return restored;
    }

    /**
     * Stops the session on this device and also removes it online, so the code stops working for
     * everyone and the characters sent to it are deleted. The local stop happens first, so it also
     * works without a connection; only the online removal can fail.
     *
     * @param callback Reports whether the online removal worked.
     */
    public void stopAndClose (@NonNull SessionRepository.CompletionCallback callback) {
        final String code = mApp.getCurrentSessionCode();
        stop();
        if (code == null) {
            callback.onSuccess();
            return;
        }
        mRepository.deleteSession(code, new SessionRepository.CompletionCallback() {
            @Override
            public void onSuccess () {
                // The code no longer works, so the reconnect dialog should not offer it
                mApp.forgetSessionCode(code);
                callback.onSuccess();
            }

            @Override
            public void onFailure (Exception e) {
                // The session is still online, so its code stays available
                callback.onFailure(e);
            }
        });
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Attaches a live players listener for the given session, so player updates keep arriving no
     * matter which screen the GM is on. Any previous listener and pending retry are removed first.
     *
     * @param sessionCode The code of the session to listen to.
     */
    private void attachPlayersListener (@NonNull String sessionCode) {
        cancelRetry();
        detachPlayersListener();
        mPlayersListener = mRepository.listenToPlayers(sessionCode, new SessionRepository.PlayersUpdateListener() {
            @Override
            public void onPlayersUpdated (List<PlayerModel> players) {
                // Ignore an update for a session that is no longer the active profile's session
                if (!sessionCode.equals(mApp.getCurrentSessionCode())) {
                    return;
                }
                mRetryDelayMs = RETRY_DELAY_MIN_MS;
                mApp.getLocalData().applySessionPlayers(players);
            }

            @Override
            public void onError (FirebaseFirestoreException error) {
                Log.w(TAG, "players listener error for " + sessionCode + ": " + error.getCode(), error);
                // Firestore has already removed this listener, so it has to be attached again
                mPlayersListener = null;
                scheduleRetry(sessionCode);
            }
        });
    }

    /** Removes the live players listener, if one is attached. */
    private void detachPlayersListener () {
        if (mPlayersListener != null) {
            mPlayersListener.remove();
            mPlayersListener = null;
        }
    }

    /**
     * Checks on the server that a session still exists. A definite "does not exist" ends it; if
     * it exists its expiry is renewed, and the listener is attached again when asked. A failed
     * check keeps the session, and is retried later when a reattach was asked.
     *
     * @param sessionCode The session code to verify.
     * @param reattach    True to attach the players listener again when the session exists.
     */
    private void verifySession (@NonNull String sessionCode, boolean reattach) {
        mRepository.sessionExists(sessionCode, new SessionRepository.SessionExistsCallback() {
            @Override
            public void onResult (boolean exists) {
                // Ignore a late answer if the GM has stopped or changed session in the meantime
                if (!sessionCode.equals(mApp.getCurrentSessionCode())) {
                    return;
                }
                if (!exists) {
                    endMissingSession(sessionCode);
                    return;
                }
                if (reattach) {
                    attachPlayersListener(sessionCode);
                }
                mRepository.extendSessionIfNeeded(sessionCode);
            }

            @Override
            public void onFailure (Exception e) {
                // Offline or not signed in yet: keep the session
                if (reattach) {
                    scheduleRetry(sessionCode);
                }
            }
        });
    }

    /**
     * Tries again after the current delay, then doubles the delay up to {@link #RETRY_DELAY_MAX_MS}.
     * The delay goes back to the minimum as soon as the listener delivers data again.
     */
    private void scheduleRetry (@NonNull String sessionCode) {
        long delay = mRetryDelayMs;
        mRetryDelayMs = Math.min(mRetryDelayMs * 2, RETRY_DELAY_MAX_MS);
        cancelRetry();
        mMainHandler.postDelayed(() -> {
            if (sessionCode.equals(mApp.getCurrentSessionCode())) {
                verifySession(sessionCode, true);
            }
        }, delay);
    }

    private void cancelRetry () {
        mMainHandler.removeCallbacksAndMessages(null);
    }

    /** Leaves a session that no longer exists and puts the local players back. */
    private void endMissingSession (@NonNull String sessionCode) {
        boolean restored = stop();
        mApp.forgetSessionCode(sessionCode);
        Log.i(TAG, "endMissingSession: session gone, local players restored=" + restored);
        Toast.makeText(mApp, R.string.status_session_no_longer_exists, Toast.LENGTH_LONG).show();

        // Whatever is left of this GM's expired sessions can go
        FirebaseUser user = mApp.getAuth().getCurrentUser();
        if (user != null) {
            mRepository.cleanupExpiredSessions(user.getUid());
        }
    }

    private void notifyStateChanged () {
        for (StateListener listener : new ArrayList<>(mListeners)) {
            listener.onSessionStateChanged();
        }
    }
}