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

public class MainActivity extends AppCompatActivity {

    private BillingManager billingManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        Toolbar toolbar = findViewById(R.id.toolbar);

        setSupportActionBar(toolbar);

        AppExtension app = (AppExtension) getApplicationContext();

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

            if (getResources().getBoolean(R.bool.isTablet) && !app.getSkillAdapter().getList().isEmpty()) {
                getSupportFragmentManager().beginTransaction()
                        .add(R.id.fragment_result, ResultFragment.newInstance(app.getSkillAdapter().getList().get(0).getName()))
                        .commit();
                setActionBarTitle(getString(R.string.title_tablet, app.getSkillAdapter().getList().get(0).getName()));
            }
        } else {
            if (getSupportActionBar() != null) {
                if (app.getActionBarTitle() != null) setActionBarTitle(app.getActionBarTitle());
                getSupportActionBar().setDisplayHomeAsUpEnabled(app.showBackNavigation());
            }
        }

        CommonUtils.getInstance().hideSoftKeyboard(this);

        // Initialize and start BillingManager (v8)
        billingManager = new BillingManager(getApplication());
        billingManager.start(); // connects, queries product details & existing purchases
    }

    @Override
    protected void onPause() {
        super.onPause();
        ((AppExtension) getApplicationContext()).saveData();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (billingManager != null) billingManager.endConnection();
    }

    /** Replace the current fragment with the new one. */
    public void replaceFragment(Fragment newFragment) {
        FragmentTransaction transaction = getSupportFragmentManager().beginTransaction();
        if (newFragment instanceof ResultFragment && getResources().getBoolean(R.bool.isTablet)) {
            transaction.replace(R.id.fragment_result, newFragment).commit();
        } else {
            transaction.replace(R.id.fragment_container, newFragment)
                    .addToBackStack(null)
                    .commit();
            if (getSupportActionBar() != null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            ((AppExtension) getApplicationContext()).setShowBackNavigation(true);
        }
    }

    private void addInitialFragmentForRole(String role) {
        Fragment fragment = ROLE_GM.equals(role)
                ? StartFragment.newInstance()
                : PlayerCharacterFragment.newInstance();
        getSupportFragmentManager().beginTransaction()
                .add(R.id.fragment_container, fragment)
                .commit();
    }

    /** Called by RoleSelectionFragment once the user has picked a role. */
    public void routeToRoleFragment(String role) {
        Fragment fragment = ROLE_GM.equals(role)
                ? StartFragment.newInstance()
                : PlayerCharacterFragment.newInstance();
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .commit();
    }

    @Override
    public boolean onSupportNavigateUp() {
        if (getSupportActionBar() != null) {
            boolean showBack = getSupportFragmentManager().getBackStackEntryCount() > 1;
            getSupportActionBar().setDisplayHomeAsUpEnabled(showBack);
            ((AppExtension) getApplicationContext()).setShowBackNavigation(showBack);
        }
        getSupportFragmentManager().popBackStack();
        AppExtension app = (AppExtension) getApplicationContext();
        setActionBarTitle(app.getActionBarTitle());
        if (getSupportActionBar() != null
                && getSupportFragmentManager().getBackStackEntryCount() == 1
                && !getResources().getBoolean(R.bool.isTablet)) {
            setActionBarTitle(getString(R.string.title_activity_main));
        }
        return true;
    }

    public void setActionBarTitle(String title) {
        if (getSupportActionBar() != null) getSupportActionBar().setTitle(title);
        ((AppExtension) getApplicationContext()).setActionBarTitle(title);
    }

    public void removeFragment(Fragment fragment) {
        FragmentTransaction transaction = getSupportFragmentManager().beginTransaction();
        transaction.remove(fragment).commit();
        FragmentManager manager = getSupportFragmentManager();
        manager.popBackStack();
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
        switch (item.getItemId()) {
            case R.id.menu_action_switch_role:
                confirmSwitchRole();
                return true;
            case R.id.menu_action_about:
                CommonUtils.getInstance().aboutInfo(MainActivity.this);
                return true;
            case R.id.action_settings_privacy:
                CommonUtils.getInstance().privacyPolicyInfo(MainActivity.this);
                return true;
            case R.id.action_settings_tip:
                // Show the tip dialog using BillingManager
                if (billingManager != null) billingManager.openTipDialog(this);
                return true;
            default:
                return super.onOptionsItemSelected(item);
        }
    }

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
}