import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();
const androidRes = path.join(root, 'android', 'app', 'src', 'main', 'res');
const androidJava = path.join(root, 'android', 'app', 'src', 'main', 'java', 'app', 'sigmaney', 'finance');
const manifestPath = path.join(root, 'android', 'app', 'src', 'main', 'AndroidManifest.xml');
const buildGradlePath = path.join(root, 'android', 'app', 'build.gradle');
const includeSms = process.env.SIGMANEY_INCLUDE_SMS !== 'false';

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

// 1. Replace default Capacitor icons with Sigmaney Σ₽ gradient icons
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
  console.log('[Sigmaney] Applied Σ₽ gradient launcher icons');

  const srcXml = path.join(root, 'resources', 'android-xml');
  if (fs.existsSync(srcXml)) {
    copyDirRecursive(srcXml, path.join(androidRes, 'xml'));
    console.log('[Sigmaney] Applied HTTPS-only network_security_config.xml');
  }
}

// 2. Copy native Java classes
const srcJava = path.join(root, 'native-android', 'java', 'app', 'sigmaney', 'finance');
copyDirRecursive(srcJava, androidJava);
console.log('[Sigmaney] Copied native Android Java classes');

// 3. Patch AndroidManifest.xml (hardened for Google Play Protect)
if (fs.existsSync(manifestPath)) {
  let xml = fs.readFileSync(manifestPath, 'utf8');

  // Remove unused READ_SMS if present
  xml = xml.replace(/\s*<uses-permission android:name="android\.permission\.READ_SMS"\s*\/>/g, '');

  const permissions = [
    '<uses-permission android:name="android.permission.INTERNET" />',
    '<uses-permission android:name="android.permission.CAMERA" />',
    '<uses-feature android:name="android.hardware.camera" android:required="false" />'
  ];
  if (includeSms) {
    permissions.push('<uses-permission android:name="android.permission.RECEIVE_SMS" />');
    permissions.push('<uses-feature android:name="android.hardware.telephony" android:required="false" />');
  }

  for (const perm of permissions) {
    if (!xml.includes(perm)) {
      xml = xml.replace('</manifest>', `    ${perm}\n</manifest>`);
    }
  }

  // Enforce strict HTTPS & disable cleartext / ADB backups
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

  const smsReceiverBlock = includeSms ? `
        <receiver
            android:name=".SigmaneySmsReceiver"
            android:exported="true"
            android:permission="android.permission.BROADCAST_SMS">
            <intent-filter>
                <action android:name="android.provider.Telephony.SMS_RECEIVED" />
            </intent-filter>
        </receiver>` : '';

  const serviceBlock = `
        <service
            android:name=".SigmaneyNotificationListener"
            android:label="Sigmaney Автоучёт"
            android:exported="true"
            android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE">
            <intent-filter>
                <action android:name="android.service.notification.NotificationListenerService" />
            </intent-filter>
        </service>${smsReceiverBlock}
`;

  if (!xml.includes('SigmaneyNotificationListener')) {
    xml = xml.replace('</application>', `${serviceBlock}\n    </application>`);
  }

  if (!xml.includes('<queries>')) {
    xml = xml.replace('</manifest>', `
    <queries>
        <package android:name="ru.nspk.mirpay" />
        <package android:name="ru.nspk.sbpay" />
        <package android:name="com.idamob.tinkoff.android" />
        <package android:name="com.tbank.app" />
        <package android:name="ru.tbank.app" />
        <package android:name="com.tbank.android" />
        <package android:name="ru.sberbankmobile" />
        <package android:name="ru.sberbank.sdbol" />
        <package android:name="ru.alfabank.mobile.android" />
        <package android:name="ru.vtb24.mobilebanking.android" />
        <package android:name="ru.vtb.mobilebanking.android" />
        <package android:name="ru.ozon.fintech.finance" />
        <package android:name="com.yandex.bank" />
        <package android:name="ru.yandex.bank" />
        <package android:name="ru.raiffeisennews" />
        <package android:name="ru.gazprombank.android.mobilebank.app" />
        <package android:name="ru.sovcomcard.halva.v1" />
        <package android:name="ru.mts.bank" />
        <package android:name="ru.mts.money" />
        <package android:name="ru.letobank.Prometheus" />
        <package android:name="ru.pochtabank.dbo" />
    </queries>\n</manifest>`);
  }
  fs.writeFileSync(manifestPath, xml, 'utf8');
  console.log(`[Sigmaney] Patched AndroidManifest.xml (includeSms=${includeSms})`);
}

// 4. Patch build.gradle versionName / versionCode & persistent Release signing config
if (fs.existsSync(buildGradlePath)) {
  let gradle = fs.readFileSync(buildGradlePath, 'utf8');
  gradle = gradle.replace(/versionCode\s+\d+/, 'versionCode 370');
  gradle = gradle.replace(/versionName\s+"[^"]+"/, 'versionName "3.7.0"');

  if (!gradle.includes('SIGMANEY_KEYSTORE_PATH') && /buildTypes\s*\{\s*release\s*\{/.test(gradle)) {
    const replacement = `signingConfigs {
        release {
            if (System.getenv("SIGMANEY_KEYSTORE_PATH") != null) {
                storeFile file(System.getenv("SIGMANEY_KEYSTORE_PATH"))
                storePassword System.getenv("SIGMANEY_KEYSTORE_PASS")
                keyAlias System.getenv("SIGMANEY_KEY_ALIAS")
                keyPassword System.getenv("SIGMANEY_KEY_PASS")
                enableV1Signing true
                enableV2Signing true
                enableV3Signing true
            }
        }
    }
    buildTypes {
        release {
            debuggable false
            minifyEnabled false
            if (System.getenv("SIGMANEY_KEYSTORE_PATH") != null) {
                signingConfig signingConfigs.release
            }`;
    gradle = gradle.replace(/buildTypes\s*\{\s*release\s*\{/, replacement);
  }
  fs.writeFileSync(buildGradlePath, gradle, 'utf8');
  console.log('[Sigmaney] Updated build.gradle to v3.3.0 (versionCode 370, Release V1+V2+V3 signing)');
}
