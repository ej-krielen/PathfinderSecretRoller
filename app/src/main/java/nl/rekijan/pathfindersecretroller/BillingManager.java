package nl.rekijan.pathfindersecretroller;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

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

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
    private static final String LOG_TAG = "BillingManager";

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private final Application mApp;
    private final Handler mMainHandler = new Handler(Looper.getMainLooper());
    private BillingClient mBillingClient;
    private final Map<String, ProductDetails> mProductDetailsMap = new HashMap<>();
    private RemoveAdsListener mRemoveAdsListener;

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
     * Displays a dialog allowing the user to select a tip amount.
     *
     * @param callingActivity The activity used to display the dialog and launch the billing flow.
     */
    public void openTipDialog(Activity callingActivity) {
        if (mProductDetailsMap.isEmpty()) {
            Toast.makeText(callingActivity, "Billing client not ready, please try again", Toast.LENGTH_SHORT).show();
            return;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(callingActivity, R.style.AlertDialogStyle);
        LayoutInflater inflater = LayoutInflater.from(callingActivity);
        View alertDialogView = inflater.inflate(R.layout.tip_dialog, null);

        builder.setTitle(callingActivity.getString(R.string.tip_dialog_title));
        builder.setNegativeButton(callingActivity.getString(R.string.dialog_cancel), null);

        TextView fullFivePriceTextView = alertDialogView.findViewById(R.id.five_full_price_textView);
        TextView fullTenPriceTextView = alertDialogView.findViewById(R.id.ten_full_price_textView);
        Button fiveButton = alertDialogView.findViewById(R.id.five_btn);
        Button tenButton = alertDialogView.findViewById(R.id.ten_btn);

        ProductDetails fiveDetails = mProductDetailsMap.get(ITEM_SKU_FIVE);
        ProductDetails tenDetails = mProductDetailsMap.get(ITEM_SKU_TEN);

        if (fiveDetails != null && fiveDetails.getOneTimePurchaseOfferDetails() != null) {
            fullFivePriceTextView.setText(fiveDetails.getOneTimePurchaseOfferDetails().getFormattedPrice());
        }
        if (tenDetails != null && tenDetails.getOneTimePurchaseOfferDetails() != null) {
            fullTenPriceTextView.setText(tenDetails.getOneTimePurchaseOfferDetails().getFormattedPrice());
        }

        builder.setView(alertDialogView);
        AlertDialog dialog = builder.create();

        fiveButton.setOnClickListener(v -> {
            if (fiveDetails != null) {
                launchBillingFlow(callingActivity, fiveDetails);
                dialog.dismiss();
            }
        });

        tenButton.setOnClickListener(v -> {
            if (tenDetails != null) {
                launchBillingFlow(callingActivity, tenDetails);
                dialog.dismiss();
            }
        });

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
            Toast.makeText(callingActivity, "Ads are already removed", Toast.LENGTH_SHORT).show();
            return;
        }

        ProductDetails details = mProductDetailsMap.get(ITEM_SKU_REMOVE_ADS);
        if (details == null) {
            Toast.makeText(callingActivity, "Billing client not ready, please try again", Toast.LENGTH_SHORT).show();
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
        if (!BuildConfig.DEBUG) {
            return;
        }
        if (mBillingClient == null || !mBillingClient.isReady()) {
            Toast.makeText(activity, "Billing client not ready, please try again", Toast.LENGTH_SHORT).show();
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
                for (Purchase p : purchases) {
                    handlePurchase(p);
                }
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
                    } else {
                        consumePurchase(purchase.getPurchaseToken());
                        // This callback runs on a Billing background thread
                        showToastOnMain("Thank you for your tip!");
                    }
                }
            });
        } else {
            Log.d(LOG_TAG, "handlePurchase: already acknowledged, isRemoveAds=" + isRemoveAds);
            if (isRemoveAds) {
                onRemoveAdsConfirmed();
            } else {
                consumePurchase(purchase.getPurchaseToken());
            }
        }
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
        app.saveData();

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
        app.saveData();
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