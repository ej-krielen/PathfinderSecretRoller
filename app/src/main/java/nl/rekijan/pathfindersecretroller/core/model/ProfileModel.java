package nl.rekijan.pathfindersecretroller.core.model;

import androidx.annotation.NonNull;

import java.util.UUID;

/**
 * One profile on this device: a GM or a player. Each profile keeps its own data (players, skills,
 * session codes, DC, own character) in its own SharedPreferences file; this model only holds what
 * the start screen needs to list it.
 * <p>
 * The role uses the same string values as the old role preference, so migrated data needs no
 * mapping.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 13-10-2026
 */
public class ProfileModel {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private String id;
    private String name;
    private String role;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constructors
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Needed by Gson. */
    public ProfileModel() {
    }

    /**
     * Creates a new profile with a fresh, unique id.
     *
     * @param name The name shown on the start screen.
     * @param role The role, one of the role constants in AppConstants.
     */
    public ProfileModel(@NonNull String name, @NonNull String role) {
        this.id = UUID.randomUUID().toString();
        this.name = name;
        this.role = role;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Getters and setters
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getRole() {
        return role;
    }
}
