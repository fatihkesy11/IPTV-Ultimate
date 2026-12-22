# IPTV Ultimate

Kotlin + Jetpack Compose tabanlı Android telefon ve Android TV IPTV oynatıcı projesi.

## Özellikler
- Türkçe, koyu temalı Compose arayüzü
- M3U / M3U8 URL listesini indirme ve kanal ayrıştırma
- Kanal ve kategori adına göre arama
- AndroidX Media3 / ExoPlayer ile yayın oynatma
- Android TV launcher kategorisi

## Geliştirme
- Android Studio
- JDK 17
- Android SDK 35
- Gradle 8.9

Projeyi Android Studio ile açıp Gradle senkronizasyonu yaptıktan sonra `app` yapılandırmasını çalıştırabilirsiniz. CI derlemesi GitHub Actions üzerinde her push ve pull request'te çalışır.

## Durum
Bu depo geliştirme aşamasındadır. Otomatik derleme başarılı olsa bile gerçek IPTV sağlayıcıları, telefonlar ve Android TV cihazları üzerinde ayrıca test edilmelidir. Şu an çoklu liste saklama, Xtream Codes, film/dizi kataloğu ve toplu yayın erişilebilirlik taraması tamamlanmış değildir.
