# ADR 002: Düz Markdown İçerik ve Satır İçi Etiketler

- **Durum:** Geçersiz kılındı (ADR-003-explicit-tags ile genişletildi)
- **Tarih:** 2026-11

## Bağlam
Notlar modülünde hem masaüstünde hızlı metin girişi sağlanması hem de verilerin yerel JSON dosyası (`notes.json`) ile ileride eklenecek REST API ve mobil istemciler arasında kayıpsız taşınması gerekiyor. Zengin metin formatları arayüz bağımlılığı yaratırken, ayrı etiket tabloları veri yapısını ve çoklu cihaz senkronizasyonunu karmaşıklaştırır.

## Karar
1. `Note.content` alanı editörden bağımsız düz metin (Markdown uyumlu `String`) olarak saklanır.
2. Etiketler (`#etiket`) ayrı bir veri yapısı veya ilişkisel tablo olarak tutulmaz; çekirdekteki `TagExtractor` sınıfı aracılığıyla metin içinden deterministik regex ile çıkarılır, Türkçe `Locale` kurallarına göre küçük harfe normalleştirilir ve tekilleştirilir.

## Alternatifler
- Zengin metin (HTML / RTF) saklamak: JavaFX `WebView` veya `HTMLEditor` bağımlılığı doğurur ve mobil istemcilerde biçim dönüştürme maliyeti yaratır.
- Ayrı bir etiket alanı (`Set<String> tags`) tutmak: Metin her düzenlendiğinde etiket listesini senkron tutma zorunluluğu ve gereksiz veri tekrarı oluşturur.

## Sonuçlar
- (+) JSON serileştirme sadeleşir; tüm platformlarda (JavaFX, Flutter, PWA) aynı ham içerik doğrudan işlenir.
- (+) Metin içine yazılan veya silinen etiketler anında güncellenir, veri tutarsızlığı yaşanmaz.
- (−) Etiket bazlı filtreleme yapılırken her sorguda not içeriği üzerinden etiket çıkarımı çalışır.