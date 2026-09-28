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

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;

import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.app.AppExtension;
import nl.rekijan.pathfindersecretroller.core.model.PlayerModel;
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
            int dc = app.getDCValue();
            mDcEditText.setText(String.valueOf(dc)); // triggers auto-calc via TextWatcher
        });
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, Bundle savedInstanceState) {
        View fragmentView = inflater.inflate(R.layout.fragment_result, container, false);
        final AppExtension app = (AppExtension) requireActivity().getApplicationContext();

        ArrayList<PlayerModel> playersWithSkill =
                CommonUtils.getInstance().filterPlayersHavingSkill(app.getLocalData().getPlayers(), mSkillName);
        mAdapter = new ResultAdapter(app, playersWithSkill, mSkillName);

        RecyclerView skillsRecyclerView = fragmentView.findViewById(R.id.result_recyclerView);
        skillsRecyclerView.setLayoutManager(new LinearLayoutManager(getActivity()));
        skillsRecyclerView.setAdapter(mAdapter);

        mDcEditText = fragmentView.findViewById(R.id.dc_editText);

        // Initial roll + calculate with persisted DC if available
        String oldDcValue = String.valueOf(app.getDCValue());
        mAdapter.rollDice();
        if (!TextUtils.isEmpty(oldDcValue)) {
            mDcEditText.setText(oldDcValue); // triggers TextWatcher below
        }

        // Open DC picker dialog
        Button pickDcButton = fragmentView.findViewById(R.id.pick_dc_button);
        pickDcButton.setOnClickListener(v -> showDcPickerDialog());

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
                    app.setDCValue(dc);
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
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        Integer dc = parsePositiveInt(mDcEditText.getText() == null ? null : mDcEditText.getText().toString());
        if (dc != null) {
            app.setDCValue(dc);
        }
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Rolls again for everyone on this screen, keeping the DC field as it is. */
    private void reRollDice() {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        Integer dc = parsePositiveInt(mDcEditText.getText() == null ? null : mDcEditText.getText().toString());
        if (dc != null) {
            app.setDCValue(dc);
        }
        // rollDice() evaluates the outcomes with the saved DC and refreshes the cards
        mAdapter.rollDice();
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