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
 * Fix: unwrap Activity safely instead of casting v.getContext() to MainActivity.
 */
public class SkillListAdapter extends RecyclerView.Adapter<SkillListAdapter.SkillViewHolder> {

    private final ArrayList<SkillModel> skills = new ArrayList<>();

    public void add(@NonNull SkillModel skill) {
        skills.add(skill);
        notifyItemInserted(skills.size() - 1);
    }

    public void addAll(@NonNull List<SkillModel> items) {
        int start = skills.size();
        skills.addAll(items);
        notifyItemRangeInserted(start, items.size());
    }

    /** Remove a skill based on position */
    public void remove(int position) {
        if (position >= 0 && position < skills.size()) {
            skills.remove(position);
            notifyItemRemoved(position);
        }
    }

    /** Remove based on the skill given */
    public void remove(@NonNull SkillModel skill) {
        int idx = skills.indexOf(skill);
        if (idx >= 0) remove(idx);
    }

    public ArrayList<SkillModel> getList() {
        return skills;
    }

    @Override
    public int getItemCount() {
        return skills.size();
    }

    /* ===== ViewHolder ===== */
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

    public void clear() {
        skills.clear();
        notifyDataSetChanged();
    }

    /* ====================== */

    @NonNull
    @Override
    public SkillViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.card_skill, parent, false);
        return new SkillViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull final SkillViewHolder holder, final int position) {
        final SkillModel skill = skills.get(position);
        holder.skillNameTextView.setText(skill.getName());

        holder.rollPartyButton.setOnClickListener(view -> {
            MainActivity activity = findMainActivity(view.getContext());
            if (activity == null) return; // not hosted by MainActivity (preview/dialog/etc.)

            // Navigate
            activity.replaceFragment(ResultFragment.newInstance(skill.getName()));

            // Update title (tablet vs phone)
            String title = activity.getResources().getBoolean(R.bool.isTablet)
                    ? activity.getString(R.string.title_tablet, skill.getName())
                    : skill.getName();
            activity.setActionBarTitle(title);
        });
    }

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