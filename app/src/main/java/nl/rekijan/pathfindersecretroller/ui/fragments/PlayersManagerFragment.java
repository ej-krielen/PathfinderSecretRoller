package nl.rekijan.pathfindersecretroller.ui.fragments;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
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
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import nl.rekijan.pathfindersecretroller.AppExtension;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.data.SessionRepository;
import nl.rekijan.pathfindersecretroller.models.PlayerModel;
import nl.rekijan.pathfindersecretroller.models.SkillModel;
import nl.rekijan.pathfindersecretroller.utilities.CommonUtils;

/**
 * Class to manage the players as a whole. From here user can add new players or edit existing.
 *
 * @author Erik-Jan Krielen ej.krielen@gmail.com
 * @see PlayerModel
 * @since 4-3-2019
 */
public class PlayersManagerFragment extends Fragment {

    public static Fragment newInstance() {
        return new PlayersManagerFragment();
    }

    private final SessionRepository sessionRepository = new SessionRepository();
    private TextView sessionStatusTextView;
    private ImageButton sessionShareButton;
    private View sessionStatusRow;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setHasOptionsMenu(true);
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, Bundle savedInstanceState) {

        View fragmentView = inflater.inflate(R.layout.fragment_players_manager, container, false);
        final AppExtension app = (AppExtension) requireActivity().getApplicationContext();

        RecyclerView playersRecyclerView = fragmentView.findViewById(R.id.players_recyclerView);
        playersRecyclerView.setHasFixedSize(true);
        LinearLayoutManager llm = new LinearLayoutManager(getActivity());
        playersRecyclerView.setLayoutManager(llm);
        playersRecyclerView.setAdapter(app.getPlayerAdapter());

        sessionStatusTextView = fragmentView.findViewById(R.id.session_status_textView);
        sessionShareButton = fragmentView.findViewById(R.id.session_share_button);
        sessionStatusRow = fragmentView.findViewById(R.id.session_status_row);

        String activeSessionCode = app.getCurrentSessionCode();
        if (activeSessionCode != null) {
            app.attachSessionListener(activeSessionCode);
        }
        updateSessionStatusUI();

        return fragmentView;
    }

    @Override
    public void onCreateOptionsMenu(Menu menu, MenuInflater inflater) {
        inflater.inflate(R.menu.menu_players, menu);
        super.onCreateOptionsMenu(menu, inflater);
    }

    @Override
    public void onPrepareOptionsMenu(@NonNull Menu menu) {
        super.onPrepareOptionsMenu(menu);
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

    public boolean onOptionsItemSelected(MenuItem item) {
        switch (item.getItemId()) {
            case R.id.menu_action_add_player:
                addPlayer();
                return true;
            case R.id.menu_action_reconnect_session:
                showReconnectDialog();
                return true;
            case R.id.menu_action_start_session:
                startNewSession();
                return true;
            case R.id.menu_action_stop_session:
                stopSession();
                return true;
            default:
                return super.onOptionsItemSelected(item);
        }
    }

    /**
     * Make a new {@link PlayerModel} with a unique name, add existing skills to it, refresh the adapter and save the data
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
        } while (!CommonUtils.getInstance().isPlayerNameUnique(playerName, app.getPlayerAdapter().getList()));

        PlayerModel playerModel = new PlayerModel(playerName);
        for (SkillModel s : app.getSkillAdapter().getList()) {
            playerModel.getSkillModels().add(new SkillModel(s.getName()));
        }
        app.getPlayerAdapter().add(playerModel);
        app.getPlayerAdapter().notifyDataSetChanged();
        app.saveData();
    }

    /**
     * Shows a dialog to enter a session code, then reconnects to that
     * session's live player list, replacing the current one.
     */
    private void showReconnectDialog() {
        final EditText input = new EditText(getActivity());
        input.setHint(R.string.hint_session_code);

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

    private void connectToSession(String sessionCode) {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        app.setCurrentSessionCode(sessionCode);
        Toast.makeText(app, R.string.status_connecting_session, Toast.LENGTH_SHORT).show();
        app.attachSessionListener(sessionCode);
        updateSessionStatusUI();
        requireActivity().invalidateOptionsMenu();
    }

    private void startNewSession() {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();

        app.getPlayerAdapter().clear();
        app.saveData();

        Toast.makeText(app, R.string.status_starting_session, Toast.LENGTH_SHORT).show();

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(app, R.string.error_not_signed_in, Toast.LENGTH_LONG).show();
            return;
        }

        sessionRepository.startSession(currentUser.getUid(), new SessionRepository.SessionStartCallback() {
            @Override
            public void onSuccess(String sessionCode) {
                app.setCurrentSessionCode(sessionCode);
                showSessionCodeDialog(sessionCode);
                app.attachSessionListener(sessionCode);
                updateSessionStatusUI();
                requireActivity().invalidateOptionsMenu();
            }

            @Override
            public void onFailure(Exception e) {
                Toast.makeText(app, R.string.status_session_start_failed, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showSessionCodeDialog(String code) {
        new AlertDialog.Builder(getActivity(), R.style.AlertDialogStyle)
                .setTitle(R.string.dialog_session_started_title)
                .setMessage(getString(R.string.dialog_session_started_message, code))
                .setPositiveButton(android.R.string.ok, null)
                .setNeutralButton(R.string.button_copy_code, (dialog, which) -> copySessionCode(code))
                .setNegativeButton(R.string.button_share_code, (dialog, which) -> shareSessionCode(code))
                .show();
    }

    private void copySessionCode(String code) {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        ClipboardManager clipboard = (ClipboardManager) app.getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("Session code", code));
            Toast.makeText(app, R.string.status_code_copied, Toast.LENGTH_SHORT).show();
        }
    }

    private void shareSessionCode(String code) {
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_TEXT, getString(R.string.share_session_code_text, code));
        startActivity(Intent.createChooser(shareIntent, getString(R.string.button_share_code)));
    }

        private void stopSession() {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        app.detachSessionListener();
        app.setCurrentSessionCode(null);
        updateSessionStatusUI();
        requireActivity().invalidateOptionsMenu();
        Toast.makeText(app, R.string.status_session_stopped, Toast.LENGTH_SHORT).show();
    }

    /** Updates the status bar to reflect whether a session is currently active. */
    private void updateSessionStatusUI() {
        if (sessionStatusTextView == null) {
            return;
        }
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        String code = app.getCurrentSessionCode();
        if (code != null) {
            sessionStatusTextView.setText(getString(R.string.status_session_active, code));
            sessionStatusRow.setBackgroundColor(
                    ContextCompat.getColor(requireContext(), R.color.session_active_background));
            sessionStatusTextView.setOnClickListener(v -> showSessionCodeDialog(code));

            sessionShareButton.setVisibility(View.VISIBLE);
            sessionShareButton.setOnClickListener(v -> shareSessionCode(code));
        } else {
            sessionStatusTextView.setText(R.string.status_session_none);
            sessionStatusRow.setBackgroundColor(
                    ContextCompat.getColor(requireContext(), R.color.session_inactive_background));
            sessionStatusTextView.setOnClickListener(null);

            sessionShareButton.setVisibility(View.GONE);
        }
    }
}