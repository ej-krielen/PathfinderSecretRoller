package nl.rekijan.pathfindersecretroller;

import static nl.rekijan.pathfindersecretroller.AppConstants.ROLE_GM;

import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.google.android.material.navigation.NavigationView;

import nl.rekijan.ads.AdConsentManager;
import nl.rekijan.ads.RekijanBannerAdView;
import nl.rekijan.pathfindersecretroller.ui.SessionUiHelper;
import nl.rekijan.pathfindersecretroller.ui.fragments.PlayerCharacterFragment;
import nl.rekijan.pathfindersecretroller.ui.fragments.ResultFragment;
import nl.rekijan.pathfindersecretroller.ui.fragments.RoleSelectionFragment;
import nl.rekijan.pathfindersecretroller.ui.fragments.SessionFragment;
import nl.rekijan.pathfindersecretroller.ui.fragments.SkillsManagerFragment;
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
    /// Constants
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private static final String BANNER_AD_UNIT_ID = "ca-app-pub-8520752189469314/6261645180";

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private BillingManager mBillingManager;
    private DrawerLayout mDrawerLayout;
    private NavigationView mNavigationView;
    private ActionBarDrawerToggle mDrawerToggle;
    private OnBackPressedCallback mDrawerBackCallback;
    private SessionManager.StateListener mSessionStateListener;
    private RekijanBannerAdView mBottomAdBar;
    private AdConsentManager mAdConsentManager;
    private int mLastBackStackCount;

    /**
     * Reacts to the consent outcome, both at startup and after the user changed their choices in
     * the privacy settings form. Refreshes the drawer so the "Privacy settings" row appears or
     * disappears once the consent status is known.
     */
    private final AdConsentManager.Callback mAdCallback = new AdConsentManager.Callback() {
        @Override
        public void onReady() {
            AppExtension app = (AppExtension) getApplicationContext();
            if (!app.isAdsRemoved() && mBottomAdBar != null) { // may have changed while consent was loading
                mBottomAdBar.load(BANNER_AD_UNIT_ID);
            }
            refreshDrawer();
        }

        @Override
        public void onFailure(@NonNull String reason) {
            // App still goes on; remove a banner that may no longer be allowed
            if (mBottomAdBar != null) {
                mBottomAdBar.destroyCurrentAd();
            }
            refreshDrawer();
        }
    };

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
        setUpDrawer(toolbar, app);

        mBottomAdBar = findViewById(R.id.bottomAdBar);

//        if (!app.isAdsRemoved()) {
//            mAdConsentManager = new AdConsentManager(this);
//            if (BuildConfig.DEBUG) {
//                mAdConsentManager.setDebugForceEea(true);
//                mAdConsentManager.requestConsentThenInit(mAdCallback, "B3EEABB8EE11C2BE770B684D95219ECB");
//            } else {
//                mAdConsentManager.requestConsentThenInit(mAdCallback);
//            }
//        }
        if (!app.isAdsRemoved()) {
            mAdConsentManager = new AdConsentManager(this);
            mAdConsentManager.requestConsentThenInit(mAdCallback);
        }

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
        } else if (app.getActionBarTitle() != null) {
            setActionBarTitle(app.getActionBarTitle());
        }

        mLastBackStackCount = getSupportFragmentManager().getBackStackEntryCount();
        getSupportFragmentManager().addOnBackStackChangedListener(this::syncTitleWithBackStack);

        // Every navigation ends in a fragment resuming, so this one hook keeps the hamburger/arrow
        // and the drawer content right, whichever way the user got there (drawer, back, rotation).
        getSupportFragmentManager().registerFragmentLifecycleCallbacks(
                new FragmentManager.FragmentLifecycleCallbacks() {
                    @Override
                    public void onFragmentResumed(@NonNull FragmentManager fm, @NonNull Fragment f) {
                        updateHomeIndicator();
                        refreshDrawer();
                    }
                }, false);

        updateHomeIndicator();
        refreshDrawer();

        CommonUtils.getInstance().hideSoftKeyboard(this);

        // Initialize and start BillingManager (v8)
        mBillingManager = new BillingManager(getApplication());
        mBillingManager.setRemoveAdsListener(() -> {
            if (mBottomAdBar != null) {
                mBottomAdBar.destroyCurrentAd();
            }
            refreshDrawer();
        });
        mBillingManager.start(); // connects, queries product details & existing purchases
    }

    @Override
    protected void onPostCreate(Bundle savedInstanceState) {
        super.onPostCreate(savedInstanceState);
        mDrawerToggle.syncState();
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        mDrawerToggle.onConfigurationChanged(newConfig);
    }

    @Override
    protected void onPause() {
        super.onPause();
        ((AppExtension) getApplicationContext()).saveData();
        if (mBottomAdBar != null) mBottomAdBar.pause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mBottomAdBar != null) mBottomAdBar.resume();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mSessionStateListener != null) {
            ((AppExtension) getApplicationContext()).getSessionManager().removeStateListener(mSessionStateListener);
        }
        if (mBillingManager != null) {
            mBillingManager.endConnection();
        }
        if (mBottomAdBar != null) mBottomAdBar.destroyCurrentAd();
    }

    @Override
    public boolean onSupportNavigateUp() {
        getSupportFragmentManager().popBackStackImmediate();
        return true;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Sets up the drawer, its toggle on the toolbar, back handling and the session listener. */
    private void setUpDrawer(Toolbar toolbar, AppExtension app) {
        mDrawerLayout = findViewById(R.id.drawer_layout);
        mNavigationView = findViewById(R.id.nav_view);

        mDrawerToggle = new ActionBarDrawerToggle(this, mDrawerLayout, toolbar,
                R.string.nav_drawer_open, R.string.nav_drawer_close);
        // On detail screens the toggle shows an arrow instead of the hamburger; the arrow goes back
        mDrawerToggle.setToolbarNavigationClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        mDrawerLayout.addDrawerListener(mDrawerToggle);

        // Back closes the drawer first
        mDrawerBackCallback = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                mDrawerLayout.closeDrawers();
            }
        };
        getOnBackPressedDispatcher().addCallback(this, mDrawerBackCallback);
        mDrawerLayout.addDrawerListener(new DrawerLayout.SimpleDrawerListener() {
            @Override
            public void onDrawerOpened(@NonNull View drawerView) {
                mDrawerBackCallback.setEnabled(true);
            }

            @Override
            public void onDrawerClosed(@NonNull View drawerView) {
                mDrawerBackCallback.setEnabled(false);
            }
        });

        // The whole drawer content lives in the header view; the NavigationView is only the container
        View header = mNavigationView.getHeaderView(0);
        header.findViewById(R.id.nav_switch_role_button).setOnClickListener(v -> {
            mDrawerLayout.closeDrawers();
            confirmSwitchRole();
        });
        bindDrawerActions(header);

        mSessionStateListener = this::refreshDrawer;
        app.getSessionManager().addStateListener(mSessionStateListener);
    }

    /** Connects every drawer row to its action. */
    private void bindDrawerActions(View header) {
        bindDrawerAction(header, R.id.nav_home, this::showStartScreen);
        bindDrawerAction(header, R.id.nav_start_session, () -> SessionUiHelper.startSession(this));
        bindDrawerAction(header, R.id.nav_reconnect_session, () -> SessionUiHelper.showReconnectDialog(this));
        bindDrawerAction(header, R.id.nav_stop_session, () -> SessionUiHelper.stopSession(this));
        bindDrawerAction(header, R.id.nav_players, () -> showDestination(SessionFragment.newInstance()));
        bindDrawerAction(header, R.id.nav_skills, () -> showDestination(SkillsManagerFragment.newInstance()));
        bindDrawerAction(header, R.id.nav_privacy, () -> CommonUtils.getInstance().privacyPolicyInfo(this));
        bindDrawerAction(header, R.id.nav_privacy_settings, () -> {
            if (mAdConsentManager != null) {
                mAdConsentManager.showPrivacyOptionsForm(mAdCallback);
            }
        });
        bindDrawerAction(header, R.id.nav_tip, () -> {
            if (mBillingManager != null) {
                mBillingManager.openTipDialog(this);
            }
        });
        bindDrawerAction(header, R.id.nav_remove_ads, () -> {
            if (mBillingManager != null) {
                mBillingManager.purchaseRemoveAds(this);
            }
        });
        bindDrawerAction(header, R.id.nav_about, () -> CommonUtils.getInstance().aboutInfo(this));
        bindDrawerAction(header, R.id.nav_manual, this::showManual);

        // Debug builds only: long-press "About" to reset the remove-ads test purchase
        if (BuildConfig.DEBUG) {
            header.findViewById(R.id.nav_about).setOnLongClickListener(v -> {
                mDrawerLayout.closeDrawers();
                if (mBillingManager != null) {
                    mBillingManager.debugResetRemoveAds(this, this::onRemoveAdsReset);
                }
                return true;
            });
        }
    }

    /** Debug builds only: after the remove-ads reset, run the consent flow and show ads again. */
    private void onRemoveAdsReset() {
        if (mAdConsentManager == null) {
            mAdConsentManager = new AdConsentManager(this);
        }
        mAdConsentManager.requestConsentThenInit(mAdCallback);
//        if (BuildConfig.DEBUG) {
//            mAdConsentManager.setDebugForceEea(true);
//            mAdConsentManager.requestConsentThenInit(mAdCallback, "B3EEABB8EE11C2BE770B684D95219ECB");
//        } else {
//            mAdConsentManager.requestConsentThenInit(mAdCallback);
//        }
        refreshDrawer();
    }

    /** Closes the drawer and then runs the action. */
    private void bindDrawerAction(View header, int viewId, Runnable action) {
        header.findViewById(viewId).setOnClickListener(v -> {
            mDrawerLayout.closeDrawers();
            action.run();
        });
    }

    /** Goes back to the GM's start screen by emptying the back stack. */
    private void showStartScreen() {
        getSupportFragmentManager().popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
    }

    /**
     * Shows a drawer destination on top of the start screen: the back stack is emptied first so
     * jumping between destinations does not pile screens up. Does nothing if it is already shown.
     */
    private void showDestination(Fragment target) {
        Fragment current = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        if (current != null && current.getClass().equals(target.getClass())) {
            return;
        }
        getSupportFragmentManager().popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        replaceFragment(target);
    }

    /** Fills the drawer for the current role and session state. */
    private void refreshDrawer() {
        if (mNavigationView == null || mNavigationView.getHeaderCount() == 0) {
            return;
        }
        AppExtension app = (AppExtension) getApplicationContext();
        String role = app.getUserRole();
        String sessionCode = app.getCurrentSessionCode();
        boolean sessionActive = sessionCode != null;
        Fragment current = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        boolean onRoleScreen = current instanceof RoleSelectionFragment;
        boolean isGm = ROLE_GM.equals(role) && !onRoleScreen;

        View header = mNavigationView.getHeaderView(0);

        View removeAdsRow = header.findViewById(R.id.nav_remove_ads);
        if (removeAdsRow != null) {
            removeAdsRow.setVisibility(app.isAdsRemoved() ? View.GONE : View.VISIBLE);
        }

        // Only shown when Google's consent SDK says users must be able to change their choices
        // (usually EEA/UK users) and ads are still in use.
        View privacySettingsRow = header.findViewById(R.id.nav_privacy_settings);
        if (privacySettingsRow != null) {
            boolean showPrivacySettings = mAdConsentManager != null
                    && !app.isAdsRemoved()
                    && mAdConsentManager.isPrivacyOptionsRequired();
            privacySettingsRow.setVisibility(showPrivacySettings ? View.VISIBLE : View.GONE);
        }

        TextView roleText = header.findViewById(R.id.nav_role_textView);
        View switchButton = header.findViewById(R.id.nav_switch_role_button);
        if (role == null || onRoleScreen) {
            roleText.setText(R.string.nav_role_none);
            switchButton.setVisibility(View.GONE);
        } else {
            String roleName = getString(ROLE_GM.equals(role) ? R.string.nav_role_gm : R.string.nav_role_player);
            roleText.setText(getString(R.string.nav_current_role, roleName));
            switchButton.setVisibility(View.VISIBLE);
        }

        header.findViewById(R.id.nav_home).setVisibility(isGm ? View.VISIBLE : View.GONE);
        header.findViewById(R.id.nav_group_session).setVisibility(isGm ? View.VISIBLE : View.GONE);
        header.findViewById(R.id.nav_group_characters).setVisibility(isGm ? View.VISIBLE : View.GONE);
        if (!isGm) {
            return;
        }

        View lamp = header.findViewById(R.id.nav_session_lamp);
        TextView statusText = header.findViewById(R.id.nav_session_status_textView);
        View shareButton = header.findViewById(R.id.nav_session_share_button);

        lamp.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this,
                sessionActive ? R.color.session_lamp_on : R.color.session_lamp_off)));
        if (sessionActive) {
            statusText.setText(getString(R.string.status_session_active, sessionCode));
            statusText.setOnClickListener(v -> SessionUiHelper.showSessionCodeDialog(this, sessionCode));
            shareButton.setVisibility(View.VISIBLE);
            shareButton.setOnClickListener(v -> SessionUiHelper.shareSessionCode(this, sessionCode));
        } else {
            statusText.setText(R.string.status_session_none);
            statusText.setOnClickListener(null);
            shareButton.setVisibility(View.GONE);
        }

        header.findViewById(R.id.nav_start_session).setVisibility(sessionActive ? View.GONE : View.VISIBLE);
        header.findViewById(R.id.nav_reconnect_session).setVisibility(sessionActive ? View.GONE : View.VISIBLE);
        header.findViewById(R.id.nav_stop_session).setVisibility(sessionActive ? View.VISIBLE : View.GONE);

        ((TextView) header.findViewById(R.id.nav_players)).setText(
                sessionActive ? R.string.nav_view_players : R.string.menu_title_manage_players);
        ((TextView) header.findViewById(R.id.nav_skills)).setText(
                sessionActive ? R.string.nav_view_skills : R.string.menu_title_manage_skills);
    }

    /**
     * Hamburger on the main screens, arrow on detail screens. The drawer is locked on the detail
     * screens so an edge swipe does not fight the back gesture.
     */
    private void updateHomeIndicator() {
        Fragment current = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        boolean topLevel = isTopLevelDestination(current);

        if (topLevel) {
            if (getSupportActionBar() != null) {
                getSupportActionBar().setDisplayHomeAsUpEnabled(false);
            }
            mDrawerToggle.setDrawerIndicatorEnabled(true);
            mDrawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_UNLOCKED);
        } else {
            mDrawerToggle.setDrawerIndicatorEnabled(false);
            // The toggle does not show the arrow by itself once its indicator is switched off
            if (getSupportActionBar() != null) {
                getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            }
            mDrawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED);
        }
    }

    /** Screens that are reachable from the drawer; anything unknown gets the back arrow. */
    private boolean isTopLevelDestination(Fragment fragment) {
        return fragment == null
                || fragment instanceof StartFragment
                || fragment instanceof SessionFragment
                || fragment instanceof SkillsManagerFragment
                || fragment instanceof PlayerCharacterFragment
                || fragment instanceof RoleSelectionFragment;
    }

    /** Keeps the title in sync with the back stack, whichever way it changed. */
    private void syncTitleWithBackStack() {
        int count = getSupportFragmentManager().getBackStackEntryCount();
        boolean popped = count < mLastBackStackCount;
        mLastBackStackCount = count;

        AppExtension app = (AppExtension) getApplicationContext();
        app.setShowBackNavigation(count > 0);

        // Only after a pop. After a push the new fragment has already set its own title.
        if (popped) {
            setActionBarTitle(app.getActionBarTitle());
            if (count <= 1 && !getResources().getBoolean(R.bool.isTablet)) {
                setActionBarTitle(getString(R.string.title_activity_main));
            }
        }
    }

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
        setActionBarTitle(getString(R.string.title_activity_main));
    }

    /** Shows the short manual; the dialog scrolls by itself when the text is long. */
    private void showManual() {
        new AlertDialog.Builder(this, R.style.AlertDialogStyle)
                .setTitle(R.string.manual_title)
                .setMessage(getText(R.string.manual_text))
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }
}