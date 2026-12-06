# Sigmaney (v3.4)

Кроссплатформенное мобильное приложение для учёта личных финансов и автоматического сбора чеков на Android и iOS (Capacitor 6).

## Ключевые возможности
- **Автоучёт оплат картой (Push + Mir Pay + СБПэй + СМС):** нативный перехват уведомлений банков и Mir Pay (`ru.nspk.mirpay`) на Android с гарантированной очередью событий в фоне, отсечением OTP-кодов и защитой от дублей. На iOS — интеграция через **Быстрые команды (Apple Shortcuts)** по схеме `sigmaney://add?amount=...&store=...`.
- **QR-сканер и умный Мультираздел:** нативный доступ к камере, поддержка API `proverkacheka.com` и встроенный офлайн-редактор разбиения чека с контролем остатка.
- **Универсальный почтовый мост (Google Apps Script):** готовый `Code.gs` встроен во вкладку «Гайд».
- **Облачная синхронизация Firebase и 3-уровневая БД категорий (БД-1 / БД-2 / БД-3):** автомиграция схемы (`v5`), экспорт/импорт `.json` и офлайн-графики (Canvas + SVG).

## Сборка подписанного Release APK (GitHub Actions)
1. Сгенерируйте постоянный ключ подписи (один раз) с помощью `scripts/generate-keystore.ps1` (Windows) или `scripts/generate-keystore.sh` (macOS/Linux).
2. Добавьте 4 секрета в репозитории (**Settings → Secrets and variables → Actions**):
   - `SIGMANEY_KEYSTORE_B64` — содержимое `SIGMANEY_KEYSTORE_B64.txt`
   - `SIGMANEY_KEYSTORE_PASS` — пароль хранилища
   - `SIGMANEY_KEY_ALIAS` — алиас ключа (`sigmaney`)
   - `SIGMANEY_KEY_PASS` — пароль ключа
3. Запустите workflow **Build Sigmaney Android Release APK** (вкладка **Actions**). При необходимости можно отключить `include_sms` для сборки Push-only без SMS-разрешения.

## Сборка для iOS (.ipa)
1. Вкладка **Actions → Build Sigmaney iOS IPA → Run workflow** (собирается на `macos-latest`).
2. Скачайте артефакт `sigmaney-v3.4-ios-unsigned.ipa` и установите на iPhone через **AltStore / SideStore / Sideloadly** (или подпишите через Xcode / Apple Developer Account для TestFlight).
