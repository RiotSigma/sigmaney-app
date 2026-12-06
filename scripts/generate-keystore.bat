@echo off
chcp 65001 >nul
setlocal enabledelayedexpansion
cd /d "%~dp0.."

echo ==================================================
echo   Sigmaney - Генерация постоянного ключа (Keystore)
echo ==================================================
echo.

set "KEYTOOL="
where keytool >nul 2>&1
if %errorlevel%==0 (
    set "KEYTOOL=keytool"
)

if "%KEYTOOL%"=="" if defined JAVA_HOME (
    if exist "%JAVA_HOME%\bin\keytool.exe" set "KEYTOOL=%JAVA_HOME%\bin\keytool.exe"
)

if "%KEYTOOL%"=="" (
    for %%D in (
        "C:\Program Files\Eclipse Adoptium"
        "C:\Program Files\Java"
        "C:\Program Files\Microsoft"
        "C:\Program Files\Android\Android Studio\jbr"
    ) do (
        if exist %%D (
            for /r %%D %%F in (keytool.exe) do (
                if "!KEYTOOL!"=="" set "KEYTOOL=%%F"
            )
        )
    )
)

if "%KEYTOOL%"=="" (
    echo [ОШИБКА] Утилита keytool.exe не найдена!
    echo Установите Java JDK 17 ^(Eclipse Temurin^) с сайта https://adoptium.net/
    echo После установки закройте и запустите этот файл снова.
    echo.
    pause
    exit /b 1
)

echo Найден keytool: "%KEYTOOL%"
echo.

set "KEYSTORE_FILE=sigmaney-release.jks"
set "ALIAS=sigmaney"

if exist "%KEYSTORE_FILE%" (
    echo [ВНИМАНИЕ] Файл %KEYSTORE_FILE% уже существует в папке проекта!
    echo Удалите или перенесите его, если действительно хотите создать новый ключ.
    echo.
    pause
    exit /b 1
)

set /p "STORE_PASS=Придумайте пароль для Keystore (минимум 6 символов, латиница/цифры): "
if "%STORE_PASS%"=="" (
    echo Пароль не может быть пустым.
    pause
    exit /b 1
)

"%KEYTOOL%" -genkeypair -v ^
  -keystore "%KEYSTORE_FILE%" ^
  -storetype PKCS12 ^
  -keyalg RSA ^
  -keysize 2048 ^
  -validity 10000 ^
  -alias "%ALIAS%" ^
  -storepass "%STORE_PASS%" ^
  -keypass "%STORE_PASS%" ^
  -dname "CN=Sigmaney, OU=Mobile, O=Sigmaney, L=Moscow, S=Moscow, C=RU"

if not %errorlevel%==0 (
    echo.
    echo [ОШИБКА] Не удалось создать keystore. Проверьте, что пароль >= 6 символов.
    echo.
    pause
    exit /b 1
)

powershell -NoProfile -ExecutionPolicy Bypass -Command "[IO.File]::WriteAllText('SIGMANEY_KEYSTORE_B64.txt', [Convert]::ToBase64String([IO.File]::ReadAllBytes('%KEYSTORE_FILE%')))"

echo.
echo ==================================================
echo   ГОТОВО!
echo ==================================================
echo Созданы файлы в корне проекта:
echo   1. %KEYSTORE_FILE%  ^(сохраните в надежном месте, НЕ загружайте в Git!^)
echo   2. SIGMANEY_KEYSTORE_B64.txt ^(скопируйте содержимое в GitHub Secret^)
echo.
echo Добавьте 4 секрета в GitHub -^> Settings -^> Secrets and variables -^> Actions:
echo   SIGMANEY_KEYSTORE_B64  = содержимое файла SIGMANEY_KEYSTORE_B64.txt
echo   SIGMANEY_KEYSTORE_PASS = %STORE_PASS%
echo   SIGMANEY_KEY_ALIAS     = %ALIAS%
echo   SIGMANEY_KEY_PASS      = %STORE_PASS%
echo.
pause
