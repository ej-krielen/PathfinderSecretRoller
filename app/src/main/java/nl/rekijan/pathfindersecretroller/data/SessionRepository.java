package nl.rekijan.pathfindersecretroller.data;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.TaskCompletionSource;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.Source;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import nl.rekijan.pathfindersecretroller.models.PlayerModel;

/**
 * Owns all Firestore access for sessions and their players. Fragments talk to this class instead
 * of calling FirebaseFirestore directly, so the data-access details (paths, field names, expiry
 * handling) live in one place.
 * <p>
 * A session lives until {@link #SESSION_RETENTION_DAYS} days after the GM last used it. The GM's
 * app renews the expiry of the session and its player profiles when it starts or reconnects. This
 * is not a Firestore TTL: expired sessions are removed by {@link #cleanupExpiredSessions}, and the
 * security rules refuse new writes once a session has expired.
 * <p>
 * Writes that touch many player profiles (deleting, renewing) are done one by one instead of in a
 * batch, so a session with many players cannot hit the batch limit for rule lookups.
 * <p>
 * Actions the user waits for report failure after at most {@link #TIMEOUT_SECONDS} seconds and
 * log the cause. Background work (renewing, cleanup) has no timeout and only logs.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 15-9-2026
 */
public class SessionRepository {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constants
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private static final String TAG = "SessionRepository";
    private static final String COLLECTION_SESSIONS = "sessions";
    private static final String COLLECTION_PLAYERS = "players";
    private static final String ALLOWED_SESSION_CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // no 0/O/1/I, avoids mix-ups
    private static final String KEY_CREATED_AT = "createdAt";
    private static final String KEY_NAME = "name";
    private static final String KEY_GM_UID = "gmUid";
    private static final String KEY_EXPIRES_AT = "expiresAt";
    private static final String KEY_SKILL_MODELS = "skillModels";
    /** Keep in sync with the 33-day limit in the Firestore rules (30 plus clock margin) and the privacy policy. */
    private static final long SESSION_RETENTION_DAYS = 30;
    /** The expiry is only renewed when that gains at least this many days, to avoid needless writes. */
    private static final long MIN_EXTENSION_GAIN_DAYS = 1;
    /** An online action that takes longer than this is reported as failed, so the user is never left waiting. */
    private static final long TIMEOUT_SECONDS = 15;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final Handler mMainHandler = new Handler(Looper.getMainLooper());

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Callback interfaces
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Callback for creating a new session. */
    public interface SessionStartCallback {
        void onSuccess (String sessionCode);

        void onFailure (Exception e);
    }

    /** Callback for a player sending data to the GM. */
    public interface SaveCallback {
        void onSuccess ();

        void onFailure (Exception e);
    }

    /** Listener for live updates to the player list in a session. */
    public interface PlayersUpdateListener {
        void onPlayersUpdated (List<PlayerModel> players);

        void onError (FirebaseFirestoreException error);
    }

    /** Callback for checking whether a session exists. */
    public interface SessionExistsCallback {
        void onResult (boolean exists);

        void onFailure (Exception e);
    }

    /** Callback for looking up the expiry time of a session. */
    public interface SessionExpiryCallback {
        /** @param expiresAt The expiry time, or null if the session does not exist or has expired. */
        void onResult (@Nullable Timestamp expiresAt);

        void onFailure (Exception e);
    }

    /** Callback for removing a session online. */
    public interface SessionDeleteCallback {
        void onSuccess ();

        void onFailure (Exception e);
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Deletes a session online: first all player profiles, then the session document itself. The
     * order matters, because the rules let the GM delete players only while the session still exists.
     * Players are deleted one by one, so a session with many players cannot hit the batch limit for
     * rule lookups.
     *
     * @param sessionCode The code of the session to delete.
     * @param callback    Reports success, or the first failure. On failure the session stays online.
     */
    public void deleteSession (@NonNull String sessionCode, @NonNull SessionDeleteCallback callback) {
        DocumentReference sessionRef = db.collection(COLLECTION_SESSIONS).document(sessionCode);
        withTimeout(sessionRef.collection(COLLECTION_PLAYERS).get(Source.SERVER), "deleteSession read players " + sessionCode)
                .addOnSuccessListener(players -> {
                    List<Task<Void>> deletes = new ArrayList<>();
                    for (QueryDocumentSnapshot playerDoc : players) {
                        deletes.add(playerDoc.getReference().delete());
                    }
                    withTimeout(Tasks.whenAll(deletes), "deleteSession delete players " + sessionCode)
                            .addOnSuccessListener(unused ->
                                    withTimeout(sessionRef.delete(), "deleteSession delete session " + sessionCode)
                                            .addOnSuccessListener(done -> callback.onSuccess())
                                            .addOnFailureListener(e -> {
                                                Log.w(TAG, "deleteSession: failed to delete session " + sessionCode, e);
                                                callback.onFailure(e);
                                            }))
                            .addOnFailureListener(e -> {
                                Log.w(TAG, "deleteSession: failed to delete players of " + sessionCode, e);
                                callback.onFailure(e);
                            });
                })
                .addOnFailureListener(e -> {
                    Log.w(TAG, "deleteSession: failed to read players of " + sessionCode, e);
                    callback.onFailure(e);
                });
    }

    /**
     * Creates a new session document with a freshly generated code, owned by gmUid. Also kicks off
     * cleanup of this GM's expired sessions in the background. Reports the generated code
     * back via the callback.
     *
     * @param gmUid    The uid of the GM creating the session.
     * @param callback Reports the generated session code on success, or an error on failure.
     */
    public void createSession (@NonNull String gmUid, @NonNull SessionStartCallback callback) {
        String code = generateSessionCode();

        Map<String, Object> sessionData = new HashMap<>();
        sessionData.put(KEY_CREATED_AT, FieldValue.serverTimestamp());
        sessionData.put(KEY_GM_UID, gmUid);
        sessionData.put(KEY_EXPIRES_AT, calculateExpiryTimestamp());

        DocumentReference sessionRef = db.collection(COLLECTION_SESSIONS).document(code);
        withTimeout(sessionRef.set(sessionData), "createSession " + code)
                .addOnSuccessListener(unused -> {
                    callback.onSuccess(code);
                    cleanupExpiredSessions(gmUid);
                })
                .addOnFailureListener(e -> {
                    Log.w(TAG, "createSession: failed for " + code, e);
                    callback.onFailure(e);
                });
    }

    /**
     * Attaches a live listener to sessions/{code}/players. Fires with the full, current player list
     * on every change. Caller owns the returned ListenerRegistration and must remove() it when done
     * (e.g. in onDestroyView) to stop background reads. No timeout: a listener is meant to stay open.
     *
     * @param sessionCode The code of the session to listen to.
     * @param listener    Receives the full player list on every change, or an error.
     * @return The ListenerRegistration to remove() when the listener is no longer needed.
     */
    @NonNull
    public ListenerRegistration listenToPlayers (@NonNull String sessionCode, @NonNull PlayersUpdateListener listener) {
        return db.collection(COLLECTION_SESSIONS).document(sessionCode).collection(COLLECTION_PLAYERS)
                .addSnapshotListener((querySnapshot, error) -> {
                    if (error != null) {
                        listener.onError(error);
                        return;
                    }
                    if (querySnapshot == null) {
                        return;
                    }
                    List<PlayerModel> players = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : querySnapshot) {
                        players.add(doc.toObject(PlayerModel.class));
                    }
                    listener.onPlayersUpdated(players);
                });
    }

    /**
     * Uploads a player's profile (name + skills) to sessions/{code}/players/{uid}. Only profile fields
     * are written; no GM-only roll state. The profile expires together with the session.
     *
     * @param sessionCode The code of the session to save the player to.
     * @param playerUid   The uid of the player, used as the document id.
     * @param player      The player's current profile (name + skills) to upload.
     * @param expiresAt   The expiry time of the session, from {@link #fetchSessionExpiry}.
     * @param callback    Reports success or failure of the upload.
     */
    public void savePlayer (@NonNull String sessionCode, @NonNull String playerUid, @NonNull PlayerModel player,
                            @NonNull Timestamp expiresAt, @NonNull SaveCallback callback) {
        Map<String, Object> playerData = new HashMap<>();
        playerData.put(KEY_NAME, player.getName());
        playerData.put(KEY_SKILL_MODELS, player.getSkillModels());
        playerData.put(KEY_EXPIRES_AT, expiresAt);

        DocumentReference playerRef = db.collection(COLLECTION_SESSIONS).document(sessionCode)
                .collection(COLLECTION_PLAYERS).document(playerUid);
        withTimeout(playerRef.set(playerData), "savePlayer " + sessionCode)
                .addOnSuccessListener(unused -> callback.onSuccess())
                .addOnFailureListener(e -> {
                    Log.w(TAG, "savePlayer: failed for session " + sessionCode, e);
                    callback.onFailure(e);
                });
    }

    /**
     * Checks whether a session exists and has not expired, without attaching a listener.
     *
     * @param sessionCode The code of the session to look up.
     * @param callback    Reports whether the session exists, or an error if that could not be determined.
     */
    public void sessionExists (@NonNull String sessionCode, @NonNull SessionExistsCallback callback) {
        withTimeout(db.collection(COLLECTION_SESSIONS).document(sessionCode).get(Source.SERVER), "sessionExists " + sessionCode)
                .addOnSuccessListener(doc -> callback.onResult(doc.exists() && !isExpired(doc)))
                .addOnFailureListener(e -> {
                    Log.w(TAG, "sessionExists: failed to check " + sessionCode, e);
                    callback.onFailure(e);
                });
    }

    /**
     * Looks up the expiry time of a session, so a player's profile can expire together with it.
     *
     * @param sessionCode The code of the session to look up.
     * @param callback    Reports the expiry time, or null if the session does not exist or has expired.
     */
    public void fetchSessionExpiry (@NonNull String sessionCode, @NonNull SessionExpiryCallback callback) {
        withTimeout(db.collection(COLLECTION_SESSIONS).document(sessionCode).get(Source.SERVER), "fetchSessionExpiry " + sessionCode)
                .addOnSuccessListener(doc -> callback.onResult(
                        doc.exists() && !isExpired(doc) ? doc.getTimestamp(KEY_EXPIRES_AT) : null))
                .addOnFailureListener(e -> {
                    Log.w(TAG, "fetchSessionExpiry: failed for " + sessionCode, e);
                    callback.onFailure(e);
                });
    }

    /**
     * Renews the expiry of a session and of all its player profiles, if that gains at least
     * {@link #MIN_EXTENSION_GAIN_DAYS} day. The session is renewed first; only then are the players
     * renewed, one by one, so a session with many players cannot hit the batch limit for rule
     * lookups. Best effort: failures are logged, and a player that fails to renew is retried on the
     * next renewal. Only the GM who owns the session is allowed to do this, so on any other device
     * it just logs and stops. No timeout: nobody waits for this.
     *
     * @param sessionCode The code of the session to renew.
     */
    public void extendSessionIfNeeded (@NonNull String sessionCode) {
        DocumentReference sessionRef = db.collection(COLLECTION_SESSIONS).document(sessionCode);
        sessionRef.get(Source.SERVER).addOnSuccessListener(sessionDoc -> {
            Timestamp current = sessionDoc.getTimestamp(KEY_EXPIRES_AT);
            long now = System.currentTimeMillis();
            long newExpiryMillis = now + TimeUnit.DAYS.toMillis(SESSION_RETENTION_DAYS);
            if (!sessionDoc.exists() || current == null || current.toDate().getTime() <= now) {
                return;
            }
            if (newExpiryMillis - current.toDate().getTime() < TimeUnit.DAYS.toMillis(MIN_EXTENSION_GAIN_DAYS)) {
                return;
            }
            Timestamp newExpiry = new Timestamp(new Date(newExpiryMillis));

            sessionRef.update(KEY_EXPIRES_AT, newExpiry)
                    .addOnSuccessListener(unused -> extendPlayers(sessionRef, newExpiry))
                    .addOnFailureListener(e ->
                            Log.w(TAG, "extendSessionIfNeeded: failed to renew session " + sessionCode, e));
        }).addOnFailureListener(e ->
                Log.w(TAG, "extendSessionIfNeeded: failed to read session " + sessionCode, e));
    }

    /**
     * Deletes this GM's own expired sessions (and their player documents). Runs quietly in the
     * background: failures are logged, not surfaced to the user, since this is best-effort
     * housekeeping. The expiry is checked here and not in the query, so no extra index is needed.
     *
     * @param gmUid The uid of the GM whose expired sessions should be cleaned up.
     */
    public void cleanupExpiredSessions (@NonNull String gmUid) {
        long now = System.currentTimeMillis();

        db.collection(COLLECTION_SESSIONS).whereEqualTo(KEY_GM_UID, gmUid).get().addOnSuccessListener(sessions -> {
            for (QueryDocumentSnapshot sessionDoc : sessions) {
                Timestamp expiresAt = sessionDoc.getTimestamp(KEY_EXPIRES_AT);
                if (expiresAt != null && expiresAt.toDate().getTime() < now) {
                    deleteSessionWithPlayers(sessionDoc.getReference());
                }
            }
        }).addOnFailureListener(e -> Log.w(TAG, "cleanupExpiredSessions: failed to query sessions", e));
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** A session past its expiry time counts as gone, matching the security rules. */
    private boolean isExpired (@NonNull DocumentSnapshot doc) {
        Timestamp expiresAt = doc.getTimestamp(KEY_EXPIRES_AT);
        return expiresAt != null && expiresAt.toDate().getTime() < System.currentTimeMillis();
    }

    /**
     * Deletes a session together with its players, as background cleanup. Uses
     * {@link #deleteSession} so the players are deleted before the session document; the rules
     * only allow the GM to delete players while the session still exists. Failures are logged
     * (by deleteSession) rather than surfaced.
     *
     * @param sessionRef Reference to the session document to delete, along with its players.
     */
    private void deleteSessionWithPlayers (@NonNull DocumentReference sessionRef) {
        deleteSession(sessionRef.getId(), new SessionDeleteCallback() {
            @Override
            public void onSuccess () {
                // Nothing to do: this is background cleanup
            }

            @Override
            public void onFailure (Exception e) {
                // Already logged by deleteSession; nothing to show, this is background cleanup
            }
        });
    }

    /**
     * Generates a random, human-friendly 6-character session code.
     *
     * @return A 6-character code drawn from {@link #ALLOWED_SESSION_CODE_CHARS}.
     */
    private String generateSessionCode () {
        Random random = new Random();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 6; i++) {
            sb.append(ALLOWED_SESSION_CODE_CHARS.charAt(random.nextInt(ALLOWED_SESSION_CODE_CHARS.length())));
        }
        return sb.toString();
    }

    /**
     * Renews the expiry of every player profile in a session, one write per player. Called after
     * the session itself has been renewed. Failures are logged per player and do not stop the others.
     *
     * @param sessionRef Reference to the session whose players should be renewed.
     * @param newExpiry  The new expiry time, the same as the session's.
     */
    private void extendPlayers (@NonNull DocumentReference sessionRef, @NonNull Timestamp newExpiry) {
        sessionRef.collection(COLLECTION_PLAYERS).get(Source.SERVER).addOnSuccessListener(players -> {
            for (QueryDocumentSnapshot playerDoc : players) {
                playerDoc.getReference().update(KEY_EXPIRES_AT, newExpiry).addOnFailureListener(e ->
                        Log.w(TAG, "extendPlayers: failed to renew player " + playerDoc.getId(), e));
            }
        }).addOnFailureListener(e ->
                Log.w(TAG, "extendPlayers: failed to read players of " + sessionRef.getId(), e));
    }

    /**
     * Fails the returned task if the given task has not finished within {@link #TIMEOUT_SECONDS}.
     * Needed because a Firestore write does not fail when there is no connection; it waits.
     * Note: the Firestore operation itself keeps running. A write that times out may still reach
     * the server later; for a session that means an unused session, which expires and is removed
     * by {@link #cleanupExpiredSessions} like any other.
     *
     * @param task The Firestore task to guard.
     * @param what Short description for the log and the exception message.
     * @return A task that completes with the original result, or fails with a TimeoutException.
     */
    private <T> Task<T> withTimeout (@NonNull Task<T> task, @NonNull String what) {
        TaskCompletionSource<T> source = new TaskCompletionSource<>();
        Runnable timeout = () -> source.trySetException(new TimeoutException(what + " timed out"));
        mMainHandler.postDelayed(timeout, TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
        task.addOnCompleteListener(t -> {
            mMainHandler.removeCallbacks(timeout);
            if (t.isSuccessful()) {
                source.trySetResult(t.getResult());
            } else {
                Exception e = t.getException();
                source.trySetException(e != null ? e : new Exception(what + " failed"));
            }
        });
        return source.getTask();
    }

    /**
     * Calculates the expiry for a session or player document: now plus
     * {@link #SESSION_RETENTION_DAYS} days. This is not a Firestore TTL field; expired sessions are
     * removed by {@link #cleanupExpiredSessions}, the security rules refuse new writes after this
     * moment, and the GM pushes it forward while the session is in use.
     * <p>
     * Keep {@link #SESSION_RETENTION_DAYS} within the 33-day cap in the Firestore rules, or creating
     * and extending sessions will be refused.
     *
     * @return A Timestamp {@link #SESSION_RETENTION_DAYS} days from now.
     */
    private Timestamp calculateExpiryTimestamp () {
        return new Timestamp(new Date(System.currentTimeMillis() + TimeUnit.DAYS.toMillis(SESSION_RETENTION_DAYS)));
    }
}