package nl.rekijan.pathfindersecretroller.ui.adapter;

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

import nl.rekijan.pathfindersecretroller.AppExtension;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.models.SkillModel;

/**
 * Adapter for editing skills. Clicks are reported via Listener so navigation
 * happens in the Activity/Fragment (no context casting).
 */
public class SkillEditAdapter extends RecyclerView.Adapter<SkillEditAdapter.SkillViewHolder> {

    /**
     * Click listener owned by the host (Activity/Fragment).
     */
    public interface Listener {
        void onEditSkillClicked (@NonNull SkillModel skill, int position);
    }

    private final Listener listener;
    private final List<SkillModel> skills;

    /**
     * Convenience ctor to keep your existing AppExtension usage.
     */
    public SkillEditAdapter (@NonNull AppExtension app, @NonNull Listener listener) {
        this(app.getSkillAdapter().getList(), listener);
    }

    public SkillEditAdapter (@NonNull List<SkillModel> skills, @NonNull Listener listener) {
        // Keep a mutable list internally so setList() can replace items.
        this.skills = new ArrayList<>(skills);
        this.listener = listener;
    }

    public List<SkillModel> getList () {
        return skills;
    }

    public void setList (@NonNull List<SkillModel> list) {
        skills.clear();
        skills.addAll(list);
        notifyDataSetChanged();
    }

    @Override
    public int getItemCount () {
        return skills.size();
    }

    /* ViewHolder region */
    public static class SkillViewHolder extends RecyclerView.ViewHolder {
        final CardView skillCardView;
        final TextView skillNameTextView;
        final Button editSkillButton;

        SkillViewHolder (@NonNull View itemView) {
            super(itemView);
            skillCardView = itemView.findViewById(R.id.skill_edit_cardView);
            skillNameTextView = itemView.findViewById(R.id.skill_name_edit_textView);
            editSkillButton = itemView.findViewById(R.id.edit_skill_button);
        }
    }
    /* End of ViewHolder region */

    @NonNull
    @Override
    public SkillViewHolder onCreateViewHolder (@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.card_skill_edit, parent, false);
        return new SkillViewHolder(v);
    }

    @Override
    public void onBindViewHolder (@NonNull SkillViewHolder holder, int position) {
        // Bind current data
        SkillModel skill = skills.get(position);
        holder.skillNameTextView.setText(skill.getName());

        // Click handler uses live adapter position to avoid stale captures
        holder.editSkillButton.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) {
                return;
            }
            listener.onEditSkillClicked(skills.get(pos), pos);
        });
    }
}