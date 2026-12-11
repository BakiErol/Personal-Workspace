# GEMINI.md

Bu projenin tüm mimari kuralları, kod standartları, tasarım sistemi ve çalışma komutları tek kaynak olarak [`CLAUDE.md`](CLAUDE.md) dosyasında tutulur.

Geliştirme veya inceleme yapmadan önce mutlaka `CLAUDE.md` dosyasını okuyun ve oradaki tüm kurallara (Hexagonal mimari, ArchUnit sınırları, Türkçe `Locale` / `ı`/`i` katlaması, `Clock` enjeksiyonu, atomik JSON, Frost Slate CSS token disiplini) birebir uyun.

## Hızlı Komutlar

```bash
./gradlew test                    # JUnit 5 + ArchUnit
./gradlew :workspace-app:run      # Masaüstü uygulamasını başlat
./gradlew clean test              # Temiz derleme + test
```
