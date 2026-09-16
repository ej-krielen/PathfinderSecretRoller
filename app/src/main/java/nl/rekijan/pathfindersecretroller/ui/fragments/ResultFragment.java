package nl.rekijan.pathfindersecretroller.ui.fragments;

import static nl.rekijan.pathfindersecretroller.AppConstants.SKILL_NAME;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;

import nl.rekijan.pathfindersecretroller.AppExtension;
import nl.rekijan.pathfindersecretroller.MainActivity;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.models.PlayerModel;
import nl.rekijan.pathfindersecretroller.ui.adapter.ResultAdapter;
import nl.rekijan.pathfindersecretroller.ui.dialogs.DcPickerDialog;
import nl.rekijan.pathfindersecretroller.utilities.CommonUtils;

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
                CommonUtils.getInstance().filterPlayersHavingSkill(app.getPlayerAdapter().getPlayers(), mSkillName);
        mAdapter = new ResultAdapter(app, playersWithSkill, mSkillName);

        RecyclerView skillsRecyclerView = fragmentView.findViewById(R.id.result_recyclerView);
        skillsRecyclerView.setHasFixedSize(true);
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

        requireActivity().addMenuProvider(new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                menuInflater.inflate(R.menu.menu_result, menu);
            }

            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem menuItem) {
                int itemId = menuItem.getItemId();
                if (itemId == R.id.menu_action_reroll) {
                    reRollDice();
                    return true;
                }
                return false;
            }
        }, getViewLifecycleOwner(), Lifecycle.State.RESUMED);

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
    /** Saves the current DC and restarts the fragment to trigger a fresh roll. */
    private void reRollDice() {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        Integer dc = parsePositiveInt(mDcEditText.getText() == null ? null : mDcEditText.getText().toString());
        if (dc != null) {
            app.setDCValue(dc);
        }

        MainActivity activity = (MainActivity) getActivity();
        if (activity != null) {
            activity.removeFragment(this);
            activity.replaceFragment(ResultFragment.newInstance(mSkillName));
            activity.setActionBarTitle(getResources().getBoolean(R.bool.isTablet)
                    ? getString(R.string.title_tablet, mSkillName) : mSkillName);
        }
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