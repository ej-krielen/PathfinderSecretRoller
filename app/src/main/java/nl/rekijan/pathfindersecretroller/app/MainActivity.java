package nl.rekijan.pathfindersecretroller.app;

import static nl.rekijan.pathfindersecretroller.app.AppConstants.ROLE_GM;

import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.navigation.NavigationView;

import java.util.List;

import nl.rekijan.ads.AdConsentManager;
import nl.rekijan.ads.RekijanBannerAdView;
import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.core.model.ProfileModel;
import nl.rekijan.pathfindersecretroller.core.model.SkillModel;
import nl.rekijan.pathfindersecretroller.core.util.CommonUtils;
import nl.rekijan.pathfindersecretroller.feature.player.PlayerCharacterFragment;
import nl.rekijan.pathfindersecretroller.feature.profile.ProfilesFragment;
import nl.rekijan.pathfindersecretroller.feature.identify.IdentifyResultFragment;
import nl.rekijan.pathfindersecretroller.feature.roll.ResultFragment;
import nl.rekijan.pathfindersecretroller.feature.session.SessionFragment;
import nl.rekijan.pathfindersecretroller.feature.session.SessionManager;
import nl.rekijan.pathfindersecretroller.feature.session.SessionUiHelper;
import nl.rekijan.pathfindersecretroller.feature.skill.SkillsManagerFragment;
import nl.rekijan.pathfindersecretroller.feature.start.StartFragment;
import nl.rekijan.pathfindersecretroller.monetization.BillingManager;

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
    private static final String STATE_TITLE = "state_title";

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private BillingManager mBillingManager;
    private DrawerLayout mDrawerLayout;
    private NavigationView mNavigationView;
    private ActionBarDrawerToggle mDrawerToggle;
    private OnBackPressedCallback mDrawerBackCallback;
    private OnBackPressedCallback mProfileRootBackCallback;
    private SessionManager.StateListener mSessionStateListener;
    private RekijanBannerAdView mBottomAdBar;
    private AdConsentManager mAdConsentManager;
    private int mLastBackStackCount;
    private String mTitle;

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
        if ((newFragment instanceof ResultFragment || newFragment instanceof IdentifyResultFragment)
                && getResources().getBoolean(R.bool.isTablet)) {
            transaction.replace(R.id.fragment_result, newFragment).commit();
        } else {
            transaction.replace(R.id.fragment_container, newFragment)
                    .addToBackStack(null)
                    .commit();
        }
    }

    /**
     * Opens the main screen of the active profile: the skill list for a GM, the character for a
     * player. Called by the start screen after switching profile. Back from there returns to the
     * start screen.
     */
    public void openActiveProfile() {
        AppExtension app = (AppExtension) getApplicationContext();
        String role = app.getUserRole();
        if (role == null) {
            return;
        }
        Fragment fragment = ROLE_GM.equals(role)
                ? StartFragment.newInstance()
                : PlayerCharacterFragment.newInstance();
        getSupportFragmentManager().popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .commit();
        setActionBarTitle(getString(R.string.title_activity_main));
        updateResultPane(role);
    }

    /** @return The billing manager, or null before onCreate has set it up. */
    @Nullable
    public BillingManager getBillingManager() {
        return mBillingManager;
    }

    /** Shows the short manual; the dialog scrolls by itself when the text is long. */
    public void showManual() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.manual_title)
                .setMessage(getText(R.string.manual_text))
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    /**
     * Sets the action bar title and remembers it, so it can be restored after a rotation.
     *
     * @param title The title to set.
     */
    public void setActionBarTitle(String title) {
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(title);
        }
        mTitle = title;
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
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        applySystemBarInsets();

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        AppExtension app = (AppExtension) getApplicationContext();
        // Registered before the drawer's callback, so an open drawer still closes first on back
        setUpProfileRootBack();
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

        // A fresh start always opens on the profile list
        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .add(R.id.fragment_container, ProfilesFragment.newInstance())
                    .commit();
            updateResultPane(null);
        } else {
            String savedTitle = savedInstanceState.getString(STATE_TITLE);
            if (savedTitle != null) {
                setActionBarTitle(savedTitle);
            }
            // The fragments come back by themselves after a rotation, but the pane's visibility
            // does not. On the profile list a profile can still be active, so check the screen.
            updateResultPane(isOnProfilesScreen() ? null : app.getUserRole());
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
                        updateProfileRootBack();
                        refreshDrawer();
                    }
                }, false);

        updateHomeIndicator();
        updateProfileRootBack();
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
        mBillingManager.setPouchListener(level -> {
            // The start screen shows the profile limit, so let it redraw
            Fragment current = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
            if (current instanceof ProfilesFragment) {
                ((ProfilesFragment) current).onPouchChanged();
            }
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
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_TITLE, mTitle);
    }

    @Override
    protected void onPause() {
        super.onPause();
        ((AppExtension) getApplicationContext()).getLocalData().save();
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
        // NavigationView only adds status-bar padding when it has no header, so the header does it itself
        ViewCompat.setOnApplyWindowInsetsListener(header, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(v.getPaddingLeft(), bars.top, v.getPaddingRight(), v.getPaddingBottom());
            return insets;
        });
        header.findViewById(R.id.nav_profiles_button).setOnClickListener(v -> {
            mDrawerLayout.closeDrawers();
            showProfiles();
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
//        if (BuildConfig.DEBUG) {
//            header.findViewById(R.id.nav_about).setOnLongClickListener(v -> {
//                mDrawerLayout.closeDrawers();
//                if (mBillingManager != null) {
//                    mBillingManager.debugResetRemoveAds(this, this::onRemoveAdsReset);
//                }
//                return true;
//            });
//        }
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
    public void showStartScreen() {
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

    /** Fills the drawer for the active profile and session state. */
    private void refreshDrawer() {
        if (mNavigationView == null || mNavigationView.getHeaderCount() == 0) {
            return;
        }
        AppExtension app = (AppExtension) getApplicationContext();
        ProfileModel profile = app.getProfileStore().getActiveProfile();
        String role = app.getUserRole();
        String sessionCode = app.getCurrentSessionCode();
        boolean sessionActive = sessionCode != null;
        Fragment current = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        boolean onProfilesScreen = current instanceof ProfilesFragment;
        boolean isGm = ROLE_GM.equals(role) && !onProfilesScreen;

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

        // On the profile list no profile is "open", even though one may still be active
        TextView profileText = header.findViewById(R.id.nav_profile_textView);
        View profilesButton = header.findViewById(R.id.nav_profiles_button);
        if (profile == null || onProfilesScreen) {
            profileText.setText(R.string.nav_profile_none);
            profilesButton.setVisibility(View.GONE);
        } else {
            String roleName = getString(ROLE_GM.equals(role) ? R.string.nav_role_gm : R.string.nav_role_player);
            profileText.setText(getString(R.string.nav_current_profile, profile.getName(), roleName));
            profilesButton.setVisibility(View.VISIBLE);
        }

        header.findViewById(R.id.nav_home).setVisibility(isGm ? View.VISIBLE : View.GONE);
        header.findViewById(R.id.nav_group_session).setVisibility(isGm ? View.VISIBLE : View.GONE);
        header.findViewById(R.id.nav_group_characters).setVisibility(isGm ? View.VISIBLE : View.GONE);
        markActiveDrawerItem(header, current);

        // Without the GM groups, "Support me" is the first group: no divider line above it,
        // and less space, because there is nothing to separate it from
        View supportCategory = header.findViewById(R.id.nav_category_support);
        supportCategory.setBackgroundResource(isGm ? R.drawable.bg_nav_category : 0);
        int topPaddingDp = isGm ? 20 : 4;
        supportCategory.setPadding(
                supportCategory.getPaddingLeft(),
                Math.round(topPaddingDp * getResources().getDisplayMetrics().density),
                supportCategory.getPaddingRight(),
                supportCategory.getPaddingBottom());

        if (!isGm) {
            return;
        }

        View lamp = header.findViewById(R.id.nav_session_lamp);
        TextView statusText = header.findViewById(R.id.nav_session_status_textView);
        View shareButton = header.findViewById(R.id.nav_session_share_button);

        lamp.setBackgroundTintList(ColorStateList.valueOf(MaterialColors.getColor(lamp,
                sessionActive ? R.attr.srColorSessionOnline : R.attr.srColorSessionOffline)));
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
                || fragment instanceof ProfilesFragment;
    }

    /** Keeps the title in sync with the back stack, whichever way it changed. */
    private void syncTitleWithBackStack() {
        int count = getSupportFragmentManager().getBackStackEntryCount();
        boolean popped = count < mLastBackStackCount;
        mLastBackStackCount = count;

        // Only after a pop. After a push the new fragment has already set its own title.
        if (popped) {
            setActionBarTitle(mTitle);
            if (count == 0 || (count == 1 && !getResources().getBoolean(R.bool.isTablet))) {
                setActionBarTitle(getString(R.string.title_activity_main));
            }
        }
    }

    /**
     * Tablets show the roll results next to the skill list, but only for the GM. For the GM the
     * pane opens on the first skill if it isn't there yet; for anyone else it is removed and the
     * main content gets the full width.
     *
     * @param role The role whose screen is shown, or null on the profile list.
     */
    private void updateResultPane(String role) {
        if (!getResources().getBoolean(R.bool.isTablet)) {
            return;
        }
        AppExtension app = (AppExtension) getApplicationContext();
        List<SkillModel> skills = app.getLocalData().getSkills();
        boolean show = ROLE_GM.equals(role) && !skills.isEmpty();

        findViewById(R.id.fragment_result).setVisibility(show ? View.VISIBLE : View.GONE);

        FragmentManager fm = getSupportFragmentManager();
        Fragment current = fm.findFragmentById(R.id.fragment_result);
        if (show && current == null) {
            String firstSkill = skills.get(0).getName();
            fm.beginTransaction()
                    .add(R.id.fragment_result, ResultFragment.newInstance(firstSkill))
                    .commit();
            setActionBarTitle(getString(R.string.title_tablet, firstSkill));
        } else if (!show && current != null) {
            fm.beginTransaction().remove(current).commit();
        }
    }

    /**
     * Goes back to the profile list. The active profile stays active, so a GM's session keeps
     * running in the background until another profile is opened.
     */
    private void showProfiles() {
        getSupportFragmentManager().popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, ProfilesFragment.newInstance())
                .commit();
        updateResultPane(null);
        setActionBarTitle(getString(R.string.app_name));
    }

    private boolean isOnProfilesScreen() {
        return getSupportFragmentManager().findFragmentById(R.id.fragment_container) instanceof ProfilesFragment;
    }

    /**
     * Back on a profile's main screen (skill list or character) goes to the profile list instead
     * of closing the app. Only enabled there; everywhere else back works as before.
     */
    private void setUpProfileRootBack() {
        mProfileRootBackCallback = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                showProfiles();
            }
        };
        getOnBackPressedDispatcher().addCallback(this, mProfileRootBackCallback);
    }

    private void updateProfileRootBack() {
        Fragment current = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        boolean onProfileRoot = getSupportFragmentManager().getBackStackEntryCount() == 0
                && (current instanceof StartFragment || current instanceof PlayerCharacterFragment);
        mProfileRootBackCallback.setEnabled(onProfileRoot);
    }

    private void applySystemBarInsets() {
        View appBar = findViewById(R.id.app_bar);
        View adBar = findViewById(R.id.bottomAdBar);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.drawer_layout), (view, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            appBar.setPadding(bars.left, bars.top, bars.right, 0);
            adBar.setPadding(bars.left, 0, bars.right, bars.bottom);
            return insets; // not consumed, so the NavigationView still receives them
        });
    }

    /** Highlights the drawer row of the screen that is currently shown. */
    private void markActiveDrawerItem(View header, Fragment current) {
        header.findViewById(R.id.nav_home).setSelected(current instanceof StartFragment);
        header.findViewById(R.id.nav_players).setSelected(current instanceof SessionFragment);
        header.findViewById(R.id.nav_skills).setSelected(current instanceof SkillsManagerFragment);
    }
}