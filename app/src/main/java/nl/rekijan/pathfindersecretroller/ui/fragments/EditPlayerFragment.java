package nl.rekijan.pathfindersecretroller.ui.fragments;

import static nl.rekijan.pathfindersecretroller.AppConstants.PLAYER_MODEL_POSITION;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import nl.rekijan.pathfindersecretroller.AppExtension;
import nl.rekijan.pathfindersecretroller.MainActivity;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.models.PlayerModel;
import nl.rekijan.pathfindersecretroller.models.SkillModel;
import nl.rekijan.pathfindersecretroller.ui.adapter.DetailedSkillAdapter;
import nl.rekijan.pathfindersecretroller.utilities.CommonUtils;

/**
 * Class to handle the editing of a PlayerModel
 *
 * @author Erik-Jan Krielen ej.krielen@gmail.com
 * @since 7-3-2019
 */
public class EditPlayerFragment extends Fragment {

    private EditText playerNameEditText;
    private DetailedSkillAdapter mAdapter;
    private int position;
    private RecyclerView skillRecyclerView;

    public static EditPlayerFragment newInstance(int position) {
        EditPlayerFragment fragment = new EditPlayerFragment();
        Bundle args = new Bundle();
        args.putInt(PLAYER_MODEL_POSITION, position);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            position = getArguments().getInt(PLAYER_MODEL_POSITION);
        }
        setHasOptionsMenu(true);
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, Bundle savedInstanceState) {

        View fragmentView = inflater.inflate(R.layout.fragment_edit_player, container, false);
        final AppExtension app = (AppExtension) requireActivity().getApplicationContext();

        playerNameEditText = fragmentView.findViewById(R.id.player_name_editText);
        PlayerModel player = app.getPlayerAdapter().getList().get(position);
        playerNameEditText.setText(player.getName());

        mAdapter = new DetailedSkillAdapter(app, skillPosition -> {
            player.getSkillModels().remove(skillPosition);
            mAdapter.notifyDataSetChanged();
        });
        mAdapter.setList(player.getSkillModels());

        skillRecyclerView = fragmentView.findViewById(R.id.detailed_skill_recyclerView);
        skillRecyclerView.setHasFixedSize(true);
        LinearLayoutManager llm = new LinearLayoutManager(getActivity());
        skillRecyclerView.setLayoutManager(llm);
        skillRecyclerView.setAdapter(mAdapter);

        fragmentView.findViewById(R.id.add_skill_button).setOnClickListener(v -> {
            player.getSkillModels().add(new SkillModel(""));
            mAdapter.notifyDataSetChanged();
            skillRecyclerView.smoothScrollToPosition(mAdapter.getItemCount() - 1);
        });

        return fragmentView;
    }

    @Override
    public void onCreateOptionsMenu(Menu menu, MenuInflater inflater) {
        inflater.inflate(R.menu.menu_edit_player, menu);
        super.onCreateOptionsMenu(menu, inflater);
    }

    public boolean onOptionsItemSelected(MenuItem item) {
        switch (item.getItemId()) {
            case R.id.menu_action_save_edit_player:
                savePlayerInfo();
                return true;
            case R.id.menu_action_remove_edit_player:
                removePlayerConfirm();
                return true;
            default:
                return super.onOptionsItemSelected(item);
        }
    }

    private void removePlayerConfirm() {
        AlertDialog.Builder builder = new AlertDialog.Builder(getActivity(), R.style.AlertDialogStyle);
        builder.setMessage(this.getString(R.string.dialog_delete_message_player))
                .setTitle(this.getString(R.string.dialog_delete_title_player));
        builder.setPositiveButton(this.getString(R.string.dialog_about_confirm_deletion), new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface dialog, int id) {
                removePlayer();
            }
        });
        builder.setNegativeButton(this.getString(R.string.dialog_cancel), new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialogInterface, int i) {
            }
        });

        AlertDialog dialog = builder.create();
        dialog.show();
    }

    private void removePlayer() {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        app.getPlayerAdapter().remove(position);
        MainActivity activity = (MainActivity) getActivity();
        assert activity != null;
        activity.removeFragment(this);
    }

    private void savePlayerInfo() {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();

        String textFromEditText = playerNameEditText.getText().toString();
        boolean isNameUnique = CommonUtils.getInstance().isPlayerNameUnique(textFromEditText, app.getPlayerAdapter().getList());
        if (isNameUnique) {
            app.getPlayerAdapter().getList().get(position).setName(playerNameEditText.getText().toString());
        } else if (!textFromEditText.equals(app.getPlayerAdapter().getList().get(position).getName())) {
            Toast.makeText(app, app.getText(R.string.error_name_not_unique), Toast.LENGTH_LONG).show();
        }

        app.getPlayerAdapter().notifyDataSetChanged();
        app.saveData();
        MainActivity activity = (MainActivity) getActivity();
        assert activity != null;
        activity.removeFragment(this);
    }
}