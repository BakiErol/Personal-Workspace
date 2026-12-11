# ADR 001: Hexagonal Mimari (Ports & Adapters)

- **Durum:** Kabul edildi
- **Tarih:** 2026-11

## Bağlam
Proje; hesap makinesi, notlar ve ileride görevler gibi modülleri tek uygulamada toplayacak. Arayüz (JavaFX) ve depolama (RAM, JSON, SQLite) zamanla değişecek, ileride aynı iş mantığı REST API üzerinden mobil istemcilere de açılacak.

## Karar
Proje iki Gradle modülüne ayrıldı:
- `workspace-core`: saf Java (yalnızca JDK). İş kuralları, servisler, DTO'lar, olaylar ve port arayüzleri.
- `workspace-app`: JavaFX arayüzü ve port adaptörleri.

Dört kural bu ayrımı korur:
1. Core'da javafx, java.sql veya üçüncü parti import yoktur.
2. Katmanlar arası veri yalnızca immutable record DTO'larla geçer.
3. İş ve durum mantığı çekirdek servislerinde yaşar.
4. Depolama core'daki port arayüzlerinin arkasındadır.

Kurallar 1 ve 2 (DTO'ların record olması ve domain nesnelerini sızdırmaması), modül izolasyonuyla birlikte ArchUnit testleriyle (`ArchitectureTest`, `AppArchitectureTest`) otomatik denetlenir.

## Alternatifler
- Tek modül, tür bazlı paketleme (models, services): daha hızlı başlanır ama UI ve iş mantığı iç içe geçer.
- JAR'ı mobil uygulamaya gömmek: iOS JVM çalıştırmadığı için elendi.

## Sonuçlar
- (+) UI veya depolama değişince core'a dokunulmaz, core kolay test edilir.
- (+) Ek bir istemci (REST API) core'un önüne eklenebilir.
- (−) Port, DTO ve adaptör katmanları küçük işler için fazladan kod gerektirir.
