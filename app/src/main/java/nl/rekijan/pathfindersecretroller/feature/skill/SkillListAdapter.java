package nl.rekijan.pathfindersecretroller.feature.skill;

import android.content.Context;
import android.content.ContextWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.cardview.widget.CardView;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import nl.rekijan.pathfindersecretroller.app.MainActivity;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.core.model.SkillModel;
import nl.rekijan.pathfindersecretroller.feature.roll.ResultFragment;

/**
 * RecyclerView.Adapter for Skill cards.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 3-3-2019
 */
public class SkillListAdapter extends RecyclerView.Adapter<SkillListAdapter.SkillViewHolder> {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private final ArrayList<SkillModel> mSkills = new ArrayList<>();

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Adds a list of skills to the existing list and notifies the adapter.
     *
     * @param items The skills to add.
     */
    public void addAll(@NonNull List<SkillModel> items) {
        int start = mSkills.size();
        mSkills.addAll(items);
        notifyItemRangeInserted(start, items.size());
    }

    /**
     * Clears all skills from the list and notifies the adapter.
     */
    public void clear() {
        int size = mSkills.size();
        if (size > 0) {
            mSkills.clear();
            notifyItemRangeRemoved(0, size);
        }
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Override methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    @Override
    public int getItemCount() {
        return mSkills.size();
    }

    @NonNull
    @Override
    public SkillViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.card_skill, parent, false);
        return new SkillViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull final SkillViewHolder holder, final int position) {
        final SkillModel skill = mSkills.get(position);
        holder.skillNameTextView.setText(skill.getName());

        holder.rollPartyButton.setOnClickListener(view -> {
            MainActivity activity = findMainActivity(view.getContext());
            if (activity == null) {
                return;
            }

            activity.replaceFragment(ResultFragment.newInstance(skill.getName()));

            String title = activity.getResources().getBoolean(R.bool.isTablet)
                    ? activity.getString(R.string.title_tablet, skill.getName())
                    : skill.getName();
            activity.setActionBarTitle(title);
        });
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Public helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** ViewHolder for skill cards. */
    public static class SkillViewHolder extends RecyclerView.ViewHolder {
        final CardView skillCardView;
        final TextView skillNameTextView;
        final Button rollPartyButton;

        SkillViewHolder(@NonNull View itemView) {
            super(itemView);
            skillCardView = itemView.findViewById(R.id.skill_cardView);
            skillNameTextView = itemView.findViewById(R.id.skill_name_textView);
            rollPartyButton = itemView.findViewById(R.id.skill_roll_party_button);
        }
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Walk ContextWrappers to find the hosting MainActivity safely. */
    private static MainActivity findMainActivity(Context context) {
        while (context instanceof ContextWrapper) {
            if (context instanceof MainActivity) {
                return (MainActivity) context;
            }
            context = ((ContextWrapper) context).getBaseContext();
        }
        return null;
    }
}