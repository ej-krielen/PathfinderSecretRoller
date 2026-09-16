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

    private SkillEditAdapter mAdapter;
    private RecyclerView skillListRecyclerView;

    public static SkillsManagerFragment newInstance () {
        return new SkillsManagerFragment();
    }

    @Override
    public void onCreate (Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setHasOptionsMenu(true);
    }

    @Override
    public View onCreateView (@NonNull LayoutInflater inflater, @Nullable ViewGroup container, Bundle savedInstanceState) {

        View fragmentView = inflater.inflate(R.layout.fragment_skills_manager, container, false);
        final AppExtension app = (AppExtension) requireActivity().getApplicationContext();

        // Adapter now takes a Listener callback; navigation happens here in the Fragment.
        mAdapter = new SkillEditAdapter(app, (skill, position) -> {
            if (app.getCurrentSessionCode() != null) {
                Toast.makeText(app, R.string.error_manage_skills_during_session, Toast.LENGTH_LONG).show();
                return;
            }
            ((MainActivity) requireActivity()).replaceFragment(EditSkillFragment.newInstance(position));
        });

        skillListRecyclerView = fragmentView.findViewById(R.id.skills_recyclerView);
        skillListRecyclerView.setHasFixedSize(true);
        LinearLayoutManager llm = new LinearLayoutManager(getActivity());
        skillListRecyclerView.setLayoutManager(llm);
        skillListRecyclerView.setAdapter(mAdapter);

        return fragmentView;
    }

    @Override
    public void onResume () {
        super.onResume();
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        mAdapter.setList(app.getSkillAdapter().getList());
        mAdapter.notifyDataSetChanged();
    }

    @Override
    public void onCreateOptionsMenu (Menu menu, MenuInflater inflater) {
        inflater.inflate(R.menu.menu_skills, menu);
        super.onCreateOptionsMenu(menu, inflater);
    }

    public boolean onOptionsItemSelected (MenuItem item) {
        switch (item.getItemId()) {
            case R.id.menu_action_add_skill:
                addSkill();
                return true;
            default:
                return super.onOptionsItemSelected(item);
        }
    }

    /**
     * Make a new {@link SkillModel} with a unique name, add it to existing players, refresh the adapter and save the data
     */
    private void addSkill(){
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();

        if (app.getCurrentSessionCode() != null) {
            Toast.makeText(app, R.string.error_manage_skills_during_session, Toast.LENGTH_LONG).show();
            return;
        }

        String skillName;
        int itemCount = app.getSkillAdapter().getItemCount()+1;

        do {
            skillName = "Skill " + itemCount;
            itemCount++;
        }
        while (!CommonUtils.getInstance().isSkillNameUnique(skillName, app.getSkillAdapter().getList()));

        SkillModel newSkill = new SkillModel(skillName);

        app.getSkillAdapter().add(newSkill);
        for (PlayerModel p : app.getPlayerAdapter().getList()){
            p.getSkillModels().add(newSkill);
        }
        app.getSkillAdapter().notifyDataSetChanged();
        mAdapter.setList(app.getSkillAdapter().getList());
        mAdapter.notifyDataSetChanged();
        app.saveData();

        skillListRecyclerView.smoothScrollToPosition(mAdapter.getItemCount() - 1);
    }
}