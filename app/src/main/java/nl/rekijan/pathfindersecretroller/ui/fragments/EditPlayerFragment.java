package nl.rekijan.pathfindersecretroller.ui.fragments;

import static nl.rekijan.pathfindersecretroller.AppConstants.PLAYER_MODEL_POSITION;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import nl.rekijan.pathfindersecretroller.AppExtension;
import nl.rekijan.pathfindersecretroller.MainActivity;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.models.PlayerModel;
import nl.rekijan.pathfindersecretroller.models.SkillModel;
import nl.rekijan.pathfindersecretroller.ui.adapter.DetailedSkillAdapter;
import nl.rekijan.pathfindersecretroller.utilities.CommonUtils;

/**
 * Class to handle the editing of a PlayerModel.
 *
 * @author Erik-Jan Krielen ej.krielen@gmail.com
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
        View fragmentView = inflater.inflate(R.layout.fragment_edit_player, container, false);
        final AppExtension app = (AppExtension) requireActivity().getApplicationContext();

        mPlayerNameEditText = fragmentView.findViewById(R.id.player_name_editText);
        PlayerModel player = app.getPlayerAdapter().getPlayers().get(mPosition);
        mPlayerNameEditText.setText(player.getName());

        mAdapter = new DetailedSkillAdapter(app, skillPosition -> mAdapter.removeSkill(skillPosition));
        mAdapter.setSkills(player.getSkillModels());

        mSkillRecyclerView = fragmentView.findViewById(R.id.detailed_skill_recyclerView);
        mSkillRecyclerView.setHasFixedSize(true);
        LinearLayoutManager llm = new LinearLayoutManager(getActivity());
        mSkillRecyclerView.setLayoutManager(llm);
        mSkillRecyclerView.setAdapter(mAdapter);

        fragmentView.findViewById(R.id.add_skill_button).setOnClickListener(v -> {
            mAdapter.addSkill(new SkillModel(""));
            mSkillRecyclerView.smoothScrollToPosition(mAdapter.getItemCount() - 1);
        });

        requireActivity().addMenuProvider(new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                menuInflater.inflate(R.menu.menu_edit_player, menu);
            }

            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem menuItem) {
                int itemId = menuItem.getItemId();
                if (itemId == R.id.menu_action_save_edit_player) {
                    savePlayerInfo();
                    return true;
                } else if (itemId == R.id.menu_action_remove_edit_player) {
                    removePlayerConfirm();
                    return true;
                }
                return false;
            }
        }, getViewLifecycleOwner(), Lifecycle.State.RESUMED);

        return fragmentView;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Displays a confirmation dialog before removing a player. */
    private void removePlayerConfirm() {
        AlertDialog.Builder builder = new AlertDialog.Builder(getActivity(), R.style.AlertDialogStyle);
        builder.setMessage(this.getString(R.string.dialog_delete_message_player))
                .setTitle(this.getString(R.string.dialog_delete_title_player));
        builder.setPositiveButton(this.getString(R.string.dialog_about_confirm_deletion), (dialog, id) -> removePlayer());
        builder.setNegativeButton(this.getString(R.string.dialog_cancel), (dialogInterface, i) -> {
        });

        AlertDialog dialog = builder.create();
        dialog.show();
    }

    /** Removes the player from the app and closes the fragment. */
    private void removePlayer() {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        app.getPlayerAdapter().remove(mPosition);
        MainActivity activity = (MainActivity) getActivity();
        if (activity != null) {
            activity.removeFragment(this);
        }
    }

    /** Saves the updated player information and closes the fragment. */
    private void savePlayerInfo() {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();

        String textFromEditText = mPlayerNameEditText.getText().toString();
        boolean isNameUnique = CommonUtils.getInstance().isPlayerNameUnique(textFromEditText, app.getPlayerAdapter().getPlayers());
        if (isNameUnique) {
            app.getPlayerAdapter().getPlayers().get(mPosition).setName(mPlayerNameEditText.getText().toString());
        } else if (!textFromEditText.equals(app.getPlayerAdapter().getPlayers().get(mPosition).getName())) {
            Toast.makeText(app, app.getText(R.string.error_name_not_unique), Toast.LENGTH_LONG).show();
        }

        app.getPlayerAdapter().notifyItemChanged(mPosition);
        app.saveData();
        MainActivity activity = (MainActivity) getActivity();
        if (activity != null) {
            activity.removeFragment(this);
        }
    }
}