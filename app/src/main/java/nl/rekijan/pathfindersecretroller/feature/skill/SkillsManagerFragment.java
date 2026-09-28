package nl.rekijan.pathfindersecretroller.feature.skill;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;

import nl.rekijan.pathfindersecretroller.app.AppExtension;
import nl.rekijan.pathfindersecretroller.app.MainActivity;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.feature.session.SessionManager;
import nl.rekijan.pathfindersecretroller.core.model.PlayerModel;
import nl.rekijan.pathfindersecretroller.core.model.SkillModel;
import nl.rekijan.pathfindersecretroller.core.util.CommonUtils;

/**
 * Class to manage the skills as a whole. From here user can add new skills or edit existing.
 * While a session is active the list is view-only.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 4-3-2019
 */
public class SkillsManagerFragment extends Fragment {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private SkillEditAdapter mAdapter;
    private RecyclerView mSkillListRecyclerView;
    private SessionManager.StateListener mStateListener;
    private ExtendedFloatingActionButton mAddSkillFab;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Creates a new instance of SkillsManagerFragment.
     *
     * @return A new instance of SkillsManagerFragment.
     */
    public static SkillsManagerFragment newInstance() {
        return new SkillsManagerFragment();
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Override methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, Bundle savedInstanceState) {
        View fragmentView = inflater.inflate(R.layout.fragment_skill_manager, container, false);
        final AppExtension app = (AppExtension) requireActivity().getApplicationContext();

        mAdapter = new SkillEditAdapter(app, (skill, position) -> {
            // Safety net: the edit buttons are hidden during a session, so this should not happen
            if (app.getCurrentSessionCode() != null) {
                Toast.makeText(app, R.string.error_manage_skills_during_session, Toast.LENGTH_LONG).show();
                return;
            }
            MainActivity activity = (MainActivity) getActivity();
            if (activity != null) {
                activity.replaceFragment(EditSkillFragment.newInstance(position));
            }
        });
        mAdapter.setReadOnly(app.getCurrentSessionCode() != null);

        mSkillListRecyclerView = fragmentView.findViewById(R.id.skills_recyclerView);
        mSkillListRecyclerView.setHasFixedSize(true);
        LinearLayoutManager llm = new LinearLayoutManager(getActivity());
        mSkillListRecyclerView.setLayoutManager(llm);
        mSkillListRecyclerView.setAdapter(mAdapter);

        // Switch between editable and view-only whenever a session starts or stops
        mStateListener = () -> {
            if (!isAdded()) {
                return;
            }
            mAdapter.setReadOnly(app.getCurrentSessionCode() != null);
            updateAddButton(app);
        };
        app.getSessionManager().addStateListener(mStateListener);

        // Add skill: a visible button instead of the easy-to-miss "+" in the toolbar
        mAddSkillFab = fragmentView.findViewById(R.id.add_skill_fab);
        mAddSkillFab.setOnClickListener(v -> addSkill());
        updateAddButton(app);

        return fragmentView;
    }

    @Override
    public void onResume() {
        super.onResume();
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        mAdapter.setSkills(app.getLocalData().getSkills());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        AppExtension app = (AppExtension) requireContext().getApplicationContext();
        app.getSessionManager().removeStateListener(mStateListener);
        mAddSkillFab = null;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Skills are view-only during a session, so the add button is only shown without one. */
    private void updateAddButton(AppExtension app) {
        if (mAddSkillFab == null) {
            return;
        }
        if (app.getCurrentSessionCode() == null) {
            mAddSkillFab.show();
        } else {
            mAddSkillFab.hide();
        }
    }

    /** Creates a new skill, adds it to all players, and updates the UI. */
    private void addSkill() {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();

        if (app.getCurrentSessionCode() != null) {
            Toast.makeText(app, R.string.error_manage_skills_during_session, Toast.LENGTH_LONG).show();
            return;
        }

        String skillName;
        int itemCount = app.getLocalData().getSkills().size() + 1;

        do {
            skillName = "Skill " + itemCount;
            itemCount++;
        } while (!CommonUtils.getInstance().isSkillNameUnique(skillName, app.getLocalData().getSkills()));

        SkillModel newSkill = new SkillModel(skillName);

        app.getLocalData().addSkill(newSkill);
        for (PlayerModel p : app.getLocalData().getPlayers()) {
            p.getSkillModels().add(new SkillModel(skillName));
        }
        mAdapter.setSkills(app.getLocalData().getSkills());
        app.getLocalData().save();

        mSkillListRecyclerView.smoothScrollToPosition(mAdapter.getItemCount() - 1);
    }
}