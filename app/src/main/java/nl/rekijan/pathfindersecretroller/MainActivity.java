package nl.rekijan.pathfindersecretroller;

import static nl.rekijan.pathfindersecretroller.AppConstants.ROLE_GM;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import nl.rekijan.pathfindersecretroller.ui.fragments.PlayerCharacterFragment;
import nl.rekijan.pathfindersecretroller.ui.fragments.ResultFragment;
import nl.rekijan.pathfindersecretroller.ui.fragments.RoleSelectionFragment;
import nl.rekijan.pathfindersecretroller.ui.fragments.StartFragment;
import nl.rekijan.pathfindersecretroller.utilities.CommonUtils;

/**
 * Main activity of the application, responsible for fragment navigation and layout management.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 3-3-2019
 */
public class MainActivity extends AppCompatActivity {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private BillingManager mBillingManager;
    private int mLastBackStackCount;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Replace the current fragment with the new one.
     *
     * @param newFragment The fragment to display.
     */
    public void replaceFragment(Fragment newFragment) {
        FragmentTransaction transaction = getSupportFragmentManager().beginTransaction();
        if (newFragment instanceof ResultFragment && getResources().getBoolean(R.bool.isTablet)) {
            transaction.replace(R.id.fragment_result, newFragment).commit();
        } else {
            transaction.replace(R.id.fragment_container, newFragment)
                    .addToBackStack(null)
                    .commit();
            if (getSupportActionBar() != null) {
                getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            }
            ((AppExtension) getApplicationContext()).setShowBackNavigation(true);
        }
    }

    /**
     * Route to the appropriate fragment based on the user's role.
     * Called by RoleSelectionFragment once the user has picked a role.
     *
     * @param role The role picked by the user (GM or Player).
     */
    public void routeToRoleFragment(String role) {
        Fragment fragment = ROLE_GM.equals(role)
                ? StartFragment.newInstance()
                : PlayerCharacterFragment.newInstance();
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .commit();
    }

    /**
     * Sets the action bar title and notifies the AppExtension.
     *
     * @param title The title to set.
     */
    public void setActionBarTitle(String title) {
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(title);
        }
        ((AppExtension) getApplicationContext()).setActionBarTitle(title);
    }

    /**
     * Removes the specified fragment and pops the back stack.
     *
     * @param fragment The fragment to remove.
     */
    public void removeFragment(Fragment fragment) {
        FragmentTransaction transaction = getSupportFragmentManager().beginTransaction();
        transaction.remove(fragment).commit();
        FragmentManager manager = getSupportFragmentManager();
        manager.popBackStack();
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Override methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        AppExtension app = (AppExtension) getApplicationContext();
        mLastBackStackCount = getSupportFragmentManager().getBackStackEntryCount();
        getSupportFragmentManager().addOnBackStackChangedListener(this::syncNavigationWithBackStack);

        // Add first fragment if fresh start
        if (savedInstanceState == null) {
            String role = app.getUserRole();
            if (role == null) {
                getSupportFragmentManager().beginTransaction()
                        .add(R.id.fragment_container, RoleSelectionFragment.newInstance())
                        .commit();
            } else {
                addInitialFragmentForRole(role);
            }

            if (getResources().getBoolean(R.bool.isTablet) && !app.getSkillAdapter().getSkills().isEmpty()) {
                getSupportFragmentManager().beginTransaction()
                        .add(R.id.fragment_result, ResultFragment.newInstance(app.getSkillAdapter().getSkills().get(0).getName()))
                        .commit();
                setActionBarTitle(getString(R.string.title_tablet, app.getSkillAdapter().getSkills().get(0).getName()));
            }
        } else {
            if (getSupportActionBar() != null) {
                if (app.getActionBarTitle() != null) {
                    setActionBarTitle(app.getActionBarTitle());
                }
                getSupportActionBar().setDisplayHomeAsUpEnabled(app.showBackNavigation());
            }
        }

        CommonUtils.getInstance().hideSoftKeyboard(this);

        // Initialize and start BillingManager (v8)
        mBillingManager = new BillingManager(getApplication());
        mBillingManager.start(); // connects, queries product details & existing purchases
    }

    @Override
    protected void onPause() {
        super.onPause();
        ((AppExtension) getApplicationContext()).saveData();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mBillingManager != null) {
            mBillingManager.endConnection();
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        getSupportFragmentManager().popBackStackImmediate();
        return true;
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        MenuItem switchRoleItem = menu.findItem(R.id.menu_action_switch_role);
        if (switchRoleItem != null) {
            Fragment current = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
            switchRoleItem.setVisible(!(current instanceof RoleSelectionFragment));
        }
        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int itemId = item.getItemId();

        if (itemId == R.id.menu_action_switch_role) {
            confirmSwitchRole();
            return true;
        } else if (itemId == R.id.menu_action_about) {
            CommonUtils.getInstance().aboutInfo(MainActivity.this);
            return true;
        } else if (itemId == R.id.action_settings_privacy) {
            CommonUtils.getInstance().privacyPolicyInfo(MainActivity.this);
            return true;
        } else if (itemId == R.id.action_settings_tip) {
            // Show the tip dialog using BillingManager
            if (mBillingManager != null) {
                mBillingManager.openTipDialog(this);
            }
            return true;
        } else {
            return super.onOptionsItemSelected(item);
        }
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Adds the initial fragment based on the user's role.
     *
     * @param role The user's role (GM or Player).
     */
    private void addInitialFragmentForRole(String role) {
        Fragment fragment = ROLE_GM.equals(role)
                ? StartFragment.newInstance()
                : PlayerCharacterFragment.newInstance();
        getSupportFragmentManager().beginTransaction()
                .add(R.id.fragment_container, fragment)
                .commit();
    }

    /** Displays a confirmation dialog before switching the user's role. */
    private void confirmSwitchRole() {
        new AlertDialog.Builder(this, R.style.AlertDialogStyle)
                .setTitle(R.string.dialog_switch_role_title)
                .setMessage(R.string.dialog_switch_role_message)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> showRoleSelection())
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    /** Clears the back stack and shows the role picker again, regardless of current role. */
    private void showRoleSelection() {
        getSupportFragmentManager().popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, RoleSelectionFragment.newInstance())
                .commit();

        AppExtension app = (AppExtension) getApplicationContext();
        app.setShowBackNavigation(false);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(false);
        }
        setActionBarTitle(getString(R.string.title_activity_main));
    }

    /**
     * Keeps the back arrow and title in sync with the back stack, whichever way it changed:
     * up arrow, system back button, swipe, popBackStack in removeFragment() or a role switch.
     */
    private void syncNavigationWithBackStack() {
        int count = getSupportFragmentManager().getBackStackEntryCount();
        boolean popped = count < mLastBackStackCount;
        mLastBackStackCount = count;

        AppExtension app = (AppExtension) getApplicationContext();
        boolean showBack = count > 0;
        app.setShowBackNavigation(showBack);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(showBack);
        }

        // Only after a pop. After a push the new fragment has already set its own title.
        if (popped) {
            setActionBarTitle(app.getActionBarTitle());
            if (count <= 1 && !getResources().getBoolean(R.bool.isTablet)) {
                setActionBarTitle(getString(R.string.title_activity_main));
            }
        }
    }
}