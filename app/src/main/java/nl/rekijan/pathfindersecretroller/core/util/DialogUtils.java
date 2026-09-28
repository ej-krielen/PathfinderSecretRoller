package nl.rekijan.pathfindersecretroller.core.util;

import android.app.Activity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import nl.rekijan.pathfindersecretroller.R;

/**
 * Small dialog helpers that any screen can use, such as a progress dialog for online actions.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 28-9-2026
 */
public final class DialogUtils {
    private DialogUtils() {
    }

    /**
     * Shows a small non-cancelable dialog with a spinner and a message, for online actions that
     * can take a few seconds. Close it with {@link #dismissSafely(Activity, AlertDialog)}.
     *
     * @param activity   The activity to show the dialog in.
     * @param messageRes The message to show next to the spinner.
     * @return The shown dialog.
     */
    public static AlertDialog showProgressDialog(@NonNull Activity activity, @StringRes int messageRes) {
        View content = LayoutInflater.from(activity).inflate(R.layout.dialog_progress, null);
        ((TextView) content.findViewById(R.id.progress_message_textView)).setText(messageRes);
        return new MaterialAlertDialogBuilder(activity)
                .setView(content)
                .setCancelable(false)
                .show();
    }

    /**
     * Closes a dialog without crashing when the activity was closed or rotated meanwhile.
     *
     * @param activity The activity the dialog was shown in.
     * @param dialog   The dialog to close.
     */
    public static void dismissSafely(@NonNull Activity activity, @NonNull AlertDialog dialog) {
        if (dialog.isShowing() && isAlive(activity)) {
            dialog.dismiss();
        }
    }

    /**
     * @param activity The activity to check.
     * @return True if the activity is not finishing or destroyed, so it can still show dialogs.
     */
    public static boolean isAlive(@NonNull Activity activity) {
        return !activity.isFinishing() && !activity.isDestroyed();
    }
}