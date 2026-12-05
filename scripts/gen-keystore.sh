#!/usr/bin/env bash
# ─────────────────────────────────────────────────────────────────────────────
# توليد مفتاح توقيع شخصي ثابت لتطبيق QatLedger (مرة واحدة فقط في العمر).
#
# ⚠️ احفظ هذا الملف وملف release.jks للأبد: إذا فقدتهما لن تستطيع إصدار تحديث
#    فوق نسخة مثبتة على أجهزة المستخدمين (أندرويد يرفض توقيعاً مختلفاً).
#
# الاستخدام:
#   bash scripts/gen-keystore.sh
# ثم أضف الأسرار الأربعة في GitHub → Settings → Secrets and variables → Actions:
#   KEYSTORE_BASE64, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD
# ─────────────────────────────────────────────────────────────────────────────
set -euo pipefail

KEYSTORE="release.jks"
ALIAS="${KEY_ALIAS:-qatledger}"
STORE_PASS="${KEYSTORE_PASSWORD:-$(openssl rand -base64 24)}"
KEY_PASS="${KEY_PASSWORD:-$STORE_PASS}"

if [ -f "$KEYSTORE" ]; then
  echo "الملف $KEYSTORE موجود بالفعل. لن أستبدله (تجنّب فقدان مفتاح التحديث)."
  exit 0
fi

command -v keytool >/dev/null || { echo "keytool غير موجود — ثبّت JDK 17 أولاً."; exit 1; }

keytool -genkeypair -v \
  -keystore "$KEYSTORE" -alias "$ALIAS" \
  -keyalg RSA -keysize 4096 -validity 36500 \
  -storepass "$STORE_PASS" -keypass "$KEY_PASS" \
  -dname "CN=QatLedger Personal Signing, OU=Partners, O=QatLedger, L=Sanaa, C=YE"

cat > keystore.properties <<PROPS
storeFile=${KEYSTORE}
storePassword=${STORE_PASS}
keyAlias=${ALIAS}
keyPassword=${KEY_PASS}
PROPS

echo
echo "✅ تم إنشاء ${KEYSTORE} و keystore.properties (كلاهما مستثنى من Git)."
echo "انسخ هذين السطرين إلى GitHub Secrets:"
echo "  KEY_ALIAS=${ALIAS}"
echo "  KEYSTORE_PASSWORD=${STORE_PASS}"
echo "  KEY_PASSWORD=${KEY_PASS}"
echo "  KEYSTORE_BASE64=$(base64 -w0 "$KEYSTORE")"
echo
echo "⚠️ خزّن ${KEYSTORE} في مكان آمن خارج الجهاز أيضاً."
