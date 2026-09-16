package nl.rekijan.pathfindersecretroller.utilities;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.text.TextUtils;
import android.view.View;
import android.view.inputmethod.InputMethodManager;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Random;

import nl.rekijan.pathfindersecretroller.AppExtension;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.models.PlayerModel;
import nl.rekijan.pathfindersecretroller.models.SkillModel;

/**
 * Class to handle common tasks
 *
 * @author Erik-Jan Krielen ej.krielen@gmail.com
 * @since 5-3-2019
 */
public class CommonUtils {

    private static CommonUtils sInstance = null;
    private Random rng;

    public static synchronized CommonUtils getInstance() {
        if (sInstance == null) {
            sInstance = new CommonUtils();
        }
        return sInstance;
    }

    /**
     * Show dialog explaining more info is available on the website
     */
    public void aboutInfo(final Activity activity) {
        AlertDialog.Builder builder = new AlertDialog.Builder(activity, R.style.AlertDialogStyle);
        builder.setMessage(activity.getString(R.string.dialog_about_info))
                .setTitle(activity.getString(R.string.dialog_about_info_title));
        builder.setPositiveButton(activity.getString(R.string.dialog_about_ok), new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface dialog, int id) {
                Intent siteIntent =
                        new Intent("android.intent.action.VIEW",
                                Uri.parse("http://www.rekijan.nl/"));
                activity.startActivity(siteIntent);
            }
        });
        builder.setNegativeButton(activity.getString(R.string.dialog_cancel), new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialogInterface, int i) {
            }
        });

        AlertDialog dialog = builder.create();
        dialog.show();
    }

    public void privacyPolicyInfo(final Activity activity) {
        AlertDialog.Builder builder = new AlertDialog.Builder(activity, R.style.AlertDialogStyle);
        builder.setMessage(activity.getString(R.string.dialog_privacy_info))
                .setTitle(activity.getString(R.string.dialog_privacy_info_title));
        builder.setPositiveButton(activity.getString(R.string.dialog_about_ok), new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface dialog, int id) {
                Intent siteIntent =
                        new Intent("android.intent.action.VIEW",
                                Uri.parse("https://rekijan.nl/privacypolicy.php"));
                activity.startActivity(siteIntent);
            }
        });
        builder.setNegativeButton(activity.getString(R.string.dialog_cancel), new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialogInterface, int i) {
            }
        });

        AlertDialog dialog = builder.create();
        dialog.show();
    }

    /**
     * Method to check if newName String isn't already being used by one of the {@link PlayerModel}
     *
     * @param newName String to compare to existing names
     * @param players ArrayList of existing players
     * @return false if the string is empty and when it is already used by another {@link PlayerModel}
     */
    public boolean isPlayerNameUnique(String newName, ArrayList<PlayerModel> players) {
        if (TextUtils.isEmpty(newName)) return false;

        for (PlayerModel p : players) {
            if (p.getName().trim().equalsIgnoreCase(newName.trim())) {
                return false;
            }
        }
        return true;
    }

    /**
     * Method to check if newName String isn't already being used by one of the {@link SkillModel}
     *
     * @param newName String to compare to existing names
     * @param skills  ArrayList of existing skills
     * @return false if the string is empty and when it is already used by another {@link SkillModel}
     */
    public boolean isSkillNameUnique(String newName, ArrayList<SkillModel> skills) {
        if (TextUtils.isEmpty(newName)) return false;

        for (SkillModel p : skills) {
            if (p.getName().trim().equalsIgnoreCase(newName.trim())) {
                return false;
            }
        }
        return true;
    }

    private Random getRandom() {
        if (rng == null) {
            rng = new Random();
            return rng;
        } else {
            return rng;
        }
    }

    private int rollDice(int maxRange) {
        return getRandom().nextInt(maxRange) + 1;
    }

    public int rollD20() {
        return rollDice(20);
    }

    /**
     * Hides the softKeyboard
     *
     * @param activity calling Activity
     */
    public void hideSoftKeyboard(Activity activity) {
        if (activity.getCurrentFocus() != null) {
            View view = activity.getCurrentFocus();
            InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
            imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
    }

    /**
     * Returns only the players that have a skill with this exact name.
     * Used so the roll screen never shows a blank card for a player who
     * simply doesn't have that skill.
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
     * Builds the list of skills to show on the roll screen: the master skill
     * list, plus any skill name a current player has that isn't in the master
     * list (e.g. a player-added skill like "Lore (undead)").
     */
    public ArrayList<SkillModel> buildDisplaySkillList(AppExtension app) {
        LinkedHashMap<String, SkillModel> merged = new LinkedHashMap<>();
        for (SkillModel s : app.getSkillAdapter().getList()) {
            merged.put(s.getName(), s);
        }
        for (PlayerModel p : app.getPlayerAdapter().getList()) {
            for (SkillModel s : p.getSkillModels()) {
                if (!merged.containsKey(s.getName())) {
                    merged.put(s.getName(), new SkillModel(s.getName()));
                }
            }
        }
        return new ArrayList<>(merged.values());
    }
}