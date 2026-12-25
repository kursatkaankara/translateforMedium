#!/usr/bin/env bash
# Yayın imza anahtarını hazırlar: release.keystore + signing.properties.
#
# Android, bir güncellemeyi ancak öncekiyle aynı anahtarla imzalandıysa kurar; bu yüzden anahtar kalıcı olmalı.
# Repo herkese açık olduğundan anahtar, yalnızca yazma yetkisi olanların görebildiği bir TASLAK sürümde durur.
# İlk çalıştırmada üretilir, sonrakilerde oradan indirilir.
set -euo pipefail

TAG=imza-anahtari
ASSET=signing.tar
API="repos/$GITHUB_REPOSITORY/releases"

draft=$(gh api --paginate "$API?per_page=100" --jq ".[] | select(.draft and .tag_name == \"$TAG\") | .id" | head -n 1)

if [[ -n "$draft" ]]; then
  asset=$(gh api "$API/$draft/assets" --jq ".[] | select(.name == \"$ASSET\") | .id")
  if [[ -z "$asset" ]]; then
    echo "::error::'$TAG' taslağında $ASSET yok. Yedeğin varsa taslağa geri yükle."
    exit 1
  fi
  gh api -H "Accept: application/octet-stream" "$API/assets/$asset" > "$ASSET"
  tar -xf "$ASSET" release.keystore signing.properties
  echo "Kayıtlı imza anahtarı kullanılıyor."
else
  # Anahtar kaybolduysa sessizce yenisini üretmek, telefonlardaki uygulamanın güncellenememesi demektir.
  published=$(gh api "$API?per_page=100" --jq '[.[] | select(.draft | not)] | length')
  if [[ "$published" != 0 && "${NEW_KEY:-false}" != true ]]; then
    echo "::error::İmza anahtarını saklayan '$TAG' taslağı silinmiş. Yedeğin yoksa iş akışını elle, 'yeni_imza' seçeneğiyle çalıştır; uygulamayı telefonda bir kez kaldırıp yeniden kurman gerekir."
    exit 1
  fi
  password=$(openssl rand -hex 24)
  echo "::add-mask::$password"
  export password
  keytool -genkeypair -keystore release.keystore -storetype PKCS12 -alias release \
    -keyalg RSA -keysize 4096 -validity 10950 -dname "CN=Turkce Oku" \
    -storepass:env password -keypass:env password
  cat > signing.properties <<EOF
storeFile=release.keystore
storePassword=$password
keyAlias=release
keyPassword=$password
EOF
  tar -cf "$ASSET" release.keystore signing.properties
  draft=$(gh api -X POST "$API" -F draft=true -f tag_name="$TAG" \
    -f name="İmza anahtarı (yayınlama, silme)" \
    -f body="Otomatik oluşturuldu. APK'lar bu anahtarla imzalanır. Taslak olarak kalmalı: yayınlarsan anahtar herkese açılır, silersen telefondaki uygulama güncellenemez." \
    --jq .id)
  if ! gh api -X POST -H "Content-Type: application/x-tar" --input "$ASSET" \
      "https://uploads.github.com/$API/$draft/assets?name=$ASSET" --silent; then
    gh api -X DELETE "$API/$draft" || true
    echo "::error::İmza anahtarı saklanamadı; bu yüzden sürüm yayınlanmadı."
    exit 1
  fi
  echo "Yeni imza anahtarı üretildi ve '$TAG' taslağına kaydedildi."
fi
rm -f "$ASSET"
