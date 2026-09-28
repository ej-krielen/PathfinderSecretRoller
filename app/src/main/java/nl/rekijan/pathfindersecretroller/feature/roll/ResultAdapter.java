package nl.rekijan.pathfindersecretroller.feature.roll;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.graphics.ColorUtils;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;

import java.util.ArrayList;

import nl.rekijan.pathfindersecretroller.app.AppConstants;
import nl.rekijan.pathfindersecretroller.app.AppExtension;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.core.model.PlayerModel;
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

            bindOutcome(holder, degree);

            int nat = player.getNaturalRoll();
            int colorAttr = (nat == 20) ? R.attr.srColorDegreeCritSuccess
                    : (nat == 1) ? R.attr.srColorDegreeCritFail
                      : R.attr.srColorDieDefault;

            int tint = MaterialColors.getColor(holder.d20Icon, colorAttr);
            ImageViewCompat.setImageTintList(holder.d20Icon, ColorStateList.valueOf(tint));

            // Pick whichever of white/black contrasts more with the die. A plain luminance
            // threshold picked white on mid-tone dies such as the dark-mode pink nat 1 (2.7:1).
            int textColor = ColorUtils.calculateContrast(Color.WHITE, tint)
                    >= ColorUtils.calculateContrast(Color.BLACK, tint) ? Color.WHITE : Color.BLACK;
            holder.d20ValueTextView.setTextColor(textColor);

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
    /**
     * Styles the outcome pill and the card for a degree of success. The pill label names the
     * outcome, so it never depends on color alone. Critical outcomes get a solid pill and a
     * colored card border so they stand out from regular success/failure (tinted pill, no border).
     */
    private void bindOutcome(PlayerViewHolder holder, AppConstants.DegreeOfSuccess degree) {
        Context context = holder.itemView.getContext();

        int backgroundRes;
        int textColorAttr;
        int cardStrokeColorAttr = 0; // 0 = no border
        switch (degree) {
            case CRITICAL_SUCCESS:
                backgroundRes = R.drawable.bg_outcome_crit_success;
                textColorAttr = R.attr.srColorOnDegreeCritSuccess;
                cardStrokeColorAttr = R.attr.srColorDegreeCritSuccess;
                break;
            case SUCCESS:
                backgroundRes = R.drawable.bg_outcome_success;
                textColorAttr = R.attr.srColorDegreeSuccess;
                break;
            case CRITICAL_FAILURE:
                backgroundRes = R.drawable.bg_outcome_crit_fail;
                textColorAttr = R.attr.srColorOnDegreeCritFail;
                cardStrokeColorAttr = R.attr.srColorDegreeCritFail;
                break;
            case FAILURE:
            default:
                backgroundRes = R.drawable.bg_outcome_fail;
                textColorAttr = R.attr.srColorDegreeFail;
                break;
        }

        int textColor = MaterialColors.getColor(holder.outcomeTextView, textColorAttr);
        TextView outcome = holder.outcomeTextView;
        outcome.setBackgroundResource(backgroundRes);
        outcome.setTextColor(textColor);

        // Always set both values: views are recycled, so a critical border must be cleared again
        if (cardStrokeColorAttr != 0) {
            holder.resultCardView.setStrokeColor(MaterialColors.getColor(holder.resultCardView, cardStrokeColorAttr));
            holder.resultCardView.setStrokeWidth(context.getResources().getDimensionPixelSize(R.dimen.outcome_critical_card_stroke));
        } else {
            holder.resultCardView.setStrokeWidth(0);
        }
    }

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