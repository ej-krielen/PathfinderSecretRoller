package nl.rekijan.pathfindersecretroller.core.model;

import android.os.Parcel;
import android.os.Parcelable;

import com.google.firebase.firestore.Exclude;
import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;

import nl.rekijan.pathfindersecretroller.app.AppConstants;

/**
 * Data model representing a player, their roll results, and their skill proficiencies.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 3-3-2019
 */
public class PlayerModel implements Parcelable {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constants
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public static final Creator<PlayerModel> CREATOR = new Creator<>() {
        @Override
        public PlayerModel createFromParcel(Parcel in) {
            return new PlayerModel(in);
        }

        @Override
        public PlayerModel[] newArray(int size) {
            return new PlayerModel[size];
        }
    };

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    @SerializedName("name")
    private String name;

    @SerializedName("success")
    private String outcome;

    @SerializedName("result")
    private int checkResult;

    @SerializedName("diceRoll")
    private int naturalRoll;

    private AppConstants.DegreeOfSuccess degreeOfSuccess;

    @SerializedName("skillModels")
    private ArrayList<SkillModel> skillModels = new ArrayList<>();

    @SerializedName("manual")
    private boolean manual;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constructor
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Required empty constructor for Firestore.
     */
    public PlayerModel() {
        // Required for Firestore
    }

    /**
     * Creates a new PlayerModel with the specified name.
     *
     * @param name The name of the player.
     */
    public PlayerModel(String name) {
        this.name = name;
        this.outcome = "";
    }

    /**
     * Constructor used by Parcelable to recreate the model from a Parcel.
     *
     * @param in The Parcel containing the model data.
     */
    protected PlayerModel(Parcel in) {
        name = in.readString();
        outcome = in.readString();
        checkResult = in.readInt();
        naturalRoll = in.readInt();
        int degreeOrdinal = in.readInt();
        degreeOfSuccess = degreeOrdinal >= 0 ? AppConstants.DegreeOfSuccess.values()[degreeOrdinal] : null;
        skillModels = in.createTypedArrayList(SkillModel.CREATOR);
        manual = in.readInt() == 1;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    /**
     * Gets the degree of success for the player's last roll.
     * This value is calculated locally and not persisted to Firestore.
     */
    @Exclude
    public String getOutcome() {
        return outcome;
    }

    public void setOutcome(String outcome) {
        this.outcome = outcome;
    }

    /**
     * Gets the total result of the player's last roll (die + modifiers).
     * This value is calculated locally and not persisted to Firestore.
     */
    @Exclude
    public int getCheckResult() {
        return checkResult;
    }

    public void setCheckResult(int checkResult) {
        this.checkResult = checkResult;
    }

    /**
     * Gets the natural die roll value (d20).
     * This value is calculated locally and not persisted to Firestore.
     */
    @Exclude
    public int getNaturalRoll() {
        return naturalRoll;
    }

    public void setNaturalRoll(int naturalRoll) {
        this.naturalRoll = naturalRoll;
    }

    /**
     * Gets the degree of success (critical failure through critical success) for the
     * player's last roll, after natural 1/20 step adjustments have been applied.
     * This value is calculated locally and not persisted to Firestore.
     */
    @Exclude
    public AppConstants.DegreeOfSuccess getDegreeOfSuccess() {
        return degreeOfSuccess;
    }

    public void setDegreeOfSuccess(AppConstants.DegreeOfSuccess degreeOfSuccess) {
        this.degreeOfSuccess = degreeOfSuccess;
    }

    /**
     * Whether the player's last roll succeeded against the checked DC (success or
     * critical success). Derived from {@link #degreeOfSuccess}; not persisted to Firestore.
     */
    @Exclude
    public boolean isPassed() {
        return degreeOfSuccess == AppConstants.DegreeOfSuccess.SUCCESS
                || degreeOfSuccess == AppConstants.DegreeOfSuccess.CRITICAL_SUCCESS;
    }

    public ArrayList<SkillModel> getSkillModels() {
        return skillModels;
    }

    public void setSkillModels(ArrayList<SkillModel> skillModels) {
        this.skillModels = skillModels;
    }

    /**
     * Whether this is a manual player: someone the GM maintains by hand (for example a player
     * without the app). Manual players are kept when a session starts or updates, and are only
     * stored on the GM's device; they are never written to or read from Firestore.
     */
    @Exclude
    public boolean isManual() {
        return manual;
    }

    @Exclude
    public void setManual(boolean manual) {
        this.manual = manual;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Override methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel parcel, int i) {
        parcel.writeString(name);
        parcel.writeString(outcome);
        parcel.writeInt(checkResult);
        parcel.writeInt(naturalRoll);
        parcel.writeInt(degreeOfSuccess != null ? degreeOfSuccess.ordinal() : -1);
        parcel.writeTypedList(skillModels);
        parcel.writeInt(manual ? 1 : 0);
    }
}