package app.sigmaney.finance;

import android.app.Notification;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import org.json.JSONObject;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public class SigmaneyNotificationListener extends NotificationListenerService {
    private static final Set<String> BANK_PACKAGES = new HashSet<>(Arrays.asList(
        "ru.sberbankmobile",
        "com.idamob.tinkoff.android",
        "ru.alfabank.mobile.android",
        "ru.vtb24.mobilebanking.android",
        "ru.ozon.fintech.finance",
        "com.yandex.bank",
        "ru.raiffeisennews",
        "ru.gazprombank.android.mobilebank.app",
        "ru.sovcomcard.halva.v1",
        "ru.mts.bank",
        "ru.letobank.Prometheus",
        "ru.rosbank.android",
        "com.openbank",
        "ru.psbank.mobile"
    ));

    private static boolean isOtpOrSecurityCode(String low) {
        return low.contains("код подтвержден")
            || low.contains("код доступа")
            || low.contains("код входа")
            || low.contains("никому не сообщайте")
            || low.contains("одноразовый пароль")
            || low.contains("пароль для входа")
            || low.contains("verification code")
            || low.contains(" otp ");
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null) return;
        String pkg = sbn.getPackageName();
        if (pkg == null || pkg.equals(getPackageName())) return;

        Notification n = sbn.getNotification();
        if (n == null) return;
        if ((n.flags & Notification.FLAG_ONGOING_EVENT) != 0) return;
        if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;

        Bundle extras = n.extras;
        if (extras == null) return;

        CharSequence titleCs = extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence textCs = extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if (textCs == null || textCs.length() == 0) {
            textCs = extras.getCharSequence(Notification.EXTRA_TEXT);
        }
        String title = titleCs != null ? titleCs.toString().trim() : "";
        String text = textCs != null ? textCs.toString().trim() : "";
        if (text.isEmpty() && title.isEmpty()) return;

        String combinedLow = (title + " " + text).toLowerCase(Locale.ROOT);
        if (isOtpOrSecurityCode(combinedLow)) return;

        boolean isKnownBank = BANK_PACKAGES.contains(pkg);
        boolean hasPaymentKeyword = combinedLow.contains("покупка")
            || combinedLow.contains("оплата")
            || combinedLow.contains("списание")
            || combinedLow.contains("списано");

        if (!isKnownBank && !hasPaymentKeyword) return;

        try {
            JSONObject obj = new JSONObject();
            obj.put("channel", "push");
            obj.put("packageName", pkg);
            obj.put("sender", title);
            obj.put("title", title);
            obj.put("text", text);
            obj.put("timestamp", sbn.getPostTime() > 0 ? sbn.getPostTime() : System.currentTimeMillis());

            if (!SigmaneyAutoCapturePlugin.dispatchLiveEvent(obj)) {
                SigmaneyEventQueue.enqueue(getApplicationContext(), obj);
            }
        } catch (Exception ignored) {}
    }
}
