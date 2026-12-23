package nl.rekijan.pathfindersecretroller.feature.player;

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

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.ArrayList;
import java.util.Locale;

import nl.rekijan.pathfindersecretroller.app.AppExtension;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.feature.session.SessionRepository;
import nl.rekijan.pathfindersecretroller.core.model.PlayerModel;
import nl.rekijan.pathfindersecretroller.core.model.ProfileModel;
import nl.rekijan.pathfindersecretroller.core.model.SavesAndSpellAttack;
import nl.rekijan.pathfindersecretroller.feature.skill.SectionHeaderAdapter;
import nl.rekijan.pathfindersecretroller.core.model.SkillModel;
import nl.rekijan.pathfindersecretroller.feature.skill.DetailedSkillAdapter;

/**
 * Screen for a player profile: fills in their character (name + skills), then
 * uploads it to Firestore under sessions/{code}/players/{uid} so the GM
 * can load it. The character and the last used code belong to the active profile.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 16-9-2026
 */
public class PlayerCharacterFragment extends Fragment {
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
        String lastCode = app.getLocalData().getPlayerLastSessionCode();
        if (!TextUtils.isEmpty(lastCode)) {
            mSessionCodeEditText.setText(lastCode);
        }

        mMyPlayer = loadOrCreateMyPlayer(app);
        mPlayerNameEditText.setText(mMyPlayer.getName());

        SavesAndSpellAttack.ensureEntries(mMyPlayer.getSkillModels());
        DetailedSkillAdapter savesAdapter = new DetailedSkillAdapter(app, true, position -> {
            // Saves and spell attack cannot be removed
        });
        savesAdapter.setSkills(mMyPlayer.getSkillModels());
        mAdapter = new DetailedSkillAdapter(app, false, position -> mAdapter.removeSkill(position));
        mAdapter.setSkills(mMyPlayer.getSkillModels());

        mSkillRecyclerView = view.findViewById(R.id.detailed_skill_recyclerView);
        mSkillRecyclerView.setHasFixedSize(true);
        mSkillRecyclerView.setLayoutManager(new LinearLayoutManager(getActivity()));
        mSkillRecyclerView.setAdapter(SectionHeaderAdapter.combine(app.getLocalData().isSavesSectionExpanded(),
                app.getLocalData()::setSavesSectionExpanded, savesAdapter, mAdapter));

        view.findViewById(R.id.add_skill_button).setOnClickListener(v -> {
            mAdapter.addSkill(new SkillModel(""));
            mSkillRecyclerView.smoothScrollToPosition(mSkillRecyclerView.getAdapter().getItemCount() - 1);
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

        // All profiles on this device share one Firebase uid, so a second character sent to the
        // same session would replace the first one there
        ProfileModel active = app.getProfileStore().getActiveProfile();
        ProfileModel other = app.getProfileStore().findOtherPlayerProfileInSession(
                sessionCode, active != null ? active.getId() : null);
        if (other != null) {
            new MaterialAlertDialogBuilder(requireActivity())
                    .setTitle(R.string.dialog_same_session_title)
                    .setMessage(getString(R.string.dialog_same_session_message, other.getName()))
                    .setPositiveButton(R.string.button_send_anyway, (d, w) -> checkAndUpload(app, sessionCode, currentUser.getUid()))
                    .setNegativeButton(R.string.dialog_cancel, null)
                    .show();
            return;
        }
        checkAndUpload(app, sessionCode, currentUser.getUid());
    }

    /** Checks that the session exists, then uploads the character to it. */
    private void checkAndUpload(AppExtension app, String code, String uid) {
        Toast.makeText(app, R.string.status_sending_to_gm, Toast.LENGTH_SHORT).show();

        mSessionRepository.fetchSessionExpiry(code, new SessionRepository.SessionExpiryCallback() {
            @Override
            public void onResult(@Nullable Timestamp expiresAt) {
                if (expiresAt == null) {
                    app.getLocalData().forgetPlayerLastSessionCode(code);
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
                app.getLocalData().setPlayerLastSessionCode(code);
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