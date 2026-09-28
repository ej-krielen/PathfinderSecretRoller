package nl.rekijan.pathfindersecretroller.feature.session;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;

import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;

import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.app.AppExtension;
import nl.rekijan.pathfindersecretroller.core.util.DialogUtils;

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
     * Fills a session status row (layout_session_status_row). While a session is active it shows a
     * green lamp, the "Session code" label, the code itself and a Share button; tapping the code
     * opens the dialog with copy and share. Without a session it shows a red lamp and the
     * standalone status, without label or Share.
     *
     * @param activity The activity hosting the row.
     * @param row      The included session status row.
     * @param code     The current session code, or null when there is no session.
     */
    public static void bindSessionStatusRow(@NonNull Activity activity, @NonNull View row, @Nullable String code) {
        View block = row.findViewById(R.id.session_status_block);
        View lamp = row.findViewById(R.id.session_status_lamp);
        TextView label = row.findViewById(R.id.session_label_textView);
        TextView status = row.findViewById(R.id.session_status_textView);
        View share = row.findViewById(R.id.session_share_button);

        boolean active = code != null;
        lamp.setBackgroundTintList(ColorStateList.valueOf(MaterialColors.getColor(lamp,
                active ? R.attr.srColorSessionOnline : R.attr.srColorSessionOffline)));
        label.setVisibility(active ? View.VISIBLE : View.GONE);
        share.setVisibility(active ? View.VISIBLE : View.GONE);

        if (active) {
            status.setText(code);
            status.setLetterSpacing(0.12f);
            block.setOnClickListener(v -> showSessionCodeDialog(activity, code));
            share.setOnClickListener(v -> shareSessionCode(activity, code));
        } else {
            status.setText(R.string.status_session_none);
            status.setLetterSpacing(0f);
            block.setOnClickListener(null);
            share.setOnClickListener(null);
        }
        // setOnClickListener(null) does not reset these, so set them explicitly
        block.setClickable(active);
        block.setFocusable(active);
    }

    /** Starts a new session and shows its code when it succeeded. */
    public static void startSession(@NonNull Activity activity) {
        AppExtension app = (AppExtension) activity.getApplicationContext();

        // The first online action can take a few seconds (sign-in, App Check, Firestore warm-up),
        // so show that something is happening and block a second tap meanwhile
        AlertDialog progress = DialogUtils.showProgressDialog(activity, R.string.status_starting_session);

        app.getSessionManager().startSession(new SessionManager.StartCallback() {
            @Override
            public void onStarted(String sessionCode) {
                DialogUtils.dismissSafely(activity, progress);
                if (DialogUtils.isAlive(activity)) {
                    showSessionCodeDialog(activity, sessionCode);
                }
            }

            @Override
            public void onNotSignedIn() {
                DialogUtils.dismissSafely(activity, progress);
                Toast.makeText(app, R.string.error_not_signed_in, Toast.LENGTH_LONG).show();
            }

            @Override
            public void onFailure(Exception e) {
                DialogUtils.dismissSafely(activity, progress);
                Toast.makeText(app, R.string.status_session_start_failed, Toast.LENGTH_LONG).show();
            }
        });
    }

    /**
     * Asks for a session code, then connects to that session. The field is pre-filled with the
     * last code used on this device, so reconnecting after a stop is one tap.
     */
    public static void showReconnectDialog(@NonNull Activity activity) {
        AppExtension app = (AppExtension) activity.getApplicationContext();
        showReconnectDialog(activity, app.getLastSessionCode(), 0);
    }

    /**
     * Shows the reconnect dialog with a given code and, optionally, an error under the field.
     * OK does not close the dialog on an empty field; it shows the error instead. A code that
     * turns out not to exist reopens this dialog with that code and a "not found" error.
     */
    private static void showReconnectDialog(@NonNull Activity activity, @Nullable String code,
                                            @StringRes int errorRes) {
        View content = LayoutInflater.from(activity).inflate(R.layout.dialog_session_code_input, null);
        TextInputLayout inputLayout = content.findViewById(R.id.session_code_inputLayout);
        EditText input = content.findViewById(R.id.session_code_editText);
        input.setFilters(new InputFilter[]{new InputFilter.AllCaps()});

        if (!TextUtils.isEmpty(code)) {
            input.setText(code);
            input.selectAll();
        }
        if (errorRes != 0) {
            inputLayout.setError(activity.getString(errorRes));
        }
        // Typing clears the error again
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                // Not needed
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                inputLayout.setError(null);
            }

            @Override
            public void afterTextChanged(Editable s) {
                // Not needed
            }
        });

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.dialog_reconnect_session_title)
                .setView(content)
                // Listener set after show(), so an empty field can keep the dialog open
                .setPositiveButton(android.R.string.ok, null)
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();

        View okButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        okButton.setOnClickListener(v -> {
            String entered = input.getText() == null ? "" : input.getText().toString().trim();
            if (TextUtils.isEmpty(entered)) {
                inputLayout.setError(activity.getString(R.string.error_session_code_empty));
                return;
            }
            dialog.dismiss();
            connect(activity, entered);
        });
        // The keyboard's Done key does the same as OK
        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                okButton.performClick();
                return true;
            }
            return false;
        });
    }

    /** Asks whether to close the session for the players too, then stops it. */
    public static void stopSession(@NonNull Activity activity) {
        AppExtension app = (AppExtension) activity.getApplicationContext();

        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.dialog_stop_session_title)
                .setMessage(R.string.dialog_stop_session_message)
                .setPositiveButton(R.string.button_close_for_everyone, (dialog, which) ->
                        app.getSessionManager().stopAndClose(new SessionRepository.CompletionCallback() {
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
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.dialog_session_started_title)
                .setMessage(activity.getString(R.string.dialog_session_started_message, code))
                .setPositiveButton(android.R.string.ok, null)
                .setNeutralButton(R.string.button_copy_code, (dialog, which) -> copySessionCode(activity, code))
                .setNegativeButton(R.string.button_share, (dialog, which) -> shareSessionCode(activity, code))
                .show();
    }

    /** Opens the system share sheet to share the session code. */
    public static void shareSessionCode(@NonNull Activity activity, String code) {
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_TEXT, activity.getString(R.string.share_session_code_text, code));
        activity.startActivity(Intent.createChooser(shareIntent, activity.getString(R.string.button_share)));
    }

    private static void connect(Activity activity, String rawCode) {
        AppExtension app = (AppExtension) activity.getApplicationContext();
        AlertDialog progress = DialogUtils.showProgressDialog(activity, R.string.status_connecting_session);

        app.getSessionManager().connect(rawCode, new SessionManager.ConnectCallback() {
            @Override
            public void onConnected(String sessionCode) {
                // Screens refresh themselves through the state listener
                DialogUtils.dismissSafely(activity, progress);
            }

            @Override
            public void onNotFound() {
                DialogUtils.dismissSafely(activity, progress);
                if (DialogUtils.isAlive(activity)) {
                    // Back to the dialog with the code still there, so a typo is easy to fix
                    showReconnectDialog(activity, rawCode, R.string.error_session_not_found);
                }
            }

            @Override
            public void onFailure(Exception e) {
                DialogUtils.dismissSafely(activity, progress);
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