package app.sigmaney.finance;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Telephony;
import android.telephony.SmsMessage;
import org.json.JSONObject;
import java.util.Locale;

public class SigmaneySmsReceiver extends BroadcastReceiver {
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

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction())) {
            return;
        }
        try {
            SmsMessage[] messages = Telephony.Sms.Intents.getMessagesFromIntent(intent);
            if (messages == null || messages.length == 0) return;

            String sender = messages[0].getDisplayOriginatingAddress();
            if (sender == null) sender = "";
            StringBuilder bodyBuilder = new StringBuilder();
            long ts = messages[0].getTimestampMillis();
            for (SmsMessage msg : messages) {
                if (msg != null && msg.getDisplayMessageBody() != null) {
                    bodyBuilder.append(msg.getDisplayMessageBody());
                }
            }
            String body = bodyBuilder.toString().trim();
            if (body.isEmpty()) return;

            String low = (sender + " " + body).toLowerCase(Locale.ROOT);
            if (isOtpOrSecurityCode(low)) return;

            boolean looksLikeBank = sender.equals("900")
                || sender.equals("1000")
                || low.contains("t-bank") || low.contains("tinkoff") || low.contains("т-банк")
                || low.contains("alfa") || low.contains("альфа")
                || low.contains("vtb") || low.contains("втб")
                || low.contains("sber") || low.contains("сбер")
                || low.contains("raiffeisen") || low.contains("gpb")
                || low.contains("ozon") || low.contains("sovcom")
                || low.contains("покупка") || low.contains("оплата") || low.contains("списание")
                || low.contains("списано") || low.contains("оплачено") || low.contains("перевод")
                || low.contains("пополнение") || low.contains("зачисление") || low.contains("озон")
                || low.contains("₽") || low.contains(" руб") || low.contains(" rub");

            if (!looksLikeBank) return;

            JSONObject obj = new JSONObject();
            obj.put("channel", "sms");
            obj.put("packageName", "android.sms");
            obj.put("sender", sender);
            obj.put("title", sender);
            obj.put("text", body);
            obj.put("timestamp", ts > 0 ? ts : System.currentTimeMillis());

            // ВСЕГДА сохраняем в очередь, затем уведомляем активный WebView
            SigmaneyEventQueue.enqueue(context.getApplicationContext(), obj);
            SigmaneyAutoCapturePlugin.notifyQueueUpdated();
        } catch (Exception ignored) {}
    }
}
