package nl.rekijan.pathfindersecretroller.feature.skill;

import static nl.rekijan.pathfindersecretroller.app.AppConstants.SKILL_MODEL_POSITION;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import nl.rekijan.pathfindersecretroller.app.AppExtension;
import nl.rekijan.pathfindersecretroller.app.MainActivity;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.core.model.PlayerModel;
import nl.rekijan.pathfindersecretroller.core.model.SkillModel;
import nl.rekijan.pathfindersecretroller.core.util.CommonUtils;

/**
 * Fragment to handle the editing of a SkillModel.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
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
        View fragmentView = inflater.inflate(R.layout.fragment_skill_edit, container, false);
        final AppExtension app = (AppExtension) requireActivity().getApplicationContext();

        mSkillNameEditText = fragmentView.findViewById(R.id.skill_name_editText);
        SkillModel skill = app.getLocalData().getSkills().get(mPosition);
        mSkillNameEditText.setText(skill.getName());

        // Save and Delete as visible buttons at the bottom instead of toolbar icons
        fragmentView.findViewById(R.id.save_button).setOnClickListener(v -> saveSkillInfo());
        fragmentView.findViewById(R.id.delete_button).setOnClickListener(v -> deleteSkillConfirm());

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

        new MaterialAlertDialogBuilder(requireActivity())
                .setTitle(R.string.dialog_delete_title_skill)
                .setMessage(R.string.dialog_delete_message_skill)
                .setPositiveButton(R.string.dialog_about_confirm_deletion, (dialog, id) -> deleteSkill())
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    /** Removes the skill from the app and all its players, then closes the fragment. */
    private void deleteSkill() {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        String skillName = app.getLocalData().getSkills().get(mPosition).getName();

        for (PlayerModel p : app.getLocalData().getPlayers()) {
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
        app.getLocalData().removeSkill(mPosition);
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
        boolean isNameUnique = CommonUtils.getInstance().isSkillNameUnique(textFromEditText, app.getLocalData().getSkills());
        if (isNameUnique) {
            String oldName = app.getLocalData().getSkills().get(mPosition).getName();
            String newName = mSkillNameEditText.getText().toString();
            for (PlayerModel p : app.getLocalData().getPlayers()) {
                for (SkillModel s : p.getSkillModels()) {
                    if (s.getName().equals(oldName)) {
                        s.setName(newName);
                    }
                }
            }
            app.getLocalData().getSkills().get(mPosition).setName(newName);
            app.getLocalData().save();
            MainActivity activity = (MainActivity) getActivity();
            if (activity != null) {
                activity.removeFragment(this);
            }
        } else if (textFromEditText.equals(app.getLocalData().getSkills().get(mPosition).getName())) {
            MainActivity activity = (MainActivity) getActivity();
            if (activity != null) {
                activity.removeFragment(this);
            }
        } else {
            Toast.makeText(app, app.getText(R.string.error_name_not_unique), Toast.LENGTH_LONG).show();
        }
    }
}