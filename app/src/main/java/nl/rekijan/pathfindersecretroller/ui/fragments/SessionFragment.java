package nl.rekijan.pathfindersecretroller.ui.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import nl.rekijan.pathfindersecretroller.AppExtension;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.SessionManager;
import nl.rekijan.pathfindersecretroller.models.PlayerModel;
import nl.rekijan.pathfindersecretroller.models.SkillModel;
import nl.rekijan.pathfindersecretroller.ui.SessionUiHelper;
import nl.rekijan.pathfindersecretroller.utilities.CommonUtils;

/**
 * Fragment to manage the active session and players list.
 *
 * @author Erik-Jan Krielen ej.krielen@gmail.com
 * @since 4-3-2019
 */
public class SessionFragment extends Fragment {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private TextView mSessionStatusTextView;
    private ImageButton mSessionShareButton;
    private View mSessionStatusRow;
    private SessionManager.StateListener mStateListener;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Creates a new instance of SessionFragment.
     *
     * @return A new instance of SessionFragment.
     */
    public static SessionFragment newInstance() {
        return new SessionFragment();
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
        View fragmentView = inflater.inflate(R.layout.fragment_session, container, false);
        final AppExtension app = (AppExtension) requireActivity().getApplicationContext();

        RecyclerView playersRecyclerView = fragmentView.findViewById(R.id.players_recyclerView);
        playersRecyclerView.setHasFixedSize(true);
        LinearLayoutManager llm = new LinearLayoutManager(getActivity());
        playersRecyclerView.setLayoutManager(llm);
        playersRecyclerView.setAdapter(app.getPlayerAdapter());

        mSessionStatusTextView = fragmentView.findViewById(R.id.session_status_textView);
        mSessionShareButton = fragmentView.findViewById(R.id.session_share_button);
        mSessionStatusRow = fragmentView.findViewById(R.id.session_status_row);

        updateSessionStatusUI();

        // Refresh this screen whenever the session state changes, whoever changed it
        mStateListener = () -> {
            if (!isAdded()) {
                return;
            }
            updateSessionStatusUI();
            app.getPlayerAdapter().notifyDataSetChanged();
        };
        app.getSessionManager().addStateListener(mStateListener);

        requireActivity().addMenuProvider(new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                menuInflater.inflate(R.menu.menu_players, menu);
            }

            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem menuItem) {
                if (menuItem.getItemId() == R.id.menu_action_add_player) {
                    addPlayer();
                    return true;
                }
                return false;
            }
        }, getViewLifecycleOwner(), Lifecycle.State.RESUMED);

        return fragmentView;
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
    /**
     * Adds a new player with a unique default name and the master skill list.
     */
    private void addPlayer() {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();

        if (app.getCurrentSessionCode() != null) {
            Toast.makeText(app, R.string.error_add_player_during_session, Toast.LENGTH_LONG).show();
            return;
        }

        String playerName;
        int itemCount = app.getPlayerAdapter().getItemCount() + 1;

        do {
            playerName = "Player " + itemCount;
            itemCount++;
        } while (!CommonUtils.getInstance().isPlayerNameUnique(playerName, app.getPlayerAdapter().getPlayers()));

        PlayerModel playerModel = new PlayerModel(playerName);
        for (SkillModel s : app.getSkillAdapter().getSkills()) {
            playerModel.getSkillModels().add(new SkillModel(s.getName()));
        }
        app.getPlayerAdapter().add(playerModel);
        app.saveData();
    }

    /** Updates the status bar to reflect whether a session is currently active. */
    private void updateSessionStatusUI() {
        if (mSessionStatusTextView == null) {
            return;
        }
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        String code = app.getCurrentSessionCode();
        if (code != null) {
            mSessionStatusTextView.setText(getString(R.string.status_session_active, code));
            mSessionStatusRow.setBackgroundColor(
                    ContextCompat.getColor(requireContext(), R.color.session_active_background));
            mSessionStatusTextView.setOnClickListener(v ->
                    SessionUiHelper.showSessionCodeDialog(requireActivity(), code));

            mSessionShareButton.setVisibility(View.VISIBLE);
            mSessionShareButton.setOnClickListener(v ->
                    SessionUiHelper.shareSessionCode(requireActivity(), code));
        } else {
            mSessionStatusTextView.setText(R.string.status_session_none);
            mSessionStatusRow.setBackgroundColor(
                    ContextCompat.getColor(requireContext(), R.color.session_inactive_background));
            mSessionStatusTextView.setOnClickListener(null);

            mSessionShareButton.setVisibility(View.GONE);
        }
    }
}