package nl.rekijan.pathfindersecretroller;

/**
 *  CONSTANTS
 *
 * @author Erik-Jan
 * @since 3-3-2019
 */
public class AppConstants {

    public static final String GSON_TAG_SKILL_LIST = "GSON_TAG_SKILL_LIST";
    public static final String GSON_TAG_PLAYER_LIST = "GSON_TAG_PLAYER_LIST";
    public static final String SHARED_PREF_TAG     = "SHARED_PREF_TAG";
    public static final String PLAYER_MODEL_POSITION = "PLAYER_MODEL_POSITION";
    public static final String SKILL_MODEL_POSITION  = "SKILL_MODEL_POSITION";
    public static final String SKILL_NAME            = "SKILL_NAME";

    public static final String ROLE_PREF_TAG = "user_role";
    public static final String ROLE_GM = "gm";
    public static final String ROLE_PLAYER = "player";
    public static final String GSON_TAG_MY_PLAYER = "my_player_profile";
    public static final String CURRENT_SESSION_CODE_TAG = "current_session_code";

    // Old keys (kept)
    public static final String DC_VALUE      = "DC_VALUE";
    public static final String DC_LEVEL      = "DC_LEVEL";
    public static final String DC_DIFFICULTY = "DC_DIFFICULTY";

    // New persisted selections
    public static final String DC_SOURCE       = "DC_SOURCE";        // int of DcSource
    public static final String DC_SIMPLE_RANK  = "DC_SIMPLE_RANK";   // 0..4
    public static final String DC_SPELL_RANK   = "DC_SPELL_RANK";    // 0..9
    public static final String DC_RARITY_INDEX = "DC_RARITY_INDEX";  // 0..3

    /** Selection source for the picker */
    public enum DcSource { BY_LEVEL, SIMPLE, SPELL_RANK }

    // ---------- Rules Tables (PF2e CRB/GMG) ----------
    /** DCs by Level (0..25) */
    public static final int[] DC_BY_LEVEL =
            {14,15,16,18,19,20,22,23,24,26,27,28,30,31,32,34,35,36,38,39,40,42,44,46,48,50};

    /** Difficulty adjustments (Inc. Easy .. Inc. Hard) */
    public static final int[] DC_ADJ = {-10, -5, -2, 0, 2, 5, 10};

    /** Simple DCs (Untrained..Legendary) */
    public static final int[] SIMPLE_DC = {10, 15, 20, 30, 40};

    /** Spell Rank DCs (1st..10th) */
    public static final int[] SPELL_RANK_DC = {15, 18, 20, 23, 26, 28, 31, 34, 36, 39};

    /** Rarity adjustment (Common..Unique) */
    public static final int[] RARITY_ADJ = {0, 2, 5, 10};

    // ---------- Helpers ----------
    public static int dcForLevel(int levelIndex, int difficultyIndex) {
        int lvl  = clamp(levelIndex, 0, DC_BY_LEVEL.length - 1);
        int diff = clamp(difficultyIndex, 0, DC_ADJ.length - 1);
        return DC_BY_LEVEL[lvl] + DC_ADJ[diff];
    }

    public static int dcForSimple(int simpleRankIndex) {
        int i = clamp(simpleRankIndex, 0, SIMPLE_DC.length - 1);
        return SIMPLE_DC[i];
    }

    public static int dcForSpellRank(int spellRankIndex, int rarityIndex) {
        int i  = clamp(spellRankIndex, 0, SPELL_RANK_DC.length - 1);
        int ri = clamp(rarityIndex,    0, RARITY_ADJ.length - 1);
        return SPELL_RANK_DC[i] + RARITY_ADJ[ri];
    }

    /** Convenience calculator if you already know the selections */
    public static int calculateDC(DcSource source,
                                  int levelIndex,
                                  int difficultyIndex,
                                  int simpleRankIndex,
                                  int spellRankIndex,
                                  int rarityIndex) {
        switch (source) {
            case SIMPLE:     return dcForSimple(simpleRankIndex);
            case SPELL_RANK: return dcForSpellRank(spellRankIndex, rarityIndex);
            default:         return dcForLevel(levelIndex, difficultyIndex);
        }
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}