package app.sigmaney.finance;

import android.app.Notification;
import android.content.ComponentName;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Parcelable;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import org.json.JSONArray;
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
        "ru.sberbankmobile_alpha",
        "com.idamob.tinkoff.android",
        "com.tbank.app",
        "ru.tbank.app",
        "ru.tinkoff.mb.android",
        "ru.alfabank.mobile.android",
        "ru.alfabank.oavdo.amc",
        "ru.vtb24.mobilebanking.android",
        "ru.vtb.mobilebanking.android",
        "ru.ozon.fintech.finance",
        "com.yandex.bank",
        "ru.yandex.bank",
        "com.yandex.pay",
        "ru.yandex.pay",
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
        "ru.unicredit.android",
        "ru.yoo.money"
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

    /**
     * Добавленная функция расширенного чтения push-уведомлений (v3.5):
     * извлекает EXTRA_TITLE_BIG, EXTRA_TITLE, EXTRA_BIG_TEXT, EXTRA_TEXT,
     * EXTRA_SUB_TEXT, EXTRA_TEXT_LINES, EXTRA_MESSAGES (MessagingStyle),
     * tickerText и реальное имя приложения (appName), а также распознаёт
     * переводы, пополнения, возвраты, кэшбэк и новые пакеты банков.
     */
    private JSONObject readPushNotificationEnhanced(StatusBarNotification sbn, String pkg, Notification n, Bundle extras) {
        CharSequence titleBigCs = extras.getCharSequence(Notification.EXTRA_TITLE_BIG);
        CharSequence titleCs = extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence subCs = extras.getCharSequence(Notification.EXTRA_SUB_TEXT);

        String title = (titleBigCs != null && titleBigCs.length() > 0)
            ? titleBigCs.toString().trim()
            : (titleCs != null ? titleCs.toString().trim() : "");
        String subText = subCs != null ? subCs.toString().trim() : "";
        String text = extractFullText(n, extras);

        JSONArray extraLinesArr = new JSONArray();
        CharSequence[] lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
        if (lines != null) {
            for (CharSequence line : lines) {
                if (line != null) {
                    String s = line.toString().trim();
                    if (!s.isEmpty() && !text.contains(s)) {
                        extraLinesArr.put(s);
                    }
                }
            }
        }
        Parcelable[] messages = extras.getParcelableArray(Notification.EXTRA_MESSAGES);
        if (messages != null) {
            for (Parcelable p : messages) {
                if (p instanceof Bundle) {
                    CharSequence msgText = ((Bundle) p).getCharSequence("text");
                    if (msgText != null) {
                        String s = msgText.toString().trim();
                        if (!s.isEmpty() && !text.contains(s)) {
                            extraLinesArr.put(s);
                        }
                    }
                }
            }
        }
        if (text.isEmpty() && extraLinesArr.length() > 0) {
            text = extraLinesArr.optString(extraLinesArr.length() - 1, "");
        }
        if (text.isEmpty() && title.isEmpty()) return null;

        String appName = "";
        try {
            PackageManager pm = getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            CharSequence label = pm.getApplicationLabel(ai);
            if (label != null) appName = label.toString().trim();
        } catch (Exception ignored) {}

        StringBuilder lowBuilder = new StringBuilder();
        lowBuilder.append(title).append(' ').append(text).append(' ').append(subText);
        for (int i = 0; i < extraLinesArr.length(); i++) {
            lowBuilder.append(' ').append(extraLinesArr.optString(i, ""));
        }
        String combinedLow = lowBuilder.toString().toLowerCase(Locale.ROOT);
        if (isOtpOrSecurityCode(combinedLow)) return null;

        String pkgLow = pkg.toLowerCase(Locale.ROOT);
        boolean isKnownBank = BANK_PACKAGES.contains(pkg)
            || pkgLow.contains("mirpay")
            || pkgLow.contains("sbpay")
            || pkgLow.contains("sberbank")
            || pkgLow.contains("tinkoff")
            || pkgLow.contains("tbank")
            || pkgLow.contains("alfabank")
            || pkgLow.contains("vtb")
            || pkgLow.contains("ozon.fintech")
            || pkgLow.contains("yandex.bank")
            || pkgLow.contains("yandex.pay")
            || pkgLow.contains("raiffeisen")
            || pkgLow.contains("gazprombank")
            || pkgLow.contains("sovcom")
            || pkgLow.contains("pochtabank")
            || pkgLow.contains("mts.bank")
            || pkgLow.contains("mts.money");

        boolean hasPaymentKeyword = combinedLow.contains("покупка")
            || combinedLow.contains("оплата")
            || combinedLow.contains("списание")
            || combinedLow.contains("списано")
            || combinedLow.contains("оплачено")
            || combinedLow.contains("перевод")
            || combinedLow.contains("переведено")
            || combinedLow.contains("пополнение")
            || combinedLow.contains("зачисление")
            || combinedLow.contains("поступление")
            || combinedLow.contains("возврат")
            || combinedLow.contains("кэшбэк")
            || combinedLow.contains("кешбэк")
            || combinedLow.contains("платёж")
            || combinedLow.contains("платеж")
            || combinedLow.contains("выдача")
            || combinedLow.contains("mir pay")
            || combinedLow.contains("мир пэй")
            || combinedLow.contains("₽")
            || combinedLow.contains(" руб")
            || combinedLow.contains("руб.")
            || combinedLow.contains(" rub");

        if (!isKnownBank && !hasPaymentKeyword) return null;

        try {
            JSONObject obj = new JSONObject();
            obj.put("channel", "push");
            obj.put("packageName", pkg);
            obj.put("appName", appName);
            obj.put("subText", subText);
            obj.put("sender", !title.isEmpty() ? title : (!appName.isEmpty() ? appName : pkg));
            obj.put("title", title);
            obj.put("text", text);
            if (extraLinesArr.length() > 0) {
                obj.put("extraLines", extraLinesArr);
            }
            obj.put("timestamp", sbn.getPostTime() > 0 ? sbn.getPostTime() : System.currentTimeMillis());
            return obj;
        } catch (Exception ignored) {
            return null;
        }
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

        JSONObject obj = readPushNotificationEnhanced(sbn, pkg, n, extras);
        if (obj == null) return;

        // ВСЕГДА сохраняем в очередь (не теряем события в фоне!), затем уведомляем активный WebView
        SigmaneyEventQueue.enqueue(getApplicationContext(), obj);
        SigmaneyAutoCapturePlugin.notifyQueueUpdated();
    }
}
