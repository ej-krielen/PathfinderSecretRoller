package nl.rekijan.pathfindersecretroller.core.model;

import android.os.Parcel;
import android.os.Parcelable;

import com.google.gson.annotations.SerializedName;

/**
 * Data model representing a specific skill, its proficiency level, and its modifier.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 3-3-2019
 */
public class SkillModel implements Parcelable {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constants
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public static final Creator<SkillModel> CREATOR = new Creator<>() {
        @Override
        public SkillModel createFromParcel(Parcel in) {
            return new SkillModel(in);
        }

        @Override
        public SkillModel[] newArray(int size) {
            return new SkillModel[size];
        }
    };

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    @SerializedName("name")
    private String name;

    @SerializedName("modifier")
    private int modifier;

    @SerializedName("proficiency")
    private String proficiency;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constructor
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Required empty constructor for Firestore.
     */
    public SkillModel() {
        // Required for Firestore
    }

    /**
     * Creates a new SkillModel with a name and default values.
     *
     * @param name The name of the skill.
     */
    public SkillModel(String name) {
        this.name = name;
        this.proficiency = Proficiency.UNTRAINED.name();
        this.modifier = 0;
    }

    /**
     * Creates a new SkillModel with all values specified.
     *
     * @param name        The name of the skill.
     * @param proficiency The proficiency level (e.g., Trained, Expert).
     * @param modifier    The total modifier for the skill.
     */
    public SkillModel(String name, String proficiency, int modifier) {
        this.name = name;
        this.proficiency = proficiency;
        this.modifier = modifier;
    }

    /**
     * Constructor used by Parcelable to recreate the model from a Parcel.
     *
     * @param in The Parcel containing the model data.
     */
    protected SkillModel(Parcel in) {
        name = in.readString();
        modifier = in.readInt();
        proficiency = in.readString();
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

    public int getModifier() {
        return modifier;
    }

    public void setModifier(int modifier) {
        this.modifier = modifier;
    }

    public String getProficiency() {
        return proficiency;
    }

    public void setProficiency(String proficiency) {
        this.proficiency = proficiency;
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
        parcel.writeInt(modifier);
        parcel.writeString(proficiency);
    }
}