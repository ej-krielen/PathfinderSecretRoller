package nl.rekijan.pathfindersecretroller.data;

import android.util.Log;

import androidx.annotation.NonNull;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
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

import nl.rekijan.pathfindersecretroller.models.PlayerModel;

/**
 * Owns all Firestore access for sessions and their players. Fragments talk
 * to this class instead of calling FirebaseFirestore directly, so the
 * data-access details (paths, field names, TTL handling) live in one place.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 15-9-2026
 */
public class SessionRepository {
    /// /////////////////////////////////////////////////////////////////////////////////////////////
    /// Constants
    /// /////////////////////////////////////////////////////////////////////////////////////////////
    private static final String COLLECTION_SESSIONS = "sessions";
    private static final String COLLECTION_PLAYERS = "players";
    private static final String ALLOWED_SESSION_CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // no 0/O/1/I, avoids mix-ups
    private static final String KEY_CREATED_AT = "createdAt";
    private static final String KEY_NAME = "name";
    private static final String KEY_GM_UID = "gmUid";
    private static final String KEY_EXPIRES_AT = "expiresAt";
    private static final String KEY_SKILL_MODELS = "skillModels";
    private static final long SESSION_RETENTION_DAYS = 7;

    /// /////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    /// /////////////////////////////////////////////////////////////////////////////////////////////
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Callback for creating a new session.
     */
    public interface SessionStartCallback {
        void onSuccess (String sessionCode);

        void onFailure (Exception e);
    }

    /**
     * Callback for a player sending data to the GM
     */
    public interface SaveCallback {
        void onSuccess ();

        void onFailure (Exception e);
    }

    /**
     * Listener for live updates to the player list in a session.
     */
    public interface PlayersUpdateListener {
        void onPlayersUpdated (List<PlayerModel> players);

        void onError (FirebaseFirestoreException error);
    }

    /**
     * Creates a new session document with a freshly generated code, owned by gmUid. Also kicks off
     * cleanup of this GM's old sessions in the background. Reports the generated code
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

        db.collection(COLLECTION_SESSIONS).document(code).set(sessionData).addOnSuccessListener(unused -> {
            callback.onSuccess(code);
            cleanupOldSessions(gmUid);
        }).addOnFailureListener(callback :: onFailure);
    }

    /**
     * Attaches a live listener to sessions/{code}/players. Fires with the full, current player list
     * on every change. Caller owns the returned ListenerRegistration and must remove() it when done
     * (e.g. in onDestroyView) to stop background reads.
     *
     * @param sessionCode The code of the session to listen to.
     * @param listener    Receives the full player list on every change, or an error.
     * @return The ListenerRegistration to remove() when the listener is no longer needed.
     */
    @NonNull
    public ListenerRegistration listenToPlayers (@NonNull String sessionCode, @NonNull PlayersUpdateListener listener) {
        return db.collection(COLLECTION_SESSIONS).document(sessionCode).collection(COLLECTION_PLAYERS).addSnapshotListener((querySnapshot, error) -> {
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
     * Uploads a player's profile (name + skills) to sessions/{code}/players/{uid}, with a TTL expiry
     * matching the session retention period. Only profile fields are written — no GM-only roll state.
     *
     * @param sessionCode The code of the session to save the player to.
     * @param playerUid   The uid of the player, used as the document id.
     * @param player      The player's current profile (name + skills) to upload.
     * @param callback    Reports success or failure of the upload.
     */
    public void savePlayer (@NonNull String sessionCode, @NonNull String playerUid, @NonNull PlayerModel player, @NonNull SaveCallback callback) {
        Map<String, Object> playerData = new HashMap<>();
        playerData.put(KEY_NAME, player.getName());
        playerData.put(KEY_SKILL_MODELS, player.getSkillModels());
        playerData.put(KEY_EXPIRES_AT, calculateExpiryTimestamp());

        db.collection(COLLECTION_SESSIONS).document(sessionCode).collection(COLLECTION_PLAYERS).document(playerUid).set(playerData).addOnSuccessListener(unused -> callback.onSuccess()).addOnFailureListener(callback :: onFailure);
    }

    /** Callback for checking whether a session exists. */
    public interface SessionExistsCallback {
        void onResult(boolean exists);

        void onFailure(Exception e);
    }

    /**
     * Checks whether a session document exists, without attaching a listener.
     *
     * @param sessionCode The code of the session to look up.
     * @param callback    Reports whether the session exists, or an error if that could not be determined.
     */
    public void sessionExists(@NonNull String sessionCode, @NonNull SessionExistsCallback callback) {
        db.collection(COLLECTION_SESSIONS).document(sessionCode).get(Source.SERVER)
                .addOnSuccessListener(doc -> callback.onResult(doc.exists()))
                .addOnFailureListener(callback::onFailure);
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Deletes this GM's own sessions (and their player documents) older than the retention period.
     * Runs quietly in the background — failures are logged, not surfaced to the user, since this is
     * best-effort housekeeping rather than a user-facing action.
     *
     * @param gmUid The uid of the GM whose old sessions should be cleaned up.
     */
    private void cleanupOldSessions (@NonNull String gmUid) {
        Timestamp cutoff = new Timestamp(new Date(System.currentTimeMillis() - TimeUnit.DAYS.toMillis(SESSION_RETENTION_DAYS)));

        db.collection(COLLECTION_SESSIONS).whereEqualTo(KEY_GM_UID, gmUid).whereLessThan(KEY_CREATED_AT, cutoff).get().addOnSuccessListener(sessions -> {
            for (QueryDocumentSnapshot sessionDoc : sessions) {
                deleteSessionWithPlayers(sessionDoc.getReference());
            }
        }).addOnFailureListener(e -> Log.w("SessionRepository", "cleanupOldSessions: failed to query old sessions", e));
    }

    /**
     * Deletes a session's players subcollection first, then the session document itself.
     * Failures at any step are logged rather than surfaced, since this runs as background cleanup.
     *
     * @param sessionRef Reference to the session document to delete, along with its players.
     */
    private void deleteSessionWithPlayers (@NonNull DocumentReference sessionRef) {
        sessionRef.collection(COLLECTION_PLAYERS).get().addOnSuccessListener(players -> {
            for (QueryDocumentSnapshot playerDoc : players) {
                playerDoc.getReference().delete().addOnFailureListener(e -> Log.w("SessionRepository", "cleanupOldSessions: failed to delete player " + playerDoc.getId(), e));
            }
            sessionRef.delete().addOnFailureListener(e -> Log.w("SessionRepository", "cleanupOldSessions: failed to delete session " + sessionRef.getId(), e));
        }).addOnFailureListener(e -> Log.w("SessionRepository", "cleanupOldSessions: failed to fetch players for session " + sessionRef.getId(), e));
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
     * Calculates a future Timestamp based on current time plus a given number of days.
     * Used for Firestore TTL (Time To Live) fields.
     *
     * @return A Timestamp {@link #SESSION_RETENTION_DAYS} days from now.
     */
    private Timestamp calculateExpiryTimestamp () {
        return new Timestamp(new Date(System.currentTimeMillis() + TimeUnit.DAYS.toMillis(SessionRepository.SESSION_RETENTION_DAYS)));
    }
}