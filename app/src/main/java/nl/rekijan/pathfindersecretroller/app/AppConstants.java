package nl.rekijan.pathfindersecretroller.app;

/**
 * Static constants and utility methods used throughout the application.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 3-3-2019
 */
public class AppConstants {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constants
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public static final String GSON_TAG_SKILL_LIST = "GSON_TAG_SKILL_LIST";
    public static final String GSON_TAG_PLAYER_LIST = "GSON_TAG_PLAYER_LIST";
    public static final String GSON_TAG_LOCAL_PLAYERS_BACKUP = "gsonLocalPlayersBackup";
    public static final String SHARED_PREF_TAG = "SHARED_PREF_TAG";
    public static final String ADS_REMOVED_TAG = "ads_removed";
    public static final String PREF_LAST_SESSION_CODE = "lastSessionCode";
    public static final String PLAYER_MODEL_POSITION = "PLAYER_MODEL_POSITION";
    public static final String SKILL_MODEL_POSITION = "SKILL_MODEL_POSITION";
    public static final String SKILL_NAME = "SKILL_NAME";

    public static final String ROLE_PREF_TAG = "user_role";
    public static final String ROLE_GM = "gm";
    public static final String ROLE_PLAYER = "player";
    public static final String GSON_TAG_MY_PLAYER = "my_player_profile";
    public static final String CURRENT_SESSION_CODE_TAG = "current_session_code";

    public static final String DC_VALUE = "DC_VALUE";
    public static final String DC_LEVEL = "DC_LEVEL";
    public static final String DC_DIFFICULTY = "DC_DIFFICULTY";

    public static final String DC_SOURCE = "DC_SOURCE";
    public static final String DC_SIMPLE_RANK = "DC_SIMPLE_RANK";
    public static final String DC_SPELL_RANK = "DC_SPELL_RANK";
    public static final String DC_RARITY_INDEX = "DC_RARITY_INDEX";

    /** The four Pathfinder 2e degrees of success, in ascending order for step adjustments.<br>
     * Order matters: evaluateOutcome() shifts by ordinal
     * */
    public enum DegreeOfSuccess {
        CRITICAL_FAILURE, FAILURE, SUCCESS, CRITICAL_SUCCESS
    }

    /** DCs by Level (0..25) according to Pathfinder 2e rules. */
    public static final int[] DC_BY_LEVEL =
            {14, 15, 16, 18, 19, 20, 22, 23, 24, 26, 27, 28, 30, 31, 32, 34, 35, 36, 38, 39, 40, 42, 44, 46, 48, 50};

    /** Difficulty adjustments (Incredibly Easy to Incredibly Hard). */
    public static final int[] DC_ADJ = {-10, -5, -2, 0, 2, 5, 10};

    /** Simple DCs (Untrained to Legendary). */
    public static final int[] SIMPLE_DC = {10, 15, 20, 30, 40};

    /** Spell Rank DCs (1st to 10th). */
    public static final int[] SPELL_RANK_DC = {15, 18, 20, 23, 26, 28, 31, 34, 36, 39};

    /** Rarity adjustment (Common to Unique). */
    public static final int[] RARITY_ADJ = {0, 2, 5, 10};

    /** Selection source for the DC picker. */
    public enum DcSource {BY_LEVEL, SIMPLE, SPELL_RANK}

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Calculates the DC for a specific level and difficulty adjustment.
     *
     * @param levelIndex      The level (0-25).
     * @param difficultyIndex The difficulty adjustment index.
     * @return The calculated DC value.
     */
    public static int dcForLevel(int levelIndex, int difficultyIndex) {
        int lvl = clamp(levelIndex, 0, DC_BY_LEVEL.length - 1);
        int diff = clamp(difficultyIndex, 0, DC_ADJ.length - 1);
        return DC_BY_LEVEL[lvl] + DC_ADJ[diff];
    }

    /**
     * Returns the simple DC for a specific proficiency rank.
     *
     * @param simpleRankIndex The proficiency rank index (0-4).
     * @return The simple DC value.
     */
    public static int dcForSimple(int simpleRankIndex) {
        int i = clamp(simpleRankIndex, 0, SIMPLE_DC.length - 1);
        return SIMPLE_DC[i];
    }

    /**
     * Calculates the DC for a specific spell rank and rarity adjustment.
     *
     * @param spellRankIndex The spell rank (0-9).
     * @param rarityIndex    The rarity adjustment index (0-3).
     * @return The calculated DC value.
     */
    public static int dcForSpellRank(int spellRankIndex, int rarityIndex) {
        int i = clamp(spellRankIndex, 0, SPELL_RANK_DC.length - 1);
        int ri = clamp(rarityIndex, 0, RARITY_ADJ.length - 1);
        return SPELL_RANK_DC[i] + RARITY_ADJ[ri];
    }

    /**
     * Convenience method to calculate the DC based on the selected source and parameters.
     *
     * @param source          The DC source mode.
     * @param levelIndex      The level index for BY_LEVEL mode.
     * @param difficultyIndex The difficulty index for BY_LEVEL mode.
     * @param simpleRankIndex The rank index for SIMPLE mode.
     * @param spellRankIndex  The rank index for SPELL_RANK mode.
     * @param rarityIndex     The rarity index for SPELL_RANK mode.
     * @return The final calculated DC.
     */
    public static int calculateDC(DcSource source,
                                  int levelIndex,
                                  int difficultyIndex,
                                  int simpleRankIndex,
                                  int spellRankIndex,
                                  int rarityIndex) {
        if (source == DcSource.SIMPLE) {
            return dcForSimple(simpleRankIndex);
        } else if (source == DcSource.SPELL_RANK) {
            return dcForSpellRank(spellRankIndex, rarityIndex);
        } else {
            return dcForLevel(levelIndex, difficultyIndex);
        }
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Clamps a value between a minimum and maximum range. */
    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}