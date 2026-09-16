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
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import nl.rekijan.pathfindersecretroller.AppExtension;
import nl.rekijan.pathfindersecretroller.MainActivity;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.models.PlayerModel;
import nl.rekijan.pathfindersecretroller.models.SkillModel;
import nl.rekijan.pathfindersecretroller.ui.adapter.SkillEditAdapter;
import nl.rekijan.pathfindersecretroller.utilities.CommonUtils;

/**
 * Class to manage the skills as a whole. From here user can add new skills or edit existing.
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
        setHasOptionsMenu(true);
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, Bundle savedInstanceState) {
        View fragmentView = inflater.inflate(R.layout.fragment_skills_manager, container, false);
        final AppExtension app = (AppExtension) requireActivity().getApplicationContext();

        mAdapter = new SkillEditAdapter(app, (skill, position) -> {
            if (app.getCurrentSessionCode() != null) {
                Toast.makeText(app, R.string.error_manage_skills_during_session, Toast.LENGTH_LONG).show();
                return;
            }
            MainActivity activity = (MainActivity) getActivity();
            if (activity != null) {
                activity.replaceFragment(EditSkillFragment.newInstance(position));
            }
        });

        mSkillListRecyclerView = fragmentView.findViewById(R.id.skills_recyclerView);
        mSkillListRecyclerView.setHasFixedSize(true);
        LinearLayoutManager llm = new LinearLayoutManager(getActivity());
        mSkillListRecyclerView.setLayoutManager(llm);
        mSkillListRecyclerView.setAdapter(mAdapter);

        return fragmentView;
    }

    @Override
    public void onResume() {
        super.onResume();
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        mAdapter.setSkills(app.getSkillAdapter().getSkills());
    }

    @Override
    public void onCreateOptionsMenu(@NonNull Menu menu, @NonNull MenuInflater inflater) {
        inflater.inflate(R.menu.menu_skills, menu);
        super.onCreateOptionsMenu(menu, inflater);
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int itemId = item.getItemId();

        if (itemId == R.id.menu_action_add_skill) {
            addSkill();
            return true;
        } else {
            return super.onOptionsItemSelected(item);
        }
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