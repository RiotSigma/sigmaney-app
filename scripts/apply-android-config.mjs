import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();
const androidRes = path.join(root, 'android', 'app', 'src', 'main', 'res');
const androidJava = path.join(root, 'android', 'app', 'src', 'main', 'java', 'app', 'sigmaney', 'finance');
const manifestPath = path.join(root, 'android', 'app', 'src', 'main', 'AndroidManifest.xml');
const buildGradlePath = path.join(root, 'android', 'app', 'build.gradle');

function copyDirRecursive(src, dest) {
  if (!fs.existsSync(src)) return;
  fs.mkdirSync(dest, { recursive: true });
  for (const entry of fs.readdirSync(src, { withFileTypes: true })) {
    const s = path.join(src, entry.name);
    const d = path.join(dest, entry.name);
    if (entry.isDirectory()) {
      copyDirRecursive(s, d);
    } else {
      fs.copyFileSync(s, d);
    }
  }
}

// 1. Replace default Capacitor icons with Sigmaney registration-screen Σ₽ gradient icons
if (fs.existsSync(androidRes)) {
  for (const entry of fs.readdirSync(androidRes)) {
    if (entry.startsWith('mipmap-') || entry.startsWith('drawable-')) {
      const dirPath = path.join(androidRes, entry);
      if (!fs.statSync(dirPath).isDirectory()) continue;
      for (const file of fs.readdirSync(dirPath)) {
        if (file.startsWith('ic_launcher')) {
          fs.rmSync(path.join(dirPath, file), { force: true });
        }
      }
    }
  }
  copyDirRecursive(path.join(root, 'resources', 'android-icons'), androidRes);
  console.log('[Sigmaney] Applied registration-screen Σ₽ gradient launcher icons');

  // 1b. Copy strict HTTPS-only network_security_config.xml
  const srcXml = path.join(root, 'resources', 'android-xml');
  if (fs.existsSync(srcXml)) {
    copyDirRecursive(srcXml, path.join(androidRes, 'xml'));
    console.log('[Sigmaney] Applied HTTPS-only network_security_config.xml');
  }
}

// 2. Copy native Java classes (MainActivity + Camera WebChromeClient + NotificationListener + SmsReceiver + Plugin)
const srcJava = path.join(root, 'native-android', 'java', 'app', 'sigmaney', 'finance');
copyDirRecursive(srcJava, androidJava);
console.log('[Sigmaney] Copied native Android Java classes');

// 3. Patch AndroidManifest.xml (hardened for Google Play Protect while preserving Push + SMS + Camera)
if (fs.existsSync(manifestPath)) {
  let xml = fs.readFileSync(manifestPath, 'utf8');

  // Remove unused READ_SMS if present from older runs
  xml = xml.replace(/\s*<uses-permission android:name="android\.permission\.READ_SMS"\s*\/>/g, '');

  const permissions = [
    '<uses-permission android:name="android.permission.INTERNET" />',
    '<uses-permission android:name="android.permission.CAMERA" />',
    '<uses-permission android:name="android.permission.RECEIVE_SMS" />',
    '<uses-feature android:name="android.hardware.camera" android:required="false" />',
    '<uses-feature android:name="android.hardware.telephony" android:required="false" />'
  ];
  for (const perm of permissions) {
    if (!xml.includes(perm)) {
      xml = xml.replace('</manifest>', `    ${perm}\n</manifest>`);
    }
  }

  // Enforce strict HTTPS & disable cleartext / unencrypted ADB backups
  xml = xml.replace(/\s*android:usesCleartextTraffic="true"/g, '');
  if (!xml.includes('android:usesCleartextTraffic="false"')) {
    xml = xml.replace('<application', '<application\n        android:usesCleartextTraffic="false"');
  }
  if (!xml.includes('android:networkSecurityConfig=')) {
    xml = xml.replace('<application', '<application\n        android:networkSecurityConfig="@xml/network_security_config"');
  }
  if (xml.includes('android:allowBackup="true"')) {
    xml = xml.replace('android:allowBackup="true"', 'android:allowBackup="false"');
  } else if (!xml.includes('android:allowBackup=')) {
    xml = xml.replace('<application', '<application\n        android:allowBackup="false"');
  }

  // Standard priority (no priority="999") for SMS_RECEIVED to avoid SMS-hijacker heuristics
  const serviceBlock = `
        <service
            android:name=".SigmaneyNotificationListener"
            android:label="Sigmaney Автоучёт"
            android:exported="true"
            android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE">
            <intent-filter>
                <action android:name="android.service.notification.NotificationListenerService" />
            </intent-filter>
        </service>

        <receiver
            android:name=".SigmaneySmsReceiver"
            android:exported="true"
            android:permission="android.permission.BROADCAST_SMS">
            <intent-filter>
                <action android:name="android.provider.Telephony.SMS_RECEIVED" />
            </intent-filter>
        </receiver>
`;

  if (!xml.includes('SigmaneyNotificationListener')) {
    xml = xml.replace('</application>', `${serviceBlock}\n    </application>`);
  }

  fs.writeFileSync(manifestPath, xml, 'utf8');
  console.log('[Sigmaney] Patched hardened AndroidManifest.xml (HTTPS-only, RECEIVE_SMS without READ_SMS/priority=999)');
}

// 4. Patch build.gradle versionName / versionCode & persistent release signing config
if (fs.existsSync(buildGradlePath)) {
  let gradle = fs.readFileSync(buildGradlePath, 'utf8');
  gradle = gradle.replace(/versionCode\s+\d+/, 'versionCode 320');
  gradle = gradle.replace(/versionName\s+"[^"]+"/, 'versionName "3.2.0"');

  if (!gradle.includes('SIGMANEY_KEYSTORE_PATH') && gradle.includes('buildTypes {')) {
    const signingSnippet = `
    signingConfigs {
        release {
            if (System.getenv("SIGMANEY_KEYSTORE_PATH") != null) {
                storeFile file(System.getenv("SIGMANEY_KEYSTORE_PATH"))
                storePassword System.getenv("SIGMANEY_KEYSTORE_PASS")
                keyAlias System.getenv("SIGMANEY_KEY_ALIAS")
                keyPassword System.getenv("SIGMANEY_KEY_PASS")
                enableV1Signing true
                enableV2Signing true
            }
        }
    }
    buildTypes {`;
    gradle = gradle.replace('buildTypes {', signingSnippet);
    gradle = gradle.replace(
      /release\s*\{/,
      'release {\n            debuggable false\n            if (System.getenv("SIGMANEY_KEYSTORE_PATH") != null) { signingConfig signingConfigs.release }'
    );
  }
  fs.writeFileSync(buildGradlePath, gradle, 'utf8');
  console.log('[Sigmaney] Updated build.gradle to v3.2.0 (versionCode 320, release signing V1+V2)');
}
