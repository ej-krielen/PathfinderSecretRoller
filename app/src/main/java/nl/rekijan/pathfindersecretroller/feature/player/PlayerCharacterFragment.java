package nl.rekijan.pathfindersecretroller.feature.player;

import static nl.rekijan.pathfindersecretroller.app.AppConstants.SHARED_PREF_TAG;

import android.content.Context;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.ArrayList;
import java.util.Locale;

import nl.rekijan.pathfindersecretroller.app.AppExtension;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.feature.session.SessionRepository;
import nl.rekijan.pathfindersecretroller.core.model.PlayerModel;
import nl.rekijan.pathfindersecretroller.core.model.SkillModel;
import nl.rekijan.pathfindersecretroller.feature.skill.DetailedSkillAdapter;

/**
 * Screen for a Player: fills in their character (name + skills), then
 * uploads it to Firestore under sessions/{code}/players/{uid} so the GM
 * can load it.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 16-9-2026
 */
public class PlayerCharacterFragment extends Fragment {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constants
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Preference key for the session code this player last sent a character to. */
    private static final String PREF_PLAYER_LAST_CODE = "player_last_session_code";

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private final SessionRepository mSessionRepository = new SessionRepository();
    private EditText mSessionCodeEditText;
    private EditText mPlayerNameEditText;
    private DetailedSkillAdapter mAdapter;
    private PlayerModel mMyPlayer;
    private RecyclerView mSkillRecyclerView;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Creates a new instance of PlayerCharacterFragment.
     *
     * @return A new instance of PlayerCharacterFragment.
     */
    public static PlayerCharacterFragment newInstance() {
        return new PlayerCharacterFragment();
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Override methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_player_character, container, false);
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();

        mSessionCodeEditText = view.findViewById(R.id.session_code_editText);
        mPlayerNameEditText = view.findViewById(R.id.player_name_editText);

        InputFilter[] existing = mSessionCodeEditText.getFilters();
        InputFilter[] filters = new InputFilter[existing.length + 1];
        System.arraycopy(existing, 0, filters, 0, existing.length);
        filters[existing.length] = new InputFilter.AllCaps();
        mSessionCodeEditText.setFilters(filters);

        // Fill in the code this player used last time
        String lastCode = app.getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE)
                .getString(PREF_PLAYER_LAST_CODE, null);
        if (!TextUtils.isEmpty(lastCode)) {
            mSessionCodeEditText.setText(lastCode);
        }

        mMyPlayer = loadOrCreateMyPlayer(app);
        mPlayerNameEditText.setText(mMyPlayer.getName());

        mAdapter = new DetailedSkillAdapter(app, position -> mAdapter.removeSkill(position));
        mAdapter.setSkills(mMyPlayer.getSkillModels());

        mSkillRecyclerView = view.findViewById(R.id.detailed_skill_recyclerView);
        mSkillRecyclerView.setHasFixedSize(true);
        mSkillRecyclerView.setLayoutManager(new LinearLayoutManager(getActivity()));
        mSkillRecyclerView.setAdapter(mAdapter);

        view.findViewById(R.id.add_skill_button).setOnClickListener(v -> {
            mAdapter.addSkill(new SkillModel(""));
            mSkillRecyclerView.smoothScrollToPosition(mAdapter.getItemCount() - 1);
        });

        view.findViewById(R.id.button_send_to_gm).setOnClickListener(v -> sendToGm(app));

        return view;
    }

    @Override
    public void onPause () {
        super.onPause();
        saveLocalDraft();
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Loads the player's previously saved character, or creates a fresh one
     * based on the app's default skill list (same skills the GM tracks).
     */
    private PlayerModel loadOrCreateMyPlayer(AppExtension app) {
        PlayerModel existing = app.getLocalData().getMyPlayer();
        if (existing != null) {
            return existing;
        }
        PlayerModel fresh = new PlayerModel("");
        ArrayList<SkillModel> skills = new ArrayList<>();
        for (SkillModel defaultSkill : app.getLocalData().getSkills()) {
            skills.add(new SkillModel(defaultSkill.getName()));
        }
        fresh.setSkillModels(skills);
        return fresh;
    }

    /**
     * Saves the local player profile and uploads it to the GM's session.
     *
     * @param app The application context.
     */
    private void sendToGm(AppExtension app) {
        String sessionCode = mSessionCodeEditText.getText().toString().trim().toUpperCase(Locale.ROOT);
        String name = mPlayerNameEditText.getText().toString().trim();

        if (TextUtils.isEmpty(sessionCode)) {
            Toast.makeText(app, R.string.error_session_code_empty, Toast.LENGTH_LONG).show();
            return;
        }
        if (TextUtils.isEmpty(name)) {
            Toast.makeText(app, R.string.error_missing_player_name, Toast.LENGTH_LONG).show();
            return;
        }

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(app, R.string.error_not_signed_in, Toast.LENGTH_LONG).show();
            return;
        }

        saveLocalDraft();

        Toast.makeText(app, R.string.status_sending_to_gm, Toast.LENGTH_SHORT).show();

        final String code = sessionCode;
        final String uid = currentUser.getUid();

        mSessionRepository.fetchSessionExpiry(code, new SessionRepository.SessionExpiryCallback() {
            @Override
            public void onResult(@Nullable Timestamp expiresAt) {
                if (expiresAt == null) {
                    android.content.SharedPreferences prefs = app.getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE);
                    if (code.equals(prefs.getString(PREF_PLAYER_LAST_CODE, null))) {
                        prefs.edit().remove(PREF_PLAYER_LAST_CODE).apply();
                    }
                    Toast.makeText(app, R.string.error_session_not_found, Toast.LENGTH_LONG).show();
                    return;
                }
                uploadPlayer(app, code, uid, expiresAt);
            }

            @Override
            public void onFailure(Exception e) {
                Toast.makeText(app, R.string.error_session_check_failed, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void uploadPlayer(AppExtension app, String code, String uid, Timestamp expiresAt) {
        mSessionRepository.savePlayer(code, uid, mMyPlayer, expiresAt, new SessionRepository.CompletionCallback() {
            @Override
            public void onSuccess() {
                app.getSharedPreferences(SHARED_PREF_TAG, Context.MODE_PRIVATE)
                        .edit().putString(PREF_PLAYER_LAST_CODE, code).apply();
                Toast.makeText(app, R.string.status_send_success, Toast.LENGTH_LONG).show();
            }

            @Override
            public void onFailure(Exception e) {
                Toast.makeText(app, R.string.status_send_failure, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void saveLocalDraft() {
        if (mMyPlayer == null || mPlayerNameEditText == null) {
            return;
        }
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        mMyPlayer.setName(mPlayerNameEditText.getText().toString().trim());
        app.getLocalData().saveMyPlayer(mMyPlayer);
    }
}