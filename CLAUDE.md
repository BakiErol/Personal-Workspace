# CLAUDE.md

Personal Workspace (Life OS): Java 21 + JavaFX 21 masaüstü uygulaması. Genel Bakış (Bento), Notlar, Görevler ve Hesap Makinesi modülleri; Hexagonal Mimari (Ports & Adapters).

## Komutlar

```bash
./gradlew check                             # JUnit 5 + ArchUnit + JaCoCo (CI bunu çalıştırır)
./gradlew test                              # JUnit 5 + ArchUnit
./gradlew :workspace-app:run                # Uygulamayı başlat
./gradlew :workspace-app:createWindowsAppImage  # JDK 21 jpackage Windows paketi
./gradlew clean check                       # Temiz derleme + test + kapsama
```

- JDK 21 (Gradle toolchain), Gradle 8.14 wrapper, `gradle/libs.versions.toml` sürüm kataloğu.
- `gradle.properties` içindeki `-Dfile.encoding=COMPAT` ayarı Türkçe karakterli Windows yollarında (`Masaüstü`) Gradle `@argfile` sorununu önler; `JavaCompile` açıkça `UTF-8` kullanır.
- Kullanıcı verisi: `~/.personal-workspace/` (`notes.json`, `tasks.json`, `calc-history.json`, `layouts.json`, `security.json`, `window-state.json`).

## Modüller

- `workspace-core`: saf Java (yalnızca JDK). Domain, servisler, DTO'lar, olaylar, port arayüzleri (`NoteRepository`, `NoteSecretVault`, `TaskRepository`, `CalculationHistoryRepository`). Paketler: `notes`, `calculator`, `tasks`, `common.event`.
- `workspace-app`: JavaFX arayüzü (`ui` — `WorkspaceModule`, `DashboardController`, `NotesController`, `TasksController`, `CalculatorController`, `MarkdownPreviewRenderer`), port adaptörleri (`adapter` — `JsonMapperFactory`, `AtomicJsonWriter`, `FileBackupSupport`, `JsonNoteRepository`, `NoteSecretManager`, `JsonTaskRepository`, `JsonCalculationHistoryRepository`, `WorkspaceLayoutRepository`, `WindowStateRepository`), yerleşim modeli (`layout` — `WidgetDefinition`, `WidgetSpan`, `WorkspaceLayoutStore`). Composition root: `WorkspaceDesktopApp`.

## Değişmez Mimari Kurallar (ArchUnit ile Denetlenir)

1. `workspace-core` içinde `javafx.*`, `java.sql.*`, `com.fasterxml.*` ve üçüncü parti import yok. Jackson yalnızca `workspace-app` içinde.
2. `..dto..` paketindeki her şey `record` olmalı ve `..domain..` sınıflarına bağımlı olmamalı.
3. Modül `..event..` sınıfları immutable `record` olmalı ve `DomainEvent` uygulamalı.
4. `workspace-app` `ui..` paketi `com.workspace.core..domain..` sınıflarını import edemez.
5. `WorkspaceDesktopApp` dışındaki `ui..` sınıfları `com.workspace.app.adapter..` sınıflarını doğrudan import edemez (ADR 003 / 005).
6. `notes`, `calculator`, `tasks` çekirdekte birbirini çift yönlü import edemez. Modüller arası bağlantı yalnızca `WorkspaceDesktopApp` içinde kurulur.

Yeni kural veya modül eklerken ilgili ArchUnit testini de güncelle.

## Kod Kuralları

- `.editorconfig`: UTF-8, 4 boşluk girinti, dosya sonunda satır sonu (`\n`), satır sonu boşluklarını sil (`.md` hariç).
- İş mantığı ve durum makineleri çekirdek servislerde yaşar (`NoteService`, `CalculatorSession`, `TaskService`). Controller'lar sadece arayüzü çizer.
- Zaman için `Clock` enjekte edilir. Üretim kodunda `LocalDateTime.now()` doğrudan çağrılmaz. Testlerde sabit/mutable saat kullanılır.
- Olaylar `EventBus` üzerinden yayınlanır. Tüm `Subscription` token'ları saklanır ve `dispose()` içinde iptal edilir. UI dinleyicileri `Platform.runLater` ile çalışır.
- Kurucularda `Objects.requireNonNull(x, "... null olamaz.")`. Hata ve kullanıcı mesajları Türkçe.
- Türkçe metin karşılaştırmasında `Locale.of("tr", "TR")`, teknik enum/kimlik büyük harfe çevirmede `Locale.ROOT` kullan. Etiket karşılaştırmada `TagExtractor.foldTurkishI` / `matches` / `containsTag` kullan (`ı`/`i` katlaması).
- Para ve hesaplama `BigDecimal`. Bölme 10 basamak, `HALF_UP`.
- Tüm JSON adaptörleri ortak `JsonMapperFactory`, `AtomicJsonWriter` ve `FileBackupSupport` kullanır: atomik yazım (`ATOMIC_MOVE`), mevcut yedeği ezmeden `.bak` yedekleme, tek bozuk kaydı atlama ve bilinmeyen JSON alanlarını yoksayma (`FAIL_ON_UNKNOWN_PROPERTIES = false`).

## Arayüz ve Tasarım (Frost Slate & Ocean Glass)

- **Tek Stil Kaynağı:** `workspace-app/src/main/resources/com/workspace/app/ui/frost-slate.css`. Token listesi: `docs/design-tokens.md`.
- **Stil Disiplini:** FXML içinde satır içi `style=` kullanma. Tüm renk, saydamlık, kenarlık ve gölge değerlerini CSS token'larından al.
- **Kabuk Düzeni (`WorkspaceModule`):**
  - **Sol Kenar Çubuğu:** Koyu cam panel (`-glass-dark`) üzerinde `Genel Bakış` (`Ctrl+1`), `Notlar` (`Ctrl+2`), `Görevler` (`Ctrl+3`), `Hesap Makinesi` (`Ctrl+4`) sekmeleri ve canlı sayaç rozetleri.
  - **Toast Bildirimleri & Pencere Durumu:** Sağ altta hafif obsidyen toast bildirimi; pencere boyutu/konumu ve son aktif sekme `window-state.json` içinde saklanır.
  - **Not Kartı Aksiyonları:** `⋮` bağlam menüsü (Sabitle, Renk alt menüsü, Dışa Aktar `.md`, Arşivle, Çöpe Taşı, Geri Yükle), editörde Markdown Önizleme (`Ctrl+P`) ve `#gizli` kasa kilit ekranı.
- **Token Senkronizasyonu:** `NoteColor` enum'u ile CSS `-note-*` token'ları birebir aynı kalmalı.

## Notlar ve Gizli Kasa

- Etiketler hibrittir: `Note.explicitTags` + içerikten `TagExtractor` ile çıkarılan etiketler (`Note.tags()` ekleme sırasını korur, ADR 004).
- `#gizli` notlar `NoteSecretManager` (PBKDF2WithHmacSHA256 + AES-256-GCM) ile diskte şifreli saklanır; 5 dakika hareketsizlikte otomatik kilitlenir (ADR 005).
- Silme iki aşamalıdır: 30 günlük salt-okunur çöp kutusu (`purgeExpired`) ve kalıcı silme (`emptyTrash`).
- Otomatik kayıt 650 ms gecikmeli; hata durumunda 3 sn sonra tekrar denenir ve kapanışta (`stop`) hemen diske yazılır.

## Geliştirme Sırası

Yeni özellik eklerken sırayla: çekirdek domain/servis + birim testi → DTO/event → adaptör + testi → controller/FXML/CSS → `WorkspaceModule` / `WorkspaceDesktopApp` bağlantısı → ArchUnit kontrolü.
