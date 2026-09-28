package nl.rekijan.pathfindersecretroller.core.model;

import android.content.Context;
import android.content.res.Configuration;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import nl.rekijan.pathfindersecretroller.R;

/**
 * Pathfinder 2e proficiency ranks. Stored by enum name so saved and shared data
 * is independent of the device language; the label is only resolved for display.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 28-9-2026
 */
public enum Proficiency {
    UNTRAINED(R.string.proficiency_untrained),
    TRAINED(R.string.proficiency_trained),
    EXPERT(R.string.proficiency_expert),
    MASTER(R.string.proficiency_master),
    LEGENDARY(R.string.proficiency_legendary);

    /** Languages older app versions may have stored translated labels in. */
    private static final Locale[] LEGACY_LOCALES = {Locale.ENGLISH};

    private static Map<String, Proficiency> sLegacyLookup;

    @StringRes
    private final int mLabelRes;

    Proficiency(@StringRes int labelRes) {
        mLabelRes = labelRes;
    }

    @StringRes
    public int getLabelRes() {
        return mLabelRes;
    }

    /**
     * Resolves a stored value: either an enum name (current format) or a
     * translated label written by an older version. Unknown values become UNTRAINED.
     */
    @NonNull
    public static Proficiency fromStored(@Nullable String stored, @NonNull Context context) {
        if (TextUtils.isEmpty(stored)) {
            return UNTRAINED;
        }
        try {
            return valueOf(stored);
        } catch (IllegalArgumentException ignored) {
            // Not an enum name, so probably a legacy translated label
        }
        Proficiency legacy = getLegacyLookup(context).get(stored);
        return legacy != null ? legacy : UNTRAINED;
    }

    private static synchronized Map<String, Proficiency> getLegacyLookup(Context context) {
        if (sLegacyLookup == null) {
            Map<String, Proficiency> map = new HashMap<>();
            for (Locale locale : LEGACY_LOCALES) {
                Configuration config = new Configuration(context.getResources().getConfiguration());
                config.setLocale(locale);
                Context localized = context.createConfigurationContext(config);
                for (Proficiency p : values()) {
                    map.put(localized.getString(p.mLabelRes), p);
                }
            }
            // The current device language, in case it isn't in the list above
            for (Proficiency p : values()) {
                map.put(context.getString(p.mLabelRes), p);
            }
            sLegacyLookup = map;
        }
        return sLegacyLookup;
    }
}