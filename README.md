# IPTV Ultimate

Kotlin + Jetpack Compose tabanlı Android telefon ve Android TV IPTV oynatıcı projesi.

## Mevcut özellikler
- Xtream Codes kullanıcı adı / şifre ile hesap doğrulama
- Xtream canlı TV, film ve dizi katalogları; kategori adları ve yayın URL'leri
- Dizi sezonlarının ve bölümlerinin yüklenmesi, bölüm seçimi ve oynatma
- İçerik filtreleri: tümü, canlı TV, filmler ve diziler
- Türkçe, koyu temalı Compose arayüzü
- Birden fazla M3U / M3U8 bağlantısını toplu ekleme (satır, virgül veya noktalı virgülle ayırma)
- Liste adreslerini cihazda saklama, uygulama açılışında yeniden yükleme ve uygulama içinden silme
- Eşzamanlı, sınırlı sayıda bağlantıyla ilk 300 yayın için erişilebilirlik kontrolü
- M3U kanal adı, grup ve logo metadatasını ayrıştırma
- Kanal ve kategori adına göre arama
- AndroidX Media3 / ExoPlayer ile yayın oynatma
- Android TV launcher desteği
- GitHub Actions ile otomatik birim testi ve debug APK derleme

## Geliştirme
- Android Studio
- JDK 17
- Android SDK 35
- Gradle 8.9

Projeyi Android Studio ile açıp Gradle senkronizasyonu yaptıktan sonra `app` yapılandırmasını çalıştırabilirsiniz. GitHub Actions iş akışı her push ve pull request'te `testDebugUnitTest` ve `assembleDebug` görevlerini çalıştırır.

## Henüz tamamlanmayanlar
- Gelişmiş yayın sağlık ölçümleri (bit hızı, codec ve sürekli oynatma kararlılığı)
- Gelişmiş TV kumandası odak akışı ve gerçek Android TV cihaz testi
- Gerçek sağlayıcı listeleriyle cihaz üzerinde oynatma testi

Bu uygulama yalnızca kullanıcının yasal olarak erişim hakkına sahip olduğu yayın listeleriyle kullanılmalıdır. Otomatik derleme başarılı olsa bile gerçek cihaz ve yayın sağlayıcıları üzerinde ayrıca test yapılmalıdır.
