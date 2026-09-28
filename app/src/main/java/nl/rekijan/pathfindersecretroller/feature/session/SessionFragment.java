package nl.rekijan.pathfindersecretroller.feature.session;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;

import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.app.AppExtension;
import nl.rekijan.pathfindersecretroller.core.data.LocalDataRepository;
import nl.rekijan.pathfindersecretroller.core.model.PlayerModel;
import nl.rekijan.pathfindersecretroller.core.model.SkillModel;
import nl.rekijan.pathfindersecretroller.core.util.CommonUtils;
import nl.rekijan.pathfindersecretroller.feature.player.PlayerAdapter;

/**
 * Fragment to manage the active session and players list.
 * During a session the players who joined are view-only; the GM can still add manual players.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 4-3-2019
 */
public class SessionFragment extends Fragment {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private RecyclerView mPlayersRecyclerView;
    private PlayerAdapter mAdapter;
    private View mSessionStatusRow;
    private ExtendedFloatingActionButton mAddPlayerFab;
    private SessionManager.StateListener mStateListener;
    private LocalDataRepository.PlayerDataListener mPlayerDataListener;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Creates a new instance of SessionFragment.
     *
     * @return A new instance of SessionFragment.
     */
    public static SessionFragment newInstance () {
        return new SessionFragment();
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Override methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    @Override
    public View onCreateView (@NonNull LayoutInflater inflater, @Nullable ViewGroup container, Bundle savedInstanceState) {
        View fragmentView = inflater.inflate(R.layout.fragment_session, container, false);
        AppExtension app = getApp();

        mAdapter = new PlayerAdapter();
        mPlayersRecyclerView = fragmentView.findViewById(R.id.players_recyclerView);
        mPlayersRecyclerView.setHasFixedSize(true);
        mPlayersRecyclerView.setLayoutManager(new LinearLayoutManager(getActivity()));
        mPlayersRecyclerView.setAdapter(mAdapter);

        mSessionStatusRow = fragmentView.findViewById(R.id.session_status_row);
        mAddPlayerFab = fragmentView.findViewById(R.id.add_player_fab);

        refreshPlayers();
        updateSessionStatusUI();

        // Refresh this screen whenever the session state or the players change, whoever changed it
        mStateListener = () -> {
            if (!isAdded()) {
                return;
            }
            updateSessionStatusUI();
            refreshPlayers();
        };
        app.getSessionManager().addStateListener(mStateListener);

        mPlayerDataListener = () -> {
            if (!isAdded()) {
                return;
            }
            refreshPlayers();
        };
        app.getLocalData().addPlayerDataListener(mPlayerDataListener);

        // Add player: a visible button instead of the easy-to-miss "+" in the toolbar
        mAddPlayerFab.setOnClickListener(v -> addPlayer());

        return fragmentView;
    }

    @Override
    public void onDestroyView () {
        super.onDestroyView();
        AppExtension app = getApp();
        app.getSessionManager().removeStateListener(mStateListener);
        app.getLocalData().removePlayerDataListener(mPlayerDataListener);
        // Detach the adapter, so it doesn't keep this screen's views alive
        mPlayersRecyclerView.setAdapter(null);
        mPlayersRecyclerView = null;
        mAdapter = null;
        mSessionStatusRow = null;
        mAddPlayerFab = null;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private AppExtension getApp () {
        return (AppExtension) requireContext().getApplicationContext();
    }

    /** Shows the current players from the repository. */
    private void refreshPlayers () {
        if (mAdapter == null) {
            return;
        }
        mAdapter.setPlayers(getApp().getLocalData().getPlayers());
    }

    /**
     * Adds a new player with a unique default name and the master skill list. During a session
     * the new player is a manual player: it stays when session players come and go. The list
     * refreshes itself through the player data listener.
     */
    private void addPlayer () {
        AppExtension app = getApp();
        LocalDataRepository data = app.getLocalData();

        String playerName;
        int itemCount = data.getPlayers().size() + 1;
        do {
            playerName = "Player " + itemCount;
            itemCount++;
        } while (!CommonUtils.getInstance().isPlayerNameUnique(playerName, data.getPlayers()));

        PlayerModel playerModel = new PlayerModel(playerName);
        playerModel.setManual(app.getCurrentSessionCode() != null);
        for (SkillModel s : data.getSkills()) {
            playerModel.getSkillModels().add(new SkillModel(s.getName()));
        }

        data.addPlayer(playerModel);
        data.save();
    }

    /**
     * Updates the status row and the add button to reflect whether a session is currently active.
     * During a session the button adds a manual player, so its label says so.
     */
    private void updateSessionStatusUI () {
        if (mSessionStatusRow == null) {
            return;
        }
        String code = getApp().getCurrentSessionCode();
        SessionUiHelper.bindSessionStatusRow(requireActivity(), mSessionStatusRow, code);
        mAddPlayerFab.setText(code != null ? R.string.menu_title_add_manual_player : R.string.menu_title_add_player);
    }
}