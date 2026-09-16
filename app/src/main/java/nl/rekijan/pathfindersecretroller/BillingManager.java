package nl.rekijan.pathfindersecretroller;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.content.DialogInterface;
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
import java.util.HashMap;
import java.util.List;

/**
 * Handles Google Play Billing logic (v8) for the app
 *
 * @author Erik-Jan Krielen ej.krielen@gmail.com
 * @since 09-09-2025
 */
public class BillingManager implements PurchasesUpdatedListener {

    private static final String ITEM_SKU_FIVE = "fiveeurodonation";
    private static final String ITEM_SKU_TEN = "teneurodonation";

    private static final String LOG_TAG = "LOG_TAG";

    private final Application app;
    private BillingClient billingClient;

    // A map to hold product details, where the key is the product ID
    private final HashMap<String, ProductDetails> productDetailsMap = new HashMap<>();

    public BillingManager (Application app) {
        this.app = app;
    }

    public void start() {
        setUpBillingClient();
    }

    public void endConnection() {
        if (billingClient != null) {
            billingClient.endConnection();
        }
    }

    private void setUpBillingClient() {
        billingClient = BillingClient.newBuilder(app)
                .setListener(this)
                .enablePendingPurchases(
                        PendingPurchasesParams.newBuilder()
                                .enableOneTimeProducts()
                                .build()
                )
                .build();

        billingClient.startConnection(new BillingClientStateListener() {
            @Override
            public void onBillingSetupFinished(@NonNull BillingResult billingResult) {
                Log.e(LOG_TAG, "BILLING SETUP FINISHED RESPONSE CODE: " + billingResult.getResponseCode() + " : " + billingResult.getDebugMessage());
                if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                    queryProductDetails();
                    queryPurchases();
                }
            }

            @Override
            public void onBillingServiceDisconnected() {
                Log.e(LOG_TAG, "onBillingServiceDisconnected()");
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

        billingClient.queryProductDetailsAsync(params, (billingResult, result) -> {
            if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK && result != null) {
                List<ProductDetails> list = result.getProductDetailsList();
                if (list != null) {
                    productDetailsMap.clear();
                    for (ProductDetails pd : list) {
                        productDetailsMap.put(pd.getProductId(), pd);
                    }
                }
                Log.d(LOG_TAG, "Product details successfully queried.");
            } else {
                Log.e(LOG_TAG, "queryProductDetailsAsync() failed with result: " + billingResult.getResponseCode());
            }
        });
    }

    public void queryPurchases() {
        QueryPurchasesParams params = QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.INAPP)
                .build();

        billingClient.queryPurchasesAsync(params, (billingResult, purchases) -> {
            if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK && purchases != null) {
                for (Purchase p : purchases) {
                    handlePurchase(p);
                }
            }
        });
    }

    @Override
    public void onPurchasesUpdated(@NonNull BillingResult billingResult, @Nullable List<Purchase> purchases) {
        if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK && purchases != null) {
            for (Purchase p : purchases) {
                handlePurchase(p);
            }
        } else if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.USER_CANCELED) {
            Log.e(LOG_TAG, "User canceled the purchase.");
        } else {
            Log.e(LOG_TAG, "onPurchasesUpdated() failed with result: " + billingResult.getResponseCode());
        }
    }

    private void handlePurchase(Purchase purchase) {
        if (purchase.getPurchaseState() == PurchaseState.PURCHASED) {
            if (!purchase.isAcknowledged()) {
                AcknowledgePurchaseParams params =
                        AcknowledgePurchaseParams.newBuilder()
                                .setPurchaseToken(purchase.getPurchaseToken())
                                .build();
                billingClient.acknowledgePurchase(params, result -> {
                    if (result.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                        consumePurchase(purchase.getPurchaseToken());
                        try {
                            Toast.makeText(app, "Thank you for your tip!", Toast.LENGTH_LONG).show();
                        } catch (Exception ignored) {}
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
        billingClient.consumeAsync(params, (result, outToken) -> {
            if (result.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                Log.d(LOG_TAG, "Purchase successfully consumed.");
            } else {
                Log.e(LOG_TAG, "consumeAsync() failed with result: " + result.getResponseCode());
            }
        });
    }

    public void openTipDialog(Activity callingActivity) {
        if (productDetailsMap.isEmpty()) {
            Toast.makeText(callingActivity, "Billing client not ready, please try again", Toast.LENGTH_SHORT).show();
            return;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(callingActivity, R.style.AlertDialogStyle);
        LayoutInflater inflater = LayoutInflater.from(callingActivity);
        final View alertDialogView = inflater.inflate(R.layout.tip_dialog, null);
        builder.setTitle(callingActivity.getString(R.string.tip_dialog_title));
        builder.setNegativeButton(callingActivity.getString(R.string.dialog_cancel), new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialogInterface, int i) { }
        });

        TextView fullFivePriceTextView = alertDialogView.findViewById(R.id.five_full_price_textView);
        TextView fullTenPriceTextView = alertDialogView.findViewById(R.id.ten_full_price_textView);
        Button fiveButton = alertDialogView.findViewById(R.id.five_btn);
        Button tenButton = alertDialogView.findViewById(R.id.ten_btn);

        ProductDetails fiveDetails = productDetailsMap.get(ITEM_SKU_FIVE);
        ProductDetails tenDetails = productDetailsMap.get(ITEM_SKU_TEN);

        if (fiveDetails != null && fiveDetails.getOneTimePurchaseOfferDetails() != null) {
            fullFivePriceTextView.setText(fiveDetails.getOneTimePurchaseOfferDetails().getFormattedPrice());
        }
        if (tenDetails != null && tenDetails.getOneTimePurchaseOfferDetails() != null) {
            fullTenPriceTextView.setText(tenDetails.getOneTimePurchaseOfferDetails().getFormattedPrice());
        }

        builder.setView(alertDialogView);
        final AlertDialog dialog = builder.create();

        fiveButton.setOnClickListener(v -> {
            if (fiveDetails != null) {
                BillingFlowParams.ProductDetailsParams pdParams =
                        BillingFlowParams.ProductDetailsParams.newBuilder()
                                .setProductDetails(fiveDetails)
                                .build();
                BillingFlowParams flow = BillingFlowParams.newBuilder()
                        .setProductDetailsParamsList(Arrays.asList(pdParams))
                        .build();
                billingClient.launchBillingFlow(callingActivity, flow);
                dialog.dismiss();
            }
        });

        tenButton.setOnClickListener(v -> {
            if (tenDetails != null) {
                BillingFlowParams.ProductDetailsParams pdParams =
                        BillingFlowParams.ProductDetailsParams.newBuilder()
                                .setProductDetails(tenDetails)
                                .build();
                BillingFlowParams flow = BillingFlowParams.newBuilder()
                        .setProductDetailsParamsList(Arrays.asList(pdParams))
                        .build();
                billingClient.launchBillingFlow(callingActivity, flow);
                dialog.dismiss();
            }
        });

        dialog.show();
    }
}