# CLAUDE.md

Personal Workspace (Life OS): Java 21 + JavaFX 21 masaüstü uygulaması. Notlar, hesap makinesi ve görevler modülleri; Hexagonal Mimari (Ports & Adapters).

## Komutlar

```bash
./gradlew test                    # JUnit 5 + ArchUnit (CI da bunu çalıştırır)
./gradlew :workspace-app:run      # Uygulamayı başlat
./gradlew clean test              # Temiz derleme + test
```

- JDK 21 (Gradle toolchain), Gradle 8.14 wrapper.
- Kullanıcı verisi: `~/.personal-workspace/` (`notes.json`, `tasks.json`, `calc-history.json`, `layouts.json`, `security.json`, `window-state.json`).

## Modüller

- `workspace-core`: saf Java (yalnızca JDK). Domain, servisler, DTO'lar, olaylar, port arayüzleri. Paketler: `notes`, `calculator`, `tasks`, `common.event`.
- `workspace-app`: JavaFX arayüzü (`ui`), port adaptörleri (`adapter`), yerleşim modeli (`layout`). Composition root: `WorkspaceDesktopApp`.

## Değişmez Mimari Kurallar (ArchUnit ile Denetlenir)

1. `workspace-core` içinde `javafx.*`, `java.sql.*`, `com.fasterxml.*` ve üçüncü parti import yok. Jackson yalnızca `workspace-app` içinde.
2. `..dto..` paketindeki her şey `record` olmalı ve `..domain..` sınıflarına bağımlı olmamalı.
3. `..event..` paketindeki olaylar immutable `record` olmalı ve `DomainEvent` arayüzünü uygulamalı.
4. `workspace-app` `ui..` paketi `com.workspace.core..domain..` sınıflarını import edemez. Yalnızca servis ve DTO kullanılır.
5. `notes`, `calculator`, `tasks` (ve yeni modüller) çekirdekte birbirini çift yönlü olarak import edemez. Modüller arası bağlantı yalnızca `WorkspaceDesktopApp` içinde kurulur (ADR 003).
6. Depolama `NoteRepository`, `CalculationHistoryRepository`, `TaskRepository` portlarının arkasındadır.

Yeni kural veya modül eklerken ilgili ArchUnit testini de güncelle.

## Kod Kuralları

- `.editorconfig`: UTF-8, 4 boşluk girinti, dosya sonunda satır sonu (`\n`), satır sonu boşluklarını sil (`.md` hariç).
- İş mantığı ve durum makineleri çekirdek servislerde yaşar (`NoteService`, `CalculatorSession`, `TaskService`). Controller'lar sadece arayüzü çizer.
- Zaman için `Clock` enjekte edilir. Üretim kodunda `LocalDateTime.now()` doğrudan çağrılmaz. Testlerde sabit/mutable saat kullanılır.
- Olaylar `EventBus` üzerinden yayınlanır. Aboneliklerin (`Subscription`) yaşam döngüsü yönetilir ve kapanışta iptal edilir. UI dinleyicileri `Platform.runLater` ile çalışır.
- Kurucularda `Objects.requireNonNull(x, "... null olamaz.")`. Hata ve kullanıcı mesajları Türkçe.
- Türkçe metin karşılaştırmasında `Locale.of("tr", "TR")`, teknik enum/kimlik büyük harfe çevirmede `Locale.ROOT` kullan. Etiket karşılaştırmada `TagExtractor.foldTurkishI` / `matches` / `containsTag` kullan (`ı`/`i` katlaması).
- Para ve hesaplama `BigDecimal`. Bölme 10 basamak, `HALF_UP`.
- JSON yazımı atomiktir (`AtomicJsonWriter`): geçici dosyaya yaz, sonra `ATOMIC_MOVE`. Bozuk dosya `.bak` olarak yedeklenir, mevcut yedeğin üzerine yazılmaz. Tek bozuk kayıt tüm veriyi kaybettirmemeli.
- Bilinmeyen JSON alanları yok sayılır (`FAIL_ON_UNKNOWN_PROPERTIES = false`, geriye/ileriye dönük uyumluluk).

## Arayüz ve Tasarım (Frost Slate & Ocean Glass)

- **Tek Stil Kaynağı:** `workspace-app/src/main/resources/com/workspace/app/ui/frost-slate.css`. Token listesi: `docs/design-tokens.md`.
- **Stil Disiplini:** FXML içinde satır içi `style=` kullanma. Tüm renk, saydamlık, kenarlık ve gölge değerlerini CSS token'larından al.
- **Kabuk Düzeni:**
  - **Sol Kenar Çubuğu (Sidebar):** Koyu yarı saydam cam panel (`-glass-dark`) üzerinde dikey sekme menüsü, seçili sekmede açık cam vurgu hapı (`active-tab`) ve sağda canlı sayaç rozetleri.
  - **Sayfa Başlığı & Ana Cam Yüzey:** Üstte modül başlığı ve alt başlık; altında tek katmanlı geniş açık buzlu cam çalışma yüzeyi (`-glass-card`).
  - **Not Kartı Aksiyonları:** Kart üzerinde hover/tıklama ile açılan `⋮` bağlam menüsü (Sabitle, Renk alt menüsü, Arşivle, Çöpe Taşı, Geri Yükle).
- **Renk Sistemi:**
  - Ana zemin: `#1E4363` → `#35678B` → `#4A7DA1` geçişli gradyan + `GaussianBlur` ambiyans katmanı.
  - Açık cam kartlar: `rgba(226, 236, 245, 0.80)` / `rgba(238, 245, 251, 0.88)`; koyu cam paneller: `rgba(18, 42, 64, 0.55)`.
  - Birincil aksiyonlar: mat obsidyen (`#111318`) üzerinde saf beyaz (`#FFFFFF`) metin.
  - Kategori vurguları: Gökyüzü (`#5CB8E6`), Zümrüt (`#34A873`), Mercan (`#E66A4E`), Kehribar (`#F0A830`).
- **Token Senkronizasyonu:** `NoteColor` enum'u ile CSS `-note-*` token'ları birebir aynı kalmalı.

## Notlar Modülü

- Etiketler hibrittir: `Note.explicitTags` (saklanır) + içerikten `TagExtractor` ile çıkarılan etiketler. `Note.tags()` birleşimi döner (ADR 004).
- Silme iki aşamalıdır: çöp kutusu (30 gün, `purgeExpired`) ve kalıcı silme (`emptyTrash`). Çöp kutusundaki notlar editörde salt okunurdur.
- Otomatik kayıt 650 ms gecikmeli; hata durumunda 3 sn sonra tekrar denenir ve uygulama kapanışında (`stop`) bekleyen değişiklikler hemen diske yazılır.

## Geliştirme Sırası

Yeni özellik eklerken sırayla: çekirdek domain/servis + birim testi → DTO/event → adaptör + testi → controller/FXML/CSS → `WorkspaceDesktopApp` bağlantısı → ArchUnit kontrolü.
