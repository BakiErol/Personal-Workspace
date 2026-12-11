# Personal Workspace (Life OS)

[![CI](https://github.com/BakiErol/Personal-Workspace/actions/workflows/ci.yml/badge.svg)](https://github.com/BakiErol/Personal-Workspace/actions/workflows/ci.yml)

Java 21 ve JavaFX 21 ile geliştirilen; günlük planlama, not alma, görev takibi ve kişisel araçları **Hexagonal Architecture (Ports & Adapters)** prensipleriyle tek bir masaüstü uygulamasında birleştiren modüler çalışma alanı.

## Mevcut Modüller

- **Genel Bakış (`Ctrl+1`):** `WorkspaceLayoutRepository` destekli Bento grid paneli; çoklu çalışma alanı profilleri (`1. Çalışma Alanım` / `2. Çalışma Alanım`), özelleştirilebilir widget seçimi, canlı özet KPI'lar, son notlar, hızlı görev ekleme ve son hesap geçmişi.
- **Notlar Modülü (`Ctrl+2`):** Başlıksız hızlı giriş, 650 ms gecikmeli otomatik kayıt (+ kapanışta güvenli yazım), sabitleme, arşivleme, kart menüsü (`⋮`) üzerinden 5 renk seçimi, hibrit etiketler (`explicitTags` + `#etiket` + Enter-to-tag + çip silme), Türkçe `ı`/`i` duyarsız anlık arama, **Markdown Önizleme (`Ctrl+P`)**, **`.md` dışa aktarma**, **PBKDF2 + AES-256-GCM şifreli `#gizli` not kasası** (5 dk hareketsizlik oto-kilidi) ve 30 günlük salt-okunur çöp kutusu.
- **Görevler Modülü (`Ctrl+3`):** Öncelik (`Yüksek`, `Orta`, `Düşük`), son tarih (gecikme vurgusu), hızlı ekleme, filtreleme (`Tümü` / `Aktif` / `Tamamlanan`), yeniden adlandırma, tamamlananları temizleme ve `~/.personal-workspace/tasks.json` üzerinde atomik JSON kalıcılığı.
- **Hesap Makinesi Modülü (`Ctrl+4`):** `BigDecimal` tabanlı hassas dört işlem, zincirleme hesaplama, ardışık `=`, bağlama duyarlı `%`, Türkçe sayı biçimi (`1.250,5`), kalıcı işlem geçmişi (`calc-history.json`, son 200 kayıt), akıllı Türkçe/İngilizce pano yapıştırma, tam klavye desteği ve sonucu tek tıkla aktif nota aktarma.

## Mimari Kurallar (ArchUnit ile Otomatik Denetlenir)

1. **Çekirdek İzolasyonu:** `workspace-core` modülü yalnızca saf JDK sınıflarını kullanır; `javafx.*`, `java.sql.*` veya `com.fasterxml.*` içermez.
2. **DTO ve Olay Sınır Kapısı:** Tüm `..dto..` ve modül `..event..` tipleri immutable `record` olarak tanımlanır; domain sınıfları dış katmanlara sızdırılmaz.
3. **Çift Yönlü Modül İzolasyonu:** `notes`, `calculator` ve `tasks` çekirdekte birbirini import etmez. Modüller arası bağlantı yalnızca composition root (`WorkspaceDesktopApp` + `WorkspaceModule`) içinde kurulur.
4. **UI → Adapter İzolasyonu:** UI kontrolcüleri somut adaptör sınıflarına doğrudan bağımlı olamaz; port arayüzleri (`NoteSecretVault`, `WorkspaceLayoutStore`) ve servisler üzerinden konuşur.

## Tasarım Sistemi (Frost Slate & Ocean Glass)

- **Ana Zemin:** `#1E4363` → `#35678B` → `#4A7DA1` geçişli derin okyanus/arduvaz gradyanı ve `GaussianBlur` ışık katmanı.
- **Cam Yüzeyler:** Açık buzlu cam kartlar (`rgba(226, 236, 245, 0.80)` / `rgba(238, 245, 251, 0.88)`), koyu cam yan menü (`rgba(18, 42, 64, 0.55)`) ve mat obsidyen (`#111318`) birincil aksiyon butonları.
- **Stil Disiplini:** Tek stil kaynağı `frost-slate.css`; FXML dosyalarında satır içi `style=` kullanılmaz. Token listesi: [`docs/design-tokens.md`](docs/design-tokens.md).

## Kurulum, Test ve Paketleme

### Gereksinimler
- **JDK 21** (Gradle toolchain ile yapılandırılmıştır)

### Test, ArchUnit ve JaCoCo Kapsama Raporu
```bash
./gradlew check
```

### Uygulamayı Çalıştırma
```bash
./gradlew :workspace-app:run
```
IntelliJ IDEA / VS Code üzerinden `com.workspace.app.Main` sınıfı doğrudan da çalıştırılabilir.

### Windows Bağımsız Uygulama Paketi (`jpackage`)
```bash
./gradlew :workspace-app:createWindowsAppImage
```

## Veri Dosyaları (`~/.personal-workspace/`)
- `notes.json` (atomik + `.bak`/`.partial-*.bak` kurtarma + `#gizli` notlar için AES-256-GCM şifreleme)
- `tasks.json`, `calc-history.json`, `layouts.json`, `security.json`, `window-state.json`
- Tüm JSON dosyaları atomik olarak yazılır, bilinmeyen alanları yoksayar ve bozulma durumunda mevcut yedeğin üzerine yazmadan `.bak` oluşturur.
