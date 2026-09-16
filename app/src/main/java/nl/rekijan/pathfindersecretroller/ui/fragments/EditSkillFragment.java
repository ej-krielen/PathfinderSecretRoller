package nl.rekijan.pathfindersecretroller.ui.fragments;

import static nl.rekijan.pathfindersecretroller.AppConstants.SKILL_MODEL_POSITION;

import android.app.AlertDialog;
import android.content.DialogInterface;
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

import nl.rekijan.pathfindersecretroller.AppExtension;
import nl.rekijan.pathfindersecretroller.MainActivity;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.models.PlayerModel;
import nl.rekijan.pathfindersecretroller.models.SkillModel;
import nl.rekijan.pathfindersecretroller.utilities.CommonUtils;

/**
 * Fragment to handle the editing of a SkillModel.
 *
 * @author Erik-Jan Krielen ej.krielen@gmail.com
 * @since 7-3-2019
 */
public class EditSkillFragment extends Fragment {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private EditText mSkillNameEditText;
    private int mPosition;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Creates a new instance of EditSkillFragment for a specific skill position.
     *
     * @param position The position of the skill in the adapter.
     * @return A new instance of EditSkillFragment.
     */
    public static EditSkillFragment newInstance(int position) {
        EditSkillFragment fragment = new EditSkillFragment();
        Bundle args = new Bundle();
        args.putInt(SKILL_MODEL_POSITION, position);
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
            mPosition = getArguments().getInt(SKILL_MODEL_POSITION);
        }
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, Bundle savedInstanceState) {
        View fragmentView = inflater.inflate(R.layout.fragment_edit_skill, container, false);
        final AppExtension app = (AppExtension) requireActivity().getApplicationContext();

        mSkillNameEditText = fragmentView.findViewById(R.id.skill_name_editText);
        SkillModel skill = app.getSkillAdapter().getSkills().get(mPosition);
        mSkillNameEditText.setText(skill.getName());


        requireActivity().addMenuProvider(new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                menuInflater.inflate(R.menu.menu_edit_skill, menu);
            }

            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem menuItem) {
                int itemId = menuItem.getItemId();
                if (itemId == R.id.menu_action_save_edit_skill) {
                    saveSkillInfo();
                    return true;
                } else if (itemId == R.id.menu_action_delete_edit_skill) {
                    deleteSkillConfirm();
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
    /** Displays a confirmation dialog before removing a skill. */
    private void deleteSkillConfirm() {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        if (app.getCurrentSessionCode() != null) {
            Toast.makeText(app, R.string.error_manage_skills_during_session, Toast.LENGTH_LONG).show();
            return;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(getActivity(), R.style.AlertDialogStyle);
        builder.setMessage(this.getString(R.string.dialog_delete_message_skill))
                .setTitle(this.getString(R.string.dialog_delete_title_skill));
        builder.setPositiveButton(this.getString(R.string.dialog_about_confirm_deletion), (dialog, id) -> deleteSkill());
        builder.setNegativeButton(this.getString(R.string.dialog_cancel), (dialogInterface, i) -> {
        });

        AlertDialog dialog = builder.create();
        dialog.show();
    }

    /** Removes the skill from the app and all its players, then closes the fragment. */
    private void deleteSkill() {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        String skillName = app.getSkillAdapter().getSkills().get(mPosition).getName();

        for (PlayerModel p : app.getPlayerAdapter().getPlayers()) {
            SkillModel toRemove = null;
            for (SkillModel s : p.getSkillModels()) {
                if (s.getName().equals(skillName)) {
                    toRemove = s;
                    break;
                }
            }
            if (toRemove != null) {
                p.getSkillModels().remove(toRemove);
            }
        }
        app.getSkillAdapter().remove(mPosition);
        MainActivity activity = (MainActivity) getActivity();
        if (activity != null) {
            activity.removeFragment(this);
        }
    }

    /** Saves the updated skill information and closes the fragment. */
    private void saveSkillInfo() {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();

        if (app.getCurrentSessionCode() != null) {
            Toast.makeText(app, R.string.error_manage_skills_during_session, Toast.LENGTH_LONG).show();
            return;
        }

        String textFromEditText = mSkillNameEditText.getText().toString();
        boolean isNameUnique = CommonUtils.getInstance().isSkillNameUnique(textFromEditText, app.getSkillAdapter().getSkills());
        if (isNameUnique) {
            String oldName = app.getSkillAdapter().getSkills().get(mPosition).getName();
            String newName = mSkillNameEditText.getText().toString();
            for (PlayerModel p : app.getPlayerAdapter().getPlayers()) {
                for (SkillModel s : p.getSkillModels()) {
                    if (s.getName().equals(oldName)) {
                        s.setName(newName);
                    }
                }
            }
            app.getSkillAdapter().getSkills().get(mPosition).setName(newName);
            app.getSkillAdapter().notifyItemChanged(mPosition);
            app.saveData();
            MainActivity activity = (MainActivity) getActivity();
            if (activity != null) {
                activity.removeFragment(this);
            }
        } else if (textFromEditText.equals(app.getSkillAdapter().getSkills().get(mPosition).getName())) {
            MainActivity activity = (MainActivity) getActivity();
            if (activity != null) {
                activity.removeFragment(this);
            }
        } else {
            Toast.makeText(app, app.getText(R.string.error_name_not_unique), Toast.LENGTH_LONG).show();
        }
    }
}