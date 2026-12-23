package nl.rekijan.pathfindersecretroller.feature.roll;

import static nl.rekijan.pathfindersecretroller.app.AppConstants.SKILL_NAME;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;

import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.app.AppExtension;
import nl.rekijan.pathfindersecretroller.core.model.PlayerModel;
import nl.rekijan.pathfindersecretroller.core.model.SavesAndSpellAttack;
import nl.rekijan.pathfindersecretroller.core.util.CommonUtils;

/**
 * Fragment to display the results of a secret roll for all players.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 3-3-2019
 */
public class ResultFragment extends Fragment {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private ResultAdapter mAdapter;
    private String mSkillName;
    private EditText mDcEditText;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Creates a new instance of ResultFragment for a specific skill.
     *
     * @param skillName The name of the skill to roll.
     * @return A new instance of ResultFragment.
     */
    public static ResultFragment newInstance(String skillName) {
        ResultFragment fragment = new ResultFragment();
        Bundle args = new Bundle();
        args.putString(SKILL_NAME, skillName);
        fragment.setArguments(args);
        return fragment;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Override methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            mSkillName = getArguments().getString(SKILL_NAME);
        }
        CommonUtils.getInstance().hideSoftKeyboard(requireActivity());

        getParentFragmentManager().setFragmentResultListener(DcPickerDialog.REQUEST_KEY, this, (requestKey, bundle) -> {
            AppExtension app = (AppExtension) requireActivity().getApplicationContext();
            if (isSpellAttack()) {
                return; // that field holds an AC
            }
            int dc = app.getDCValue();
            mDcEditText.setText(String.valueOf(dc)); // triggers auto-calc via TextWatcher
        });
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, Bundle savedInstanceState) {
        View fragmentView = inflater.inflate(R.layout.fragment_result, container, false);
        final AppExtension app = (AppExtension) requireActivity().getApplicationContext();

        if (SavesAndSpellAttack.isReserved(mSkillName)) {
            // Players the GM keeps by hand get an entry; session players only count once they sent one
            for (PlayerModel p : app.getLocalData().getPlayers()) {
                if (p.isManual() || app.getCurrentSessionCode() == null) {
                    SavesAndSpellAttack.ensureEntry(p.getSkillModels(), mSkillName);
                }
            }
        }
        ArrayList<PlayerModel> playersWithSkill =
                CommonUtils.getInstance().filterPlayersHavingSkill(app.getLocalData().getPlayers(), mSkillName);
        mAdapter = new ResultAdapter(app, playersWithSkill, mSkillName);

        RecyclerView skillsRecyclerView = fragmentView.findViewById(R.id.result_recyclerView);
        skillsRecyclerView.setLayoutManager(new LinearLayoutManager(getActivity()));
        skillsRecyclerView.setAdapter(mAdapter);

        mDcEditText = fragmentView.findViewById(R.id.dc_editText);

        fragmentView.findViewById(R.id.results_none_textView)
                .setVisibility(playersWithSkill.isEmpty() ? View.VISIBLE : View.GONE);

        // Initial roll + calculate with the persisted DC (or AC) if available
        int target = isSpellAttack() ? app.getLocalData().getSpellAttackAc() : app.getDCValue();
        mAdapter.calculateSuccess(target);
        mAdapter.rollDice();
        if (target > 0) {
            mDcEditText.setText(String.valueOf(target));
        }

        // Open DC picker dialog
        Button pickDcButton = fragmentView.findViewById(R.id.pick_dc_button);
        pickDcButton.setOnClickListener(v -> showDcPickerDialog());

        if (isSpellAttack()) {
            showSpellAttackOptions(fragmentView);
        }

        // --- Auto-calc on valid positive input ---
        mDcEditText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                // Not implemented
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                // Not implemented
            }

            @Override
            public void afterTextChanged(Editable s) {
                Integer dc = parsePositiveInt(s == null ? null : s.toString());
                if (dc != null) {
                    saveTarget(dc);
                    mAdapter.calculateSuccess(dc);
                }
                // If dc is invalid/empty, do nothing (keeps last valid result on screen).
            }
        });

        // Reroll everyone: a visible button instead of the toolbar icon, which was easy to miss
        fragmentView.findViewById(R.id.reroll_all_button).setOnClickListener(v -> reRollDice());

        return fragmentView;
    }

    @Override
    public void onPause() {
        super.onPause();
        // Save last valid DC if present
        Integer dc = parsePositiveInt(mDcEditText.getText() == null ? null : mDcEditText.getText().toString());
        if (dc != null) {
            saveTarget(dc);
        }
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Rolls again for everyone on this screen, keeping the DC field as it is. */
    private void reRollDice() {
        // rollDice() evaluates the outcomes with the last valid target and refreshes the cards
        mAdapter.rollDice();
    }

    private boolean isSpellAttack() {
        return SavesAndSpellAttack.SPELL_ATTACK.equals(mSkillName);
    }

    /** Remembers the DC, or the AC for a spell attack, so neither overwrites the other. */
    private void saveTarget(int target) {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        if (isSpellAttack()) {
            app.getLocalData().setSpellAttackAc(target);
        } else {
            app.setDCValue(target);
        }
    }

    /** Turns the DC row into an AC field and shows the penalty and undetected options. */
    private void showSpellAttackOptions(View view) {
        ((TextView) view.findViewById(R.id.dc_label_textView)).setText(R.string.ac_text_label);
        ((TextInputLayout) view.findViewById(R.id.dc_inputLayout)).setHint(R.string.ac_hint);
        view.findViewById(R.id.pick_dc_button).setVisibility(View.GONE);
        view.findViewById(R.id.spell_attack_options).setVisibility(View.VISIBLE);

        MaterialButtonToggleGroup map = view.findViewById(R.id.map_toggle_group);
        map.check(R.id.map_none_button);
        map.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                int attackIndex = checkedId == R.id.map_second_button ? 1
                        : checkedId == R.id.map_third_button ? 2 : 0;
                mAdapter.setAttackPenalty(SavesAndSpellAttack.attackPenalty(attackIndex));
            }
        });

        MaterialSwitch undetected = view.findViewById(R.id.undetected_switch);
        undetected.setOnCheckedChangeListener((button, checked) -> mAdapter.setUndetected(checked));
    }

    /** Shows the DC picker dialog. */
    private void showDcPickerDialog() {
        new DcPickerDialog().show(getParentFragmentManager(), "DcPickerDialog");
    }

    /**
     * Parses a string into a positive integer.
     *
     * @param s The string to parse.
     * @return The positive integer, or null if invalid/empty/zero.
     */
    @Nullable
    private Integer parsePositiveInt(@Nullable String s) {
        if (TextUtils.isEmpty(s)) {
            return null;
        }
        try {
            int val = Integer.parseInt(s.trim());
            return val > 0 ? val : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}