package app.sigmaney.finance;

import android.app.Notification;
import android.app.Person;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Parcelable;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.RemoteViews;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class SigmaneyNotificationListener extends NotificationListenerService {
    private static volatile SigmaneyNotificationListener activeListener;

    private static final Set<String> BANK_PACKAGES = new HashSet<>(Arrays.asList(
        // Платёжные приложения (не банки: Mir Pay, СБПэй)
        "ru.nspk.mirpay",
        "ru.nspk.sbpay",
        // Крупнейшие банки РФ
        "ru.sberbankmobile",
        "ru.sberbank.sdbol",
        "ru.sberbankmobile_alpha",
        "com.idamob.tinkoff.android",
        "com.tbank.app",
        "ru.tbank.app",
        "com.tbank.android",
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

    public static boolean isConnected() {
        return activeListener != null;
    }

    public static void requestServiceRebind(Context ctx) {
        if (ctx == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return;
        try {
            NotificationListenerService.requestRebind(
                new ComponentName(ctx.getApplicationContext(), SigmaneyNotificationListener.class)
            );
        } catch (Throwable ignored) {}
    }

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

    private static String clip(String s, int maxLen) {
        if (s == null) return "";
        String clean = s.replace('\n', ' ').replace('\r', ' ').trim();
        return clean.length() > maxLen ? clean.substring(0, maxLen) + "…" : clean;
    }

    private static boolean isKnownFinancialPackage(String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        if (BANK_PACKAGES.contains(pkg)) return true;
        String pkgLow = pkg.toLowerCase(Locale.ROOT);
        return pkgLow.contains("mirpay")
            || pkgLow.contains("sbpay")
            || pkgLow.contains("sberbank")
            || pkgLow.contains("tinkoff")
            || pkgLow.contains("tbank")
            || pkgLow.contains("idamob")
            || pkgLow.contains("tcsbank")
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
    }

    private static String extractFullText(Notification n, Bundle extras) {
        StringBuilder sb = new StringBuilder();
        if (extras != null) {
            CharSequence bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
            CharSequence text = extras.getCharSequence(Notification.EXTRA_TEXT);
            CharSequence subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT);
            CharSequence summaryText = extras.getCharSequence("android.summaryText");
            CharSequence infoText = extras.getCharSequence("android.infoText");
            CharSequence[] lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);

            if (bigText != null && bigText.length() > 0) {
                sb.append(bigText);
            }
            if (text != null && text.length() > 0) {
                String tStr = text.toString().trim();
                if (!tStr.isEmpty() && !sb.toString().contains(tStr)) {
                    if (sb.length() > 0) sb.append(" • ");
                    sb.append(tStr);
                }
            }
            if (lines != null && lines.length > 0) {
                for (CharSequence line : lines) {
                    if (line != null && line.length() > 0) {
                        String lStr = line.toString().trim();
                        if (!lStr.isEmpty() && !sb.toString().contains(lStr)) {
                            if (sb.length() > 0) sb.append(" • ");
                            sb.append(lStr);
                        }
                    }
                }
            }
            CharSequence[] extraTexts = new CharSequence[] { subText, summaryText, infoText };
            for (CharSequence cs : extraTexts) {
                if (cs != null && cs.length() > 0) {
                    String s = cs.toString().trim();
                    if (!s.isEmpty() && !sb.toString().contains(s)) {
                        if (sb.length() > 0) sb.append(" • ");
                        sb.append(s);
                    }
                }
            }
        }
        if (sb.length() == 0 && n.tickerText != null) {
            sb.append(n.tickerText);
        }
        return sb.toString().trim();
    }

    @SuppressWarnings("deprecation")
    private List<String> extractTextFromRemoteViews(String pkg, Notification n) {
        List<String> out = new ArrayList<>();
        try {
            RemoteViews rv = n.bigContentView != null ? n.bigContentView : n.contentView;
            if (rv == null) return out;
            Context remoteCtx = getApplicationContext();
            try {
                remoteCtx = createPackageContext(pkg, Context.CONTEXT_IGNORE_SECURITY);
            } catch (Throwable ignored) {}
            FrameLayout container = new FrameLayout(remoteCtx);
            View view = rv.apply(remoteCtx, container);
            collectTextViews(view, out);
        } catch (Throwable ignored) {}
        return out;
    }

    private void collectTextViews(View view, List<String> out) {
        if (view == null) return;
        if (view instanceof TextView) {
            CharSequence cs = ((TextView) view).getText();
            if (cs != null) {
                String s = cs.toString().trim();
                if (!s.isEmpty() && !out.contains(s)) {
                    out.add(s);
                }
            }
        } else if (view instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) view;
            for (int i = 0; i < vg.getChildCount(); i++) {
                collectTextViews(vg.getChildAt(i), out);
            }
        }
    }

    /**
     * Расширенное чтение push-уведомлений (v3.7):
     * - Читает стандартные extras, MessagingStyle (включая android.app.Person), InboxStyle,
     *   tickerText и кастомные RemoteViews с правильным createPackageContext(pkg).
     * - Пишет диагностику в кольцевой буфер даже при раннем отклонении банковского push.
     * - Не блокирует живые события (onNotificationPosted) через seen_sbn_keys.
     */
    private JSONObject readPushNotificationEnhanced(StatusBarNotification sbn, String pkg, Notification n, boolean isActiveScan) {
        Bundle extras = n.extras;
        boolean isKnownBank = isKnownFinancialPackage(pkg);
        String title = "";
        String subText = "";
        JSONArray extraLinesArr = new JSONArray();

        if (extras != null) {
            CharSequence titleBigCs = extras.getCharSequence(Notification.EXTRA_TITLE_BIG);
            CharSequence titleCs = extras.getCharSequence(Notification.EXTRA_TITLE);
            CharSequence convTitleCs = extras.getCharSequence("android.conversationTitle");
            CharSequence subCs = extras.getCharSequence(Notification.EXTRA_SUB_TEXT);

            if (titleBigCs != null && titleBigCs.length() > 0) {
                title = titleBigCs.toString().trim();
            } else if (titleCs != null && titleCs.length() > 0) {
                title = titleCs.toString().trim();
            } else if (convTitleCs != null && convTitleCs.length() > 0) {
                title = convTitleCs.toString().trim();
            }
            if (subCs != null) subText = subCs.toString().trim();
        }

        String text = extractFullText(n, extras);

        if (extras != null) {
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
            Parcelable[] messages = extras.getParcelableArray("android.messages");
            if (messages != null) {
                for (Parcelable p : messages) {
                    if (p instanceof Bundle) {
                        Bundle mb = (Bundle) p;
                        CharSequence msgText = mb.getCharSequence("text");
                        if (msgText != null) {
                            String s = msgText.toString().trim();
                            if (!s.isEmpty() && !text.contains(s)) {
                                extraLinesArr.put(s);
                            }
                        }
                        if (title.isEmpty()) {
                            CharSequence msgSender = mb.getCharSequence("sender");
                            if (msgSender != null && msgSender.length() > 0) {
                                title = msgSender.toString().trim();
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                                Parcelable sp = mb.getParcelable("sender_person");
                                if (sp instanceof Person) {
                                    CharSequence pn = ((Person) sp).getName();
                                    if (pn != null && pn.length() > 0) {
                                        title = pn.toString().trim();
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Резерв для кастомных RemoteViews с контекстом исходного пакета (фикс Resources.NotFoundException)
        if (text.isEmpty() && extraLinesArr.length() == 0) {
            List<String> rvTexts = extractTextFromRemoteViews(pkg, n);
            for (String s : rvTexts) {
                if (title.isEmpty()) {
                    title = s;
                } else if (!s.equals(title)) {
                    extraLinesArr.put(s);
                }
            }
        }

        if (text.isEmpty() && extraLinesArr.length() > 0) {
            StringBuilder fb = new StringBuilder();
            for (int i = 0; i < extraLinesArr.length(); i++) {
                String s = extraLinesArr.optString(i, "");
                if (!s.isEmpty()) {
                    if (fb.length() > 0) fb.append(". ");
                    fb.append(s);
                }
            }
            text = fb.toString();
        }
        if (text.isEmpty() && title.isEmpty()) {
            if (isKnownBank && !isActiveScan) {
                SigmaneyEventQueue.appendDebugLog(getApplicationContext(),
                    pkg + " | SKIP:empty_text | flags=" + n.flags);
            }
            return null;
        }

        boolean isGroupSummary = (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0;
        StringBuilder lowBuilder = new StringBuilder();
        lowBuilder.append(title).append(' ').append(text).append(' ').append(subText);
        for (int i = 0; i < extraLinesArr.length(); i++) {
            lowBuilder.append(' ').append(extraLinesArr.optString(i, ""));
        }
        String combinedLow = lowBuilder.toString().toLowerCase(Locale.ROOT);

        if (isGroupSummary && !combinedLow.contains("₽") && !combinedLow.contains(" руб") && !combinedLow.contains(" rub")) {
            if (isKnownBank && !isActiveScan) {
                SigmaneyEventQueue.appendDebugLog(getApplicationContext(),
                    pkg + " | SKIP:group_summary | " + clip(title, 20));
            }
            return null;
        }
        if (isOtpOrSecurityCode(combinedLow)) {
            if (isKnownBank && !isActiveScan) {
                SigmaneyEventQueue.appendDebugLog(getApplicationContext(),
                    pkg + " | SKIP:otp | " + clip(title, 20));
            }
            return null;
        }

        String appName = "";
        try {
            PackageManager pm = getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            CharSequence label = pm.getApplicationLabel(ai);
            if (label != null) appName = label.toString().trim();
        } catch (Exception ignored) {}

        boolean hasPaymentKeyword = combinedLow.contains("покупка")
            || combinedLow.contains("покупки")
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
            || combinedLow.contains("сумма")
            || combinedLow.contains("mir pay")
            || combinedLow.contains("мир пэй")
            || combinedLow.contains("карта mir")
            || combinedLow.contains("₽")
            || combinedLow.contains(" руб")
            || combinedLow.contains("руб.")
            || combinedLow.contains("р.")
            || combinedLow.contains(" rub");

        if (!isKnownBank && !hasPaymentKeyword) return null;

        long postTime = sbn.getPostTime() > 0 ? sbn.getPostTime() : System.currentTimeMillis();
        String sbnKey = sbn.getKey() != null ? sbn.getKey() : pkg;
        String fingerprint = sbnKey + "|" + postTime + "|" + (title + "|" + text).hashCode();

        // При повторном сканировании шторки не дублируем уже поставленные уведомления;
        // для живого onNotificationPosted всегда записываем отпечаток и ставим в очередь.
        boolean isNew = SigmaneyEventQueue.markSbnIfNew(getApplicationContext(), fingerprint);
        if (isActiveScan && !isNew) {
            return null;
        }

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
            obj.put("timestamp", postTime);
            SigmaneyEventQueue.appendDebugLog(getApplicationContext(),
                pkg + " | OK | " + clip(title, 20) + " | " + clip(text, 34));
            return obj;
        } catch (Exception ignored) {
            return null;
        }
    }

    private void processSbn(StatusBarNotification sbn, boolean isActiveScan) {
        if (sbn == null) return;
        String pkg = sbn.getPackageName();
        if (pkg == null || pkg.equals(getPackageName())) return;

        Notification n = sbn.getNotification();
        if (n == null) return;
        if ((n.flags & Notification.FLAG_ONGOING_EVENT) != 0) {
            if (isKnownFinancialPackage(pkg) && !isActiveScan) {
                SigmaneyEventQueue.appendDebugLog(getApplicationContext(), pkg + " | SKIP:ongoing");
            }
            return;
        }

        JSONObject obj = readPushNotificationEnhanced(sbn, pkg, n, isActiveScan);
        if (obj == null) return;

        // ВСЕГДА сохраняем в очередь (не теряем события в фоне!), затем уведомляем активный WebView
        SigmaneyEventQueue.enqueue(getApplicationContext(), obj);
        SigmaneyAutoCapturePlugin.notifyQueueUpdated();
    }

    public static void scanActiveNow() {
        SigmaneyNotificationListener inst = activeListener;
        if (inst == null) return;
        try {
            StatusBarNotification[] active = inst.getActiveNotifications();
            if (active == null) return;
            for (StatusBarNotification sbn : active) {
                inst.processSbn(sbn, true);
            }
        } catch (Throwable ignored) {}
    }

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        activeListener = this;
        SigmaneyEventQueue.appendDebugLog(getApplicationContext(), "Listener connected");
        scanActiveNow();
    }

    @Override
    public void onListenerDisconnected() {
        if (activeListener == this) {
            activeListener = null;
        }
        super.onListenerDisconnected();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                requestRebind(new ComponentName(this, SigmaneyNotificationListener.class));
            } catch (Exception ignored) {}
        }
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        activeListener = this;
        processSbn(sbn, false);
    }
}
