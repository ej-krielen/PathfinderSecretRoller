package nl.rekijan.pathfindersecretroller;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import nl.rekijan.pathfindersecretroller.data.SessionRepository;

/**
 * Owns the session lifecycle (start, connect, stop) and tells interested screens when the
 * session state changes, so every screen shows the same state.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 20-9-2026
 */
public class SessionManager {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Callback interfaces
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Notified whenever a session is started, connected, stopped or found to be gone. */
    public interface StateListener {
        void onSessionStateChanged();
    }

    /** Result of trying to connect to an existing session. */
    public interface ConnectCallback {
        void onConnected(String sessionCode);

        void onNotFound();

        void onFailure(Exception e);
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private final AppExtension mApp;
    private final SessionRepository mRepository;
    private final List<StateListener> mListeners = new ArrayList<>();

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constructor
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public SessionManager(@NonNull AppExtension app, @NonNull SessionRepository repository) {
        mApp = app;
        mRepository = repository;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public void addStateListener(StateListener listener) {
        mListeners.add(listener);
    }

    public void removeStateListener(StateListener listener) {
        mListeners.remove(listener);
    }

    /** @return True if a session is currently active. */
    public boolean isActive() {
        return mApp.getCurrentSessionCode() != null;
    }

    /**
     * Creates a new session on Firestore. The local players are only swapped out once that
     * succeeded, so a failed start never costs the GM their local players.
     *
     * @param gmUid    The uid of the GM starting the session.
     * @param callback Reports the new session code, or the failure.
     */
    public void startSession(@NonNull String gmUid, @NonNull SessionRepository.SessionStartCallback callback) {
        mRepository.createSession(gmUid, new SessionRepository.SessionStartCallback() {
            @Override
            public void onSuccess(String sessionCode) {
                mApp.backupLocalPlayers();
                mApp.getPlayerAdapter().clear();
                mApp.setCurrentSessionCode(sessionCode);
                mApp.attachSessionListener(sessionCode);
                notifyStateChanged();
                callback.onSuccess(sessionCode);
            }

            @Override
            public void onFailure(Exception e) {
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
    public void connect(@NonNull String rawCode, @NonNull ConnectCallback callback) {
        final String sessionCode = rawCode.trim().toUpperCase(Locale.ROOT);
        mRepository.sessionExists(sessionCode, new SessionRepository.SessionExistsCallback() {
            @Override
            public void onResult(boolean exists) {
                if (!exists) {
                    callback.onNotFound();
                    return;
                }
                if (!isActive()) {
                    mApp.backupLocalPlayers();
                }
                mApp.setCurrentSessionCode(sessionCode);
                mApp.attachSessionListener(sessionCode);
                notifyStateChanged();
                callback.onConnected(sessionCode);
            }

            @Override
            public void onFailure(Exception e) {
                callback.onFailure(e);
            }
        });
    }

    /**
     * Leaves the current session, clears the code and puts the local players back.
     *
     * @return True if local players were restored, false if there was no backup.
     */
    public boolean stop() {
        mApp.detachSessionListener();
        mApp.setCurrentSessionCode(null);
        boolean restored = mApp.restoreLocalPlayers();
        notifyStateChanged();
        return restored;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private void notifyStateChanged() {
        for (StateListener listener : new ArrayList<>(mListeners)) {
            listener.onSessionStateChanged();
        }
    }
}