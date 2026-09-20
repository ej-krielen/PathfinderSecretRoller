package nl.rekijan.pathfindersecretroller.ui.adapter;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.cardview.widget.CardView;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;

import nl.rekijan.pathfindersecretroller.AppConstants;
import nl.rekijan.pathfindersecretroller.AppExtension;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.models.PlayerModel;
import nl.rekijan.pathfindersecretroller.models.SkillModel;
import nl.rekijan.pathfindersecretroller.utilities.CommonUtils;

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
     * and calculates degrees of success against the current party DC.
     */
    public void rollDice() {
        int dc = mApp.getDCValue();
        for (PlayerModel p : mPlayers) {
            SkillModel playerSkill = findSkillForPlayer(p);
            int diceRoll = CommonUtils.getInstance().rollD20();
            int endResult = diceRoll + (playerSkill != null ? playerSkill.getModifier() : 0);
            p.setNaturalRoll(diceRoll);
            p.setCheckResult(endResult);
            evaluateOutcome(p, dc);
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
        for (PlayerModel p : mPlayers) {
            evaluateOutcome(p, dc);
        }
        notifyItemRangeChanged(0, mPlayers.size());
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

            holder.proficiencyValueTextView.setText(playerSkill.getProficiency());
            int mod = playerSkill.getModifier();
            holder.modValueTextView.setText(mod >= 0 ? "+" + mod : String.valueOf(mod));

            holder.outcomeTextView.setText(player.getOutcome());

            AppConstants.DegreeOfSuccess degree = player.getDegreeOfSuccess();
            if (degree == null) {
                degree = AppConstants.DegreeOfSuccess.FAILURE;
            }

            int outcomeBackgroundRes;
            int outcomeTextColorRes;
            switch (degree) {
                case CRITICAL_SUCCESS:
                    outcomeBackgroundRes = R.drawable.bg_outcome_crit_success;
                    outcomeTextColorRes = R.color.white;
                    break;
                case SUCCESS:
                    outcomeBackgroundRes = R.drawable.bg_outcome_success;
                    outcomeTextColorRes = R.color.outcome_success_text;
                    break;
                case CRITICAL_FAILURE:
                    outcomeBackgroundRes = R.drawable.bg_outcome_crit_fail;
                    outcomeTextColorRes = R.color.white;
                    break;
                case FAILURE:
                default:
                    outcomeBackgroundRes = R.drawable.bg_outcome_fail;
                    outcomeTextColorRes = R.color.outcome_fail_text;
                    break;
            }
            holder.outcomeTextView.setBackgroundResource(outcomeBackgroundRes);
            holder.outcomeTextView.setTextColor(
                    ContextCompat.getColor(holder.itemView.getContext(), outcomeTextColorRes));

            int nat = player.getNaturalRoll();
            int colorRes = (nat == 20) ? R.color.die_crit_success
                    : (nat == 1) ? R.color.die_crit_fail
                      : R.color.die_default;

            int tint = ContextCompat.getColor(holder.itemView.getContext(), colorRes);
            ImageViewCompat.setImageTintList(holder.d20Icon, ColorStateList.valueOf(tint));

            int textColor = ColorUtils.calculateLuminance(tint) < 0.5 ? 0xFFFFFFFF : 0xFF000000;
            holder.d20ValueTextView.setTextColor(textColor);

            holder.rerollPlayerButton.setOnClickListener(v -> rerollDice(player));
        }
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Public helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** ViewHolder for displaying single player roll results. */
    public static class PlayerViewHolder extends RecyclerView.ViewHolder {
        final CardView resultCardView;
        final TextView playerNameTextView;
        final MaterialButton rerollPlayerButton;
        final TextView outcomeTextView;
        final TextView d20ValueTextView;
        final TextView checkValueTextView;
        final TextView proficiencyValueTextView;
        final TextView modValueTextView;
        final ImageView d20Icon;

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
        }
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Re-rolls a single player's check and recalculates outcomes. */
    private void rerollDice(PlayerModel player) {
        SkillModel playerSkill = findSkillForPlayer(player);
        int diceRoll = CommonUtils.getInstance().rollD20();
        int endResult = diceRoll + (playerSkill != null ? playerSkill.getModifier() : 0);
        player.setNaturalRoll(diceRoll);
        player.setCheckResult(endResult);

        evaluateOutcome(player, mApp.getDCValue());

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
        int result = p.getCheckResult();

        AppConstants.DegreeOfSuccess degree;
        if (result >= dc + 10) {
            degree = AppConstants.DegreeOfSuccess.CRITICAL_SUCCESS;
        } else if (result >= dc) {
            degree = AppConstants.DegreeOfSuccess.SUCCESS;
        } else if (result <= dc - 10) {
            degree = AppConstants.DegreeOfSuccess.CRITICAL_FAILURE;
        } else {
            degree = AppConstants.DegreeOfSuccess.FAILURE;
        }

        // A natural 20 shifts the result one step better; a natural 1 shifts it one step worse.
        int naturalRoll = p.getNaturalRoll();
        if (naturalRoll == 20 && degree.ordinal() < AppConstants.DegreeOfSuccess.CRITICAL_SUCCESS.ordinal()) {
            degree = AppConstants.DegreeOfSuccess.values()[degree.ordinal() + 1];
        } else if (naturalRoll == 1 && degree.ordinal() > AppConstants.DegreeOfSuccess.CRITICAL_FAILURE.ordinal()) {
            degree = AppConstants.DegreeOfSuccess.values()[degree.ordinal() - 1];
        }

        int outcomeStringRes;
        switch (degree) {
            case CRITICAL_SUCCESS:
                outcomeStringRes = R.string.result_critical_success;
                break;
            case SUCCESS:
                outcomeStringRes = R.string.result_success;
                break;
            case CRITICAL_FAILURE:
                outcomeStringRes = R.string.result_critical_fail;
                break;
            case FAILURE:
            default:
                outcomeStringRes = R.string.result_failed;
                break;
        }
        p.setOutcome(mApp.getString(outcomeStringRes));
        p.setDegreeOfSuccess(degree);
    }
}