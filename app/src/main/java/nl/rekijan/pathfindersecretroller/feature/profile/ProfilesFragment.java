package nl.rekijan.pathfindersecretroller.feature.profile;

import static nl.rekijan.pathfindersecretroller.app.AppConstants.ROLE_GM;
import static nl.rekijan.pathfindersecretroller.app.AppConstants.ROLE_PLAYER;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;

import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.app.AppExtension;
import nl.rekijan.pathfindersecretroller.app.MainActivity;
import nl.rekijan.pathfindersecretroller.core.data.ProfileStore;
import nl.rekijan.pathfindersecretroller.core.model.ProfileModel;
import nl.rekijan.pathfindersecretroller.feature.session.SessionManager;
import nl.rekijan.pathfindersecretroller.monetization.BillingManager;

/**
 * The start screen: lists the profiles on this device, opens one on tap, and makes, renames and
 * deletes them. Also holds the "How to use" button, and shows the manual by itself the first time.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 13-10-2026
 */
public class ProfilesFragment extends Fragment {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constants
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private static final int MENU_RENAME = 1;
    private static final int MENU_DELETE = 2;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private RecyclerView mRecyclerView;
    private ProfileAdapter mAdapter;
    private TextView mCountText;
    private View mEmptyText;
    private SessionManager.StateListener mStateListener;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public static ProfilesFragment newInstance() {
        return new ProfilesFragment();
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Override methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_profiles, container, false);
        AppExtension app = getApp();

        mCountText = view.findViewById(R.id.profiles_count_textView);
        mEmptyText = view.findViewById(R.id.profiles_empty_textView);

        mAdapter = new ProfileAdapter(app.getProfileStore(), new ProfileAdapter.Listener() {
            @Override
            public void onOpen(@NonNull ProfileModel profile) {
                openProfile(profile);
            }

            @Override
            public void onOptions(@NonNull ProfileModel profile, @NonNull View anchor) {
                showOptions(profile, anchor);
            }
        });
        mRecyclerView = view.findViewById(R.id.profiles_recyclerView);
        mRecyclerView.setLayoutManager(new LinearLayoutManager(getActivity()));
        mRecyclerView.setAdapter(mAdapter);

        view.findViewById(R.id.new_profile_fab).setOnClickListener(v -> onNewProfileClicked());
        view.findViewById(R.id.how_to_use_button).setOnClickListener(v -> mainActivity().showManual());

        // The cards show which GM profiles have a session, so redraw when that changes
        mStateListener = () -> {
            if (isAdded()) {
                refresh();
            }
        };
        app.getSessionManager().addStateListener(mStateListener);

        refresh();

        // First start (or first start after the update that added profiles): explain the app once
        if (!app.isManualSeen()) {
            app.setManualSeen();
            mainActivity().showManual();
        }
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        mainActivity().setActionBarTitle(getString(R.string.app_name));
        refresh();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        getApp().getSessionManager().removeStateListener(mStateListener);
        mRecyclerView.setAdapter(null);
        mRecyclerView = null;
        mAdapter = null;
        mCountText = null;
        mEmptyText = null;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private AppExtension getApp() {
        return (AppExtension) requireContext().getApplicationContext();
    }

    private MainActivity mainActivity() {
        return (MainActivity) requireActivity();
    }

    private void refresh() {
        if (mAdapter == null) {
            return;
        }
        ProfileStore store = getApp().getProfileStore();
        int count = store.getProfiles().size();
        mAdapter.setProfiles(store.getProfiles());
        mCountText.setText(getString(R.string.profiles_count, count, store.getProfileLimit()));
        mEmptyText.setVisibility(count == 0 ? View.VISIBLE : View.GONE);
    }

    private void openProfile(@NonNull ProfileModel profile) {
        getApp().switchProfile(profile.getId());
        mainActivity().openActiveProfile();
    }

    /** Called by the activity when a Spacious Pouch was bought, restored or refunded. */
    public void onPouchChanged() {
        if (!isAdded()) {
            return;
        }
        refresh();
        Toast.makeText(requireContext(),
                getString(R.string.billing_pouch_thanks, getApp().getProfileStore().getProfileLimit()),
                Toast.LENGTH_LONG).show();
    }

    private void onNewProfileClicked() {
        ProfileStore store = getApp().getProfileStore();
        if (!store.canCreateProfile()) {
            showLimitDialog(store);
            return;
        }
        showProfileDialog(null);
    }

    /**
     * Tells the user the limit is reached. While a bigger pouch type is still available and its
     * price has loaded, offers to buy it; otherwise only suggests deleting a profile.
     */
    private void showLimitDialog(@NonNull ProfileStore store) {
        int nextLevel = store.getPouchLevel() + 1;
        BillingManager billing = mainActivity().getBillingManager();
        String price = billing != null && nextLevel <= ProfileStore.MAX_POUCH_LEVEL
                ? billing.getPouchPrice(nextLevel) : null;

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dialog_profile_limit_title);
        if (price == null) {
            builder.setMessage(getString(R.string.dialog_profile_limit_message, store.getProfileLimit()))
                    .setPositiveButton(android.R.string.ok, null);
        } else {
            String pouchName = getResources().getStringArray(R.array.pouch_names)[nextLevel - 1];
            builder.setMessage(getString(R.string.dialog_profile_limit_buy_message,
                            store.getProfileLimit(), pouchName, ProfileStore.PROFILES_PER_POUCH, price))
                    .setPositiveButton(R.string.button_get_pouch,
                            (d, w) -> billing.purchasePouch(requireActivity(), nextLevel))
                    .setNegativeButton(R.string.dialog_cancel, null);
        }
        builder.show();
    }

    /**
     * Shows the dialog to make a new profile (name and role), or to rename an existing one (name
     * only). OK keeps the dialog open while something is missing and shows what. A new profile
     * opens right away.
     *
     * @param existing The profile to rename, or null to make a new one.
     */
    private void showProfileDialog(@Nullable ProfileModel existing) {
        boolean isNew = existing == null;
        View content = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_profile, null);
        TextInputLayout nameLayout = content.findViewById(R.id.profile_name_inputLayout);
        EditText nameInput = content.findViewById(R.id.profile_name_editText);
        View roleGroup = content.findViewById(R.id.profile_role_group);
        MaterialButtonToggleGroup roleToggle = content.findViewById(R.id.profile_role_toggle);
        View roleError = content.findViewById(R.id.profile_role_error_textView);

        roleGroup.setVisibility(isNew ? View.VISIBLE : View.GONE);
        if (!isNew) {
            nameInput.setText(existing.getName());
            nameInput.selectAll();
        }
        nameInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                // Not needed
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                nameLayout.setError(null);
            }

            @Override
            public void afterTextChanged(Editable s) {
                // Not needed
            }
        });
        roleToggle.addOnButtonCheckedListener((group, checkedId, isChecked) -> roleError.setVisibility(View.GONE));

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(isNew ? R.string.dialog_new_profile_title : R.string.dialog_rename_profile_title)
                .setView(content)
                // Listener set after show(), so a missing name or role can keep the dialog open
                .setPositiveButton(isNew ? R.string.button_create : R.string.button_save, null)
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = nameInput.getText() == null ? "" : nameInput.getText().toString().trim();
            if (name.isEmpty()) {
                nameLayout.setError(getString(R.string.error_profile_name_empty));
                return;
            }
            ProfileStore store = getApp().getProfileStore();
            if (!isNew) {
                store.renameProfile(existing.getId(), name);
                dialog.dismiss();
                refresh();
                return;
            }
            int checkedId = roleToggle.getCheckedButtonId();
            if (checkedId == View.NO_ID) {
                roleError.setVisibility(View.VISIBLE);
                return;
            }
            String role = checkedId == R.id.profile_role_gm ? ROLE_GM : ROLE_PLAYER;
            ProfileModel created = store.createProfile(name, role);
            dialog.dismiss();
            if (created != null) {
                openProfile(created);
            } else {
                refresh();
            }
        });
    }

    private void showOptions(@NonNull ProfileModel profile, @NonNull View anchor) {
        PopupMenu popup = new PopupMenu(requireContext(), anchor);
        popup.getMenu().add(Menu.NONE, MENU_RENAME, 0, R.string.button_rename);
        popup.getMenu().add(Menu.NONE, MENU_DELETE, 1, R.string.button_delete);
        popup.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == MENU_RENAME) {
                showProfileDialog(profile);
                return true;
            }
            if (item.getItemId() == MENU_DELETE) {
                confirmDelete(profile);
                return true;
            }
            return false;
        });
        popup.show();
    }

    /** Asks before deleting; mentions it when a running session will be closed for the players. */
    private void confirmDelete(@NonNull ProfileModel profile) {
        String sessionCode = getApp().getProfileStore().getSessionCode(profile.getId());
        String message = sessionCode != null
                ? getString(R.string.dialog_delete_profile_session_message, profile.getName(), sessionCode)
                : getString(R.string.dialog_delete_profile_message, profile.getName());

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dialog_delete_profile_title)
                .setMessage(message)
                .setPositiveButton(R.string.button_delete, (d, w) -> {
                    getApp().deleteProfile(profile.getId());
                    refresh();
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }
}
