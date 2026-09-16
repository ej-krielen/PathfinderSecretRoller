package nl.rekijan.pathfindersecretroller.ui.fragments;

import android.os.Bundle;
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

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.ArrayList;

import nl.rekijan.pathfindersecretroller.AppExtension;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.data.SessionRepository;
import nl.rekijan.pathfindersecretroller.models.PlayerModel;
import nl.rekijan.pathfindersecretroller.models.SkillModel;
import nl.rekijan.pathfindersecretroller.ui.adapter.DetailedSkillAdapter;

/**
 * Screen for a Player: fills in their character (name + skills), then
 * uploads it to Firestore under sessions/{code}/players/{uid} so the GM
 * can load it. The character data itself is also saved locally, so it
 * survives between sessions without needing to be re-typed.
 */
public class PlayerCharacterFragment extends Fragment {

    private final SessionRepository sessionRepository = new SessionRepository();
    private EditText sessionCodeEditText;
    private EditText playerNameEditText;
    private DetailedSkillAdapter mAdapter;
    private PlayerModel myPlayer;
    private RecyclerView skillRecyclerView;

    public static PlayerCharacterFragment newInstance() {
        return new PlayerCharacterFragment();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_player_join, container, false);
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();

        sessionCodeEditText = view.findViewById(R.id.session_code_editText);
        playerNameEditText = view.findViewById(R.id.player_name_editText);

        myPlayer = loadOrCreateMyPlayer(app);
        playerNameEditText.setText(myPlayer.getName());

        mAdapter = new DetailedSkillAdapter(app, position -> {
            myPlayer.getSkillModels().remove(position);
            mAdapter.notifyDataSetChanged();
        });
        mAdapter.setList(myPlayer.getSkillModels());

        skillRecyclerView = view.findViewById(R.id.detailed_skill_recyclerView);
        skillRecyclerView.setHasFixedSize(true);
        skillRecyclerView.setLayoutManager(new LinearLayoutManager(getActivity()));
        skillRecyclerView.setAdapter(mAdapter);

        view.findViewById(R.id.add_skill_button).setOnClickListener(v -> {
            myPlayer.getSkillModels().add(new SkillModel(""));
            mAdapter.notifyDataSetChanged();
            skillRecyclerView.smoothScrollToPosition(mAdapter.getItemCount() - 1);
        });

        view.findViewById(R.id.button_send_to_gm).setOnClickListener(v -> sendToGm(app));

        return view;
    }

    /**
     * Loads the player's previously saved character, or creates a fresh one
     * based on the app's default skill list (same skills the GM tracks).
     */
    private PlayerModel loadOrCreateMyPlayer(AppExtension app) {
        PlayerModel existing = app.getMyPlayer();
        if (existing != null) {
            return existing;
        }
        PlayerModel fresh = new PlayerModel("");
        ArrayList<SkillModel> skills = new ArrayList<>();
        for (SkillModel defaultSkill : app.getSkillAdapter().getList()) {
            skills.add(new SkillModel(defaultSkill.getName()));
        }
        fresh.setSkillModels(skills);
        return fresh;
    }

    private void sendToGm(AppExtension app) {
        String sessionCode = sessionCodeEditText.getText().toString().trim();
        String name = playerNameEditText.getText().toString().trim();

        if (TextUtils.isEmpty(sessionCode)) {
            Toast.makeText(app, R.string.error_missing_session_code, Toast.LENGTH_LONG).show();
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

        myPlayer.setName(name);
        app.saveMyPlayer(myPlayer);

        Toast.makeText(app, R.string.status_sending_to_gm, Toast.LENGTH_SHORT).show();

        sessionRepository.savePlayerToSession(sessionCode, currentUser.getUid(), myPlayer, new SessionRepository.SaveCallback() {
            @Override
            public void onSuccess() {
                Toast.makeText(app, R.string.status_send_success, Toast.LENGTH_LONG).show();
            }

            @Override
            public void onFailure(Exception e) {
                Toast.makeText(app, R.string.status_send_failure, Toast.LENGTH_LONG).show();
            }
        });
    }
}