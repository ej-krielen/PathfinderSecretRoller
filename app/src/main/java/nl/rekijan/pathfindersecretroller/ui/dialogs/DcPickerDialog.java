package nl.rekijan.pathfindersecretroller.ui.dialogs;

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

/**
 * Dialog for selecting a Difficulty Class (DC) using various Pathfinder 2e rules.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 3-3-2019
 */
public class DcPickerDialog extends DialogFragment {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private DcPickerDialogListener mCallback;

    // UI
    private TextView mTvDcValue;
    private MaterialButtonToggleGroup mToggleGroup;
    private LinearLayout mGroupLevel, mGroupSimple, mGroupSpell;
    private MaterialAutoCompleteTextView mDdLevel, mDdDifficulty, mDdSimpleRank, mDdSpellRank, mDdRarity;

    // Selections
    private AppConstants.DcSource mSource = AppConstants.DcSource.BY_LEVEL;
    private int mLevelIndex = 0;
    private int mDifficultyIndex = 3; // "Normal"
    private int mSimpleRankIndex = 1; // Trained
    private int mSpellRankIndex = 0;  // Rank 1
    private int mRarityIndex = 0;     // Common

    private SharedPreferences mPrefs;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Override methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            mCallback = (DcPickerDialogListener) getTargetFragment();
        } catch (ClassCastException e) {
            throw new ClassCastException("Calling fragment must implement DcPickerDialogListener");
        }

        mPrefs = requireContext().getSharedPreferences(AppConstants.SHARED_PREF_TAG, Context.MODE_PRIVATE);
        // Load persisted state (if any)
        mSource          = getSafeSource(mPrefs.getInt(AppConstants.DC_SOURCE, AppConstants.DcSource.BY_LEVEL.ordinal()));
        mLevelIndex      = mPrefs.getInt(AppConstants.DC_LEVEL, 0);
        mDifficultyIndex = mPrefs.getInt(AppConstants.DC_DIFFICULTY, 3);
        mSimpleRankIndex = mPrefs.getInt(AppConstants.DC_SIMPLE_RANK, 1);
        mSpellRankIndex  = mPrefs.getInt(AppConstants.DC_SPELL_RANK, 0);
        mRarityIndex     = mPrefs.getInt(AppConstants.DC_RARITY_INDEX, 0);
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
        updateDcPreview();

        return new MaterialAlertDialogBuilder(requireContext(), R.style.AlertDialogStyle)
                .setView(dialogLayout)
                .setPositiveButton(R.string.dialog_ok, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialogInterface, int i) {
                        int dc = calculateCurrentDC();
                        persist(dc);
                        if (mCallback != null) {
                            mCallback.onPositiveClick();
                        }
                        dismiss();
                    }
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .create();
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private void bindViews(View root) {
        mTvDcValue   = root.findViewById(R.id.dc_value_textView);
        mToggleGroup = root.findViewById(R.id.toggle_mode_group);

        mGroupLevel  = root.findViewById(R.id.group_level);
        mGroupSimple = root.findViewById(R.id.group_simple);
        mGroupSpell  = root.findViewById(R.id.group_spell);

        mDdLevel      = root.findViewById(R.id.level_dropdown);
        mDdDifficulty = root.findViewById(R.id.difficulty_dropdown);
        mDdSimpleRank = root.findViewById(R.id.simple_rank_dropdown);
        mDdSpellRank  = root.findViewById(R.id.spell_rank_dropdown);
        mDdRarity     = root.findViewById(R.id.rarity_dropdown);
    }

    private void setupToggle() {
        // Preselect current mode
        if (mSource == DcSource.SIMPLE) {
            mToggleGroup.check(R.id.btn_mode_simple);
        } else if (mSource == DcSource.SPELL_RANK) {
            mToggleGroup.check(R.id.btn_mode_spell);
        } else {
            mToggleGroup.check(R.id.btn_mode_level);
        }

        mToggleGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) {
                return;
            }
            if (checkedId == R.id.btn_mode_level) {
                mSource = DcSource.BY_LEVEL;
            } else if (checkedId == R.id.btn_mode_simple) {
                mSource = DcSource.SIMPLE;
            } else if (checkedId == R.id.btn_mode_spell) {
                mSource = DcSource.SPELL_RANK;
            }
            updateVisibilityForMode();
            updateDcPreview();
        });
    }

    private void updateVisibilityForMode() {
        mGroupLevel.setVisibility(mSource == DcSource.BY_LEVEL ? View.VISIBLE : View.GONE);
        mGroupSimple.setVisibility(mSource == DcSource.SIMPLE ? View.VISIBLE : View.GONE);
        mGroupSpell.setVisibility(mSource == DcSource.SPELL_RANK ? View.VISIBLE : View.GONE);
    }

    private void setupDropdowns() {
        // Level 0..25
        String[] levels = new String[DC_BY_LEVEL.length];
        for (int i = 0; i < levels.length; i++) {
            levels[i] = String.valueOf(i);
        }
        setAdapter(mDdLevel, levels, mLevelIndex, pos -> {
            mLevelIndex = pos;
            updateDcPreview();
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
        setAdapter(mDdDifficulty, diffs, mDifficultyIndex, pos -> {
            mDifficultyIndex = pos;
            updateDcPreview();
        });

        // Simple ranks
        String[] simple = new String[] {
                getString(R.string.rank_untrained) + " (10)",
                getString(R.string.rank_trained)   + " (15)",
                getString(R.string.rank_expert)    + " (20)",
                getString(R.string.rank_master)    + " (30)",
                getString(R.string.rank_legendary) + " (40)"
        };
        setAdapter(mDdSimpleRank, simple, mSimpleRankIndex, pos -> {
            mSimpleRankIndex = pos;
            updateDcPreview();
        });

        // Spell ranks 1..10 with DC preview
        String[] ranks = new String[SPELL_RANK_DC.length];
        for (int i = 0; i < ranks.length; i++) {
            int shownRank = i + 1;
            ranks[i] = getString(R.string.rank_n, shownRank) + " (" + SPELL_RANK_DC[i] + ")";
        }
        setAdapter(mDdSpellRank, ranks, mSpellRankIndex, pos -> {
            mSpellRankIndex = pos;
            updateDcPreview();
        });

        // Rarity
        String[] rarities = new String[] {
                getString(R.string.rarity_common)   + " (+" + RARITY_ADJ[0] + ")",
                getString(R.string.rarity_uncommon) + " (+" + RARITY_ADJ[1] + ")",
                getString(R.string.rarity_rare)     + " (+" + RARITY_ADJ[2] + ")",
                getString(R.string.rarity_unique)   + " (+" + RARITY_ADJ[3] + ")"
        };
        setAdapter(mDdRarity, rarities, mRarityIndex, pos -> {
            mRarityIndex = pos;
            updateDcPreview();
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

    private void updateDcPreview() {
        mTvDcValue.setText(String.valueOf(calculateCurrentDC()));
    }

    private int calculateCurrentDC() {
        return AppConstants.calculateDC(mSource,
                mLevelIndex,
                mDifficultyIndex,
                mSimpleRankIndex,
                mSpellRankIndex,
                mRarityIndex);
    }

    private void persist(int dc) {
        mPrefs.edit()
                .putInt(AppConstants.DC_SOURCE, mSource.ordinal())
                .putInt(AppConstants.DC_LEVEL, mLevelIndex)
                .putInt(AppConstants.DC_DIFFICULTY, mDifficultyIndex)
                .putInt(AppConstants.DC_SIMPLE_RANK, mSimpleRankIndex)
                .putInt(AppConstants.DC_SPELL_RANK, mSpellRankIndex)
                .putInt(AppConstants.DC_RARITY_INDEX, mRarityIndex)
                .putInt(AppConstants.DC_VALUE, dc)
                .apply();
    }

    private static DcSource getSafeSource(int ordinal) {
        DcSource[] vals = DcSource.values();
        if (ordinal < 0 || ordinal >= vals.length) {
            return DcSource.BY_LEVEL;
        }
        return vals[ordinal];
    }
}