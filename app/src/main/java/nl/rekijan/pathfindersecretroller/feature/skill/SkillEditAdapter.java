package nl.rekijan.pathfindersecretroller.feature.skill;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.cardview.widget.CardView;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import nl.rekijan.pathfindersecretroller.app.AppExtension;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.core.model.SkillModel;

/**
 * Adapter for viewing and selecting skills from the master list to edit them.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 3-3-2019
 */
public class SkillEditAdapter extends RecyclerView.Adapter<SkillEditAdapter.SkillViewHolder> {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Callback for when a skill edit button is clicked. */
    public interface Listener {
        void onEditSkillClicked(@NonNull SkillModel skill, int position);
    }

    private final Listener mListener;
    private final List<SkillModel> mSkills;
    private boolean mReadOnly;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constructor
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Convenience constructor that pulls the skill list from AppExtension.
     *
     * @param app      The application context.
     * @param listener The listener for edit clicks.
     */
    public SkillEditAdapter(@NonNull AppExtension app, @NonNull Listener listener) {
        this(app.getLocalData().getSkills(), listener);
    }

    /**
     * Main constructor for SkillEditAdapter.
     *
     * @param skills   The list of skills to display.
     * @param listener The listener for edit clicks.
     */
    public SkillEditAdapter(@NonNull List<SkillModel> skills, @NonNull Listener listener) {
        this.mSkills = new ArrayList<>(skills);
        this.mListener = listener;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Returns the current list of skills.
     *
     * @return The list of SkillModel objects.
     */
    public List<SkillModel> getSkills() {
        return mSkills;
    }

    /**
     * Switches the adapter between editable and view-only. In view-only mode the edit buttons
     * are hidden. The rows are refreshed explicitly, because DiffUtil only compares skill names
     * and would not notice this change.
     *
     * @param readOnly True to hide the edit buttons.
     */
    public void setReadOnly(boolean readOnly) {
        if (mReadOnly == readOnly) {
            return;
        }
        mReadOnly = readOnly;
        notifyItemRangeChanged(0, getItemCount());
    }

    /**
     * Updates the skill list using DiffUtil for better performance and animations.
     *
     * @param newSkills The new list of skills.
     */
    public void setSkills(@NonNull List<SkillModel> newSkills) {
        DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return mSkills.size();
            }

            @Override
            public int getNewListSize() {
                return newSkills.size();
            }

            @Override
            public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                return mSkills.get(oldItemPosition).getName().equals(newSkills.get(newItemPosition).getName());
            }

            @Override
            public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                return mSkills.get(oldItemPosition).getName().equals(newSkills.get(newItemPosition).getName());
            }
        });
        mSkills.clear();
        mSkills.addAll(newSkills);
        diffResult.dispatchUpdatesTo(this);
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
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.card_skill_edit, parent, false);
        return new SkillViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull SkillViewHolder holder, int position) {
        SkillModel skill = mSkills.get(position);
        holder.skillNameTextView.setText(skill.getName());

        holder.editSkillButton.setVisibility(mReadOnly ? View.GONE : View.VISIBLE);
        holder.editSkillButton.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) {
                return;
            }
            mListener.onEditSkillClicked(mSkills.get(pos), pos);
        });
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Public helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** ViewHolder for skill edit rows. */
    public static class SkillViewHolder extends RecyclerView.ViewHolder {
        final CardView skillCardView;
        final TextView skillNameTextView;
        final Button editSkillButton;

        SkillViewHolder(@NonNull View itemView) {
            super(itemView);
            skillCardView = itemView.findViewById(R.id.skill_edit_cardView);
            skillNameTextView = itemView.findViewById(R.id.skill_name_edit_textView);
            editSkillButton = itemView.findViewById(R.id.edit_skill_button);
        }
    }
}