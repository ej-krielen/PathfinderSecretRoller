package nl.rekijan.pathfindersecretroller.utilities;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;

import androidx.annotation.Nullable;

/** Unwrap any Context (AppCompat/Material use wrappers) to its hosting Activity. */
public final class ContextUtils {
    private ContextUtils() {}

    @Nullable
    public static Activity findActivity(Context context) {
        while (context instanceof ContextWrapper) {
            if (context instanceof Activity) return (Activity) context;
            context = ((ContextWrapper) context).getBaseContext();
        }
        return null;
    }
}
