#!/usr/bin/env bash
# ─────────────────────────────────────────────────────────────────────────────
# يجهّز مفتاح توقيع ثابت داخل بيئة GitHub Actions (لا يحتاج أي سر من المستخدم).
#
# الأولوية:
#   1) السر KEYSTORE_BASE64 (مفتاحك الشخصي) إن وُجد → يُستخدم هو.
#   2) وإلا: مفتاح يُولَّد مرة واحدة ويُحفظ في /tmp/qat-signing (تعيده actions/cache
#      في كل تشغيل)، فتبقى كل الإصدارات موقّعة بنفس المفتاح.
#
# يكتب في جذر المستودع: release.jks + keystore.properties
# ─────────────────────────────────────────────────────────────────────────────
set -euo pipefail

# 0) المفتاح الثابت المرفق بالمستودع (الأساس — يضمن بصمة توقيع واحدة للأبد)
if [ -f "signing/qatledger-ci.p12" ]; then
  cp signing/qatledger-ci.p12 release.p12
  cp signing/keystore.properties.ci keystore.properties
  sed -i 's|^storeFile=.*|storeFile=release.p12|' keystore.properties
  echo "✅ مفتاح التوقيع الثابت المرفق (نفس بصمة كل الإصدارات)."
  exit 0
fi

if [ -n "${KEYSTORE_BASE64:-}" ]; then
  echo "$KEYSTORE_BASE64" | base64 -d > release.jks
  {
    printf 'storeFile=release.jks\n'
    printf 'storePassword=%s\n' "${KEYSTORE_PASSWORD}"
    printf 'keyAlias=%s\n' "${KEY_ALIAS}"
    printf 'keyPassword=%s\n' "${KEY_PASSWORD}"
  } > keystore.properties
  echo "✅ مفتاح المستخدم من الأسرار."
  exit 0
fi

BASE="/tmp/qat-signing"
mkdir -p "$BASE"
if [ ! -f "$BASE/release.jks" ]; then
  PASS="$(openssl rand -hex 16)"
  keytool -genkeypair -v -keystore "$BASE/release.jks" -alias qatledger \
    -keyalg RSA -keysize 4096 -validity 36500 \
    -storepass "$PASS" -keypass "$PASS" \
    -dname "CN=QatLedger Signing, OU=Partners, O=QatLedger, L=Sanaa, C=YE" >/dev/null 2>&1
  printf '%s' "$PASS" > "$BASE/pass.txt"
  echo "🆕 مفتاح توقيع جديد وُلد وحُفظ في ذاكرة Actions."
else
  echo "✅ مفتاح التوقيع المحفوظ مستعيد من ذاكرة Actions."
fi

cp "$BASE/release.jks" release.jks
{
  printf 'storeFile=release.jks\n'
  printf 'storePassword=%s\n' "$(cat "$BASE/pass.txt")"
  printf 'keyAlias=qatledger\n'
  printf 'keyPassword=%s\n' "$(cat "$BASE/pass.txt")"
} > keystore.properties

chmod 600 keystore.properties release.jks
echo "بصمة الشهادة:"
keytool -list -v -keystore release.jks -storepass "$(cat "$BASE/pass.txt")" -alias qatledger 2>/dev/null \
  | grep -E "SHA256:|Valid from" | head -3 || true
