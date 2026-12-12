package dz.guardian.app;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class TipsActivity extends Activity {
    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private TextView head(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(19);
        t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setTextColor(Color.rgb(10, 95, 78));
        t.setPadding(0, dp(20), 0, dp(8));
        return t;
    }

    private TextView body(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(15);
        t.setTextColor(Color.rgb(23, 32, 42));
        t.setLineSpacing(0, 1.35f);
        t.setPadding(0, dp(2), 0, dp(6));
        return t;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Color.rgb(246, 247, 249));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = dp(20);
        root.setPadding(p, p, p, p);
        sv.addView(root);

        root.addView(head("كيف يسرقون أموالك؟"));
        root.addView(body("1) الانتحال وسرقة الرمز: يتصل بك منتحل صفة موظف بريد أو درك ويطلب OTP أو PIN «لإصلاح» حسابك، ثم يغيّر رقم هاتفك المسجل ويحوّل أموال CCP. هذه هي الطريقة الأولى في الجزائر بأدلة رسمية (قضية 740 ضحية).\n\n"
                + "2) التصيد: رسائل SMS أو صفحات فيسبوك مزيفة تشبه الرسمي تطلب بياناتك، وروابط تقليد مثل poste-dz-secure.\n\n"
                + "3) تطبيقات مزيفة: نسخة BaridiMob من خارج Play بتوقيع مختلف.\n\n"
                + "4) حصينات خبيثة: تطلب صلاحية Accessibility فترى الشاشة وتسجل الكتابة وتسرق الرسائل وتعرض نافذة مزيفة فوق البنك.\n\n"
                + "5) التحكم عن بعد: «دعم» وهمي يقنعك بتثبيت AnyDesk فيرى شاشتك لحظة وصول الرمز.\n\n"
                + "6) تبديل الشريحة SIM swap: يستولي على رقمك عند المشغل فتصله رموزك.\n\n"
                + "7) اعتراض SS7 وثغرات الخوادم: خارج يد هاتفك وحارسك — إصلاحها عند البنك والمشغلين.\n\n"
                + "8) خداع الدفع: عروض ومسابقات وهمية تدفعك لتحويل تأمين أو ثمن وهمي."));

        root.addView(head("بطاقة البريد وكلمة السر المحفوظتان فوق البنك — هل تُسرق؟"));
        root.addView(body("نعم، قد تُستعمل ضدك بهذه الطرق:\n"
                + "• البريد المحفوظ يظهر كنص مقترح فوق أي تطبيق — كل من يرى شاشتك (شخص بجانبك، مشاركة شاشة، RAT) يعرف اسم مستخدمك ويسهل عليه التصيد الموجه لك.\n"
                + "• كلمة السر تظهر كنقاط عند الكتابة لكن لوحة مفاتيح خبيثة أو حصين وصول قد يلتقط كل ضغطة.\n"
                + "• نافذة مقلدة تشبه بطاقة الملء التلقائي قد تخدعك لتدخل بياناتك فيها.\n\n"
                + "الحماية: لا تحفظ كلمة سر البنك في المتصفح، استعمل كلمة فريدة، وفعّل بصمة التطبيق إن وفرها البنك. بطاقة الملء الشرعية تأتي من نظام Android وإدارة كلمات Google؛ أي بطاقة من تطبيق غريب فوق بنكك هي خطر. الحارس يميّز بطاقة النظام الشرعية ولا ينبّه عليها وحدها، لكنه ينبّهك إن ظهرت مع سياق خطير (مكالمة جارية أو تحكم عن بعد)."));

        root.addView(head("ماذا يفعل الحارس لكل طريقة؟"));
        root.addView(body("• طلب رمز/PIN في رسالة: ينبّه فوراً (فحص إشعارات محلي).\n"
                + "• رابط مقلد: ينبّه قبل النقر إن قلّد نطاقاً رسمياً أو كان مختصراً مشبوهاً.\n"
                + "• نافذة فوق البنك: يرصدها وينسبها لصاحبها وينبّه بسببها.\n"
                + "• تحكم عن بعد قبل البنك: تنبيه تتابع خلال 5 دقائق.\n"
                + "• مكالمة + بنك مفتوح: تنبيه سياقي (بإذن الهاتف).\n"
                + "• لوحة مفاتيح غريبة: تنبيه عند فتح البنك بها.\n"
                + "• تطبيق مقلد: فحص توقيع الرسمي في صفحة الفحص.\n"
                + "• SIM swap / SS7 / خوادم: لا يدّعي كشفها — خارج قدرة أي تطبيق مستقل، مذكورة هنا للصدق."));

        root.addView(head("نصائح ذهبية"));
        root.addView(body("1) لا تشارك OTP أو PIN أو كلمة سر مع أي كان، مهما بدا رسمياً — بريد الجزائر والقضاء لا يطلبانها بالهاتف أبداً.\n"
                + "2) حمّل BaridiMob وECCP من Play Store فقط، ولا «تحديث» عبر رابط رسالة.\n"
                + "3) عند الشك: أوقف الخدمة مؤقتاً من الشباك الآلي، غيّر الرقم المرتبط، بلّغ الأمن، واتصل بـ1530.\n"
                + "4) لا تشارك شاشتك أبداً مع «دعم» يطلب التحكم عن بعد.\n"
                + "5) احذف أي خدمة وصول ولوحة مفاتيح أو تطبيق لا تعرفه — راجع فحص الحارس دورياً.\n"
                + "6) أخفِ معاينة الرسائل على شاشة القفل من إعدادات الإشعارات.\n"
                + "7) كلمة فريدة لكل حساب مالي، ولا تحفظ كلمة سر البنك في المتصفح.\n"
                + "8) حدّث هاتفك وتطبيقاتك دائماً، وتجنب APK من خارج المتجر.\n"
                + "9) عند تبديل الشريحة أو فقدان الشبكة فجأة راقب حسابك فوراً وأبلغ مشغّلك.\n"
                + "10) تأكد أنك دافع أم قابض قبل أي دفع QR — «استلم جائزتك» أسلوب خداع معروف."));

        setContentView(sv);
    }
}
