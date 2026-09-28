package nl.rekijan.pathfindersecretroller.feature.skill;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.core.model.Proficiency;
import nl.rekijan.pathfindersecretroller.core.model.SkillModel;

/**
 * Read-only adapter for displaying a player's skills. No editing, no click handling.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 18-9-2026
 */
public class ViewSkillAdapter extends RecyclerView.Adapter<ViewSkillAdapter.SkillViewHolder> {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private final List<SkillModel> mSkills;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public ViewSkillAdapter(List<SkillModel> skills) {
        mSkills = skills;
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
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.card_skill_view, parent, false);
        return new SkillViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull SkillViewHolder holder, int position) {
        SkillModel skill = mSkills.get(position);
        holder.skillNameTextView.setText(skill.getName());
        holder.skillProficiencyTextView.setText(Proficiency.fromStored(skill.getProficiency(), holder.itemView.getContext()).getLabelRes());
        int mod = skill.getModifier();
        holder.skillModifierTextView.setText(mod >= 0 ? "+" + mod : String.valueOf(mod));
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Public helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** ViewHolder for read-only skill rows. */
    public static class SkillViewHolder extends RecyclerView.ViewHolder {
        final TextView skillNameTextView;
        final TextView skillProficiencyTextView;
        final TextView skillModifierTextView;

        SkillViewHolder(View itemView) {
            super(itemView);
            skillNameTextView = itemView.findViewById(R.id.skill_name_textView);
            skillProficiencyTextView = itemView.findViewById(R.id.skill_proficiency_textView);
            skillModifierTextView = itemView.findViewById(R.id.skill_modifier_textView);
        }
    }
}