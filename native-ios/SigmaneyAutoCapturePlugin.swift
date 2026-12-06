import Foundation
import AVFoundation
import UIKit
import Capacitor

@objc(SigmaneyAutoCapturePlugin)
public class SigmaneyAutoCapturePlugin: CAPPlugin, CAPBridgedPlugin {
    public let identifier = "SigmaneyAutoCapturePlugin"
    public let jsName = "SigmaneyAutoCapture"
    public let pluginMethods: [CAPPluginMethod] = [
        CAPPluginMethod(name: "getStatus", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "requestCameraPermission", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "requestSmsPermission", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "openNotificationListenerSettings", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "openAppSettings", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "drainPendingEvents", returnType: CAPPluginReturnPromise)
    ]

    private let queueKey = "sigmaney_ios_pending_events_json"

    @objc func getStatus(_ call: CAPPluginCall) {
        let camAuth = AVCaptureDevice.authorizationStatus(for: .video) == .authorized
        let count = loadQueue().count
        call.resolve([
            "isNative": true,
            "platform": "ios",
            "cameraGranted": camAuth,
            "notificationAccessGranted": false,
            "smsGranted": false,
            "pendingCount": count
        ])
    }

    @objc func requestCameraPermission(_ call: CAPPluginCall) {
        let status = AVCaptureDevice.authorizationStatus(for: .video)
        if status == .authorized {
            call.resolve(["granted": true])
            return
        }
        AVCaptureDevice.requestAccess(for: .video) { granted in
            DispatchQueue.main.async {
                call.resolve(["granted": granted])
            }
        }
    }

    @objc func requestSmsPermission(_ call: CAPPluginCall) {
        // iOS не предоставляет приложениям доступ к чтению входящих СМС.
        // Используйте автоматизацию Apple Shortcuts -> sigmaney://add?amount=...&store=...
        call.resolve(["granted": false, "unsupportedOnIos": true])
    }

    @objc func openNotificationListenerSettings(_ call: CAPPluginCall) {
        // На iOS системный перехват push других приложений запрещён политикой Apple.
        openAppSettings(call)
    }

    @objc func openAppSettings(_ call: CAPPluginCall) {
        DispatchQueue.main.async {
            if let url = URL(string: UIApplication.openSettingsURLString), UIApplication.shared.canOpenURL(url) {
                UIApplication.shared.open(url, options: [:], completionHandler: nil)
            }
            call.resolve()
        }
    }

    @objc func drainPendingEvents(_ call: CAPPluginCall) {
        let events = loadQueue()
        UserDefaults.standard.set("[]", forKey: queueKey)
        call.resolve(["events": events])
    }

    private func loadQueue() -> [[String: Any]] {
        guard let raw = UserDefaults.standard.string(forKey: queueKey),
              let data = raw.data(using: .utf8),
              let arr = try? JSONSerialization.jsonObject(with: data) as? [[String: Any]] else {
            return []
        }
        return arr
    }
}
