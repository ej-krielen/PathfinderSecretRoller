package nl.rekijan.pathfindersecretroller.feature.roll;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;

import nl.rekijan.pathfindersecretroller.app.AppConstants;
import nl.rekijan.pathfindersecretroller.app.AppExtension;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.core.model.DegreeCalculator;
import nl.rekijan.pathfindersecretroller.core.model.PlayerModel;
import nl.rekijan.pathfindersecretroller.core.model.Proficiency;
import nl.rekijan.pathfindersecretroller.core.model.SavesAndSpellAttack;
import nl.rekijan.pathfindersecretroller.core.model.SkillModel;
import nl.rekijan.pathfindersecretroller.core.util.CommonUtils;

/**
 * RecyclerView.Adapter for results of skills being rolled.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 3-3-2019
 */
public class ResultAdapter extends RecyclerView.Adapter<ResultAdapter.PlayerViewHolder> {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private final AppExtension mApp;
    private final String mSkillName;
    private final ArrayList<PlayerModel> mPlayers;
    /** Flat check of each player, rolled along with the d20 so the switch never rerolls. */
    private final Map<PlayerModel, Integer> mFlatChecks = new IdentityHashMap<>();
    /** The DC, or the AC for a spell attack; 0 while nothing has been entered. */
    private int mTarget;
    private int mAttackPenalty;
    private boolean mUndetected;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constructor
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public ResultAdapter(AppExtension app, ArrayList<PlayerModel> players, String skillName) {
        this.mApp = app;
        this.mPlayers = players;
        this.mSkillName = skillName;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Rolls a d20 for each player, updates natural rolls, modifies totals,
     * and calculates degrees of success against the current target.
     */
    public void rollDice() {
        for (PlayerModel p : mPlayers) {
            SkillModel playerSkill = findSkillForPlayer(p);
            int diceRoll = CommonUtils.getInstance().rollD20();
            int endResult = diceRoll + (playerSkill != null ? playerSkill.getModifier() : 0) + mAttackPenalty;
            p.setNaturalRoll(diceRoll);
            p.setCheckResult(endResult);
            mFlatChecks.put(p, CommonUtils.getInstance().rollD20());
            evaluateOutcome(p, mTarget);
        }
        notifyItemRangeChanged(0, mPlayers.size());
    }

    /**
     * Compares each player's roll result against a specific DC value and updates
     * their localized success outcome texts accordingly.
     *
     * @param dc The check DC value to verify success against.
     */
    public void calculateSuccess(int dc) {
        mTarget = dc;
        for (PlayerModel p : mPlayers) {
            evaluateOutcome(p, dc);
        }
        notifyItemRangeChanged(0, mPlayers.size());
    }

    /** Applies the multiple attack penalty to the dice already rolled. */
    public void setAttackPenalty(int penalty) {
        mAttackPenalty = penalty;
        for (PlayerModel p : mPlayers) {
            SkillModel playerSkill = findSkillForPlayer(p);
            p.setCheckResult(p.getNaturalRoll() + (playerSkill != null ? playerSkill.getModifier() : 0) + penalty);
        }
        calculateSuccess(mTarget);
    }

    /** Turns the flat check for an undetected target on or off, keeping the dice. */
    public void setUndetected(boolean undetected) {
        mUndetected = undetected;
        calculateSuccess(mTarget);
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Override methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    @Override
    public int getItemCount() {
        return mPlayers.size();
    }

    @NonNull
    @Override
    public PlayerViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.card_result, parent, false);
        return new PlayerViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull final PlayerViewHolder holder, final int position) {
        final PlayerModel player = mPlayers.get(position);

        holder.playerNameTextView.setText(player.getName());

        SkillModel playerSkill = findSkillForPlayer(player);

        if (playerSkill != null) {
            holder.d20ValueTextView.setText(String.valueOf(player.getNaturalRoll()));
            holder.checkValueTextView.setText(String.valueOf(player.getCheckResult()));

            holder.proficiencyValueTextView.setText(
                    Proficiency.fromStored(playerSkill.getProficiency(), mApp).getLabelRes());
            int mod = playerSkill.getModifier();
            String modText = mod >= 0 ? "+" + mod : String.valueOf(mod);
            holder.modValueTextView.setText(mAttackPenalty == 0 ? modText
                    : mApp.getString(R.string.result_mod_with_map, modText, mAttackPenalty));

            Integer flatCheck = mFlatChecks.get(player);
            boolean showFlatCheck = mUndetected && flatCheck != null;
            holder.flatCheckTextView.setVisibility(showFlatCheck ? View.VISIBLE : View.GONE);
            if (showFlatCheck) {
                holder.flatCheckTextView.setText(mApp.getString(R.string.flat_check_value, flatCheck));
            }

            holder.outcomeTextView.setText(player.getOutcome());

            AppConstants.DegreeOfSuccess degree = player.getDegreeOfSuccess();
            if (degree == null) {
                degree = AppConstants.DegreeOfSuccess.FAILURE;
            }

            OutcomeStyler.apply(holder.resultCardView, holder.outcomeTextView, degree);
            // Without a target there is no outcome yet, unless the flat check already failed
            boolean hasOutcome = mTarget > 0 || (showFlatCheck
                    && !SavesAndSpellAttack.passesUndetectedFlatCheck(flatCheck));
            holder.outcomeTextView.setVisibility(hasOutcome ? View.VISIBLE : View.INVISIBLE);
            if (!hasOutcome) {
                holder.resultCardView.setStrokeWidth(0);
            }

            OutcomeStyler.applyDie(holder.d20Icon, holder.d20ValueTextView, player.getNaturalRoll());

            holder.rerollPlayerButton.setOnClickListener(v -> rerollDice(player));
        }
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Public helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** ViewHolder for displaying single player roll results. */
    public static class PlayerViewHolder extends RecyclerView.ViewHolder {
        final MaterialCardView resultCardView;
        final TextView playerNameTextView;
        final MaterialButton rerollPlayerButton;
        final TextView outcomeTextView;
        final TextView d20ValueTextView;
        final TextView checkValueTextView;
        final TextView proficiencyValueTextView;
        final TextView modValueTextView;
        final ImageView d20Icon;
        final TextView flatCheckTextView;

        PlayerViewHolder(View itemView) {
            super(itemView);
            resultCardView = itemView.findViewById(R.id.result_cardView);
            playerNameTextView = itemView.findViewById(R.id.result_player_name_textView);
            rerollPlayerButton = itemView.findViewById(R.id.reroll_player_button);
            outcomeTextView = itemView.findViewById(R.id.result_player_outcome_textView);
            d20ValueTextView = itemView.findViewById(R.id.d20_value);
            checkValueTextView = itemView.findViewById(R.id.result_player_check_result_textView);
            proficiencyValueTextView = itemView.findViewById(R.id.result_player_proficiency_textView);
            modValueTextView = itemView.findViewById(R.id.result_player_modifier_textView);
            d20Icon = itemView.findViewById(R.id.d20_icon);
            flatCheckTextView = itemView.findViewById(R.id.result_player_flat_check_textView);
        }
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Re-rolls a single player's check and recalculates outcomes. */
    private void rerollDice(PlayerModel player) {
        SkillModel playerSkill = findSkillForPlayer(player);
        int diceRoll = CommonUtils.getInstance().rollD20();
        int endResult = diceRoll + (playerSkill != null ? playerSkill.getModifier() : 0) + mAttackPenalty;
        player.setNaturalRoll(diceRoll);
        player.setCheckResult(endResult);
        mFlatChecks.put(player, CommonUtils.getInstance().rollD20());

        evaluateOutcome(player, mTarget);

        int position = mPlayers.indexOf(player);
        if (position != -1) {
            notifyItemChanged(position);
        }
    }

    /** Finds the SkillModel corresponding to this adapter's skill name for a player. */
    private SkillModel findSkillForPlayer(PlayerModel player) {
        for (SkillModel s : player.getSkillModels()) {
            if (s.getName().equals(mSkillName)) {
                return s;
            }
        }
        return null;
    }

    /** Calculates the degree of success for a single player against a DC, per PF2e rules. */
    private void evaluateOutcome(PlayerModel p, int dc) {
        AppConstants.DegreeOfSuccess degree = DegreeCalculator.degree(p.getCheckResult(), p.getNaturalRoll(), dc);
        int outcomeStringRes = OutcomeStyler.label(degree);
        // A failed flat check means the spell misses, whatever the attack roll was
        Integer flatCheck = mFlatChecks.get(p);
        if (mUndetected && flatCheck != null && !SavesAndSpellAttack.passesUndetectedFlatCheck(flatCheck)) {
            degree = AppConstants.DegreeOfSuccess.FAILURE;
            outcomeStringRes = R.string.result_flat_check_failed;
        }
        p.setOutcome(mApp.getString(outcomeStringRes));
        p.setDegreeOfSuccess(degree);
    }
}
