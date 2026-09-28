package nl.rekijan.pathfindersecretroller.core.util;

import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;

import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.core.model.SkillModel;

/**
 * Listener for EditText that updates a SkillModel based on user input.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 3-3-2019
 */
public class GenericTextWatcher implements TextWatcher {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private final View mView;
    private final SkillModel mSkill;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constructor
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public GenericTextWatcher(SkillModel skill, View view) {
        this.mSkill = skill;
        this.mView = view;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Override methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    @Override
    public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        // Not implemented
    }

    @Override
    public void onTextChanged(CharSequence s, int start, int before, int count) {
        // Not implemented
    }

    /** Updates the SkillModel based on which EditText was edited. */
    @Override
    public void afterTextChanged(Editable s) {
        String text = s.toString();
        int viewId = mView.getId();

        if (viewId == R.id.skill_modifier_editText) {
            if (TextUtils.isEmpty(text)) {
                mSkill.setModifier(0);
            } else {
                try {
                    mSkill.setModifier(Integer.parseInt(text));
                } catch (NumberFormatException ignored) {
                    // Incomplete or invalid input ("-", "+", too large): keep the last valid value
                }
            }
        } else if (viewId == R.id.skill_name_editText) {
            mSkill.setName(text);
        }
    }
}