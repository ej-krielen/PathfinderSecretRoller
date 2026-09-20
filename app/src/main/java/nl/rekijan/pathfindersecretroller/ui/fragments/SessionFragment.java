package nl.rekijan.pathfindersecretroller.ui.fragments;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.TextUtils;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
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

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.Locale;

import nl.rekijan.pathfindersecretroller.AppExtension;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.data.SessionRepository;
import nl.rekijan.pathfindersecretroller.models.PlayerModel;
import nl.rekijan.pathfindersecretroller.models.SkillModel;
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
    private final SessionRepository mSessionRepository = new SessionRepository();
    private TextView mSessionStatusTextView;
    private ImageButton mSessionShareButton;
    private View mSessionStatusRow;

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

        String activeSessionCode = app.getCurrentSessionCode();
        if (activeSessionCode != null) {
            app.attachSessionListener(activeSessionCode);
        }
        updateSessionStatusUI();

        requireActivity().addMenuProvider(new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                menuInflater.inflate(R.menu.menu_players, menu);
            }

            @Override
            public void onPrepareMenu(@NonNull Menu menu) {
                AppExtension app = (AppExtension) requireActivity().getApplicationContext();
                boolean sessionActive = app.getCurrentSessionCode() != null;

                MenuItem startItem = menu.findItem(R.id.menu_action_start_session);
                if (startItem != null) {
                    startItem.setVisible(!sessionActive);
                }

                MenuItem reconnectItem = menu.findItem(R.id.menu_action_reconnect_session);
                if (reconnectItem != null) {
                    reconnectItem.setVisible(!sessionActive);
                }

                MenuItem stopItem = menu.findItem(R.id.menu_action_stop_session);
                if (stopItem != null) {
                    stopItem.setVisible(sessionActive);
                }
            }

            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem menuItem) {
                int itemId = menuItem.getItemId();
                if (itemId == R.id.menu_action_add_player) {
                    addPlayer();
                    return true;
                } else if (itemId == R.id.menu_action_reconnect_session) {
                    showReconnectDialog();
                    return true;
                } else if (itemId == R.id.menu_action_start_session) {
                    startNewSession();
                    return true;
                } else if (itemId == R.id.menu_action_stop_session) {
                    stopSession();
                    return true;
                }
                return false;
            }
        }, getViewLifecycleOwner(), Lifecycle.State.RESUMED);

        return fragmentView;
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

    /**
     * Shows a dialog to enter a session code, then reconnects to that
     * session's live player list, replacing the current one.
     */
    private void showReconnectDialog() {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        final EditText input = new EditText(getActivity());
        input.setHint(R.string.hint_session_code);
        input.setFilters(new InputFilter[]{new InputFilter.AllCaps()});

        String lastCode = app.getLastSessionCode();
        if (!TextUtils.isEmpty(lastCode)) {
            input.setText(lastCode);
            input.selectAll();
        }

        new AlertDialog.Builder(getActivity(), R.style.AlertDialogStyle)
                .setTitle(R.string.dialog_reconnect_session_title)
                .setView(input)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    String code = input.getText().toString().trim();
                    if (!TextUtils.isEmpty(code)) {
                        connectToSession(code);
                    }
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    /** Connects to an existing session, after checking that it exists, and updates the UI. */
    private void connectToSession(String rawCode) {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        final String sessionCode = rawCode.trim().toUpperCase(Locale.ROOT);
        Toast.makeText(app, R.string.status_connecting_session, Toast.LENGTH_SHORT).show();

        mSessionRepository.sessionExists(sessionCode, new SessionRepository.SessionExistsCallback() {
            @Override
            public void onResult(boolean exists) {
                if (!exists) {
                    Toast.makeText(app, R.string.error_session_not_found, Toast.LENGTH_LONG).show();
                    return;
                }
                if (app.getCurrentSessionCode() == null) {
                    app.backupLocalPlayers();
                }
                app.setCurrentSessionCode(sessionCode);
                app.attachSessionListener(sessionCode);
                if (!isAdded()) {
                    return;
                }
                updateSessionStatusUI();
                requireActivity().invalidateMenu();
                app.getPlayerAdapter().notifyDataSetChanged();
            }

            @Override
            public void onFailure(Exception e) {
                Log.w("SessionFragment", "connectToSession: could not check session " + sessionCode, e);
                Toast.makeText(app, R.string.error_session_check_failed, Toast.LENGTH_LONG).show();
            }
        });
    }

    /** Creates a new session on Firestore; local players are only swapped out once it succeeded. */
    private void startNewSession() {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(app, R.string.error_not_signed_in, Toast.LENGTH_LONG).show();
            return;
        }

        Toast.makeText(app, R.string.status_starting_session, Toast.LENGTH_SHORT).show();

        mSessionRepository.createSession(currentUser.getUid(), new SessionRepository.SessionStartCallback() {
            @Override
            public void onSuccess(String sessionCode) {
                app.backupLocalPlayers();
                app.getPlayerAdapter().clear();
                app.setCurrentSessionCode(sessionCode);
                app.attachSessionListener(sessionCode);
                if (!isAdded()) {
                    return;
                }
                showSessionCodeDialog(sessionCode);
                updateSessionStatusUI();
                requireActivity().invalidateMenu();
                app.getPlayerAdapter().notifyDataSetChanged();
            }

            @Override
            public void onFailure(Exception e) {
                Toast.makeText(app, R.string.status_session_start_failed, Toast.LENGTH_LONG).show();
            }
        });
    }

    /** Detaches from the current session, clears the code and restores the local players. */
    private void stopSession() {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        app.detachSessionListener();
        app.setCurrentSessionCode(null);
        app.restoreLocalPlayers();
        updateSessionStatusUI();
        requireActivity().invalidateMenu();
        app.getPlayerAdapter().notifyDataSetChanged();
        Toast.makeText(app, R.string.status_session_stopped, Toast.LENGTH_SHORT).show();
    }

    /** Shows a dialog displaying the session code with options to copy or share. */
    private void showSessionCodeDialog(String code) {
        new AlertDialog.Builder(getActivity(), R.style.AlertDialogStyle)
                .setTitle(R.string.dialog_session_started_title)
                .setMessage(getString(R.string.dialog_session_started_message, code))
                .setPositiveButton(android.R.string.ok, null)
                .setNeutralButton(R.string.button_copy_code, (dialog, which) -> copySessionCode(code))
                .setNegativeButton(R.string.button_share_code, (dialog, which) -> shareSessionCode(code))
                .show();
    }

    /** Copies the session code to the system clipboard. */
    private void copySessionCode(String code) {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        ClipboardManager clipboard = (ClipboardManager) app.getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("Session code", code));
            Toast.makeText(app, R.string.status_code_copied, Toast.LENGTH_SHORT).show();
        }
    }

    /** Opens the system share sheet to share the session code. */
    private void shareSessionCode(String code) {
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_TEXT, getString(R.string.share_session_code_text, code));
        startActivity(Intent.createChooser(shareIntent, getString(R.string.button_share_code)));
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
            mSessionStatusTextView.setOnClickListener(v -> showSessionCodeDialog(code));

            mSessionShareButton.setVisibility(View.VISIBLE);
            mSessionShareButton.setOnClickListener(v -> shareSessionCode(code));
        } else {
            mSessionStatusTextView.setText(R.string.status_session_none);
            mSessionStatusRow.setBackgroundColor(
                    ContextCompat.getColor(requireContext(), R.color.session_inactive_background));
            mSessionStatusTextView.setOnClickListener(null);

            mSessionShareButton.setVisibility(View.GONE);
        }
    }
}