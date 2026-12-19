package dz.guardian.app;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.android.billingclient.api.AcknowledgePurchaseParams;
import com.android.billingclient.api.BillingClient;
import com.android.billingclient.api.BillingClientStateListener;
import com.android.billingclient.api.BillingFlowParams;
import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.PendingPurchasesParams;
import com.android.billingclient.api.ProductDetails;
import com.android.billingclient.api.Purchase;
import com.android.billingclient.api.QueryProductDetailsParams;
import com.android.billingclient.api.QueryPurchasesParams;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class PaywallActivity extends Activity {
    private static final String BASE_MONTHLY = "monthly";
    private static final String BASE_YEARLY = "yearly";

    private BillingClient billingClient;
    private Button monthlyBtn;
    private Button yearlyBtn;
    private Button lifetimeBtn;
    private TextView statusView;
    private ProductDetails monthlyPd;
    private ProductDetails yearlyPd;
    private ProductDetails lifetimePd;
    private String monthlyToken;
    private String yearlyToken;
    private boolean monthlyIsTrial;
    private boolean yearlyIsTrial;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int reconnectTries = 0;

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private String pick(String ar, String fr) {
        return L.isFr(this) ? fr : ar;
    }

    private TextView txt(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size * GuardianCore.fontScale(this));
        t.setTextColor(color);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setLineSpacing(0, 1.3f);
        return t;
    }

    private GradientDrawable rounded(int color, int r) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(r));
        g.setColor(color);
        return g;
    }

    private void setStatus(String s) {
        if (statusView != null) statusView.setText(s);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setLayoutDirection(L.isFr(this) ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Color.rgb(246, 247, 249));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = dp(20);
        root.setPadding(p, p, p, p);
        sv.addView(root);

        TextView ptitle = txt(pick("اشتراك GuardPay DZ", "Abonnement GuardPay DZ"), 24, Color.rgb(23, 32, 42), true);
        ptitle.setContentDescription("GuardPayPaywall");
        root.addView(ptitle);
        boolean expired = GuardianCore.isTrialExpired(this);
        String status = GuardianCore.isStorePremium(this)
                ? pick("اشتراك المتجر نشط ✓ — شكراً لدعمك.", "Abonnement Play actif ✓ — merci de votre soutien.")
                : expired
                ? pick("انتهت التجربة المجانية (10 أيام). التنبيهات متوقفة الآن حتى الاشتراك.",
                        "L'essai gratuit (10 jours) est terminé. Les alertes sont suspendues jusqu'à l'abonnement.")
                : pick("تجربتك المجانية نشطة: متبقٍّ " + GuardianCore.trialDaysLeft(this) + " أيام من 10.",
                        "Votre essai gratuit est actif : plus que " + GuardianCore.trialDaysLeft(this) + " jours sur 10.");
        TextView st = txt(status, 16, expired && !GuardianCore.isStorePremium(this) ? Color.rgb(192, 57, 43) : Color.rgb(91, 107, 123), false);
        st.setPadding(0, dp(8), 0, dp(20));
        root.addView(st);
        statusView = st;

        LinearLayout monthly = card();
        monthly.addView(txt(pick("شهري", "Mensuel"), 18, Color.rgb(23, 32, 42), true));
        monthly.addView(txt(pick("300 دج / شهر", "300 DA / mois"), 26, Color.rgb(14, 124, 102), true));
        monthly.addView(txt(pick("كل تنبيهات الحماية: روابط مقلدة، طلبات رموز، نوافذ فوق البنك، تتابع تحكم عن بعد، فحص الجهاز. تجربة مجانية 10 أيام عبر Play.",
                "Toutes les alertes : liens imités, demandes de codes, fenêtres sur la banque, séquence de contrôle à distance, analyse de l'appareil. Essai gratuit 10 jours via Play."), 15, Color.rgb(91, 107, 123), false));
        monthlyBtn = planButton(pick("اختر الشهري", "Choisir le mensuel"));
        monthly.addView(monthlyBtn);
        root.addView(monthly);

        LinearLayout yearly = card();
        yearly.addView(txt(pick("سنوي — الأفضل قيمة", "Annuel — meilleur rapport"), 18, Color.rgb(23, 32, 42), true));
        yearly.addView(txt(pick("2499 دج / سنة", "2499 DA / an"), 26, Color.rgb(14, 124, 102), true));
        yearly.addView(txt(pick("وفّر نحو 30% مقارنة بالشهري. نفس كل الميزات. تجربة مجانية 10 أيام عبر Play.",
                "Économisez environ 30% par rapport au mensuel. Mêmes fonctions. Essai gratuit 10 jours via Play."), 15, Color.rgb(91, 107, 123), false));
        yearlyBtn = planButton(pick("اختر السنوي", "Choisir l'annuel"));
        yearly.addView(yearlyBtn);
        root.addView(yearly);

        LinearLayout lifetime = card();
        lifetime.addView(txt(pick("دائم — مرة واحدة", "Permanent — paiement unique"), 18, Color.rgb(23, 32, 42), true));
        lifetime.addView(txt(pick("9900 دج مرة واحدة", "9900 DA une fois"), 26, Color.rgb(14, 124, 102), true));
        lifetime.addView(txt(pick("بلا تجديد شهري: ادفع مرة واحدة واستمتع دائماً. نفس كل الميزات.",
                "Sans renouvellement : payez une fois, profitez pour toujours. Mêmes fonctions."), 15, Color.rgb(91, 107, 123), false));
        lifetimeBtn = planButton(pick("اختر الدائم", "Choisir le permanent"));
        lifetime.addView(lifetimeBtn);
        root.addView(lifetime);

        monthlyBtn.setOnClickListener(v -> onPlanClicked("monthly"));
        yearlyBtn.setOnClickListener(v -> onPlanClicked("yearly"));
        lifetimeBtn.setOnClickListener(v -> onPlanClicked("lifetime"));

        Button retryBtn = new Button(this);
        retryBtn.setText(pick("إعادة التحقق من متجر Play", "Revérifier le Play Store"));
        retryBtn.setTextSize(15 * GuardianCore.fontScale(this));
        retryBtn.setAllCaps(false);
        retryBtn.setBackground(rounded(Color.WHITE, 14));
        retryBtn.setTextColor(Color.rgb(14, 124, 102));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
        rlp.topMargin = dp(4);
        retryBtn.setLayoutParams(rlp);
        retryBtn.setOnClickListener(v -> retryBilling());
        root.addView(retryBtn);

        TextView note = txt(pick("الدفع عبر Google Play Billing. الأزرار تُفعّل تلقائياً عندما تتوفر المنتجات في المتجر (شهري 300 دج، سنوي 2499 دج، دائم 9900 دج، مع تجربة مجانية 10 أيام للاشتراكات). الأسعار قابلة للتعديل من المالك قبل الإطلاق العام.",
                "Paiement via Google Play Billing. Les boutons s'activent automatiquement quand les produits sont disponibles dans la boutique (mensuel 300 DA, annuel 2499 DA, permanent 9900 DA, essai gratuit 10 jours pour les abonnements). Prix modifiables par le propriétaire avant le lancement public."), 13, Color.rgb(91, 107, 123), false);
        note.setPadding(0, dp(16), 0, 0);
        root.addView(note);

        root.setAlpha(0f);
        root.animate().alpha(1f).setDuration(300).start();
        // Marker sits on the title TextView (set above), not on the ScrollView: a
        // description on a scroll container hides its children from TalkBack and never
        // appears in a uiautomator dump.
        setContentView(sv);
        connectBilling();
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(rounded(Color.WHITE, 16));
        int pad = dp(16);
        c.setPadding(pad, pad, pad, pad);
        c.setElevation(dp(2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        c.setLayoutParams(lp);
        return c;
    }

    private Button planButton(String s) {
        Button b = new Button(this);
        b.setTag(s);
        b.setText(s + pick(" — قريباً عبر Play", " — bientôt via Play"));
        b.setTextSize(16 * GuardianCore.fontScale(this));
        b.setAllCaps(false);
        b.setEnabled(true);
        b.setBackground(rounded(Color.rgb(165, 175, 185), 14));
        b.setTextColor(Color.WHITE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
        lp.topMargin = dp(12);
        b.setLayoutParams(lp);
        return b;
    }

    private void enableButton(Button b) {
        if (b == null) return;
        Object tag = b.getTag();
        if (tag != null) b.setText(String.valueOf(tag));
        b.setBackground(rounded(Color.rgb(14, 124, 102), 14));
        b.setEnabled(true);
    }

    private void onPlanClicked(String plan) {
        ProductDetails pd = null;
        String token = null;
        if ("monthly".equals(plan)) { pd = monthlyPd; token = monthlyToken; }
        else if ("yearly".equals(plan)) { pd = yearlyPd; token = yearlyToken; }
        else { pd = lifetimePd; }
        if (pd == null) {
            setStatus(pick("جارٍ جلب منتجات متجر Play... إن استمر، تأكد أن حساب Play Store هو حساب المختبِر نفسه أو اضغط إعادة التحقق.",
                    "Chargement des produits Play... si cela dure, vérifiez que le compte Play Store est celui du testeur ou réessayez."));
            retryBilling();
            return;
        }
        launchPurchase(pd, token);
    }

    private void retryBilling() {
        reconnectTries = 0;
        if (billingClient == null || !billingClient.isReady()) {
            connectBilling();
        } else {
            queryProducts();
            queryExisting();
        }
        Toast.makeText(this, pick("جار التحقق من منتجات المتجر...", "Vérification des produits..."), Toast.LENGTH_SHORT).show();
    }

    private void connectBilling() {
        // Every reconnect path (setup failure, disconnection, manual retry, purchase attempt
        // while not ready) lands here. Building a new client without closing the previous one
        // left up to four live BillingClients with their own purchase listeners in one
        // activity, so one purchase could be handled several times and each dead client kept
        // its service binding.
        if (billingClient != null) {
            try { billingClient.endConnection(); } catch (Exception ignored) { }
            billingClient = null;
        }
        billingClient = BillingClient.newBuilder(this)
                .setListener((result, purchases) -> {
                    if (result.getResponseCode() == BillingClient.BillingResponseCode.OK && purchases != null) {
                        for (Purchase p : purchases) handlePurchase(p);
                    } else if (result.getResponseCode() == BillingClient.BillingResponseCode.USER_CANCELED) {
                        setStatus(pick("أُلغي الشراء — لم يتم أي خصم.", "Achat annulé — aucun débit."));
                    } else {
                        String msg = pick("لم تتم عملية الشراء (رمز " + result.getResponseCode()
                                        + "). الأسباب الشائعة: حساب Play Store ليس حساب المختبِر، خدمة Play غير محدّثة، أو المنتج غير متاح لهذا الحساب بعد. أعد المحاولة أو أعد فتح الصفحة.",
                                "Achat non terminé (code " + result.getResponseCode()
                                        + "). Causes fréquentes : compte Play Store différent de celui du testeur, services Play à jour, produit indisponible pour ce compte. Réessayez ou rouvrez la page.");
                        setStatus(msg);
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                    }
                })
                .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
                .enableAutoServiceReconnection()
                .build();
        billingClient.startConnection(new BillingClientStateListener() {
            @Override
            public void onBillingServiceDisconnected() {
                setStatus(pick("انقطع اتصال متجر Play — إعادة المحاولة...", "Connexion Play interrompue — nouvel essai..."));
                scheduleReconnect();
            }

            @Override
            public void onBillingSetupFinished(BillingResult r) {
                if (r.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                    reconnectTries = 0;
                    queryProducts();
                    queryExisting();
                } else {
                    String msg = pick("خدمة فوترة Play غير متاحة على هذا الجهاز الآن (رمز " + r.getResponseCode()
                                    + "). تأكد من تحديث خدمة Play ثم أعد فتح الصفحة أو اضغط إعادة التحقق.",
                            "Facturation Play indisponible sur cet appareil (code " + r.getResponseCode()
                                    + "). Mettez à jour les services Play puis rouvrez la page ou réessayez.");
                    setStatus(msg);
                    Toast.makeText(PaywallActivity.this, msg, Toast.LENGTH_LONG).show();
                    scheduleReconnect();
                }
            }
        });
    }

    private void scheduleReconnect() {
        if (reconnectTries >= 3) return;
        reconnectTries++;
        handler.postDelayed(this::connectBilling, 2000);
    }

    private static boolean isTrialOffer(ProductDetails.SubscriptionOfferDetails offer) {
        try {
            List<ProductDetails.PricingPhase> phases = offer.getPricingPhases().getPricingPhaseList();
            return !phases.isEmpty() && phases.get(0).getPriceAmountMicros() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    private void queryProducts() {
        if (billingClient == null) return;
        // Billing Library requires SINGLE-TYPE product lists per query (mixed SUBS+INAPP
        // throws IllegalArgumentException and crashes — reproduced on device logcat 2026-12-14).
        try {
            List<QueryProductDetailsParams.Product> subs = new ArrayList<>();
            subs.add(QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(GuardianCore.PRODUCT_SUBS).setProductType(BillingClient.ProductType.SUBS).build());
            billingClient.queryProductDetailsAsync(
                    QueryProductDetailsParams.newBuilder().setProductList(subs).build(),
                    (billingResult, result) -> {
                        if (billingResult.getResponseCode() != BillingClient.BillingResponseCode.OK) {
                            String msg = pick("تعذر جلب اشتراكات المتجر (رمز " + billingResult.getResponseCode()
                                            + "). أعد فتح الصفحة أو اضغط إعادة التحقق.",
                                    "Abonnements indisponibles (code " + billingResult.getResponseCode()
                                            + "). Rouvrez la page ou réessayez.");
                            setStatus(msg);
                            Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                            return;
                        }
                        if (result != null) {
                            for (ProductDetails pd : result.getProductDetailsList()) {
                                if (GuardianCore.PRODUCT_SUBS.equals(pd.getProductId())
                                        && pd.getSubscriptionOfferDetails() != null) {
                                    for (ProductDetails.SubscriptionOfferDetails offer : pd.getSubscriptionOfferDetails()) {
                                        boolean trial = isTrialOffer(offer);
                                        if (BASE_MONTHLY.equals(offer.getBasePlanId())) {
                                            if (monthlyPd == null || (trial && !monthlyIsTrial)) {
                                                monthlyPd = pd; monthlyToken = offer.getOfferToken(); monthlyIsTrial = trial;
                                            }
                                        } else if (BASE_YEARLY.equals(offer.getBasePlanId())) {
                                            if (yearlyPd == null || (trial && !yearlyIsTrial)) {
                                                yearlyPd = pd; yearlyToken = offer.getOfferToken(); yearlyIsTrial = trial;
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        refreshPlanButtons();
                    });
        } catch (Exception e) {
            setStatus(pick("تعذر جلب اشتراكات المتجر مؤقتاً — أعد الضغط على إعادة التحقق.",
                    "Abonnements momentanément indisponibles — réessayez la vérification."));
        }
        try {
            List<QueryProductDetailsParams.Product> inapp = new ArrayList<>();
            inapp.add(QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(GuardianCore.PRODUCT_LIFETIME).setProductType(BillingClient.ProductType.INAPP).build());
            billingClient.queryProductDetailsAsync(
                    QueryProductDetailsParams.newBuilder().setProductList(inapp).build(),
                    (billingResult, result) -> {
                        if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK && result != null) {
                            for (ProductDetails pd : result.getProductDetailsList()) {
                                if (GuardianCore.PRODUCT_LIFETIME.equals(pd.getProductId())) lifetimePd = pd;
                            }
                        }
                        refreshPlanButtons();
                    });
        } catch (Exception e) {
            setStatus(pick("تعذر جلب المنتج الدائم مؤقتاً — أعد الضغط على إعادة التحقق.",
                    "Produit permanent momentanément indisponible — réessayez."));
        }
    }

    private void refreshPlanButtons() {
        if (monthlyPd != null) enableButton(monthlyBtn);
        if (yearlyPd != null) enableButton(yearlyBtn);
        if (lifetimePd != null) enableButton(lifetimeBtn);
        if (monthlyPd == null && yearlyPd == null && lifetimePd == null) {
            setStatus(pick("منتجات المتجر غير متاحة بعد لهذا الحساب. تأكد من تحديث التطبيق وأن حساب Play Store هو حساب المختبِر نفسه، ثم أعد فتح الصفحة.",
                    "Produits Play indisponibles pour ce compte. Mettez à jour l'application, vérifiez que le compte Play Store est celui du testeur, puis rouvrez la page."));
        }
    }

    private void launchPurchase(ProductDetails pd, String offerToken) {
        try {
            if (pd == null) {
                String m0 = pick("المنتج غير متاح لهذا الحساب بعد — أعد فتح الصفحة أو اضغط إعادة التحقق.", "Produit indisponible pour ce compte — rouvrez la page ou réessayez.");
                setStatus(m0);
                Toast.makeText(this, m0, Toast.LENGTH_LONG).show();
                return;
            }
            if (billingClient == null || !billingClient.isReady()) {
                String m0 = pick("خدمة شراء Play غير جاهزة بعد — جارٍ إعادة الاتصال، أعد الضغط بعد لحظات.", "Facturation Play non prête — reconnexion, réessayez dans un instant.");
                setStatus(m0);
                Toast.makeText(this, m0, Toast.LENGTH_LONG).show();
                connectBilling();
                return;
            }
            if (pd.getSubscriptionOfferDetails() != null && offerToken == null) {
                String m1 = pick("عرض الاشتراك غير متاح لهذا الحساب بعد.", "Offre d'abonnement indisponible pour ce compte.");
                setStatus(m1);
                Toast.makeText(this, m1, Toast.LENGTH_LONG).show();
                return;
            }
            BillingFlowParams.ProductDetailsParams.Builder b =
                    BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(pd);
            if (offerToken != null) b.setOfferToken(offerToken);
            BillingResult r = billingClient.launchBillingFlow(this,
                    BillingFlowParams.newBuilder()
                            .setProductDetailsParamsList(Collections.singletonList(b.build()))
                            .build());
            if (r.getResponseCode() != BillingClient.BillingResponseCode.OK) {
                String msg = pick("تعذر فتح صفحة شراء Play (رمز " + r.getResponseCode()
                                + "). تأكد أن حساب Play Store هو حساب المختبِر نفسه وحدّث خدمة Play، ثم أعد المحاولة من هنا — لا تغادر الصفحة.",
                        "Impossible d'ouvrir l'achat Play (code " + r.getResponseCode()
                                + "). Vérifiez que le compte Play Store est celui du testeur, mettez à jour les services Play, puis réessayez ici.");
                setStatus(msg);
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
            } else {
                setStatus(pick("فُتحت صفحة شراء Play...", "Page d'achat Play ouverte..."));
            }
        } catch (Exception e) {
            String msg = pick("تعذر فتح صفحة الشراء مؤقتاً (" + e.getClass().getSimpleName()
                            + "). ابقَ في هذه الصفحة وأعد الضغط، أو أعد فتحها.",
                    "Ouverture de l'achat impossible momentanément (" + e.getClass().getSimpleName()
                            + "). Restez sur cette page et réessayez.");
            setStatus(msg);
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
        }
    }

    private void acknowledgeIfNeeded(Purchase p) {
        if (p.isAcknowledged()) return;
        try {
            billingClient.acknowledgePurchase(
                    AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.getPurchaseToken()).build(),
                    result -> { });
        } catch (Exception ignored) {
        }
    }

    private void handlePurchase(Purchase p) {
        if (p.getPurchaseState() == Purchase.PurchaseState.PENDING) {
            setStatus(pick("الشراء قيد الانتظار — سيُفعَّل عند إتمامه.", "Achat en attente — activation à la confirmation."));
            return;
        }
        if (p.getPurchaseState() != Purchase.PurchaseState.PURCHASED) {
            // PENDING is handled above; UNSPECIFIED_STATE used to fall through this guard and
            // return with no message at all, so a purchase that Play could not classify left
            // the user staring at an unchanged screen believing the tap did nothing.
            setStatus(pick("لم يُؤكَّد الشراء بعد من المتجر — إن خُصم مبلغ فسيظهر الاشتراك هنا بعد قليل، وإلا أعد المحاولة.",
                    "Achat pas encore confirmé par la boutique — si un montant a été débité, l'abonnement apparaîtra ici sous peu ; sinon réessayez."));
            return;
        }
        if (!GuardianCore.verifyPurchaseSignature(p.getOriginalJson(), p.getSignature())) {
            setStatus(pick("تعذر التحقق من الشراء — لم يُفعَّل شيء.", "Achat non vérifié — rien n'a été activé."));
            return;
        }
        // A valid signature only proves Play sold *something*. A purchase for a product we
        // do not sell (renamed base plan, removed SKU, leftover test purchase) must not
        // unlock the paid alerts.
        if (!GuardianCore.productsGrantPremium(p.getProducts())) {
            setStatus(pick("هذا الشراء لا يخص الحارس — لم يُفعَّل شيء.", "Cet achat ne concerne pas le Gardien — rien n'a été activé."));
            return;
        }
        boolean lifetime = p.getProducts().contains(GuardianCore.PRODUCT_LIFETIME);
        acknowledgeIfNeeded(p);
        GuardianCore.setStorePremium(this, true, lifetime || GuardianCore.isLifetimePremium(this),
                p.getProducts().isEmpty() ? "" : p.getProducts().get(0));
        setStatus(pick("اشتراك المتجر نشط ✓ — شكراً لدعمك.", "Abonnement Play actif ✓ — merci de votre soutien."));
    }

    private void queryExisting() {
        billingClient.queryPurchasesAsync(
                QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build(),
                (subBillingResult, subPurchases) -> {
                    boolean subActive = false;
                    String pid = "";
                    if (subBillingResult.getResponseCode() == BillingClient.BillingResponseCode.OK && subPurchases != null) {
                        for (Purchase p : subPurchases) {
                            if (p.getPurchaseState() == Purchase.PurchaseState.PURCHASED
                                    && GuardianCore.verifyPurchaseSignature(p.getOriginalJson(), p.getSignature())
                                    && GuardianCore.productsGrantPremium(p.getProducts())) {
                                subActive = true;
                                pid = p.getProducts().isEmpty() ? "" : p.getProducts().get(0);
                                acknowledgeIfNeeded(p);
                            }
                        }
                    }
                    final boolean subA = subActive;
                    final String subPid = pid;
                    billingClient.queryPurchasesAsync(
                            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(),
                            (lifeBillingResult, lifePurchases) -> {
                                boolean lifeActive = false;
                                if (lifeBillingResult.getResponseCode() == BillingClient.BillingResponseCode.OK && lifePurchases != null) {
                                    for (Purchase p : lifePurchases) {
                                        if (p.getPurchaseState() == Purchase.PurchaseState.PURCHASED
                                                && p.getProducts().contains(GuardianCore.PRODUCT_LIFETIME)
                                                && GuardianCore.verifyPurchaseSignature(p.getOriginalJson(), p.getSignature())) {
                                            lifeActive = true;
                                            acknowledgeIfNeeded(p);
                                        }
                                    }
                                }
                                // Never downgrade on a Play error: if either purchase query
                                // failed, the answer is unknown and the previous state stands.
                                boolean subOk = subBillingResult.getResponseCode() == BillingClient.BillingResponseCode.OK;
                                boolean lifeOk = lifeBillingResult.getResponseCode() == BillingClient.BillingResponseCode.OK;
                                if (!subOk && !lifeOk) return;
                                boolean lifetime = GuardianCore.refreshedLifetime(lifeOk, lifeActive,
                                        GuardianCore.isLifetimePremium(PaywallActivity.this));
                                boolean premium = GuardianCore.refreshedPremium(subOk, subA, lifetime,
                                        GuardianCore.rawStorePremium(PaywallActivity.this));
                                GuardianCore.setStorePremium(PaywallActivity.this, premium, lifetime, subPid,
                                        subOk && lifeOk);
                                if (subA || lifetime) {
                                    setStatus(pick("اشتراك المتجر نشط ✓ — شكراً لدعمك.", "Abonnement Play actif ✓ — merci de votre soutien."));
                                }
                            });
                });
    }

    @Override
    protected void onDestroy() {
        try { handler.removeCallbacksAndMessages(null); } catch (Exception ignored) { }
        if (billingClient != null) billingClient.endConnection();
        super.onDestroy();
    }
}
