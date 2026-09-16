package nl.rekijan.pathfindersecretroller.ui.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import nl.rekijan.pathfindersecretroller.AppExtension;
import nl.rekijan.pathfindersecretroller.MainActivity;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.ui.adapter.SkillListAdapter;
import nl.rekijan.pathfindersecretroller.utilities.CommonUtils;

/**
 * Initial fragment shown to the GM, displaying available skills to roll.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 16-9-2026
 */
public class StartFragment extends Fragment implements AppExtension.PlayerDataListener {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private SkillListAdapter mAdapter;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constructor
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Required empty public constructor. */
    public StartFragment() {
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Creates a new instance of StartFragment.
     *
     * @return A new instance of StartFragment.
     */
    public static StartFragment newInstance() {
        return new StartFragment();
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Override methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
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

        requireActivity().addMenuProvider(new MenuProvider() {
            @Override
            public void onCreateMenu (@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                menuInflater.inflate(R.menu.menu_start, menu);
            }

            @Override
            public boolean onMenuItemSelected (@NonNull MenuItem menuItem) {
                int itemId = menuItem.getItemId();
                MainActivity activity = (MainActivity) getActivity();
                if (activity == null) {
                    return false;
                }
                if (itemId == R.id.menu_action_manage_players) {
                    activity.replaceFragment(SessionFragment.newInstance());
                    return true;
                } else if (itemId == R.id.menu_action_manage_skills) {
                    activity.replaceFragment(SkillsManagerFragment.newInstance());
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

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Refreshes the list of displayed skills from the master list and active players. */
    private void refreshSkillList() {
        if (mAdapter == null) {
            return;
        }
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        mAdapter.clear();
        mAdapter.addAll(CommonUtils.getInstance().buildDisplaySkillList(app));
    }
}