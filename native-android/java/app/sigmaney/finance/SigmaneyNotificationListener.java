package app.sigmaney.finance;

import android.app.Notification;
import android.content.ComponentName;
import android.os.Build;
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
        // Mir Pay & СБПэй
        "ru.nspk.mirpay",
        "ru.nspk.sbpay",
        // Крупнейшие банки РФ
        "ru.sberbankmobile",
        "ru.sberbank.sdbol",
        "com.idamob.tinkoff.android",
        "com.tbank.app",
        "ru.alfabank.mobile.android",
        "ru.vtb24.mobilebanking.android",
        "ru.vtb.mobilebanking.android",
        "ru.ozon.fintech.finance",
        "com.yandex.bank",
        "ru.yandex.bank",
        "ru.raiffeisennews",
        "ru.gazprombank.android.mobilebank.app",
        "ru.sovcomcard.halva.v1",
        "ru.mts.bank",
        "ru.mts.money",
        "ru.letobank.Prometheus",
        "ru.pochtabank.dbo",
        "ru.rosbank.android",
        "com.openbank",
        "ru.psbank.mobile",
        "com.bifit.mobile.private.uralsib",
        "ru.mkb.mobile",
        "ru.otpbank.mobile",
        "ru.rshb.dbo",
        "ru.akbars.mobile",
        "ru.bspb",
        "ru.homecredit.mycredit",
        "ru.unicredit.android"
    ));

    private static boolean isOtpOrSecurityCode(String low) {
        return low.contains("код подтвержден")
            || low.contains("код доступа")
            || low.contains("код входа")
            || low.contains("код операц")
            || low.contains("никому не сообщайте")
            || low.contains("одноразовый пароль")
            || low.contains("пароль для входа")
            || low.contains("verification code")
            || low.contains(" otp ");
    }

    private static String extractFullText(Notification n, Bundle extras) {
        StringBuilder sb = new StringBuilder();
        CharSequence bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
        CharSequence text = extras.getCharSequence(Notification.EXTRA_TEXT);
        CharSequence subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT);
        CharSequence[] lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);

        if (bigText != null && bigText.length() > 0) {
            sb.append(bigText);
        } else if (text != null && text.length() > 0) {
            sb.append(text);
        }
        if (lines != null && lines.length > 0) {
            for (CharSequence line : lines) {
                if (line != null && line.length() > 0) {
                    if (sb.length() > 0) sb.append(" • ");
                    sb.append(line);
                }
            }
        }
        if (subText != null && subText.length() > 0) {
            String subStr = subText.toString().trim();
            if (!subStr.isEmpty() && !sb.toString().contains(subStr)) {
                if (sb.length() > 0) sb.append(" • ");
                sb.append(subStr);
            }
        }
        if (sb.length() == 0 && n.tickerText != null) {
            sb.append(n.tickerText);
        }
        return sb.toString().trim();
    }

    @Override
    public void onListenerDisconnected() {
        super.onListenerDisconnected();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                requestRebind(new ComponentName(this, SigmaneyNotificationListener.class));
            } catch (Exception ignored) {}
        }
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
        String title = titleCs != null ? titleCs.toString().trim() : "";
        String text = extractFullText(n, extras);
        if (text.isEmpty() && title.isEmpty()) return;

        String combinedLow = (title + " " + text).toLowerCase(Locale.ROOT);
        if (isOtpOrSecurityCode(combinedLow)) return;

        boolean isKnownBank = BANK_PACKAGES.contains(pkg)
            || pkg.toLowerCase(Locale.ROOT).contains("mirpay")
            || pkg.toLowerCase(Locale.ROOT).contains("sberbank")
            || pkg.toLowerCase(Locale.ROOT).contains("tinkoff")
            || pkg.toLowerCase(Locale.ROOT).contains("alfabank")
            || pkg.toLowerCase(Locale.ROOT).contains("vtb");

        boolean hasPaymentKeyword = combinedLow.contains("покупка")
            || combinedLow.contains("оплата")
            || combinedLow.contains("списание")
            || combinedLow.contains("списано")
            || combinedLow.contains("оплачено")
            || combinedLow.contains("mir pay")
            || combinedLow.contains("мир пэй")
            || combinedLow.contains("₽")
            || combinedLow.contains(" руб")
            || combinedLow.contains(" rub");

        if (!isKnownBank && !hasPaymentKeyword) return;

        try {
            JSONObject obj = new JSONObject();
            obj.put("channel", "push");
            obj.put("packageName", pkg);
            obj.put("sender", title);
            obj.put("title", title);
            obj.put("text", text);
            obj.put("timestamp", sbn.getPostTime() > 0 ? sbn.getPostTime() : System.currentTimeMillis());

            // ВСЕГДА сохраняем в очередь (не теряем события в фоне!), затем уведомляем активный WebView
            SigmaneyEventQueue.enqueue(getApplicationContext(), obj);
            SigmaneyAutoCapturePlugin.notifyQueueUpdated();
        } catch (Exception ignored) {}
    }
}
