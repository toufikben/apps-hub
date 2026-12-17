package dz.guardian.app;

import android.content.Context;

import com.android.billingclient.api.BillingClient;
import com.android.billingclient.api.BillingClientStateListener;
import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.PendingPurchasesParams;
import com.android.billingclient.api.Purchase;
import com.android.billingclient.api.QueryPurchasesParams;

import java.util.List;

// Re-verifies the Play subscription/lifetime state WITHOUT opening the paywall.
// Without this, `premium_store` was only ever refreshed on the paywall screen, so a
// refunded or cancelled subscriber kept receiving paid alerts forever. Called once per
// app open; on any billing error the previous flag is left untouched (never downgrade
// a paying user because Play was briefly unreachable).
public final class BillingRefresh {

    private BillingRefresh() {
    }

    public static void verifyAsync(Context ctx) {
        final Context app = ctx.getApplicationContext();
        BillingClient client;
        try {
            client = BillingClient.newBuilder(app)
                    .setListener((result, purchases) -> { })
                    .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
                    .build();
        } catch (Exception e) {
            return;
        }
        client.startConnection(new BillingClientStateListener() {
            @Override
            public void onBillingServiceDisconnected() {
                // Nothing to do: keep the last known state.
            }

            @Override
            public void onBillingSetupFinished(BillingResult r) {
                if (r.getResponseCode() != BillingClient.BillingResponseCode.OK) {
                    try { client.endConnection(); } catch (Exception ignored) { }
                    return;
                }
                client.queryPurchasesAsync(
                        QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build(),
                        (subResult, subs) -> client.queryPurchasesAsync(
                                QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(),
                                (lifeResult, lifes) -> finish(app, client, subResult, subs, lifeResult, lifes)));
            }
        });
    }

    private static void finish(Context app, BillingClient client, BillingResult subResult,
                               List<Purchase> subs, BillingResult lifeResult, List<Purchase> lifes) {
        try {
            boolean subOk = subResult.getResponseCode() == BillingClient.BillingResponseCode.OK;
            boolean lifeOk = lifeResult.getResponseCode() == BillingClient.BillingResponseCode.OK;
            if (!subOk && !lifeOk) return;

            boolean subActive = false;
            String pid = "";
            if (subOk && subs != null) {
                for (Purchase p : subs) {
                    if (p.getPurchaseState() == Purchase.PurchaseState.PURCHASED
                            && GuardianCore.verifyPurchaseSignature(p.getOriginalJson(), p.getSignature())) {
                        subActive = true;
                        pid = p.getProducts().isEmpty() ? "" : p.getProducts().get(0);
                    }
                }
            }
            boolean lifeActive = false;
            if (lifeOk && lifes != null) {
                for (Purchase p : lifes) {
                    if (p.getPurchaseState() == Purchase.PurchaseState.PURCHASED
                            && p.getProducts().contains(GuardianCore.PRODUCT_LIFETIME)
                            && GuardianCore.verifyPurchaseSignature(p.getOriginalJson(), p.getSignature())) {
                        lifeActive = true;
                    }
                }
            }
            // Only write when the answer is trustworthy: a lifetime purchase already on
            // record stays on record even if the INAPP query failed (Play hiccup).
            boolean lifetime = lifeActive || GuardianCore.isLifetimePremium(app);
            GuardianCore.setStorePremium(app, subActive || lifetime, lifetime, pid);
        } catch (Exception ignored) {
        } finally {
            try { client.endConnection(); } catch (Exception ignored) { }
        }
    }
}
