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
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;

import nl.rekijan.pathfindersecretroller.AppExtension;
import nl.rekijan.pathfindersecretroller.MainActivity;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.listener.DcPickerDialogListener;
import nl.rekijan.pathfindersecretroller.models.PlayerModel;
import nl.rekijan.pathfindersecretroller.ui.adapter.ResultAdapter;
import nl.rekijan.pathfindersecretroller.utilities.CommonUtils;
import nl.rekijan.pathfindersecretroller.utilities.DcPickerDialog;

public class ResultFragment extends Fragment implements DcPickerDialogListener {
    private ResultAdapter mAdapter;
    private String skillName;
    private EditText dcEditText;

    public static ResultFragment newInstance(String skillName) {
        ResultFragment fragment = new ResultFragment();
        Bundle args = new Bundle();
        args.putString(SKILL_NAME, skillName);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            skillName = getArguments().getString(SKILL_NAME);
        }
        setHasOptionsMenu(true);
        CommonUtils.getInstance().hideSoftKeyboard(requireActivity());
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, Bundle savedInstanceState) {

        View fragmentView = inflater.inflate(R.layout.fragment_result, container, false);
        final AppExtension app = (AppExtension) requireActivity().getApplicationContext();

        ArrayList<PlayerModel> playersWithSkill =
                CommonUtils.getInstance().filterPlayersHavingSkill(app.getPlayerAdapter().getList(), skillName);
        mAdapter = new ResultAdapter(app, playersWithSkill, skillName);

        RecyclerView skillsRecyclerView = fragmentView.findViewById(R.id.result_recyclerView);
        skillsRecyclerView.setHasFixedSize(true);
        skillsRecyclerView.setLayoutManager(new LinearLayoutManager(getActivity()));
        skillsRecyclerView.setAdapter(mAdapter);

        dcEditText = fragmentView.findViewById(R.id.dc_editText);

        // Initial roll + calculate with persisted DC if available
        String oldDcValue = String.valueOf(app.getDCvalue());
        mAdapter.rollDice();
        if (!TextUtils.isEmpty(oldDcValue)) {
            dcEditText.setText(oldDcValue); // triggers TextWatcher below
            // If you want to avoid double-calc due to TextWatcher, you can skip manual calculate here.
            // mAdapter.calculateSuccess(Integer.parseInt(oldDcValue));
        }

        // Open DC picker dialog
        Button pickDCbutton = fragmentView.findViewById(R.id.pick_dc_button);
        pickDCbutton.setOnClickListener(v -> showDCpickerDialog());

        // --- Auto-calc on valid positive input ---
        dcEditText.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @Override public void afterTextChanged(Editable s) {
                Integer dc = parsePositiveInt(s == null ? null : s.toString());
                if (dc != null) {
                    app.saveDCvalue(dc);
                    mAdapter.calculateSuccess(dc);
                }
                // If dc is invalid/empty, do nothing (keeps last valid result on screen).
            }
        });

        return fragmentView;
    }

    @Override
    public void onPause() {
        super.onPause();
        // Save last valid DC if present
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        Integer dc = parsePositiveInt(dcEditText.getText() == null ? null : dcEditText.getText().toString());
        if (dc != null) {
            app.saveDCvalue(dc);
        }
    }

    @Override
    public void onCreateOptionsMenu(Menu menu, MenuInflater inflater) {
        inflater.inflate(R.menu.menu_result, menu);
        super.onCreateOptionsMenu(menu, inflater);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        switch (item.getItemId()) {
            case R.id.menu_action_reroll:
                reRoll();
                return true;
            default:
                return super.onOptionsItemSelected(item);
        }
    }

    private void reRoll(){
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        Integer dc = parsePositiveInt(dcEditText.getText() == null ? null : dcEditText.getText().toString());
        if (dc != null) {
            app.saveDCvalue(dc);
        }

        MainActivity activity = (MainActivity) getActivity();
        assert activity != null;
        activity.removeFragment(this);
        activity.replaceFragment(ResultFragment.newInstance(skillName));
        activity.setActionBarTitle(getResources().getBoolean(R.bool.isTablet)
                ? getString(R.string.title_tablet, skillName) : skillName);
    }

    private void showDCpickerDialog() {
        DialogFragment dialog = new DcPickerDialog();
        dialog.setTargetFragment(this, 0);
        assert getFragmentManager() != null;
        dialog.show(getFragmentManager(), "DcPickerDialog");
    }

    @Override
    public void onPositiveClick() {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        int dc = app.getDCvalue();
        dcEditText.setText(String.valueOf(dc)); // triggers auto-calc via TextWatcher
        // mAdapter.calculateSuccess(dc); // not needed; TextWatcher handles it
        mAdapter.notifyDataSetChanged();
    }

    /** Parse positive integer, return null if invalid/empty/zero */
    @Nullable
    private Integer parsePositiveInt(@Nullable String s) {
        if (TextUtils.isEmpty(s)) return null;
        try {
            int val = Integer.parseInt(s.trim());
            return val > 0 ? val : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}