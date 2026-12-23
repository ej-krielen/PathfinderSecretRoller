package nl.rekijan.pathfindersecretroller.feature.player;

import static nl.rekijan.pathfindersecretroller.app.AppConstants.PLAYER_MODEL_POSITION;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import nl.rekijan.pathfindersecretroller.app.AppExtension;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.core.model.PlayerModel;
import nl.rekijan.pathfindersecretroller.core.model.SavesAndSpellAttack;
import nl.rekijan.pathfindersecretroller.feature.skill.SectionHeaderAdapter;
import nl.rekijan.pathfindersecretroller.feature.skill.ViewSkillAdapter;

/**
 * Read-only screen for viewing a player's profile during an active session,
 * when editing is disabled since the GM's data isn't the source of truth.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 18-9-2026
 */
public class ViewPlayerFragment extends Fragment {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private int mPosition;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Creates a new instance of ViewPlayerFragment for a specific player position.
     *
     * @param position The position of the player in the adapter.
     * @return A new instance of ViewPlayerFragment.
     */
    public static ViewPlayerFragment newInstance(int position) {
        ViewPlayerFragment fragment = new ViewPlayerFragment();
        Bundle args = new Bundle();
        args.putInt(PLAYER_MODEL_POSITION, position);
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
            mPosition = getArguments().getInt(PLAYER_MODEL_POSITION);
        }
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, Bundle savedInstanceState) {
        View fragmentView = inflater.inflate(R.layout.fragment_player_view, container, false);
        final AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        PlayerModel player = app.getLocalData().getPlayers().get(mPosition);

        TextView playerNameTextView = fragmentView.findViewById(R.id.player_name_textView);
        playerNameTextView.setText(player.getName());

        RecyclerView skillRecyclerView = fragmentView.findViewById(R.id.detailed_skill_recyclerView);
        skillRecyclerView.setHasFixedSize(true);
        skillRecyclerView.setLayoutManager(new LinearLayoutManager(getActivity()));
        skillRecyclerView.setAdapter(SectionHeaderAdapter.combine(app.getLocalData().isSavesSectionExpanded(),
                app.getLocalData()::setSavesSectionExpanded,
                new ViewSkillAdapter(SavesAndSpellAttack.fixedEntries(player.getSkillModels())),
                new ViewSkillAdapter(SavesAndSpellAttack.otherSkills(player.getSkillModels()))));

        if (requireActivity() instanceof AppCompatActivity) {
            ActionBar actionBar = ((AppCompatActivity) requireActivity()).getSupportActionBar();
            if (actionBar != null) {
                actionBar.setTitle(player.getName());
            }
        }

        return fragmentView;
    }
}