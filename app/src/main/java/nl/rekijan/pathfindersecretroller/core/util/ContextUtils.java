package nl.rekijan.pathfindersecretroller.core.util;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;

import androidx.annotation.Nullable;

/**
 * Utility methods for context-related operations.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 16-9-2026
 */
public final class ContextUtils {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constructor
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Private constructor to prevent instantiation. */
    private ContextUtils() {
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Unwraps a Context to find its hosting Activity.
     *
     * @param context The context to unwrap.
     * @return The hosting Activity, or null if not found.
     */
    @Nullable
    public static Activity findActivity(Context context) {
        Context current = context;
        while (current instanceof ContextWrapper) {
            if (current instanceof Activity) {
                return (Activity) current;
            }
            current = ((ContextWrapper) current).getBaseContext();
        }
        return null;
    }
}
