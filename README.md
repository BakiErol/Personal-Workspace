# Personal Workspace (Life OS)

[![CI](https://github.com/BakiErol/Personal-Workspace/actions/workflows/ci.yml/badge.svg)](https://github.com/BakiErol/Personal-Workspace/actions/workflows/ci.yml)

Java 21 ve JavaFX 21 ile geliştirilen; günlük planlama, not alma ve kişisel araçları **Hexagonal Architecture (Ports & Adapters)** prensipleriyle tek bir masaüstü uygulamasında birleştiren modüler çalışma alanı.

## Mevcut Modüller

- **Notlar Modülü:** Başlıksız sıfır sürtünmeli giriş, 650 ms gecikmeli otomatik kayıt, sabitleme, arşivleme, 5 renk kart etiketi, metin içi `#etiket` çıkarımı, Türkçe büyük/küçük harf duyarsız anlık arama, 30 günlük çöp kutusu ve `~/.personal-workspace/notes.json` üzerinde atomik JSON kalıcılığı.
- **Hesap Makinesi Modülü:** `BigDecimal` tabanlı hassas dört işlem, zincirleme hesaplama, ardışık `=`, bağlama duyarlı `%`, Türkçe sayı biçimi (`1.250,5`), işlem geçmişi katmanı, tam klavye/pano desteği ve sonucu tek tıkla aktif nota aktarma.

## Mimari Kurallar

1. **Çekirdek İzolasyonu:** `workspace-core` modülü yalnızca saf JDK sınıflarını kullanır; `javafx.*`, `java.sql.*` veya üçüncü parti kütüphane içermez.
2. **DTO Sınır Kapısı:** UI ve dış adaptörler domain varlıklarıyla doğrudan konuşmaz; katmanlar arası veri immutable `record` DTO'lar üzerinden taşınır.
3. **Use-Case Odaklı Servisler:** Tüm iş kuralları ve durum makineleri (`CalculatorSession`, `NoteService`) çekirdek servislerde yaşar.
4. **Repository Soyutlaması ve Modül İzolasyonu:** Depolama `NoteRepository` / `CalculationHistoryRepository` portlarının arkasındadır. Özellik modülleri çekirdekte birbirini import etmez; kurallar **ArchUnit** testleriyle otomatik denetlenir.

## Tasarım Sistemi (Atelier Noir & Brass)

- **Zemin & Yüzey:** `#0B0B0F` (Obsidian Ink), `#16161E` (Charcoal Noir), `#1D1D27` (Elevated Slate), `#282834` (Kenarlık)
- **Metin:** `#F4F1EA` (Ana metin), `#9E9B95` (İkincil metin), `#C4624B` (Hata)
- **Vurgular:** `#D4AF37` (Altın — üzerinde `#0B0B0F` metin), `#C5A880` (Şampanya Pirinç), `#43634C` (Adaçayı)
- Ayrıntılı token listesi için [`docs/design-tokens.md`](docs/design-tokens.md) dosyasına bakabilirsiniz.

## Kurulum ve Çalıştırma

### Gereksinimler
- **JDK 21** (Gradle toolchain ile yapılandırılmıştır)

### Testleri Çalıştırma (JUnit 5 + ArchUnit)
```bash
./gradlew test
```

### Uygulamayı Çalıştırma
```bash
./gradlew :workspace-app:run
```
IntelliJ IDEA'da `com.workspace.app.Main` sınıfını doğrudan da çalıştırabilirsiniz.

Notlar `~/.personal-workspace/notes.json` dosyasında saklanır. Dosya bozulursa `notes.json.bak` olarak yedeklenir ve uygulama boş açılır; tek tek bozuk kayıtlar atlanır, sağlam notlar yüklenmeye devam eder.
