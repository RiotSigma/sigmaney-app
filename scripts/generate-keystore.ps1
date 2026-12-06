# Скрипт генерации постоянного Release-ключа подписи для Sigmaney (Windows PowerShell)
$ErrorActionPreference = "Stop"
Set-Location (Split-Path -Parent $PSScriptRoot)

try {
    $KeystoreFile = "sigmaney-release.jks"
    $Alias = "sigmaney"

    $Keytool = (Get-Command keytool -ErrorAction SilentlyContinue).Source
    if (-not $Keytool) {
        $searchRoots = @(
            "C:\Program Files\Eclipse Adoptium",
            "C:\Program Files\Java",
            "C:\Program Files\Microsoft",
            "C:\Program Files\Android\Android Studio\jbr"
        )
        foreach ($r in $searchRoots) {
            if (Test-Path $r) {
                $found = Get-ChildItem -Path $r -Filter "keytool.exe" -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1
                if ($found) { $Keytool = $found.FullName; break }
            }
        }
    }
    if (-not $Keytool) {
        throw "Утилита keytool.exe не найдена. Установите JDK 17 (https://adoptium.net/) и повторите запуск."
    }

    if (Test-Path $KeystoreFile) {
        throw "Файл $KeystoreFile уже существует! Сохраните его и не перезаписывайте."
    }

    $StorePass = Read-Host "Придумайте пароль для Keystore (минимум 6 символов)"
    if ($StorePass.Length -lt 6) {
        throw "Пароль должен быть не короче 6 символов."
    }

    & $Keytool -genkeypair -v `
        -keystore $KeystoreFile `
        -storetype PKCS12 `
        -keyalg RSA `
        -keysize 2048 `
        -validity 10000 `
        -alias $Alias `
        -storepass $StorePass `
        -keypass $StorePass `
        -dname "CN=Sigmaney, OU=Mobile, O=Sigmaney, L=Moscow, S=Moscow, C=RU"

    if ($LASTEXITCODE -ne 0) { throw "keytool завершился с ошибкой ($LASTEXITCODE)." }

    $B64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path $KeystoreFile)))
    Set-Content -Path "SIGMANEY_KEYSTORE_B64.txt" -Value $B64 -NoNewline

    Write-Host ""
    Write-Host "Готово! Файл $KeystoreFile создан (сохраните его и НЕ загружайте в Git!)." -ForegroundColor Green
    Write-Host "Добавьте 4 секрета в GitHub -> Settings -> Secrets and variables -> Actions:" -ForegroundColor Cyan
    Write-Host "  SIGMANEY_KEYSTORE_B64  = содержимое файла SIGMANEY_KEYSTORE_B64.txt"
    Write-Host "  SIGMANEY_KEYSTORE_PASS = $StorePass"
    Write-Host "  SIGMANEY_KEY_ALIAS     = $Alias"
    Write-Host "  SIGMANEY_KEY_PASS      = $StorePass"
} catch {
    Write-Host ""
    Write-Host "ОШИБКА: $_" -ForegroundColor Red
} finally {
    Write-Host ""
    Read-Host "Нажмите Enter, чтобы закрыть окно"
}
