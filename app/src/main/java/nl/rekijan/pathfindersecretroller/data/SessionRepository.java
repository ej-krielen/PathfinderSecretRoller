package nl.rekijan.pathfindersecretroller.data;

import androidx.annotation.NonNull;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;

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
 */
public class SessionRepository {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constants
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private static final String COLLECTION_SESSIONS = "sessions";
    private static final String COLLECTION_PLAYERS = "players";
    private static final String SESSION_CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // no 0/O/1/I, avoids mix-ups
    private static final String SESSION_CREATED_AT = "createdAt";
    private static final String SESSION_NAMES = "name";
    private static final String SESSION_GM_UID = "gmUid";
    private static final String SESSION_EXPIRES_AT = "expiresAt";
    private static final String SESSION_SKILL_MODELS = "skillModels";
    private static final long SESSION_RETENTION_DAYS = 7;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Listeners
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Callback for creating a new session. */
    public interface SessionStartCallback {
        void onSuccess (String sessionCode);
        void onFailure (Exception e);
    }

    /** Callback for a player sending data to the GM */
    public interface SaveCallback {
        void onSuccess ();
        void onFailure (Exception e);
    }

    /** Callback for the live player's listener. */
    public interface PlayersUpdateListener {
        void onPlayersUpdated (List<PlayerModel> players);
        void onError (Exception e);
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Creates a new session document with a freshly generated code, owned by gmUid. Also kicks off
     * cleanup of this GM's old sessions in the background. Reports the generated code
     * back via the callback. */
    public void startSession (@NonNull String gmUid, @NonNull SessionStartCallback callback) {
        String code = generateSessionCode();

        Map<String, Object> sessionData = new HashMap<>();
        sessionData.put(SESSION_CREATED_AT, FieldValue.serverTimestamp());
        sessionData.put(SESSION_GM_UID, gmUid);
        sessionData.put(SESSION_EXPIRES_AT, expiresInDays(SESSION_RETENTION_DAYS));

        db.collection(COLLECTION_SESSIONS).document(code).set(sessionData)
                .addOnSuccessListener(unused -> {
                    callback.onSuccess(code);
                    cleanupOldSessions(gmUid);})
                .addOnFailureListener(callback :: onFailure);
    }

    /** Attaches a live listener to sessions/{code}/players. Fires with the full, current player list
     * on every change. Caller owns the returned ListenerRegistration and must remove() it when done
     * (e.g. in onDestroyView) to stop background reads. */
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

    /** Uploads a player's profile (name + skills) to sessions/{code}/players/{uid}, with a TTL expiry matching the session retention period.
     * Only profile fields are written — no GM-only roll state */
    public void savePlayerToSession (@NonNull String sessionCode, @NonNull String playerUid, @NonNull PlayerModel player, @NonNull SaveCallback callback) {
        Map<String, Object> playerData = new HashMap<>();
        playerData.put(SESSION_NAMES, player.getName());
        playerData.put(SESSION_SKILL_MODELS, player.getSkillModels());
        playerData.put(SESSION_EXPIRES_AT, expiresInDays(SESSION_RETENTION_DAYS));

        db.collection(COLLECTION_SESSIONS).document(sessionCode).collection(COLLECTION_PLAYERS).document(playerUid).set(playerData).addOnSuccessListener(unused -> callback.onSuccess()).addOnFailureListener(callback :: onFailure);
    }

    /** Deletes this GM's own sessions (and their player documents) older than the retention period.
     * Runs quietly in the background — failures are ignored, since this is best-effort housekeeping, not a user-facing action. */
    private void cleanupOldSessions (@NonNull String gmUid) {
        Timestamp cutoff = new Timestamp(new Date(System.currentTimeMillis() - TimeUnit.DAYS.toMillis(SESSION_RETENTION_DAYS)));

        db.collection(COLLECTION_SESSIONS).whereEqualTo(SESSION_GM_UID, gmUid).whereLessThan(SESSION_CREATED_AT, cutoff).get().addOnSuccessListener(sessions -> {
            for (QueryDocumentSnapshot sessionDoc : sessions) {
                deleteSessionWithPlayers(sessionDoc.getReference());
            }
        });
    }

    /** Deletes a session's players subcollection first, then the session document itself. */
    private void deleteSessionWithPlayers (@NonNull DocumentReference sessionRef) {
        sessionRef.collection(COLLECTION_PLAYERS).get().addOnSuccessListener(players -> {
            for (QueryDocumentSnapshot playerDoc : players) {
                playerDoc.getReference().delete();
            }
            sessionRef.delete();
        });
    }

    /** Generates a random, human-friendly 6-character session code. */
    private String generateSessionCode () {
        Random random = new Random();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 6; i++) {
            sb.append(SESSION_CODE_CHARS.charAt(random.nextInt(SESSION_CODE_CHARS.length())));
        }
        return sb.toString();
    }

    private Timestamp expiresInDays (long days) {
        return new Timestamp(new Date(System.currentTimeMillis() + TimeUnit.DAYS.toMillis(days)));
    }
}