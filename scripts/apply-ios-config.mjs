import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();
const iosAppDir = path.join(root, 'ios', 'App', 'App');
const plistPath = path.join(iosAppDir, 'Info.plist');
const appIconDir = path.join(iosAppDir, 'Assets.xcassets', 'AppIcon.appiconset');

if (!fs.existsSync(iosAppDir)) {
  console.error('[Sigmaney iOS] Папка ios/App/App не найдена. Сначала выполните: npx cap add ios');
  process.exit(1);
}

// 1. Copy Swift plugin
const srcSwift = path.join(root, 'native-ios', 'SigmaneyAutoCapturePlugin.swift');
if (fs.existsSync(srcSwift)) {
  fs.copyFileSync(srcSwift, path.join(iosAppDir, 'SigmaneyAutoCapturePlugin.swift'));
  console.log('[Sigmaney iOS] Copied SigmaneyAutoCapturePlugin.swift');
}

// 2. Apply 1024x1024 iOS AppIcon
const srcIcon = path.join(root, 'resources', 'ios-icons', 'AppIcon-1024.png');
if (fs.existsSync(srcIcon) && fs.existsSync(appIconDir)) {
  fs.copyFileSync(srcIcon, path.join(appIconDir, 'AppIcon-512@2x.png'));
  const contentsJson = {
    images: [
      {
        filename: 'AppIcon-512@2x.png',
        idiom: 'universal',
        platform: 'ios',
        size: '1024x1024'
      }
    ],
    info: { author: 'xcode', version: 1 }
  };
  fs.writeFileSync(path.join(appIconDir, 'Contents.json'), JSON.stringify(contentsJson, null, 2), 'utf8');
  console.log('[Sigmaney iOS] Applied 1024x1024 Σ₽ gradient AppIcon');
}

// 3. Patch Info.plist (Camera permission, Version 3.3.0, sigmaney:// URL scheme for Apple Shortcuts)
if (fs.existsSync(plistPath)) {
  let plist = fs.readFileSync(plistPath, 'utf8');

  const injectKeyIfMissing = (key, block) => {
    if (!plist.includes(`<key>${key}</key>`)) {
      plist = plist.replace('</dict>\n</plist>', `${block}\n</dict>\n</plist>`);
    }
  };

  injectKeyIfMissing(
    'NSCameraUsageDescription',
    `\t<key>NSCameraUsageDescription</key>\n\t<string>Камера используется для сканирования QR-кодов на кассовых чеках.</string>`
  );

  injectKeyIfMissing(
    'CFBundleURLTypes',
    `\t<key>CFBundleURLTypes</key>
\t<array>
\t\t<dict>
\t\t\t<key>CFBundleURLName</key>
\t\t\t<string>app.sigmaney.finance</string>
\t\t\t<key>CFBundleURLSchemes</key>
\t\t\t<array>
\t\t\t\t<string>sigmaney</string>
\t\t\t</array>
\t\t</dict>
\t</array>`
  );

  plist = plist.replace(
    /(<key>CFBundleShortVersionString<\/key>\s*<string>)[^<]*(<\/string>)/,
    '$13.4.0$2'
  );
  plist = plist.replace(
    /(<key>CFBundleVersion<\/key>\s*<string>)[^<]*(<\/string>)/,
    '$1340$2'
  );

  fs.writeFileSync(plistPath, plist, 'utf8');
  console.log('[Sigmaney iOS] Patched Info.plist (Camera, sigmaney:// URL scheme, v3.4.0)');
}
