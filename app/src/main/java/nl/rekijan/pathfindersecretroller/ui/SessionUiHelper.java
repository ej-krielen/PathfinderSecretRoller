package nl.rekijan.pathfindersecretroller.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.text.InputFilter;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import nl.rekijan.pathfindersecretroller.AppExtension;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.SessionManager;
import nl.rekijan.pathfindersecretroller.data.SessionRepository;

/**
 * Session dialogs and actions that are triggered from outside the session screen
 * (the navigation drawer). Screens refresh themselves through the SessionManager state listener.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 20-9-2026
 */
public final class SessionUiHelper {
    private SessionUiHelper() {
    }

    /**
     * Fills a session status row (layout_session_status_row): the session code with a share button
     * on the active background while a session is active, or the standalone status on the inactive
     * background otherwise. Tapping the code opens the dialog with copy and share.
     *
     * @param activity The activity hosting the row.
     * @param row      The included session status row.
     * @param code     The current session code, or null when there is no session.
     */
    public static void bindSessionStatusRow(@NonNull Activity activity, @NonNull View row, @Nullable String code) {
        TextView status = row.findViewById(R.id.session_status_textView);
        ImageButton share = row.findViewById(R.id.session_share_button);

        if (code == null) {
            status.setText(R.string.status_session_none);
            row.setBackgroundColor(ContextCompat.getColor(activity, R.color.session_inactive_background));
            status.setOnClickListener(null);
            share.setOnClickListener(null);
            share.setVisibility(View.GONE);
        } else {
            status.setText(activity.getString(R.string.status_session_active, code));
            row.setBackgroundColor(ContextCompat.getColor(activity, R.color.session_active_background));
            status.setOnClickListener(v -> showSessionCodeDialog(activity, code));
            share.setOnClickListener(v -> shareSessionCode(activity, code));
            share.setVisibility(View.VISIBLE);
        }
        // setOnClickListener(null) does not reset these, so set them explicitly
        status.setClickable(code != null);
        status.setFocusable(code != null);
    }

    /** Starts a new session and shows its code when it succeeded. */
    public static void startSession(@NonNull Activity activity) {
        AppExtension app = (AppExtension) activity.getApplicationContext();

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(app, R.string.error_not_signed_in, Toast.LENGTH_LONG).show();
            return;
        }

        Toast.makeText(app, R.string.status_starting_session, Toast.LENGTH_SHORT).show();

        app.getSessionManager().startSession(currentUser.getUid(), new SessionRepository.SessionStartCallback() {
            @Override
            public void onSuccess(String sessionCode) {
                if (!activity.isFinishing() && !activity.isDestroyed()) {
                    showSessionCodeDialog(activity, sessionCode);
                }
            }

            @Override
            public void onFailure(Exception e) {
                Toast.makeText(app, R.string.status_session_start_failed, Toast.LENGTH_LONG).show();
            }
        });
    }

    /** Asks for a session code, then connects to that session. */
    public static void showReconnectDialog(@NonNull Activity activity) {
        AppExtension app = (AppExtension) activity.getApplicationContext();
        final EditText input = new EditText(activity);
        input.setHint(R.string.hint_session_code);
        input.setFilters(new InputFilter[]{new InputFilter.AllCaps()});

        String lastCode = app.getLastSessionCode();
        if (!TextUtils.isEmpty(lastCode)) {
            input.setText(lastCode);
            input.selectAll();
        }

        new AlertDialog.Builder(activity, R.style.AlertDialogStyle)
                .setTitle(R.string.dialog_reconnect_session_title)
                .setView(input)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    String code = input.getText().toString().trim();
                    if (!TextUtils.isEmpty(code)) {
                        connect(activity, code);
                    }
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    /** Asks whether to close the session for the players too, then stops it. */
    public static void stopSession(@NonNull Activity activity) {
        AppExtension app = (AppExtension) activity.getApplicationContext();

        new AlertDialog.Builder(activity, R.style.AlertDialogStyle)
                .setTitle(R.string.dialog_stop_session_title)
                .setMessage(R.string.dialog_stop_session_message)
                .setPositiveButton(R.string.button_close_for_everyone, (dialog, which) ->
                        app.getSessionManager().stopAndClose(new SessionRepository.SessionDeleteCallback() {
                            @Override
                            public void onSuccess() {
                                Toast.makeText(app, R.string.status_session_closed, Toast.LENGTH_SHORT).show();
                            }

                            @Override
                            public void onFailure(Exception e) {
                                Toast.makeText(app, R.string.error_session_close_failed, Toast.LENGTH_LONG).show();
                            }
                        }))
                .setNeutralButton(R.string.button_stop_keep_online, (dialog, which) -> {
                    app.getSessionManager().stop();
                    Toast.makeText(app, R.string.status_session_stopped, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    /** Shows a dialog displaying the session code with options to copy or share. */
    public static void showSessionCodeDialog(@NonNull Activity activity, String code) {
        new AlertDialog.Builder(activity, R.style.AlertDialogStyle)
                .setTitle(R.string.dialog_session_started_title)
                .setMessage(activity.getString(R.string.dialog_session_started_message, code))
                .setPositiveButton(android.R.string.ok, null)
                .setNeutralButton(R.string.button_copy_code, (dialog, which) -> copySessionCode(activity, code))
                .setNegativeButton(R.string.button_share_code, (dialog, which) -> shareSessionCode(activity, code))
                .show();
    }

    /** Opens the system share sheet to share the session code. */
    public static void shareSessionCode(@NonNull Activity activity, String code) {
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_TEXT, activity.getString(R.string.share_session_code_text, code));
        activity.startActivity(Intent.createChooser(shareIntent, activity.getString(R.string.button_share_code)));
    }

    private static void connect(Activity activity, String rawCode) {
        AppExtension app = (AppExtension) activity.getApplicationContext();
        Toast.makeText(app, R.string.status_connecting_session, Toast.LENGTH_SHORT).show();

        app.getSessionManager().connect(rawCode, new SessionManager.ConnectCallback() {
            @Override
            public void onConnected(String sessionCode) {
                // Nothing to do: screens refresh through the state listener
            }

            @Override
            public void onNotFound() {
                Toast.makeText(app, R.string.error_session_not_found, Toast.LENGTH_LONG).show();
            }

            @Override
            public void onFailure(Exception e) {
                Toast.makeText(app, R.string.error_session_check_failed, Toast.LENGTH_LONG).show();
            }
        });
    }

    private static void copySessionCode(Activity activity, String code) {
        AppExtension app = (AppExtension) activity.getApplicationContext();
        ClipboardManager clipboard = (ClipboardManager) app.getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("Session code", code));
            Toast.makeText(app, R.string.status_code_copied, Toast.LENGTH_SHORT).show();
        }
    }
}