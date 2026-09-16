package nl.rekijan.pathfindersecretroller.utilities;

import static nl.rekijan.pathfindersecretroller.AppConstants.DC_BY_LEVEL;
import static nl.rekijan.pathfindersecretroller.AppConstants.DcSource;
import static nl.rekijan.pathfindersecretroller.AppConstants.RARITY_ADJ;
import static nl.rekijan.pathfindersecretroller.AppConstants.SPELL_RANK_DC;

import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.DialogFragment;

import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;

import nl.rekijan.pathfindersecretroller.AppConstants;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.listener.DcPickerDialogListener;

public class DcPickerDialog extends DialogFragment {

    private DcPickerDialogListener callback;

    // UI
    private TextView tvDcValue;
    private MaterialButtonToggleGroup toggleGroup;
    private LinearLayout groupLevel, groupSimple, groupSpell;
    private MaterialAutoCompleteTextView ddLevel, ddDifficulty, ddSimpleRank, ddSpellRank, ddRarity;

    // Selections
    private AppConstants.DcSource source = AppConstants.DcSource.BY_LEVEL;
    private int levelIndex = 0;
    private int difficultyIndex = 3; // "Normal"
    private int simpleRankIndex = 1; // Trained
    private int spellRankIndex = 0;  // Rank 1
    private int rarityIndex = 0;     // Common

    private SharedPreferences sp;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            callback = (DcPickerDialogListener) getTargetFragment();
        } catch (ClassCastException e) {
            // If you migrate away from setTargetFragment, you can also use FragmentResult API.
            throw new ClassCastException("Calling fragment must implement DcPickerDialogListener");
        }

        sp = requireContext().getSharedPreferences(AppConstants.SHARED_PREF_TAG, Context.MODE_PRIVATE);
        // Load persisted state (if any)
        source           = safeSource(sp.getInt(AppConstants.DC_SOURCE, AppConstants.DcSource.BY_LEVEL.ordinal()));
        levelIndex       = sp.getInt(AppConstants.DC_LEVEL, 0);
        difficultyIndex  = sp.getInt(AppConstants.DC_DIFFICULTY, 3);
        simpleRankIndex  = sp.getInt(AppConstants.DC_SIMPLE_RANK, 1);
        spellRankIndex   = sp.getInt(AppConstants.DC_SPELL_RANK, 0);
        rarityIndex      = sp.getInt(AppConstants.DC_RARITY_INDEX, 0);
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        LayoutInflater inflater = requireActivity().getLayoutInflater();
        View dialogLayout = inflater.inflate(R.layout.dc_picker_dialog, null);

        bindViews(dialogLayout);
        setupDropdowns();
        setupToggle();
        updateVisibilityForMode();
        previewDC();

        return new MaterialAlertDialogBuilder(requireContext(), R.style.AlertDialogStyle)
                .setView(dialogLayout)
                .setPositiveButton(R.string.dialog_ok, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialogInterface, int i) {
                        int dc = currentDC();
                        persist(dc);
                        if (callback != null) {
                            callback.onPositiveClick();
                        }
                        dismiss();
                    }
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .create();
    }

    private void bindViews(View root) {
        tvDcValue   = root.findViewById(R.id.dc_value_textView);
        toggleGroup = root.findViewById(R.id.toggle_mode_group);

        groupLevel  = root.findViewById(R.id.group_level);
        groupSimple = root.findViewById(R.id.group_simple);
        groupSpell  = root.findViewById(R.id.group_spell);

        ddLevel       = root.findViewById(R.id.level_dropdown);
        ddDifficulty  = root.findViewById(R.id.difficulty_dropdown);
        ddSimpleRank  = root.findViewById(R.id.simple_rank_dropdown);
        ddSpellRank   = root.findViewById(R.id.spell_rank_dropdown);
        ddRarity      = root.findViewById(R.id.rarity_dropdown);
    }

    private void setupToggle() {
        // Preselect current mode
        int buttonId = R.id.btn_mode_level;
        if (source == DcSource.SIMPLE) buttonId = R.id.btn_mode_simple;
        else if (source == DcSource.SPELL_RANK) buttonId = R.id.btn_mode_spell;
        toggleGroup.check(buttonId);

        toggleGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            if (checkedId == R.id.btn_mode_level)      source = DcSource.BY_LEVEL;
            else if (checkedId == R.id.btn_mode_simple) source = DcSource.SIMPLE;
            else if (checkedId == R.id.btn_mode_spell)  source = DcSource.SPELL_RANK;
            updateVisibilityForMode();
            previewDC();
        });
    }

    private void updateVisibilityForMode() {
        groupLevel.setVisibility(source == DcSource.BY_LEVEL ? View.VISIBLE : View.GONE);
        groupSimple.setVisibility(source == DcSource.SIMPLE ? View.VISIBLE : View.GONE);
        groupSpell.setVisibility(source == DcSource.SPELL_RANK ? View.VISIBLE : View.GONE);
    }

    private void setupDropdowns() {
        // Level 0..25
        String[] levels = new String[DC_BY_LEVEL.length];
        for (int i = 0; i < levels.length; i++) levels[i] = String.valueOf(i);
        setAdapter(ddLevel, levels, levelIndex, pos -> {
            levelIndex = pos;
            previewDC();
        });

        // Difficulty labels (match DC_ADJ order)
        String[] diffs = new String[] {
                getString(R.string.dc_picker_label_ieasy),
                getString(R.string.dc_picker_label_veasy),
                getString(R.string.dc_picker_label_easy),
                getString(R.string.dc_picker_label_normal),
                getString(R.string.dc_picker_label_hard),
                getString(R.string.dc_picker_label_vhard),
                getString(R.string.dc_picker_label_ihard)
        };
        setAdapter(ddDifficulty, diffs, difficultyIndex, pos -> {
            difficultyIndex = pos;
            previewDC();
        });

        // Simple ranks
        String[] simple = new String[] {
                getString(R.string.rank_untrained) + " (10)",
                getString(R.string.rank_trained)   + " (15)",
                getString(R.string.rank_expert)    + " (20)",
                getString(R.string.rank_master)    + " (30)",
                getString(R.string.rank_legendary) + " (40)"
        };
        setAdapter(ddSimpleRank, simple, simpleRankIndex, pos -> {
            simpleRankIndex = pos;
            previewDC();
        });

        // Spell ranks 1..10 with DC preview
        String[] ranks = new String[SPELL_RANK_DC.length];
        for (int i = 0; i < ranks.length; i++) {
            int shownRank = i + 1;
            ranks[i] = getString(R.string.rank_n, shownRank) + " (" + SPELL_RANK_DC[i] + ")";
        }
        setAdapter(ddSpellRank, ranks, spellRankIndex, pos -> {
            spellRankIndex = pos;
            previewDC();
        });

        // Rarity
        String[] rarities = new String[] {
                getString(R.string.rarity_common)   + " (+" + RARITY_ADJ[0] + ")",
                getString(R.string.rarity_uncommon) + " (+" + RARITY_ADJ[1] + ")",
                getString(R.string.rarity_rare)     + " (+" + RARITY_ADJ[2] + ")",
                getString(R.string.rarity_unique)   + " (+" + RARITY_ADJ[3] + ")"
        };
        setAdapter(ddRarity, rarities, rarityIndex, pos -> {
            rarityIndex = pos;
            previewDC();
        });
    }

    private interface OnPick { void onPicked(int pos); }

    private void setAdapter(MaterialAutoCompleteTextView view,
                            String[] items,
                            int initialIndex,
                            OnPick onPick) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_list_item_1, items);
        view.setAdapter(adapter);
        // Set current text
        if (initialIndex >= 0 && initialIndex < items.length) {
            view.setText(items[initialIndex], false);
        }
        view.setOnItemClickListener((parent, v, position, id) -> onPick.onPicked(position));
    }

    private void previewDC() {
        tvDcValue.setText(String.valueOf(currentDC()));
    }

    private int currentDC() {
        return AppConstants.calculateDC(source,
                levelIndex,
                difficultyIndex,
                simpleRankIndex,
                spellRankIndex,
                rarityIndex);
    }

    private void persist(int dc) {
        sp.edit()
                .putInt(AppConstants.DC_SOURCE, source.ordinal())
                .putInt(AppConstants.DC_LEVEL, levelIndex)
                .putInt(AppConstants.DC_DIFFICULTY, difficultyIndex)
                .putInt(AppConstants.DC_SIMPLE_RANK, simpleRankIndex)
                .putInt(AppConstants.DC_SPELL_RANK, spellRankIndex)
                .putInt(AppConstants.DC_RARITY_INDEX, rarityIndex)
                .putInt(AppConstants.DC_VALUE, dc)
                .apply();
    }

    private static DcSource safeSource(int ordinal) {
        DcSource[] vals = DcSource.values();
        if (ordinal < 0 || ordinal >= vals.length) return DcSource.BY_LEVEL;
        return vals[ordinal];
    }
}