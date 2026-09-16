package nl.rekijan.pathfindersecretroller.ui.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import nl.rekijan.pathfindersecretroller.AppExtension;
import nl.rekijan.pathfindersecretroller.MainActivity;
import nl.rekijan.pathfindersecretroller.R;

import static nl.rekijan.pathfindersecretroller.AppConstants.ROLE_GM;
import static nl.rekijan.pathfindersecretroller.AppConstants.ROLE_PLAYER;

/**
 * First screen on a fresh install (or after switching role):
 * lets the user choose whether this device is used as GM or as Player.
 */
public class RoleSelectionFragment extends Fragment {

    public static RoleSelectionFragment newInstance() {
        return new RoleSelectionFragment();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_role_selection, container, false);

        view.findViewById(R.id.button_role_gm).setOnClickListener(v -> chooseRole(ROLE_GM));
        view.findViewById(R.id.button_role_player).setOnClickListener(v -> chooseRole(ROLE_PLAYER));

        return view;
    }

    private void chooseRole(String role) {
        AppExtension app = (AppExtension) requireActivity().getApplicationContext();
        app.setUserRole(role);
        ((MainActivity) requireActivity()).routeToRoleFragment(role);
    }
}