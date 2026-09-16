package nl.rekijan.pathfindersecretroller.ui.adapter;

import android.app.AlertDialog;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Spinner;

import androidx.annotation.NonNull;
import androidx.cardview.widget.CardView;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;

import nl.rekijan.pathfindersecretroller.AppExtension;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.listener.GenericTextWatcher;
import nl.rekijan.pathfindersecretroller.models.SkillModel;

/**
 * Adapter for editing a player's skills: name, proficiency, modifier.
 * Also supports removing a skill via the Listener callback.
 *
 * @see nl.rekijan.pathfindersecretroller.ui.fragments.EditPlayerFragment
 */
public class DetailedSkillAdapter extends RecyclerView.Adapter<DetailedSkillAdapter.SkillViewHolder> {

    /** Callback for removing a skill, owned by the host Fragment. */
    public interface Listener {
        void onDeleteSkillClicked(int position);
    }

    private final AppExtension app;
    private final Listener listener;
    private ArrayList<SkillModel> skills = new ArrayList<>();

    public DetailedSkillAdapter(AppExtension app, Listener listener) {
        this.app = app;
        this.listener = listener;
    }

    public ArrayList<SkillModel> getList() {
        return skills;
    }

    public void setList(ArrayList<SkillModel> skills) {
        this.skills = skills;
    }

    @Override
    public int getItemCount() {
        return skills.size();
    }

    /* ViewHolder region */
    public static class SkillViewHolder extends RecyclerView.ViewHolder {
        CardView skillCardView;
        EditText skillNameEditText;
        Spinner skillProficiencySpinner;
        EditText skillModifierEditText;
        ImageButton skillDeleteButton;

        SkillViewHolder(View itemView) {
            super(itemView);
            skillCardView = itemView.findViewById(R.id.skill_cardView);
            skillNameEditText = itemView.findViewById(R.id.skill_name_editText);
            skillProficiencySpinner = itemView.findViewById(R.id.skill_proficiency_spinner);
            skillModifierEditText = itemView.findViewById(R.id.skill_modifier_editText);
            skillDeleteButton = itemView.findViewById(R.id.skill_delete_button);
        }
    }
    /* End of Viewholder region */

    @NonNull
    @Override
    public SkillViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.card_detailed_skill, parent, false);
        return new SkillViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull DetailedSkillAdapter.SkillViewHolder holder, int position) {
        // Remove old watchers to avoid double watchers on recycled views
        GenericTextWatcher oldNameWatcher = (GenericTextWatcher) holder.skillNameEditText.getTag();
        if (oldNameWatcher != null) {
            holder.skillNameEditText.removeTextChangedListener(oldNameWatcher);
        }
        GenericTextWatcher oldModifierWatcher = (GenericTextWatcher) holder.skillModifierEditText.getTag();
        if (oldModifierWatcher != null) {
            holder.skillModifierEditText.removeTextChangedListener(oldModifierWatcher);
        }

        final SkillModel skill = skills.get(position);
        holder.skillNameEditText.setText(skill.getName());
        holder.skillModifierEditText.setText(String.valueOf(skill.getModifier()));

        final String[] difficulty = new String[]{app.getString(R.string.proficiency_untrained), app.getString(R.string.proficiency_trained), app.getString(R.string.proficiency_expert), app.getString(R.string.proficiency_master), app.getString(R.string.proficiency_legendary)};
        ArrayAdapter<String> difficultySpinnerAdapter =
                new ArrayAdapter<>(app, R.layout.spinner_item, difficulty);
        difficultySpinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        holder.skillProficiencySpinner.setAdapter(difficultySpinnerAdapter);

        int currentPos = 0;
        for (int i = 0; i < difficulty.length; i++) {
            if (skill.getProficiency().equals(difficulty[i])) {
                currentPos = i;
                break;
            }
        }
        holder.skillProficiencySpinner.setSelection(currentPos);

        holder.skillProficiencySpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> adapterView, View view, int pos, long id) {
                skill.setProficiency(difficulty[pos]);
            }

            @Override
            public void onNothingSelected(AdapterView<?> adapterView) {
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
            if (pos != RecyclerView.NO_POSITION) {
                listener.onDeleteSkillClicked(pos);
            }
        });

        holder.skillDeleteButton.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) {
                return;
            }
            SkillModel skillToDelete = skills.get(pos);

            new AlertDialog.Builder(v.getContext(), R.style.AlertDialogStyle)
                    .setTitle(R.string.dialog_delete_title_skill)
                    .setMessage(v.getContext().getString(R.string.dialog_delete_message_skill_character, skillToDelete.getName()))
                    .setPositiveButton(R.string.dialog_about_confirm_deletion, (dialog, which) -> {
                        int deletePos = holder.getBindingAdapterPosition();
                        if (deletePos != RecyclerView.NO_POSITION) {
                            listener.onDeleteSkillClicked(deletePos);
                        }
                    })
                    .setNegativeButton(R.string.dialog_cancel, null)
                    .show();
        });
    }
}