package nl.rekijan.pathfindersecretroller.ui.adapter;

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

import nl.rekijan.pathfindersecretroller.MainActivity;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.models.SkillModel;
import nl.rekijan.pathfindersecretroller.ui.fragments.ResultFragment;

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
     * Adds a single skill to the list and notifies the adapter.
     *
     * @param skill The skill to add.
     */
    public void add(@NonNull SkillModel skill) {
        mSkills.add(skill);
        notifyItemInserted(mSkills.size() - 1);
    }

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
     * Removes a skill from the list at a specific position and notifies the adapter.
     *
     * @param position The index of the skill to remove.
     */
    public void remove(int position) {
        if (position >= 0 && position < mSkills.size()) {
            mSkills.remove(position);
            notifyItemRemoved(position);
        }
    }

    /**
     * Removes a specific skill from the list and notifies the adapter.
     *
     * @param skill The skill object to remove.
     */
    public void remove(@NonNull SkillModel skill) {
        int idx = mSkills.indexOf(skill);
        if (idx >= 0) {
            remove(idx);
        }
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

    /**
     * Returns the current list of skills.
     *
     * @return An ArrayList of SkillModel.
     */
    public ArrayList<SkillModel> getSkills() {
        return mSkills;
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