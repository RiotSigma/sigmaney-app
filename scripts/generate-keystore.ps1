# Скрипт генерации постоянного Release-ключа подписи для Sigmaney (Windows PowerShell)
# Требуется установленная Java (JDK 17+) с утилитой keytool в PATH.

$KeystoreFile = "sigmaney-release.jks"
$Alias = "sigmaney"
$StorePass = Read-Host "Придумайте пароль для Keystore (минимум 6 символов)"
$KeyPass = $StorePass

if (Test-Path $KeystoreFile) {
    Write-Host "Файл $KeystoreFile уже существует! Удалите или переименуйте его, если хотите создать новый." -ForegroundColor Yellow
    exit 1
}

keytool -genkeypair -v `
    -keystore $KeystoreFile `
    -storetype PKCS12 `
    -keyalg RSA `
    -keysize 2048 `
    -validity 10000 `
    -alias $Alias `
    -storepass $StorePass `
    -keypass $KeyPass `
    -dname "CN=Sigmaney, OU=Mobile, O=Sigmaney, L=Moscow, S=Moscow, C=RU"

if ($LASTEXITCODE -ne 0) {
    Write-Host "Ошибка запуска keytool. Установите JDK 17 (например, Eclipse Temurin)." -ForegroundColor Red
    exit 1
}

$B64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path $KeystoreFile)))
Set-Content -Path "SIGMANEY_KEYSTORE_B64.txt" -Value $B64 -NoNewline

Write-Host ""
Write-Host "Готово! Файл $KeystoreFile создан (сохраните его в надёжном месте и НЕ загружайте в Git!)." -ForegroundColor Green
Write-Host "Добавьте 4 секрета в GitHub -> Settings -> Secrets and variables -> Actions:" -ForegroundColor Cyan
Write-Host "  SIGMANEY_KEYSTORE_B64  = содержимое файла SIGMANEY_KEYSTORE_B64.txt"
Write-Host "  SIGMANEY_KEYSTORE_PASS = $StorePass"
Write-Host "  SIGMANEY_KEY_ALIAS     = $Alias"
Write-Host "  SIGMANEY_KEY_PASS      = $KeyPass"
