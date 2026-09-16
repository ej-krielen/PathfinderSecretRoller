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

import nl.rekijan.pathfindersecretroller.AppExtension;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.models.PlayerModel;
import nl.rekijan.pathfindersecretroller.models.SkillModel;
import nl.rekijan.pathfindersecretroller.utilities.CommonUtils;

/**
 * RecyclerView.Adapter for results of skills being rolled
 */
public class ResultAdapter extends RecyclerView.Adapter<ResultAdapter.PlayerViewHolder> {

    private final AppExtension app;
    private final String skillName;
    private ArrayList<PlayerModel> players;

    public ResultAdapter(AppExtension app, ArrayList<PlayerModel> players, String skillName) {
        this.app = app;
        this.players = players;
        this.skillName = skillName;
    }

    public ArrayList<PlayerModel> getList() { return players; }

    public void setPlayers(ArrayList<PlayerModel> players) { this.players = players; }

    @Override public int getItemCount() { return players.size(); }

    /** Roll d20 for each player and update results */
    public void rollDice() {
        for (PlayerModel p : players) {
            SkillModel playerSkill = null;
            for (SkillModel s : p.getSkillModels()) {
                if (s.getName().equals(skillName)) { playerSkill = s; break; }
            }
            int diceRoll = CommonUtils.getInstance().rollD20();
            int endResult = diceRoll + (playerSkill != null ? playerSkill.getModifier() : 0);
            p.setDiceRoll(diceRoll);
            p.setResult(endResult);
            calculateSuccess(app.getDCvalue());
        }
        notifyDataSetChanged();
    }

    /** Reroll for one player */
    private void rerollDice(PlayerModel player) {
        SkillModel playerSkill = null;
        for (SkillModel s : player.getSkillModels()) {
            if (s.getName().equals(skillName)) { playerSkill = s; break; }
        }
        int diceRoll = CommonUtils.getInstance().rollD20();
        int endResult = diceRoll + (playerSkill != null ? playerSkill.getModifier() : 0);
        player.setDiceRoll(diceRoll);
        player.setResult(endResult);
        calculateSuccess(app.getDCvalue());
        notifyDataSetChanged();
    }

    /** Compare results with DC and set success strings */
    public void calculateSuccess(int dc) {
        for (PlayerModel p : players) {
            int result = p.getResult();
            if (result >= dc) {
                if ((result - 10) >= dc) {
                    p.setSuccess(app.getString(R.string.result_critical_success));
                } else {
                    p.setSuccess(app.getString(R.string.result_success));
                }
            } else {
                if (result <= (dc - 10)) {
                    p.setSuccess(app.getString(R.string.result_critical_fail));
                } else {
                    p.setSuccess(app.getString(R.string.result_failed));
                }
            }
            // natural 1 / 20 override
            if (p.getDiceRoll() == 1) {
                p.setSuccess(app.getString(R.string.result_natural_one));
            } else if (p.getDiceRoll() == 20) {
                p.setSuccess(app.getString(R.string.result_natural_twenty));
            }
        }
        notifyDataSetChanged();
    }

    /* ===== ViewHolder ===== */
    public static class PlayerViewHolder extends RecyclerView.ViewHolder {
        CardView resultCardView;
        TextView playerNameTextView;
        MaterialButton rerollPlayerButton;

        TextView outcomeTextView;
        TextView d20ValueTextView;
        TextView checkValueTextView;
        TextView proficiencyValueTextView;
        TextView modValueTextView;

        ImageView d20Icon;   // <— add this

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

            d20Icon = itemView.findViewById(R.id.d20_icon); // <— bind it
        }
    }

    /* ====================== */

    @NonNull
    @Override
    public PlayerViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.card_result, parent, false);
        return new PlayerViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull final ResultAdapter.PlayerViewHolder holder, final int position) {
        final PlayerModel player = players.get(position);

        holder.playerNameTextView.setText(player.getName());

        SkillModel playerSkill = null;
        for (SkillModel s : player.getSkillModels()) {
            if (s.getName().equals(skillName)) {
                playerSkill = s;
                break;
            }
        }

        if (playerSkill != null) {
            // Dice + totals
            holder.d20ValueTextView.setText(String.valueOf(player.getDiceRoll()));  // natural value
            holder.checkValueTextView.setText(String.valueOf(player.getResult()));

            // Proficiency + mod
            holder.proficiencyValueTextView.setText(playerSkill.getProficiency());
            int mod = playerSkill.getModifier();
            holder.modValueTextView.setText(mod >= 0 ? "+" + mod : String.valueOf(mod));

            // Outcome pill text
            holder.outcomeTextView.setText(player.getSuccess());

            int nat = player.getDiceRoll(); // 1..20
            int colorRes = (nat == 20) ? R.color.die_crit_success
                    : (nat == 1)  ? R.color.die_crit_fail
                    : R.color.die_default;

            int tint = ContextCompat.getColor(holder.itemView.getContext(), colorRes);
            ImageViewCompat.setImageTintList(holder.d20Icon, ColorStateList.valueOf(tint));

            int textColor = ColorUtils.calculateLuminance(tint) < 0.5 ? 0xFFFFFFFF : 0xFF000000;
            holder.d20ValueTextView.setTextColor(textColor);

            holder.rerollPlayerButton.setOnClickListener(v -> rerollDice(player));
        }
    }
}