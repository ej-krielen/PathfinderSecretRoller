package nl.rekijan.pathfindersecretroller.ui.adapter;

import android.app.AlertDialog;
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

import java.util.ArrayList;
import java.util.List;

import nl.rekijan.pathfindersecretroller.AppExtension;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.listener.GenericTextWatcher;
import nl.rekijan.pathfindersecretroller.models.SkillModel;

/**
 * Adapter for editing a player's skills: name, proficiency, modifier.
 * Also supports removing a skill via a confirmation dialog.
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
    private List<SkillModel> mSkills = new ArrayList<>();

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constructor
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public DetailedSkillAdapter(AppExtension app, Listener listener) {
        this.mApp = app;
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
     * @param newSkills The new list of skills.
     */
    public void setSkills(List<SkillModel> newSkills) {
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
        mSkills.add(skill);
        notifyItemInserted(mSkills.size() - 1);
    }

    /** Removes a skill from the list and notifies the adapter. */
    public void removeSkill(int position) {
        if (position >= 0 && position < mSkills.size()) {
            mSkills.remove(position);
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
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.card_detailed_skill, parent, false);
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

        final String[] difficulty = new String[]{
                mApp.getString(R.string.proficiency_untrained),
                mApp.getString(R.string.proficiency_trained),
                mApp.getString(R.string.proficiency_expert),
                mApp.getString(R.string.proficiency_master),
                mApp.getString(R.string.proficiency_legendary)
        };

        // Shows only the first letter (U/T/E/M/L, the community shorthand) in the
        // closed spinner, but the full proficiency name once the dropdown is open.
        ArrayAdapter<String> difficultySpinnerAdapter = new ArrayAdapter<String>(mApp, R.layout.spinner_item, difficulty) {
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

        holder.skillProficiencySpinner.setSelection(findProficiencyPosition(skill.getProficiency(), difficulty));

        holder.skillProficiencySpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> adapterView, View view, int pos, long id) {
                skill.setProficiency(difficulty[pos]);
            }

            @Override
            public void onNothingSelected(AdapterView<?> adapterView) {
                // Not implemented
            }
        });

        GenericTextWatcher newNameWatcher = new GenericTextWatcher(skill, holder.skillNameEditText);
        holder.skillNameEditText.setTag(newNameWatcher);
        holder.skillNameEditText.addTextChangedListener(newNameWatcher);

        GenericTextWatcher newModifierWatcher = new GenericTextWatcher(skill, holder.skillModifierEditText);
        holder.skillModifierEditText.setTag(newModifierWatcher);
        holder.skillModifierEditText.addTextChangedListener(newModifierWatcher);

        holder.skillDeleteButton.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) {
                return;
            }
            SkillModel skillToDelete = mSkills.get(pos);

            new AlertDialog.Builder(v.getContext(), R.style.AlertDialogStyle)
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

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private int findProficiencyPosition(String proficiency, String[] difficultyArray) {
        for (int i = 0; i < difficultyArray.length; i++) {
            if (proficiency.equals(difficultyArray[i])) {
                return i;
            }
        }
        return 0;
    }
}