package nl.rekijan.pathfindersecretroller.ui.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import nl.rekijan.pathfindersecretroller.AppExtension;
import nl.rekijan.pathfindersecretroller.MainActivity;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.ui.adapter.SkillListAdapter;
import nl.rekijan.pathfindersecretroller.utilities.CommonUtils;

/**
 * Class to handle the initial fragment to be shown
 */
public class StartFragment extends Fragment implements AppExtension.PlayerDataListener {

    private SkillListAdapter mAdapter;

    public StartFragment() {
        // Required empty public constructor
    }

    public static StartFragment newInstance() {
        return new StartFragment();
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setHasOptionsMenu(true);
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        View fragmentView = inflater.inflate(R.layout.fragment_start, container, false);
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();

        mAdapter = new SkillListAdapter();
        mAdapter.addAll(CommonUtils.getInstance().buildDisplaySkillList(app));

        RecyclerView skillsRecyclerView = fragmentView.findViewById(R.id.skills_recyclerView);
        skillsRecyclerView.setHasFixedSize(true);
        LinearLayoutManager llm = new LinearLayoutManager(getActivity());
        skillsRecyclerView.setLayoutManager(llm);
        skillsRecyclerView.setAdapter(mAdapter);

        return fragmentView;
    }

    @Override
    public void onResume() {
        super.onResume();
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        app.addPlayerDataListener(this);
        refreshSkillList();
    }

    @Override
    public void onPause() {
        super.onPause();
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        app.removePlayerDataListener(this);
    }

    @Override
    public void onPlayerDataChanged() {
        if (!isAdded()) {
            return;
        }
        refreshSkillList();
    }

    private void refreshSkillList() {
        if (mAdapter == null) {
            return;
        }
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        mAdapter.clear();
        mAdapter.addAll(CommonUtils.getInstance().buildDisplaySkillList(app));
    }

    @Override
    public void onCreateOptionsMenu(Menu menu, MenuInflater inflater) {
        inflater.inflate(R.menu.menu_start, menu);
        super.onCreateOptionsMenu(menu, inflater);
    }

    public boolean onOptionsItemSelected(MenuItem item) {
        MainActivity activity = (MainActivity) getActivity();
        assert activity != null;

        switch (item.getItemId()) {
            case R.id.menu_action_manage_players:
                activity.replaceFragment(PlayersManagerFragment.newInstance());
                return true;
            case R.id.menu_action_manage_skills:
                activity.replaceFragment(SkillsManagerFragment.newInstance());
                return true;
            default:
                return super.onOptionsItemSelected(item);
        }
    }
}