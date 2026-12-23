package nl.rekijan.pathfindersecretroller.feature.player;

import static nl.rekijan.pathfindersecretroller.app.AppConstants.PLAYER_MODEL_POSITION;

import android.os.Bundle;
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

import nl.rekijan.pathfindersecretroller.app.AppExtension;
import nl.rekijan.pathfindersecretroller.app.MainActivity;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.core.model.PlayerModel;
import nl.rekijan.pathfindersecretroller.core.model.SavesAndSpellAttack;
import nl.rekijan.pathfindersecretroller.feature.skill.SectionHeaderAdapter;
import nl.rekijan.pathfindersecretroller.core.model.SkillModel;
import nl.rekijan.pathfindersecretroller.feature.skill.DetailedSkillAdapter;
import nl.rekijan.pathfindersecretroller.core.util.CommonUtils;

/**
 * Class to handle the editing of a PlayerModel.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 7-3-2019
 */
public class EditPlayerFragment extends Fragment {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private EditText mPlayerNameEditText;
    private DetailedSkillAdapter mAdapter;
    private int mPosition;
    private RecyclerView mSkillRecyclerView;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Creates a new instance of EditPlayerFragment for a specific player position.
     *
     * @param position The position of the player in the adapter.
     * @return A new instance of EditPlayerFragment.
     */
    public static EditPlayerFragment newInstance(int position) {
        EditPlayerFragment fragment = new EditPlayerFragment();
        Bundle args = new Bundle();
        args.putInt(PLAYER_MODEL_POSITION, position);
        fragment.setArguments(args);
        return fragment;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Override methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            mPosition = getArguments().getInt(PLAYER_MODEL_POSITION);
        }
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, Bundle savedInstanceState) {
        View fragmentView = inflater.inflate(R.layout.fragment_player_edit, container, false);
        final AppExtension app = (AppExtension) requireActivity().getApplicationContext();

        mPlayerNameEditText = fragmentView.findViewById(R.id.player_name_editText);
        PlayerModel player = app.getLocalData().getPlayers().get(mPosition);
        mPlayerNameEditText.setText(player.getName());

        SavesAndSpellAttack.ensureEntries(player.getSkillModels());
        DetailedSkillAdapter savesAdapter = new DetailedSkillAdapter(app, true, position -> {
            // Saves and spell attack cannot be removed
        });
        savesAdapter.setSkills(player.getSkillModels());
        mAdapter = new DetailedSkillAdapter(app, false, skillPosition -> mAdapter.removeSkill(skillPosition));
        mAdapter.setSkills(player.getSkillModels());

        mSkillRecyclerView = fragmentView.findViewById(R.id.detailed_skill_recyclerView);
        mSkillRecyclerView.setHasFixedSize(true);
        LinearLayoutManager llm = new LinearLayoutManager(getActivity());
        mSkillRecyclerView.setLayoutManager(llm);
        mSkillRecyclerView.setAdapter(SectionHeaderAdapter.combine(app.getLocalData().isSavesSectionExpanded(),
                app.getLocalData()::setSavesSectionExpanded, savesAdapter, mAdapter));

        fragmentView.findViewById(R.id.add_skill_button).setOnClickListener(v -> {
            mAdapter.addSkill(new SkillModel(""));
            mSkillRecyclerView.smoothScrollToPosition(mSkillRecyclerView.getAdapter().getItemCount() - 1);
        });

        // Save and Delete as visible buttons at the bottom instead of toolbar icons
        fragmentView.findViewById(R.id.save_button).setOnClickListener(v -> savePlayerInfo());
        fragmentView.findViewById(R.id.delete_button).setOnClickListener(v -> removePlayerConfirm());

        return fragmentView;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Displays a confirmation dialog before removing a player. */
    private void removePlayerConfirm() {
        new MaterialAlertDialogBuilder(requireActivity())
                .setTitle(R.string.dialog_delete_title_player)
                .setMessage(R.string.dialog_delete_message_player)
                .setPositiveButton(R.string.dialog_about_confirm_deletion, (dialog, id) -> removePlayer())
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    /** Removes the player from the app and closes the fragment. */
    private void removePlayer() {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        app.getLocalData().removePlayer(mPosition);
        MainActivity activity = (MainActivity) getActivity();
        if (activity != null) {
            activity.removeFragment(this);
        }
    }

    /** Saves the updated player information and closes the fragment. */
    private void savePlayerInfo() {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();

        String textFromEditText = mPlayerNameEditText.getText().toString();
        boolean isNameUnique = CommonUtils.getInstance().isPlayerNameUnique(textFromEditText, app.getLocalData().getPlayers());
        if (isNameUnique) {
            app.getLocalData().getPlayers().get(mPosition).setName(mPlayerNameEditText.getText().toString());
        } else if (!textFromEditText.equals(app.getLocalData().getPlayers().get(mPosition).getName())) {
            Toast.makeText(app, app.getText(R.string.error_name_not_unique), Toast.LENGTH_LONG).show();
        }

        app.getLocalData().notifyPlayersChanged();
        app.getLocalData().save();
        MainActivity activity = (MainActivity) getActivity();
        if (activity != null) {
            activity.removeFragment(this);
        }
    }
}