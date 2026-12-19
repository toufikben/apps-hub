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
                // Nothing to do about the state: keep the last known value. But the client
                // must still be released. This builder has no auto-reconnection, so after a
                // disconnect the setup callback never fires and the early-return path that
                // normally ends the connection is unreachable: the binding stayed open for
                // the life of the process, and every later app open added another one.
                try { client.endConnection(); } catch (Exception ignored) { }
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
                            && GuardianCore.verifyPurchaseSignature(p.getOriginalJson(), p.getSignature())
                            && GuardianCore.productsGrantPremium(p.getProducts())) {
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
            // Each side is only trusted when its own query answered. Checking "both failed"
            // instead let a failed subscription query plus a successful one-time-product
            // query overwrite a paying subscriber as free — the exact case the guard was
            // written for. A side with no answer keeps its previous value, and the pair is
            // only stamped as freshly verified when BOTH answered.
            boolean prevPremium = GuardianCore.rawStorePremium(app);
            boolean prevLifetime = GuardianCore.isLifetimePremium(app);
            boolean lifetime = GuardianCore.refreshedLifetime(lifeOk, lifeActive, prevLifetime);
            boolean premium = GuardianCore.refreshedPremium(subOk, subActive, lifetime, prevPremium);
            GuardianCore.setStorePremium(app, premium, lifetime, pid, subOk && lifeOk);
        } catch (Exception ignored) {
        } finally {
            try { client.endConnection(); } catch (Exception ignored) { }
        }
    }
}
