#!/usr/bin/env bash
set -euo pipefail

KEYSTORE_FILE="sigmaney-release.jks"
ALIAS="sigmaney"

if [ -f "$KEYSTORE_FILE" ]; then
  echo "Файл $KEYSTORE_FILE уже существует! Сохраните его и не перезаписывайте."
  exit 1
fi

read -rsp "Придумайте пароль для Keystore (минимум 6 символов): " STORE_PASS
echo ""

keytool -genkeypair -v   -keystore "$KEYSTORE_FILE"   -storetype PKCS12   -keyalg RSA   -keysize 2048   -validity 10000   -alias "$ALIAS"   -storepass "$STORE_PASS"   -keypass "$STORE_PASS"   -dname "CN=Sigmaney, OU=Mobile, O=Sigmaney, L=Moscow, S=Moscow, C=RU"

base64 -w 0 "$KEYSTORE_FILE" 2>/dev/null || base64 "$KEYSTORE_FILE" | tr -d '\n' > SIGMANEY_KEYSTORE_B64.txt
if [ ! -s SIGMANEY_KEYSTORE_B64.txt ]; then
  base64 -w 0 "$KEYSTORE_FILE" > SIGMANEY_KEYSTORE_B64.txt
fi

echo ""
echo "Готово! Файл $KEYSTORE_FILE создан (НЕ загружайте его в Git!)."
echo "Добавьте 4 секрета в GitHub -> Settings -> Secrets and variables -> Actions:"
echo "  SIGMANEY_KEYSTORE_B64  = содержимое файла SIGMANEY_KEYSTORE_B64.txt"
echo "  SIGMANEY_KEYSTORE_PASS = $STORE_PASS"
echo "  SIGMANEY_KEY_ALIAS     = $ALIAS"
echo "  SIGMANEY_KEY_PASS      = $STORE_PASS"
