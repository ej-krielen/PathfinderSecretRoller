package nl.rekijan.pathfindersecretroller.ui.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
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
import nl.rekijan.pathfindersecretroller.SessionManager;
import nl.rekijan.pathfindersecretroller.models.PlayerModel;
import nl.rekijan.pathfindersecretroller.models.SkillModel;
import nl.rekijan.pathfindersecretroller.ui.adapter.SkillEditAdapter;
import nl.rekijan.pathfindersecretroller.utilities.CommonUtils;

/**
 * Class to manage the skills as a whole. From here user can add new skills or edit existing.
 * While a session is active the list is view-only.
 *
 * @author Erik-Jan Krielen ej.krielen@gmail.com
 * @since 4-3-2019
 */
public class SkillsManagerFragment extends Fragment {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private SkillEditAdapter mAdapter;
    private RecyclerView mSkillListRecyclerView;
    private SessionManager.StateListener mStateListener;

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
        View fragmentView = inflater.inflate(R.layout.fragment_skills_manager, container, false);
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
            requireActivity().invalidateMenu();
        };
        app.getSessionManager().addStateListener(mStateListener);

        requireActivity().addMenuProvider(new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                menuInflater.inflate(R.menu.menu_skills, menu);
            }

            @Override
            public void onPrepareMenu(@NonNull Menu menu) {
                MenuItem addItem = menu.findItem(R.id.menu_action_add_skill);
                if (addItem != null) {
                    addItem.setVisible(app.getCurrentSessionCode() == null);
                }
            }

            @Override
            public boolean onMenuItemSelected (@NonNull MenuItem menuItem) {
                int itemId = menuItem.getItemId();
                if (itemId == R.id.menu_action_add_skill) {
                    addSkill();
                    return true;
                }
                return false;
            }
        }, getViewLifecycleOwner(), Lifecycle.State.RESUMED);

        return fragmentView;
    }

    @Override
    public void onResume() {
        super.onResume();
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        mAdapter.setSkills(app.getSkillAdapter().getSkills());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        AppExtension app = (AppExtension) requireContext().getApplicationContext();
        app.getSessionManager().removeStateListener(mStateListener);
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Creates a new skill, adds it to all players, and updates the UI. */
    private void addSkill() {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();

        if (app.getCurrentSessionCode() != null) {
            Toast.makeText(app, R.string.error_manage_skills_during_session, Toast.LENGTH_LONG).show();
            return;
        }

        String skillName;
        int itemCount = app.getSkillAdapter().getItemCount() + 1;

        do {
            skillName = "Skill " + itemCount;
            itemCount++;
        } while (!CommonUtils.getInstance().isSkillNameUnique(skillName, app.getSkillAdapter().getSkills()));

        SkillModel newSkill = new SkillModel(skillName);

        app.getSkillAdapter().add(newSkill);
        for (PlayerModel p : app.getPlayerAdapter().getPlayers()) {
            p.getSkillModels().add(new SkillModel(skillName));
        }
        mAdapter.setSkills(app.getSkillAdapter().getSkills());
        app.saveData();

        mSkillListRecyclerView.smoothScrollToPosition(mAdapter.getItemCount() - 1);
    }
}