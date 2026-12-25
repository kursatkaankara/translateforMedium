# Türkçe Oku

Medium'daki İngilizce makaleleri Türkçe okumak için Android uygulaması.

**[Son sürümü indir (APK)](https://github.com/kursatkaankara/translateforMedium/releases/latest/download/TurkceOku.apk)** · Android 8.0 ve üstü

## Kullanım

1. Medium uygulamasında makaleyi aç, **Paylaş** simgesine dokun.
2. Listeden **Türkçe Oku**'yu seç.
3. Makale Türkçe açılır. Geri tuşu seni Medium'da kaldığın yere döndürür.

Okurken:

- Bir paragrafa dokununca o paragrafın İngilizcesi görünür; üstteki düğme bütün makaleyi değiştirir.
- Kalın yazılar, bağlantılar, resimler ve listeler korunur. Kod blokları çevrilmez.
- Yazı boyutu, yazı tipi ve tema (açık, sepya, koyu) ayarlanabilir.
- Çevrilen makaleler listede kalır, internetsiz açılır ve kaldığın yerden devam eder.

### Cümle cümle iki dilli okuma

**Ayarlar → Okuma biçimi → Cümle cümle iki dilli** açıkken makalenin tamamında her İngilizce cümlenin hemen altında Türkçesi görünür.
Türkçe metnin rengini aynı yerden seçebilirsin. İkisi de okurken görünüm simgesinden değiştirilebilir; kapatınca eski görünüme dönülür.

Başka bir uygulamada seçtiğin metni de metin menüsündeki **Türkçeye çevir** ile çevirebilirsin.

### İlk kurulum

APK'yı telefonda indirip aç. Android, tarayıcının uygulama yüklemesine izin vermeni ister; bir kez izin vermen yeterli.
Yeni sürüm çıktığında uygulamanın ana ekranında **İndir** düğmesi belirir ve kurulu sürümün üzerine güncellenir.

### Üyelere özel makaleler

Medium bu makalelerin yalnızca başını gösterir. Medium üyeliğin varsa uygulamada bir kez **Giriş yap**, makalelerin tamamı çevrilir.
Google ile giriş uygulama içi tarayıcılarda engellendiği için e-postayla giriş yapman gerekir.

### Çeviri ve gizlilik

| Seçenek | Kalite | İnternet | Metin nereye gider? |
| --- | --- | --- | --- |
| Google Çeviri (varsayılan) | Daha iyi | Gerekir | Google'a gönderilir |
| Yalnızca telefonda (ML Kit) | Daha düşük | Yalnızca ~30 MB'lık model indirilirken | Telefondan çıkmaz |

Google Çeviri'nin kullanılan web uç noktası ücretsiz ve anahtarsızdır ama resmî olarak belgelenmemiştir; bir gün değişebilir.
Telefona dil modeli indirdiysen, Google'a ulaşılamadığında uygulama kendiliğinden ona geçer.

Medium oturumun yalnızca telefonunda durur, yedeklere de girmez.

## Yeni sürüm nasıl çıkar?

Varsayılan dala gönderilen her kod değişikliğinde [GitHub Actions](.github/workflows/release.yml) testleri çalıştırır,
APK'yı derleyip imzalar ve [Releases](https://github.com/kursatkaankara/translateforMedium/releases) altında `v1.0.<numara>` olarak yayınlar.
Diğer dallarda yalnızca testler çalışır (varsayılan dal henüz yoksa sürüm, gönderilen daldan çıkar); sadece `.md` dosyalarını değiştirmek yeni sürüm üretmez.

> **İmza anahtarı:** Releases sayfasında yalnızca senin görebildiğin `İmza anahtarı` adlı bir **taslak** var.
> Onu yayınlama ve silme. Yayınlarsan anahtar herkese açılır, silersen telefondaki uygulama güncellenemez.
> İçindeki `signing.tar` dosyasını bir kez indirip güvenli bir yerde saklaman iyi olur.

## Geliştirme

JDK 17+ ve Android SDK gerekir.

```sh
./gradlew :app:assembleDebug          # hata ayıklama APK'sı
./gradlew :app:testDebugUnitTest      # uygulama testleri
./gradlew :app:recordRoborazziDebug   # ekran görüntüleri: app/build/outputs/roborazzi
cd extractor-tests && npm ci && npm test
```

Paylaşılan adres görünmez bir WebView'de açılır, [`extractor.js`](app/src/main/assets/extractor.js) makaleyi bloklara ayırır,
[`ArticleTranslator`](app/src/main/java/com/kursatkaankara/turkceoku/translate/ArticleTranslator.kt) blokları partiler hâlinde çevirir,
[`ReaderScreen`](app/src/main/java/com/kursatkaankara/turkceoku/ui/ReaderScreen.kt) gösterir.
Medium sayfa yapısını değiştirirse bakılacak yer `extractor.js`'dir.
