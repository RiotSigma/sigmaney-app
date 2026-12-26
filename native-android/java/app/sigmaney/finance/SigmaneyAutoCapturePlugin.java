package app.sigmaney.finance;

import android.Manifest;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.provider.Settings;
import androidx.core.content.ContextCompat;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;
import org.json.JSONArray;

@CapacitorPlugin(
    name = "SigmaneyAutoCapture",
    permissions = {
        @Permission(alias = "camera", strings = { Manifest.permission.CAMERA }),
        @Permission(alias = "sms", strings = { Manifest.permission.RECEIVE_SMS })
    }
)
public class SigmaneyAutoCapturePlugin extends Plugin {
    private static volatile SigmaneyAutoCapturePlugin activeInstance;
    private static volatile boolean isForeground = false;

    @Override
    public void load() {
        super.load();
        activeInstance = this;
        isForeground = true;
    }

    @Override
    protected void handleOnResume() {
        super.handleOnResume();
        activeInstance = this;
        isForeground = true;
        if (isNotificationAccessGranted() && !SigmaneyNotificationListener.isConnected()) {
            SigmaneyNotificationListener.requestServiceRebind(getContext());
        }
        notifyQueueUpdated();
    }

    @Override
    protected void handleOnPause() {
        isForeground = false;
        super.handleOnPause();
    }

    @Override
    protected void handleOnDestroy() {
        isForeground = false;
        if (activeInstance == this) {
            activeInstance = null;
        }
        super.handleOnDestroy();
    }

    /**
     * Уведомляет JS о том, что в нативной очереди появились новые события.
     * Событие уже гарантированно сохранено в SigmaneyEventQueue, поэтому
     * даже если WebView в фоне или приостановлен, ничего не потеряется.
     */
    public static void notifyQueueUpdated() {
        SigmaneyAutoCapturePlugin inst = activeInstance;
        if (inst == null || !isForeground || inst.getBridge() == null) return;
        try {
            int pending = SigmaneyEventQueue.count(inst.getContext());
            if (pending <= 0) return;
            JSObject payload = new JSObject();
            payload.put("pendingCount", pending);
            inst.notifyListeners("paymentQueueUpdated", payload, false);
        } catch (Exception ignored) {}
    }

    private boolean isNotificationAccessGranted() {
        try {
            String flat = Settings.Secure.getString(getContext().getContentResolver(), "enabled_notification_listeners");
            if (flat == null || flat.isEmpty()) return false;
            ComponentName cn = new ComponentName(getContext(), SigmaneyNotificationListener.class);
            return flat.contains(cn.flattenToString()) || flat.contains(getContext().getPackageName());
        } catch (Exception e) {
            return false;
        }
    }

    @PluginMethod
    public void getStatus(PluginCall call) {
        boolean cam = ContextCompat.checkSelfPermission(getContext(), Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
        boolean sms = ContextCompat.checkSelfPermission(getContext(), Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED;
        boolean notif = isNotificationAccessGranted();
        boolean connected = SigmaneyNotificationListener.isConnected();
        if (notif && !connected) {
            SigmaneyNotificationListener.requestServiceRebind(getContext());
        }

        JSObject ret = new JSObject();
        ret.put("isNative", true);
        ret.put("platform", "android");
        ret.put("cameraGranted", cam);
        ret.put("notificationAccessGranted", notif);
        ret.put("listenerConnected", connected);
        ret.put("smsGranted", sms);
        ret.put("pendingCount", SigmaneyEventQueue.count(getContext()));
        call.resolve(ret);
    }

    @PluginMethod
    public void requestCameraPermission(PluginCall call) {
        if (getPermissionState("camera") == PermissionState.GRANTED) {
            JSObject ret = new JSObject();
            ret.put("granted", true);
            call.resolve(ret);
            return;
        }
        requestPermissionForAlias("camera", call, "cameraPermCallback");
    }

    @PermissionCallback
    private void cameraPermCallback(PluginCall call) {
        JSObject ret = new JSObject();
        ret.put("granted", getPermissionState("camera") == PermissionState.GRANTED);
        call.resolve(ret);
    }

    @PluginMethod
    public void requestSmsPermission(PluginCall call) {
        if (getPermissionState("sms") == PermissionState.GRANTED) {
            JSObject ret = new JSObject();
            ret.put("granted", true);
            call.resolve(ret);
            return;
        }
        requestPermissionForAlias("sms", call, "smsPermCallback");
    }

    @PermissionCallback
    private void smsPermCallback(PluginCall call) {
        JSObject ret = new JSObject();
        ret.put("granted", getPermissionState("sms") == PermissionState.GRANTED);
        call.resolve(ret);
    }

    @PluginMethod
    public void openNotificationListenerSettings(PluginCall call) {
        try {
            Intent intent = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(intent);
            call.resolve();
        } catch (Exception e) {
            call.reject("Cannot open notification settings: " + e.getMessage());
        }
    }

    @PluginMethod
    public void openAppSettings(PluginCall call) {
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.fromParts("package", getContext().getPackageName(), null));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(intent);
            call.resolve();
        } catch (Exception e) {
            call.reject("Cannot open app settings: " + e.getMessage());
        }
    }

    @PluginMethod
    public void drainPendingEvents(PluginCall call) {
        if (isNotificationAccessGranted() && !SigmaneyNotificationListener.isConnected()) {
            SigmaneyNotificationListener.requestServiceRebind(getContext());
        }
        SigmaneyNotificationListener.scanActiveNow();
        JSONArray drained = SigmaneyEventQueue.drain(getContext());
        JSArray jsArr = new JSArray();
        for (int i = 0; i < drained.length(); i++) {
            jsArr.put(drained.opt(i));
        }
        JSObject ret = new JSObject();
        ret.put("events", jsArr);
        ret.put("listenerConnected", SigmaneyNotificationListener.isConnected());
        ret.put("debugLog", SigmaneyEventQueue.getDebugLog(getContext()));
        call.resolve(ret);
    }
}
