package nl.rekijan.pathfindersecretroller.feature.start;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.app.AppExtension;
import nl.rekijan.pathfindersecretroller.app.MainActivity;
import nl.rekijan.pathfindersecretroller.feature.identify.IdentifyFragment;
import nl.rekijan.pathfindersecretroller.core.data.LocalDataRepository;
import nl.rekijan.pathfindersecretroller.core.util.CommonUtils;
import nl.rekijan.pathfindersecretroller.feature.session.SessionManager;
import nl.rekijan.pathfindersecretroller.feature.session.SessionUiHelper;
import nl.rekijan.pathfindersecretroller.core.model.SavesAndSpellAttack;
import nl.rekijan.pathfindersecretroller.core.model.SkillModel;
import nl.rekijan.pathfindersecretroller.feature.skill.SectionHeaderAdapter;
import nl.rekijan.pathfindersecretroller.feature.skill.SkillListAdapter;

/**
 * Initial fragment shown to the GM, displaying available skills to roll. While a session is
 * active, a status row at the top shows its code: tapping the code opens the copy/share dialog,
 * the share button shares it directly. Without a session the row is hidden.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 16-9-2026
 */
public class StartFragment extends Fragment implements LocalDataRepository.PlayerDataListener, SessionManager.StateListener {
    /// /////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    /// /////////////////////////////////////////////////////////////////////////////////////////////
    private SkillListAdapter mAdapter;
    private View mSessionStatusRow;

    /// /////////////////////////////////////////////////////////////////////////////////////////////
    /// Constructor
    /// /////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Required empty public constructor.
     */
    public StartFragment () {
    }

    /// /////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    /// /////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Creates a new instance of StartFragment.
     *
     * @return A new instance of StartFragment.
     */
    public static StartFragment newInstance () {
        return new StartFragment();
    }

    /// /////////////////////////////////////////////////////////////////////////////////////////////
    /// Override methods
    /// /////////////////////////////////////////////////////////////////////////////////////////////
    @Override
    public View onCreateView (@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View fragmentView = inflater.inflate(R.layout.fragment_start, container, false);

        mSessionStatusRow = fragmentView.findViewById(R.id.session_status_row);

        fragmentView.findViewById(R.id.identify_button).setOnClickListener(v ->
                ((MainActivity) requireActivity()).replaceFragment(IdentifyFragment.newInstance()));

        mAdapter = new SkillListAdapter();
        mAdapter.addAll(CommonUtils.getInstance().buildDisplaySkillList(getApp()));

        RecyclerView skillsRecyclerView = fragmentView.findViewById(R.id.skills_recyclerView);
        skillsRecyclerView.setHasFixedSize(true);
        skillsRecyclerView.setLayoutManager(new LinearLayoutManager(getActivity()));

        // Saves and spell attack in a collapsible section above the skills
        SkillListAdapter savesAdapter = new SkillListAdapter();
        List<SkillModel> saves = new ArrayList<>();
        for (String name : SavesAndSpellAttack.NAMES) {
            saves.add(new SkillModel(name));
        }
        savesAdapter.addAll(saves);
        LocalDataRepository data = getApp().getLocalData();
        skillsRecyclerView.setAdapter(SectionHeaderAdapter.combine(data.isSavesSectionExpanded(),
                data::setSavesSectionExpanded, savesAdapter, mAdapter));

        return fragmentView;
    }

    @Override
    public void onResume () {
        super.onResume();
        AppExtension app = getApp();
        app.getLocalData().addPlayerDataListener(this);
        app.getSessionManager().addStateListener(this);
        refreshSkillList();
        refreshSessionStatusRow();
    }

    @Override
    public void onPause () {
        super.onPause();
        AppExtension app = getApp();
        app.getLocalData().removePlayerDataListener(this);
        app.getSessionManager().removeStateListener(this);
    }

    @Override
    public void onDestroyView () {
        super.onDestroyView();
        mSessionStatusRow = null;
    }

    @Override
    public void onPlayerDataChanged () {
        if (!isAdded()) {
            return;
        }
        refreshSkillList();
    }

    @Override
    public void onSessionStateChanged () {
        if (!isAdded()) {
            return;
        }
        refreshSessionStatusRow();
    }

    /// /////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    /// /////////////////////////////////////////////////////////////////////////////////////////////
    private AppExtension getApp () {
        return (AppExtension) requireActivity().getApplicationContext();
    }

    /**
     * Refreshes the list of displayed skills from the master list and active players.
     */
    private void refreshSkillList () {
        if (mAdapter == null) {
            return;
        }
        mAdapter.clear();
        mAdapter.addAll(CommonUtils.getInstance().buildDisplaySkillList(getApp()));
    }

    /**
     * Shows the session status row with the current code, or hides it when there is no session.
     */
    private void refreshSessionStatusRow () {
        if (mSessionStatusRow == null) {
            return;
        }
        String code = getApp().getCurrentSessionCode();
        if (code == null) {
            mSessionStatusRow.setVisibility(View.GONE);
        }
        else {
            SessionUiHelper.bindSessionStatusRow(requireActivity(), mSessionStatusRow, code);
            mSessionStatusRow.setVisibility(View.VISIBLE);
        }
    }
}