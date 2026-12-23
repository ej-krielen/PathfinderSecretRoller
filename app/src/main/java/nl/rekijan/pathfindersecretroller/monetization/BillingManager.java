package nl.rekijan.pathfindersecretroller.monetization;

import android.app.Activity;
import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.android.billingclient.api.AcknowledgePurchaseParams;
import com.android.billingclient.api.BillingClient;
import com.android.billingclient.api.BillingClientStateListener;
import com.android.billingclient.api.BillingFlowParams;
import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.ConsumeParams;
import com.android.billingclient.api.PendingPurchasesParams;
import com.android.billingclient.api.ProductDetails;
import com.android.billingclient.api.Purchase;
import com.android.billingclient.api.Purchase.PurchaseState;
import com.android.billingclient.api.PurchasesUpdatedListener;
import com.android.billingclient.api.QueryProductDetailsParams;
import com.android.billingclient.api.QueryPurchasesParams;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import nl.rekijan.pathfindersecretroller.R;
import nl.rekijan.pathfindersecretroller.app.AppExtension;

/**
 * Handles Google Play Billing logic (v8) for the app.
 *
 * @author Erik-Jan Krielen rekijan.apps@gmail.com
 * @since 09-09-2025
 */
public class BillingManager implements PurchasesUpdatedListener {
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constants
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private static final String ITEM_SKU_FIVE = "fiveeurodonation";
    private static final String ITEM_SKU_TEN = "teneurodonation";
    private static final String ITEM_SKU_REMOVE_ADS = "remove_ads";
    /**
     * The Spacious Pouch types I to IV, in order: index 0 is type I. One-time, non-consumable
     * products; each type adds room for more profiles (see ProfileStore).
     */
    private static final String[] ITEM_SKUS_POUCH = {
            "profiles_pouch_1", "profiles_pouch_2", "profiles_pouch_3", "profiles_pouch_4"};
    private static final String LOG_TAG = "BillingManager";

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private final Application mApp;
    private final Handler mMainHandler = new Handler(Looper.getMainLooper());
    private BillingClient mBillingClient;
    private final Map<String, ProductDetails> mProductDetailsMap = new HashMap<>();
    private RemoveAdsListener mRemoveAdsListener;
    private PouchListener mPouchListener;

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Interfaces
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Notified when the remove-ads purchase is confirmed (fresh purchase, or found on restore).
     * Always called on the main thread, so implementations may touch views directly.
     */
    public interface RemoveAdsListener {
        void onAdsRemoved();
    }

    /**
     * Notified when the owned Spacious Pouch type changed: bought, found on restore, or lowered
     * after a refund. Always called on the main thread.
     */
    public interface PouchListener {
        void onPouchLevelChanged(int newLevel);
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Constructor
    ////////////////////////////////////////////////////////////////////////////////////////////////
    public BillingManager(Application app) {
        this.mApp = app;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /** Initiates the connection to the Google Play Billing service. */
    public void start() {
        setUpBillingClient();
    }

    /** Terminates the connection to the Google Play Billing service. */
    public void endConnection() {
        if (mBillingClient != null) {
            mBillingClient.endConnection();
        }
    }

    /**
     * Registers a listener that fires once, on the main thread, as soon as the remove-ads purchase
     * is confirmed (either a fresh purchase, or one found while restoring purchases on startup).
     */
    public void setRemoveAdsListener(RemoveAdsListener listener) {
        this.mRemoveAdsListener = listener;
    }

    public void setPouchListener(PouchListener listener) {
        this.mPouchListener = listener;
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Override methods
    ////////////////////////////////////////////////////////////////////////////////////////////////
    @Override
    public void onPurchasesUpdated(@NonNull BillingResult billingResult, @Nullable List<Purchase> purchases) {
        if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK && purchases != null) {
            for (Purchase p : purchases) {
                handlePurchase(p);
            }
        } else if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.USER_CANCELED) {
            Log.d(LOG_TAG, "User canceled the purchase.");
        } else {
            Log.e(LOG_TAG, "onPurchasesUpdated() failed with result: " + billingResult.getResponseCode());
        }
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Public helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    /**
     * Displays a dialog allowing the user to select a tip amount. Each tip is a tappable row that
     * shows the price Google Play returned, in the user's currency. A tip whose product details
     * did not load is left out.
     *
     * @param callingActivity The activity used to display the dialog and launch the billing flow.
     */
    public void openTipDialog(Activity callingActivity) {
        ProductDetails smallDetails = mProductDetailsMap.get(ITEM_SKU_FIVE);
        ProductDetails bigDetails = mProductDetailsMap.get(ITEM_SKU_TEN);
        String smallPrice = formattedPrice(smallDetails);
        String bigPrice = formattedPrice(bigDetails);

        if (smallPrice == null && bigPrice == null) {
            Toast.makeText(callingActivity, R.string.billing_not_ready, Toast.LENGTH_SHORT).show();
            return;
        }

        View content = LayoutInflater.from(callingActivity).inflate(R.layout.dialog_tip, null);

        AlertDialog dialog = new MaterialAlertDialogBuilder(callingActivity)
                .setTitle(R.string.tip_dialog_title)
                .setView(content)
                .setNegativeButton(R.string.dialog_cancel, null)
                .create();

        bindTipRow(callingActivity, dialog, content.findViewById(R.id.tip_small_row),
                content.findViewById(R.id.tip_small_price), smallDetails, smallPrice);
        bindTipRow(callingActivity, dialog, content.findViewById(R.id.tip_big_row),
                content.findViewById(R.id.tip_big_price), bigDetails, bigPrice);

        dialog.show();
    }

    /**
     * Launches the purchase flow for the one-time "remove ads" product.
     * Does nothing (with a toast) if product details haven't loaded yet, or if it was already bought.
     *
     * @param callingActivity The activity used to launch the billing flow.
     */
    public void purchaseRemoveAds(Activity callingActivity) {
        AppExtension app = (AppExtension) mApp;
        if (app.isAdsRemoved()) {
            Toast.makeText(callingActivity, R.string.billing_ads_already_removed, Toast.LENGTH_SHORT).show();
            return;
        }

        ProductDetails details = mProductDetailsMap.get(ITEM_SKU_REMOVE_ADS);
        if (details == null) {
            Toast.makeText(callingActivity, R.string.billing_not_ready, Toast.LENGTH_SHORT).show();
            return;
        }

        launchBillingFlow(callingActivity, details);
    }

    /**
     * @param level The pouch type, 1 to 4.
     * @return The Google Play price of that pouch type, or null if it has not loaded (yet).
     */
    @Nullable
    public String getPouchPrice(int level) {
        String sku = pouchSku(level);
        return sku != null ? formattedPrice(mProductDetailsMap.get(sku)) : null;
    }

    /**
     * Launches the purchase flow for a Spacious Pouch type. Does nothing (with a toast) if its
     * product details haven't loaded yet.
     *
     * @param callingActivity The activity used to launch the billing flow.
     * @param level           The pouch type to buy, 1 to 4.
     */
    public void purchasePouch(Activity callingActivity, int level) {
        String sku = pouchSku(level);
        ProductDetails details = sku != null ? mProductDetailsMap.get(sku) : null;
        if (details == null) {
            Toast.makeText(callingActivity, R.string.billing_not_ready, Toast.LENGTH_SHORT).show();
            return;
        }
        launchBillingFlow(callingActivity, details);
    }

    /**
     * DEBUG BUILDS ONLY. Consumes the remove-ads purchase so it can be bought again, and clears the
     * local flag. Refunding a test purchase in the Play Console does not always reach
     * queryPurchasesAsync() right away; consuming it does. Does nothing in release builds.
     *
     * @param activity Used for the result toast.
     * @param onDone   Runs on the main thread after the reset succeeded, e.g. to show ads again.
     */
    public void debugResetRemoveAds(Activity activity, @Nullable Runnable onDone) {
//        if (!BuildConfig.DEBUG) {
//            return;
//        }
        if (mBillingClient == null || !mBillingClient.isReady()) {
            Toast.makeText(activity, R.string.billing_not_ready, Toast.LENGTH_SHORT).show();
            return;
        }

        QueryPurchasesParams params = QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.INAPP)
                .build();

        mBillingClient.queryPurchasesAsync(params, (billingResult, purchases) -> {
            if (billingResult.getResponseCode() != BillingClient.BillingResponseCode.OK) {
                showToastOnMain("Reset failed: could not query purchases ("
                        + billingResult.getResponseCode() + ")");
                return;
            }

            Purchase removeAdsPurchase = null;
            for (Purchase p : purchases) {
                if (p.getProducts().contains(ITEM_SKU_REMOVE_ADS)) {
                    removeAdsPurchase = p;
                    break;
                }
            }

            if (removeAdsPurchase == null) {
                // Nothing to consume at Google's side; only the local flag was left behind
                clearLocalRemoveAds();
                Log.d(LOG_TAG, "debugResetRemoveAds: no purchase found, local flag cleared");
                showToastOnMain("No remove-ads purchase found; local flag cleared");
                runOnMain(onDone);
                return;
            }

            ConsumeParams consumeParams = ConsumeParams.newBuilder()
                    .setPurchaseToken(removeAdsPurchase.getPurchaseToken())
                    .build();
            mBillingClient.consumeAsync(consumeParams, (result, outToken) -> {
                Log.d(LOG_TAG, "debugResetRemoveAds: consume result=" + result.getResponseCode());
                if (result.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                    clearLocalRemoveAds();
                    showToastOnMain("Remove-ads purchase reset");
                    runOnMain(onDone);
                } else {
                    showToastOnMain("Reset failed: " + result.getResponseCode()
                            + " " + result.getDebugMessage());
                }
            });
        });
    }

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Private helpers
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private void setUpBillingClient() {
        mBillingClient = BillingClient.newBuilder(mApp)
                .setListener(this)
                .enablePendingPurchases(PendingPurchasesParams.newBuilder()
                        .enableOneTimeProducts()
                        .build())
                .build();

        mBillingClient.startConnection(new BillingClientStateListener() {
            @Override
            public void onBillingSetupFinished(@NonNull BillingResult billingResult) {
                if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                    queryProductDetails();
                    queryPurchases();
                } else {
                    Log.e(LOG_TAG, "Billing setup failed: " + billingResult.getDebugMessage());
                }
            }

            @Override
            public void onBillingServiceDisconnected() {
                Log.d(LOG_TAG, "Billing service disconnected.");
            }
        });
    }

    private void queryProductDetails() {
        List<QueryProductDetailsParams.Product> productList = Arrays.asList(
                QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(ITEM_SKU_FIVE)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build(),
                QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(ITEM_SKU_TEN)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build(),
                QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(ITEM_SKU_REMOVE_ADS)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
        );
        productList = new ArrayList<>(productList);
        for (String sku : ITEM_SKUS_POUCH) {
            productList.add(QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(sku)
                    .setProductType(BillingClient.ProductType.INAPP)
                    .build());
        }

        QueryProductDetailsParams params = QueryProductDetailsParams.newBuilder()
                .setProductList(productList)
                .build();

        mBillingClient.queryProductDetailsAsync(params, (billingResult, result) -> {
            if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                mProductDetailsMap.clear();
                for (ProductDetails pd : result.getProductDetailsList()) {
                    mProductDetailsMap.put(pd.getProductId(), pd);
                }
            } else {
                Log.e(LOG_TAG, "queryProductDetailsAsync() failed: " + billingResult.getDebugMessage());
            }
        });
    }

    private void queryPurchases() {
        QueryPurchasesParams params = QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.INAPP)
                .build();

        mBillingClient.queryPurchasesAsync(params, (billingResult, purchases) -> {
            Log.d(LOG_TAG, "queryPurchases: code=" + billingResult.getResponseCode()
                    + " count=" + purchases.size());
            if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                int ownedPouchLevel = 0;
                for (Purchase p : purchases) {
                    handlePurchase(p);
                    if (p.getPurchaseState() == PurchaseState.PURCHASED) {
                        ownedPouchLevel = Math.max(ownedPouchLevel, pouchLevelOf(p));
                    }
                }
                // What Google Play reports is leading, so a refunded pouch lowers the limit again
                setPouchLevel(ownedPouchLevel);
            }
        });
    }

    private void handlePurchase(Purchase purchase) {
        Log.d(LOG_TAG, "handlePurchase: state=" + purchase.getPurchaseState()
                + " products=" + purchase.getProducts()
                + " acknowledged=" + purchase.isAcknowledged());

        if (purchase.getPurchaseState() != PurchaseState.PURCHASED) {
            return;
        }

        boolean isRemoveAds = purchase.getProducts().contains(ITEM_SKU_REMOVE_ADS);
        // Pouches are one-time products like remove-ads: acknowledged, never consumed
        int pouchLevel = pouchLevelOf(purchase);

        if (!purchase.isAcknowledged()) {
            AcknowledgePurchaseParams params = AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(purchase.getPurchaseToken())
                    .build();
            mBillingClient.acknowledgePurchase(params, result -> {
                Log.d(LOG_TAG, "acknowledgePurchase result=" + result.getResponseCode()
                        + " isRemoveAds=" + isRemoveAds);
                if (result.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                    if (isRemoveAds) {
                        onRemoveAdsConfirmed();
                    } else if (pouchLevel > 0) {
                        onPouchConfirmed(pouchLevel);
                    } else {
                        consumePurchase(purchase.getPurchaseToken());
                        // This callback runs on a Billing background thread
                        showToastOnMain(mApp.getString(R.string.billing_tip_thanks));
                    }
                }
            });
        } else {
            Log.d(LOG_TAG, "handlePurchase: already acknowledged, isRemoveAds=" + isRemoveAds);
            if (isRemoveAds) {
                onRemoveAdsConfirmed();
            } else if (pouchLevel > 0) {
                onPouchConfirmed(pouchLevel);
            } else {
                consumePurchase(purchase.getPurchaseToken());
            }
        }
    }

    /** @return The pouch type (1 to 4) this purchase is for, or 0 if it is not a pouch. */
    private int pouchLevelOf(Purchase purchase) {
        int level = 0;
        for (int i = 0; i < ITEM_SKUS_POUCH.length; i++) {
            if (purchase.getProducts().contains(ITEM_SKUS_POUCH[i])) {
                level = Math.max(level, i + 1);
            }
        }
        return level;
    }

    @Nullable
    private String pouchSku(int level) {
        return level >= 1 && level <= ITEM_SKUS_POUCH.length ? ITEM_SKUS_POUCH[level - 1] : null;
    }

    /** A confirmed pouch purchase only ever raises the level; lowering is left to the restore query. */
    private void onPouchConfirmed(int level) {
        AppExtension app = (AppExtension) mApp;
        if (level > app.getProfileStore().getPouchLevel()) {
            setPouchLevel(level);
        }
    }

    /**
     * Stores the owned pouch type and tells the listener on the main thread when it changed.
     * Safe to call from a Billing background thread.
     */
    private void setPouchLevel(int level) {
        mMainHandler.post(() -> {
            AppExtension app = (AppExtension) mApp;
            if (app.getProfileStore().getPouchLevel() == level) {
                return;
            }
            app.getProfileStore().setPouchLevel(level);
            Log.d(LOG_TAG, "setPouchLevel: " + level);
            if (mPouchListener != null) {
                mPouchListener.onPouchLevelChanged(level);
            }
        });
    }

    /**
     * Persists the remove-ads flag and notifies the listener on the main thread, if any. Safe to
     * call repeatedly (e.g. once from a fresh purchase and again from the startup restore query),
     * and from any thread: Billing callbacks usually arrive on a background thread.
     */
    private void onRemoveAdsConfirmed() {
        AppExtension app = (AppExtension) mApp;
        boolean wasAlreadyKnown = app.isAdsRemoved();
        app.setAdsRemoved(true);
        app.getLocalData().save();

        Log.d(LOG_TAG, "onRemoveAdsConfirmed: wasAlreadyKnown=" + wasAlreadyKnown
                + " listener=" + (mRemoveAdsListener != null));

        if (!wasAlreadyKnown && mRemoveAdsListener != null) {
            // Capture now, so a later setRemoveAdsListener() cannot swap it out mid-post
            RemoveAdsListener listener = mRemoveAdsListener;
            mMainHandler.post(listener::onAdsRemoved);
        }
    }

    /** Clears the persisted remove-ads flag. Only used by the debug reset. */
    private void clearLocalRemoveAds() {
        AppExtension app = (AppExtension) mApp;
        app.setAdsRemoved(false);
        app.getLocalData().save();
    }

    private void consumePurchase(String token) {
        ConsumeParams params = ConsumeParams.newBuilder()
                .setPurchaseToken(token)
                .build();
        mBillingClient.consumeAsync(params, (result, outToken) -> {
            if (result.getResponseCode() != BillingClient.BillingResponseCode.OK) {
                Log.e(LOG_TAG, "consumeAsync() failed: " + result.getDebugMessage());
            }
        });
    }

    private void launchBillingFlow(Activity activity, ProductDetails productDetails) {
        BillingFlowParams.ProductDetailsParams pdParams = BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(productDetails)
                .build();
        BillingFlowParams flow = BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(Collections.singletonList(pdParams))
                .build();
        mBillingClient.launchBillingFlow(activity, flow);
    }

    /** Returns the Google Play price text for a one-time product, or null if it is not available. */
    @Nullable
    private String formattedPrice(@Nullable ProductDetails details) {
        if (details == null || details.getOneTimePurchaseOfferDetails() == null) {
            return null;
        }
        return details.getOneTimePurchaseOfferDetails().getFormattedPrice();
    }

    /** Shows one tip row with its price and starts the purchase on tap, or hides it without a price. */
    private void bindTipRow(Activity activity, AlertDialog dialog, View row, TextView priceView,
                            @Nullable ProductDetails details, @Nullable String price) {
        if (details == null || price == null) {
            row.setVisibility(View.GONE);
            return;
        }
        priceView.setText(price);
        row.setOnClickListener(v -> {
            dialog.dismiss();
            launchBillingFlow(activity, details);
        });
    }

    /** Billing callbacks are not guaranteed to arrive on the main thread; toasts must. */
    private void showToastOnMain(String message) {
        mMainHandler.post(() -> Toast.makeText(mApp, message, Toast.LENGTH_LONG).show());
    }

    private void runOnMain(@Nullable Runnable action) {
        if (action != null) {
            mMainHandler.post(action);
        }
    }
}