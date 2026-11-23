# \# CLAUDE.md

# 

# Personal Workspace (Life OS): Java 21 + JavaFX 21 masaüstü uygulaması. Notlar, hesap makinesi ve görevler modülleri, Hexagonal Mimari (Ports \& Adapters).

# 

# \## Komutlar

# 

# ```bash

# ./gradlew test                    # JUnit 5 + ArchUnit (CI da bunu çalıştırır)

# ./gradlew :workspace-app:run      # Uygulamayı başlat

# ./gradlew clean test              # Temiz derleme + test

# ```

# 

# \- JDK 21 (Gradle toolchain), Gradle 8.14 wrapper.

# \- Kullanıcı verisi: `\\\~/.personal-workspace/` (`notes.json`, `layouts.json`, `security.json`).

# 

# \## Modüller

# 

# \- `workspace-core`: saf Java (yalnızca JDK). Domain, servisler, DTO'lar, olaylar, port arayüzleri. Paketler: `notes`, `calculator`, `tasks`, `common.event`.

# \- `workspace-app`: JavaFX arayüzü (`ui`), port adaptörleri (`adapter`), yerleşim modeli (`layout`). Composition root: `WorkspaceDesktopApp`.

# 

# \## Değişmez mimari kurallar (ArchUnit ile denetlenir)

# 

# 1\. `workspace-core` içinde `javafx.\\\*`, `java.sql.\\\*` ve üçüncü parti import yok. Jackson yalnızca `workspace-app` içinde.

# 2\. `..dto..` paketindeki her şey `record` olmalı ve `..domain..` sınıflarına bağımlı olmamalı.

# 3\. `workspace-app` `ui..` paketi `com.workspace.core..domain..` sınıflarını import edemez. Servis ve DTO kullanılır.

# 4\. `notes`, `calculator` (ve yeni modüller) çekirdekte birbirini import etmez. Modüller arası bağlantı yalnızca `WorkspaceDesktopApp` içinde kurulur (ADR 003), örn. `CalculatorController` → `notesController::appendCalculation`.

# 5\. Depolama `NoteRepository`, `CalculationHistoryRepository`, `TaskRepository` portlarının arkasındadır.

# 

# Yeni kural veya modül eklerken ilgili ArchUnit testini de güncelle.

# 

# \## Kod kuralları

# 

# \- `.editorconfig`: UTF-8, 4 boşluk girinti, dosya sonunda satır sonu, satır sonu boşluklarını sil (`.md` hariç).

# \- İş mantığı ve durum makineleri çekirdek servislerde yaşar (`NoteService`, `CalculatorSession`). Controller'lar sadece arayüzü çizer.

# \- Zaman için `Clock` enjekte edilir. `LocalDateTime.now()` doğrudan çağrılmaz. Testlerde sabit/mutable saat kullanılır.

# \- Olaylar `EventBus` üzerinden yayınlanır. Olaylar immutable `record` ve `DomainEvent` uygular. UI dinleyicileri `Platform.runLater` ile çalışır.

# \- Kurucularda `Objects.requireNonNull(x, "... null olamaz.")`. Hata ve kullanıcı mesajları Türkçe.

# \- Türkçe metin karşılaştırmasında `Locale.of("tr", "TR")` kullan. Etiket karşılaştırmada `TagExtractor.foldTurkishI` / `matches` / `containsTag` kullan (`ı`/`i` katlaması).

# \- Para ve hesaplama `BigDecimal`. Bölme 10 basamak, `HALF\\\_UP`.

# \- JSON yazımı atomiktir: geçici dosyaya yaz, sonra `ATOMIC\\\_MOVE`. Bozuk dosya `.bak` olarak yedeklenir, mevcut yedeğin üzerine yazılmaz. Tek bozuk kayıt tüm veriyi kaybettirmemeli.

# \- Bilinmeyen JSON alanları yok sayılır (geriye/ileriye dönük uyumluluk).

# 

# \## Arayüz ve tasarım

# 

# \- \*\*Tema ve Tek Kaynak:\*\* Tema "Frost Slate \& Ocean Glass" (soğuk arduvaz-okyanus gradyan zemin üzerinde katmanlı buzlu cam kartlar). Tek stil kaynağı: `workspace-app/src/main/resources/com/workspace/app/ui/frost-slate.css`. Token listesi: `docs/design-tokens.md`.

# \- \*\*Stil Disiplini:\*\* FXML içinde satır içi `style=` kullanma. Tüm renk, saydamlık, yarıçap ve gölge değerlerini CSS token'larından al.

# \- \*\*Yerleşim ve Bileşen Tipi:\*\*

# &#x20; - \*\*Sol Kenar Çubuğu (Sidebar):\*\* Koyu yarı saydam cam panel üzerinde kategorize edilmiş dikey menü, seçili sekmede yuvarlatılmış açık cam vurgu hapı (`pill`), sağda dairesel bildirim/sayaç rozetleri ve en altta ilerleme/kota çubuğu.

# &#x20; - \*\*Üst Araç Çubuğu:\*\* Sol/ortada kısayol rozetli (`Ctrl+K` / `⌘K`) yüzen arama kapsülü, sağda dairesel cam yardımcı ikon butonları.

# &#x20; - \*\*Modüler Kart Izgarası:\*\* Üstte büyük karşılama/sayfa başlığı ve kapsül aksiyon butonları; ana alanda geniş köşeli asimetrik büyük çalışma kartları ve altında 4 sütunlu kompakt özet/KPI kartları (sol üstte yuvarlatılmış kare ikon rozeti, sağ üstte durum/değişim rozeti, ortada kalın ana değer, altta ikincil açıklama).

# &#x20; - \*\*Köşe Yuvarlaklığı:\*\* Ana kartlarda `18px–24px`, ikon rozetlerinde `10px–12px`, butonlarda, sekme seçicilerde ve arama çubuğunda tam yuvarlatılmış hap (`999px`) formu kullanılır.

# \- \*\*Renk Sistemi:\*\*

# &#x20; - \*\*Ana Zemin (Canvas):\*\* Derin okyanus/arduvaz mavisi geçişli gradyan (`#1E4363` → `#35678B` → `#4A7DA1`).

# &#x20; - \*\*Açık Buzlu Cam Kartlar:\*\* Yüksek okunabilirlik sunan buz mavisi / kırık beyaz yarı saydam dolgu (`rgba(226, 236, 245, 0.80)`, vurgulu/aktif yüzeylerde `rgba(238, 245, 251, 0.88)`).

# &#x20; - \*\*Koyu Cam Paneller (Sidebar \& Arama Çubuğu):\*\* Derin lacivert-arduvaz yarı saydam yüzey (`rgba(18, 42, 64, 0.55)`) üzerinde beyaz (`#FFFFFF`) ve yumuşak buz mavisi (`#B8D0E4`) metin.

# &#x20; - \*\*Tipografi Kontrastı:\*\* Açık buzlu cam kartlar üzerinde koyu lacivert-kömür ana metin (`#111827` / `#162230`) ve arduvaz ikincil metin (`#526477`).

# &#x20; - \*\*Birincil Aksiyon \& Aktif Seçici:\*\* Mat obsidyen/kömür (`#111318`) dolgulu hap butonlar ve üzerinde saf beyaz (`#FFFFFF`) metin.

# &#x20; - \*\*Vurgu ve Kategori Renkleri:\*\* Gökyüzü mavisi (`#5CB8E6`), zümrüt yeşili (`#34A873`), mercan turuncusu (`#E66A4E`) ve sıcak kehribar (`#F0A830`).

# \- \*\*Saydamlık ve Glassmorphism Efektleri:\*\*

# &#x20; - Arayüz katmanlı buzlu cam (`glassmorphism`) estetiği kullanır; tüm kart ve paneller arka plan gradyanını yumuşakça süzen yarı saydam alfa dolgulara sahiptir.

# &#x20; - Cam kenar etkisini vurgulamak için panellerde `1px` yarı saydam açık kenarlık (`rgba(255, 255, 255, 0.25)` açık kartlarda, `rgba(255, 255, 255, 0.14)` koyu panellerde) ve yumuşak `DropShadow` kullanılır.

# &#x20; - JavaFX'te doğrudan CSS `backdrop-filter` bulunmadığından buzlu cam derinliği; arka plan katmanında `GaussianBlur` + yarı saydam alfa renk katmanları ve ince iç/dış kenarlık kombinasyonuyla sağlanır.

# \- \*\*Token Senkronizasyonu:\*\* `NoteColor` enum'u ile CSS `-note-\\\*` token'ları bu buzlu/pastel-canlı paletle (`#5CB8E6`, `#34A873`, `#E66A4E`, `#F0A830` vb.) birebir aynı kalmalı.

# 

# \## Notlar modülü

# 

# \- Etiketler hibrittir: `Note.explicitTags` (saklanır) + içerikten `TagExtractor` ile çıkarılan etiketler. `Note.tags()` birleşimi döner (ADR 003 explicit tags).

# \- Silme iki aşamalıdır: çöp kutusu (30 gün, `purgeExpired`) ve kalıcı silme (`emptyTrash`).

# \- Otomatik kayıt 650 ms gecikmeli. Kayıt hatasında 3 sn sonra tekrar denenir.

# 

# \## Dikkat edilecekler

# 

# \- `NoteSecretManager` (parola) henüz arayüze bağlı değil. `#gizli` notlar için maskeleme tamamlanmadı.

# \- `TaskService` için adaptör ve arayüz yok. `WidgetDefinition` / `WorkspaceLayoutRepository` arayüze bağlı değil.

# \- `docs/adr/` altında iki dosya `003` numaralı, biri `004`'e taşınmalı.

# \- Yeni özellik eklerken sırayla: çekirdek servis + test → DTO → adaptör → controller/FXML → `WorkspaceDesktopApp` bağlantısı.

