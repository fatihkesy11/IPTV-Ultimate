# IPTV Ultimate

Kotlin + Jetpack Compose ile geliştirilen, telefon ve Android TV odaklı Türkçe IPTV oynatıcı.

## Mevcut özellikler

- M3U / M3U8 bağlantılarını ayrı isimli profiller olarak ekleme, seçme ve silme
- Xtream Codes hesaplarını ayrı profiller olarak kaydetme ve hesaplar arasında geçiş
- Profil bazında favoriler ve son izlenenler
- XMLTV EPG adresini kaydetme, program rehberini yükleme ve M3U tvg-id / kanal adıyla eşleştirme
- Uygulama açılışında kayıtlı EPG kaynağını yeniden yükleme
- Xtream kullanıcı adı ve parolasını Android Keystore tabanlı AES-GCM şifrelemesiyle cihazda saklama
- Xtream canlı TV, film ve dizi katalogları
- Dizi bölümlerini yükleme ve oynatma
- Profil bazlı içerik yükleme; farklı hesapların kanallarını tek listede birleştirmeme
- Canlı TV, film ve dizi filtreleri
- Kanal ve kategori adına göre arama
- İlk 300 M3U yayını için sınırlı eşzamanlı erişilebilirlik kontrolü
- M3U kanal adı, grup ve logo metadatasını ayrıştırma
- AndroidX Media3 / ExoPlayer ile yayın oynatma
- Türkçe koyu temalı Jetpack Compose arayüzü
- Android TV launcher bildirimi ve temel kumanda odak desteği
- GitHub Actions ile otomatik birim testleri ve debug APK derlemesi

## Geliştirme ortamı

- Android Studio
- JDK 17
- Android SDK 35
- Gradle 8.9

Projeyi Android Studio ile açıp Gradle senkronizasyonu yaptıktan sonra `app` yapılandırmasını çalıştırabilirsiniz. GitHub Actions, her push ve pull request'te `testDebugUnitTest` ve `assembleDebug` görevlerini çalıştırır.

## Yol haritası

- XMLTV EPG için kanal logosu ve program zaman çizelgesi iyileştirmeleri
- Favoriler ve son izlenenler
- Gerçek kanal logoları ve VOD afişleri / içerik detayları
- Telefon ve Android TV için uyarlanmış gezinme ve D-pad odak akışı
- QR kodla cihaz eşleştirme ve izleme durumunu senkronize etme
- Sağlayıcı destekliyorsa catch-up / timeshift gibi gelişmiş yayın özellikleri
- Gerçek cihazlarda performans, oynatma ve uyumluluk testleri

## Güvenlik ve kullanım

Xtream hesap parolaları uygulama içinde düz metin olarak değil, Android Keystore tarafından korunan AES-GCM anahtarıyla şifrelenerek saklanır. Uygulama verileri veya uygulama kaldırıldığında Android Keystore anahtarının silinmesi durumunda kayıtlı hesap yeniden eklenmelidir.

Bu uygulama yayın veya abonelik sağlamaz. Yalnızca kullanıcının yasal erişim hakkına sahip olduğu yayın listeleriyle kullanılmalıdır. CI derlemesinin başarılı olması, her sağlayıcı veya cihazda oynatmanın doğrulandığı anlamına gelmez.
