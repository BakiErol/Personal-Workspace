# Personal Workspace (Life OS)

Java 21 ve JavaFX 21 ile gelistirilen, Hexagonal (Ports & Adapters) mimariye sahip moduler kisisel calisma alani uygulamasi.

## Mimari Kurallar
1. **Cekirdek Izolasyonu:** workspace-core modulu UI veya veritabani bagimliligi icermez.
2. **DTO Siniri:** Katmanlar arasi iletisim immutable record tipleri uzerinden yurutulur.
3. **Use-Case Servisleri:** Tum is ve durum kurallari cekirdek servislerde yasar.
4. **Repository Soyutlamasi:** Veri erisimi cekirdekteki port arayuzleriyle soyutlanir.

## Tasarim Sistemi (Atelier Noir & Brass)
- Zemin: #0B0B0F | Kart & Rakam Tusu: #16161E | Yardimci Tus: #1D1D27 | Kenarlik: #282834
- Ana Metin: #F4F1EA | Ikincil Metin: #9E9B95
- Vurgular: Altin #D4AF37 (uzerinde #0B0B0F metin), Sampanya Pirinc #C5A880, Adacayi #43634C
