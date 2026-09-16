package nl.rekijan.pathfindersecretroller;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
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
    private static final String LOG_TAG = "BillingManager";

    ////////////////////////////////////////////////////////////////////////////////////////////////
    /// Members
    ////////////////////////////////////////////////////////////////////////////////////////////////
    private final Application mApp;
    private BillingClient mBillingClient;
    private final Map<String, ProductDetails> mProductDetailsMap = new HashMap<>();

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
                        .build()
        );

        QueryProductDetailsParams params = QueryProductDetailsParams.newBuilder()
                .setProductList(productList)
                .build();

        mBillingClient.queryProductDetailsAsync(params, (billingResult, result) -> {
            if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK && result.getProductDetailsList() != null) {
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
            if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                for (Purchase p : purchases) {
                    handlePurchase(p);
                }
            }
        });
    }

    private void handlePurchase(Purchase purchase) {
        if (purchase.getPurchaseState() == PurchaseState.PURCHASED) {
            if (!purchase.isAcknowledged()) {
                AcknowledgePurchaseParams params = AcknowledgePurchaseParams.newBuilder()
                        .setPurchaseToken(purchase.getPurchaseToken())
                        .build();
                mBillingClient.acknowledgePurchase(params, result -> {
                    if (result.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                        consumePurchase(purchase.getPurchaseToken());
                        Toast.makeText(mApp, "Thank you for your tip!", Toast.LENGTH_LONG).show();
                    }
                });
            } else {
                consumePurchase(purchase.getPurchaseToken());
            }
        }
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
}