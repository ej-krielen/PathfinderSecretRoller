package nl.rekijan.pathfindersecretroller.feature.skill;

import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.cardview.widget.CardView;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

import nl.rekijan.pathfindersecretroller.app.AppExtension;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.core.util.GenericTextWatcher;
import nl.rekijan.pathfindersecretroller.core.model.Proficiency;
import nl.rekijan.pathfindersecretroller.core.model.SavesAndSpellAttack;
import nl.rekijan.pathfindersecretroller.core.model.SkillModel;

/**
 * Adapter for editing a player's skills: name, proficiency, modifier.
 * Also supports removing a skill via a confirmation dialog.
 * <p>
 * One instance shows either the ordinary skills or the saves and spell attack of the same list.
 * The latter have a fixed name and cannot be removed.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 3-3-2019
 */
public class DetailedSkillAdapter extends RecyclerView.Adapter<DetailedSkillAdapter.SkillViewHolder> {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Callback for removing a skill, owned by the host Fragment. */
    public interface Listener {
        void onDeleteSkillClicked(int position);
    }

    private final AppExtension mApp;
    private final Listener mListener;
    private final boolean mFixedEntries;
    /** The player's own list; changes are made here. */
    private List<SkillModel> mAllSkills = new ArrayList<>();
    /** The part of {@link #mAllSkills} this adapter shows. */
    private List<SkillModel> mSkills = new ArrayList<>();

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constructor
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public DetailedSkillAdapter(AppExtension app, boolean fixedEntries, Listener listener) {
        this.mApp = app;
        this.mFixedEntries = fixedEntries;
        this.mListener = listener;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public List<SkillModel> getSkills() {
        return mSkills;
    }

    /**
     * Updates the skill list using DiffUtil for better performance and animations.
     *
     * @param allSkills The player's whole skill list; this adapter shows its own part of it.
     */
    public void setSkills(List<SkillModel> allSkills) {
        final List<SkillModel> newSkills = mFixedEntries
                ? SavesAndSpellAttack.fixedEntries(allSkills)
                : SavesAndSpellAttack.otherSkills(allSkills);
        mAllSkills = allSkills;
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
                return mSkills.get(oldItemPosition) == newSkills.get(newItemPosition);
            }

            @Override
            public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                SkillModel oldS = mSkills.get(oldItemPosition);
                SkillModel newS = newSkills.get(newItemPosition);
                return oldS.getName().equals(newS.getName()) &&
                        oldS.getModifier() == newS.getModifier() &&
                        oldS.getProficiency().equals(newS.getProficiency());
            }
        });
        this.mSkills = newSkills;
        diffResult.dispatchUpdatesTo(this);
    }

    /** Adds a skill to the list and notifies the adapter. */
    public void addSkill(SkillModel skill) {
        mAllSkills.add(skill);
        mSkills.add(skill);
        notifyItemInserted(mSkills.size() - 1);
    }

    /** Removes a skill from the list and notifies the adapter. */
    public void removeSkill(int position) {
        if (position >= 0 && position < mSkills.size()) {
            SkillModel removed = mSkills.remove(position);
            mAllSkills.removeIf(s -> s == removed);
            notifyItemRemoved(position);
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
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.card_skill_detailed, parent, false);
        return new SkillViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull SkillViewHolder holder, int position) {
        // Remove old watchers to avoid double watchers on recycled views
        GenericTextWatcher oldNameWatcher = (GenericTextWatcher) holder.skillNameEditText.getTag();
        if (oldNameWatcher != null) {
            holder.skillNameEditText.removeTextChangedListener(oldNameWatcher);
        }
        GenericTextWatcher oldModifierWatcher = (GenericTextWatcher) holder.skillModifierEditText.getTag();
        if (oldModifierWatcher != null) {
            holder.skillModifierEditText.removeTextChangedListener(oldModifierWatcher);
        }

        final SkillModel skill = mSkills.get(position);
        holder.skillNameEditText.setText(skill.getName());
        holder.skillModifierEditText.setText(String.valueOf(skill.getModifier()));

        final Proficiency[] ranks = Proficiency.values();
        final String[] difficulty = new String[ranks.length];
        for (int i = 0; i < ranks.length; i++) {
            difficulty[i] = mApp.getString(ranks[i].getLabelRes());
        }

        // Shows only the first letter (U/T/E/M/L, the community shorthand) in the
        // closed spinner, but the full proficiency name once the dropdown is open.
        ArrayAdapter<String> difficultySpinnerAdapter = new ArrayAdapter<String>(holder.itemView.getContext(), R.layout.item_spinner, difficulty) {
            @NonNull
            @Override
            public View getView(int position, View convertView, @NonNull ViewGroup parent) {
                View view = super.getView(position, convertView, parent);
                if (view instanceof TextView) {
                    TextView textView = (TextView) view;
                    textView.setText(String.valueOf(difficulty[position].charAt(0)));
                    textView.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                }
                return view;
            }
        };

        difficultySpinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        holder.skillProficiencySpinner.setAdapter(difficultySpinnerAdapter);

        holder.skillProficiencySpinner.setSelection(Proficiency.fromStored(skill.getProficiency(), mApp).ordinal());

        holder.skillProficiencySpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> adapterView, View view, int pos, long id) {
                skill.setProficiency(ranks[pos].name());
            }

            @Override
            public void onNothingSelected(AdapterView<?> adapterView) {
                // Not implemented
            }
        });

        if (mFixedEntries) {
            // Fixed name, shown as a label; these rows are never recycled for ordinary skills
            holder.skillNameEditText.setFocusable(false);
            holder.skillNameEditText.setCursorVisible(false);
            holder.skillNameEditText.setBackground(null);
            holder.skillDeleteButton.setVisibility(View.INVISIBLE);
        } else {
            GenericTextWatcher newNameWatcher = new GenericTextWatcher(skill, holder.skillNameEditText);
            holder.skillNameEditText.setTag(newNameWatcher);
            holder.skillNameEditText.addTextChangedListener(newNameWatcher);
        }

        GenericTextWatcher newModifierWatcher = new GenericTextWatcher(skill, holder.skillModifierEditText);
        holder.skillModifierEditText.setTag(newModifierWatcher);
        holder.skillModifierEditText.addTextChangedListener(newModifierWatcher);

        holder.skillDeleteButton.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) {
                return;
            }
            SkillModel skillToDelete = mSkills.get(pos);

            new MaterialAlertDialogBuilder(v.getContext())
                    .setTitle(R.string.dialog_delete_title_skill)
                    .setMessage(v.getContext().getString(R.string.dialog_delete_message_skill_character, skillToDelete.getName()))
                    .setPositiveButton(R.string.dialog_about_confirm_deletion, (dialog, which) -> {
                        int deletePos = holder.getBindingAdapterPosition();
                        if (deletePos != RecyclerView.NO_POSITION) {
                            mListener.onDeleteSkillClicked(deletePos);
                        }
                    })
                    .setNegativeButton(R.string.dialog_cancel, null)
                    .show();
        });
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Public helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** ViewHolder for skill rows. */
    public static class SkillViewHolder extends RecyclerView.ViewHolder {
        final CardView skillCardView;
        final EditText skillNameEditText;
        final Spinner skillProficiencySpinner;
        final EditText skillModifierEditText;
        final ImageButton skillDeleteButton;

        SkillViewHolder(View itemView) {
            super(itemView);
            skillCardView = itemView.findViewById(R.id.skill_cardView);
            skillNameEditText = itemView.findViewById(R.id.skill_name_editText);
            skillProficiencySpinner = itemView.findViewById(R.id.skill_proficiency_spinner);
            skillModifierEditText = itemView.findViewById(R.id.skill_modifier_editText);
            skillDeleteButton = itemView.findViewById(R.id.skill_delete_button);
        }
    }
}