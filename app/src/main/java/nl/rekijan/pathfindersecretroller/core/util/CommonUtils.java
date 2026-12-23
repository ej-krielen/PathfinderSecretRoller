package nl.rekijan.pathfindersecretroller.core.util;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.view.inputmethod.InputMethodManager;

import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.google.android.gms.oss.licenses.OssLicensesMenuActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.FirebaseFirestoreException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Random;
import java.util.concurrent.TimeoutException;

import nl.rekijan.pathfindersecretroller.app.AppExtension;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.core.model.PlayerModel;
import nl.rekijan.pathfindersecretroller.core.model.SavesAndSpellAttack;
import nl.rekijan.pathfindersecretroller.core.model.SkillModel;

/**
 * Utility class to handle common tasks across the application.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 5-3-2019
 */
public class CommonUtils {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private static CommonUtils sInstance = null;
    private Random mRng;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Gets the singleton instance of CommonUtils.
     *
     * @return The singleton instance.
     */
    public static synchronized CommonUtils getInstance() {
        if (sInstance == null) {
            sInstance = new CommonUtils();
        }
        return sInstance;
    }

    /**
     * Displays a dialog with information about the app and a link to the website.
     *
     * @param activity The hosting activity.
     */
    public void aboutInfo(final Activity activity) {
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(activity);
        builder.setMessage(activity.getString(R.string.dialog_about_info))
                .setTitle(activity.getString(R.string.dialog_about_info_title));
        builder.setPositiveButton(activity.getString(R.string.dialog_about_ok), (dialog, id) -> {
            Intent siteIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("http://www.rekijan.nl/"));
            activity.startActivity(siteIntent);
        });
        builder.setNeutralButton(R.string.font_licenses_button, (dialog, which) -> licensesInfo(activity));
        builder.setNegativeButton(activity.getString(R.string.dialog_cancel), null);

        builder.show();
    }

    /**
     * Shows the ORC Notice for the game rules the app uses, followed by the licenses of the bundled
     * fonts (Manrope, Cinzel). Both must stay reachable in the app: the ORC License requires the
     * notice in the product, and the SIL Open Font License requires the license text to ship with
     * the fonts.
     *
     * @param activity The activity to show the dialog in.
     */
    public void licensesInfo(Activity activity) {
        String text = readRawText(activity, R.raw.orc_notice) + "\n\n" + readRawText(activity, R.raw.font_licenses);
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.licenses_title)
                .setMessage(text)
                .setPositiveButton(android.R.string.ok, null)
                .setNeutralButton(R.string.licenses_other_libraries, (d, w) ->
                        activity.startActivity(new Intent(activity, OssLicensesMenuActivity.class)))
                .show();
    }

    /** Reads a text file from res/raw. Returns an empty string if it cannot be read. */
    private String readRawText(Activity activity, int rawResId) {
        StringBuilder text = new StringBuilder();
        try (InputStream in = activity.getResources().openRawResource(rawResId);
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                text.append(line).append('\n');
            }
        } catch (IOException e) {
            Log.e("CommonUtils", "Could not read raw resource " + rawResId, e);
        }
        return text.toString();
    }

    /**
     * Displays a dialog with information about the privacy policy.
     *
     * @param activity The hosting activity.
     */
    public void privacyPolicyInfo(final Activity activity) {
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(activity);
        builder.setMessage(activity.getString(R.string.dialog_privacy_info))
                .setTitle(activity.getString(R.string.dialog_privacy_info_title));
        builder.setPositiveButton(activity.getString(R.string.dialog_about_ok), (dialog, id) -> {
            Intent siteIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://rekijan.nl/privacypolicy-secretroller.php"));
            activity.startActivity(siteIntent);
        });
        builder.setNegativeButton(activity.getString(R.string.dialog_cancel), null);

        builder.show();
    }

    /**
     * Checks if a player name is unique within a list of players.
     *
     * @param newName The name to check.
     * @param players The list of existing players.
     * @return True if the name is unique and not empty, false otherwise.
     */
    public boolean isPlayerNameUnique(String newName, ArrayList<PlayerModel> players) {
        if (TextUtils.isEmpty(newName)) {
            return false;
        }

        for (PlayerModel p : players) {
            if (p.getName().trim().equalsIgnoreCase(newName.trim())) {
                return false;
            }
        }
        return true;
    }

    /**
     * Checks if a skill name is unique within a list of skills.
     *
     * @param newName The name to check.
     * @param skills  The list of existing skills.
     * @return True if the name is unique and not empty, false otherwise.
     */
    public boolean isSkillNameUnique(String newName, ArrayList<SkillModel> skills) {
        if (TextUtils.isEmpty(newName) || SavesAndSpellAttack.isReserved(newName)) {
            return false;
        }

        for (SkillModel s : skills) {
            if (s.getName().trim().equalsIgnoreCase(newName.trim())) {
                return false;
            }
        }
        return true;
    }

    /**
     * Simulates a d20 roll.
     *
     * @return A random integer between 1 and 20.
     */
    public int rollD20() {
        return rollDice(20);
    }

    /**
     * Hides the soft keyboard if it's currently showing.
     *
     * @param activity The hosting activity.
     */
    public void hideSoftKeyboard(Activity activity) {
        if (activity.getCurrentFocus() != null) {
            View view = activity.getCurrentFocus();
            InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
            }
        }
    }

    /**
     * Returns only the players that have a skill with this exact name.
     *
     * @param players   The list of players to filter.
     * @param skillName The name of the skill to search for.
     * @return An ArrayList of players who possess the skill.
     */
    public ArrayList<PlayerModel> filterPlayersHavingSkill(ArrayList<PlayerModel> players, String skillName) {
        ArrayList<PlayerModel> result = new ArrayList<>();
        for (PlayerModel p : players) {
            for (SkillModel s : p.getSkillModels()) {
                if (s.getName().equals(skillName)) {
                    result.add(p);
                    break;
                }
            }
        }
        return result;
    }

    /**
     * Builds the list of skills to show on the roll screen.
     *
     * @param app The application context.
     * @return An ArrayList of combined SkillModel objects.
     */
    public ArrayList<SkillModel> buildDisplaySkillList(AppExtension app) {
        LinkedHashMap<String, SkillModel> merged = new LinkedHashMap<>();
        for (SkillModel s : app.getLocalData().getSkills()) {
            merged.put(s.getName(), s);
        }
        for (PlayerModel p : app.getLocalData().getPlayers()) {
            for (SkillModel s : p.getSkillModels()) {
                if (!merged.containsKey(s.getName())) {
                    merged.put(s.getName(), new SkillModel(s.getName()));
                }
            }
        }
        // Saves and spell attack have their own section
        merged.keySet().removeIf(SavesAndSpellAttack::isReserved);
        if (app.getCurrentSessionCode() != null) {
            // Skill management is locked during a session, so hide skills no connected player has.
            ArrayList<SkillModel> inUse = new ArrayList<>();
            for (SkillModel s : merged.values()) {
                if (!filterPlayersHavingSkill(app.getLocalData().getPlayers(), s.getName()).isEmpty()) {
                    inUse.add(s);
                }
            }
            if (!inUse.isEmpty()) {
                return inUse;
            }
        }
        return new ArrayList<>(merged.values());
    }

    /**
     * Picks the message to show the user for a failed online action. Users can't act on the exact
     * cause, so only "connection problem" and "anything else" are told apart.
     *
     * @param e The failure from a SessionRepository or SessionManager callback.
     * @return The string resource to show.
     */
    @StringRes
    public static int onlineErrorMessage(@Nullable Exception e) {
        if (e instanceof TimeoutException) {
            return R.string.error_online_connection;
        }
        if (e instanceof FirebaseFirestoreException
                && ((FirebaseFirestoreException) e).getCode() == FirebaseFirestoreException.Code.UNAVAILABLE) {
            return R.string.error_online_connection;
        }
        return R.string.error_online_generic;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Gets the Random number generator, initializing it if necessary. */
    private Random getRng() {
        if (mRng == null) {
            mRng = new Random();
        }
        return mRng;
    }

    /** Simulates a die roll with a specific range. */
    private int rollDice(int maxRange) {
        return getRng().nextInt(maxRange) + 1;
    }
}