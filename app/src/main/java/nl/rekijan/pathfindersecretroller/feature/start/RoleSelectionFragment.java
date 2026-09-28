package nl.rekijan.pathfindersecretroller.feature.start;

import static nl.rekijan.pathfindersecretroller.app.AppConstants.ROLE_GM;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.ROLE_PLAYER;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import nl.rekijan.pathfindersecretroller.app.AppExtension;
import nl.rekijan.pathfindersecretroller.app.MainActivity;
import nl.rekijan.pathfindersecretroller.R;

/**
 * First screen on a fresh install or after switching roles.
 * Allows the user to choose between the GM and Player roles.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 16-9-2026
 */
public class RoleSelectionFragment extends Fragment {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Creates a new instance of RoleSelectionFragment.
     *
     * @return A new instance of RoleSelectionFragment.
     */
    public static RoleSelectionFragment newInstance() {
        return new RoleSelectionFragment();
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Override methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_role_selection, container, false);

        view.findViewById(R.id.button_role_gm).setOnClickListener(v -> chooseRole(ROLE_GM));
        view.findViewById(R.id.button_role_player).setOnClickListener(v -> chooseRole(ROLE_PLAYER));

        return view;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Sets the user role and routes to the appropriate initial fragment.
     *
     * @param role The selected role (GM or Player).
     */
    private void chooseRole(String role) {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        app.setUserRole(role);
        MainActivity activity = (MainActivity) getActivity();
        if (activity != null) {
            activity.routeToRoleFragment(role);
        }
    }
}