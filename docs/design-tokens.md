# Frost Slate & Ocean Glass — Tasarım Token Referansı

Uygulama "Frost Slate & Ocean Glass" temasını kullanır (soğuk arduvaz-okyanus gradyan zemin üzerinde katmanlı buzlu cam kartlar). Tüm arayüz renkleri, saydamlıklar, kenarlıklar ve gölge efektleri `workspace-app/src/main/resources/com/workspace/app/ui/frost-slate.css` dosyasında tanımlı token'lardan gelir; FXML dosyalarında satır içi `style=` kullanılmaz.

## Yüzey ve Metin Token'ları

| Token | Değer | Kullanım Yeri |
| :--- | :--- | :--- |
| `-bg-canvas-gradient` | `#1E4363` → `#35678B` → `#4A7DA1` | Ana pencere okyanus-arduvaz geçişli zemini |
| `-glass-card` | `rgba(226, 236, 245, 0.80)` | Açık buzlu cam ana kartlar ve KPI kartları |
| `-glass-card-elevated` | `rgba(238, 245, 251, 0.88)` | Vurgulu/aktif cam yüzeyler, yan liste ve metin editörü |
| `-glass-dark` | `rgba(18, 42, 64, 0.55)` | Sol kenar çubuğu (sidebar) ve yüzen üst arama kapsülü |
| `-border-glass-light` | `rgba(255, 255, 255, 0.25)` | Açık buzlu cam kartların `1px` dış kenarlığı |
| `-border-glass-dark` | `rgba(255, 255, 255, 0.14)` | Koyu cam panellerin `1px` dış kenarlığı |
| `-text-primary` | `#111827` | Açık cam kartlar üzerindeki ana başlık ve içerik metni |
| `-text-primary-alt` | `#162230` | Açık cam buton ve etiket rozet metni |
| `-text-secondary` | `#526477` | İkincil açıklamalar ve pasif etiketler |
| `-text-on-dark` | `#FFFFFF` | Koyu cam paneller ve mat obsidyen butonlar üzerindeki ana metin |
| `-text-on-dark-muted` | `#B8D0E4` | Koyu cam paneller üzerindeki ikincil/pasif metin |
| `-text-error` | `#E66A4E` | Hata mesajları |
| `-accent-obsidian` | `#111318` | Birincil aksiyon hap butonları ve `=` tuşu (üzerinde `#FFFFFF` metin) |
| `-accent-sky` | `#5CB8E6` | Gökyüzü mavisi vurgu (operatörler, odak kenarlığı, rozet) |
| `-accent-emerald` | `#34A873` | Zümrüt yeşili vurgu (`AC` tuşu ve başarı/geçmiş KPI) |
| `-accent-coral` | `#E66A4E` | Mercan turuncusu vurgu (silme/uyarı ve arşiv/çöp KPI) |
| `-accent-amber` | `#F0A830` | Sıcak kehribar vurgu (sabitleme rozeti ve sabit KPI) |

## Not Kartı Renkleri (`NoteColor`)

Eski tema adları (`BRASS`, `SAGE`, `RUST`, `SLATE`) geriye dönük uyumluluk için `NoteColor.fromString(...)` içinde otomatik eşlenir (`BRASS→AMBER`, `SAGE→EMERALD`, `RUST→CORAL`, `SLATE→SKY`).

| Enum | Token | Hex |
| :--- | :--- | :--- |
| `DEFAULT` | `-note-default` | `#64748B` |
| `SKY` | `-note-sky` | `#5CB8E6` |
| `EMERALD` | `-note-emerald` | `#34A873` |
| `CORAL` | `-note-coral` | `#E66A4E` |
| `AMBER` | `-note-amber` | `#F0A830` |

## Görsel Kurallar
1. Ana kartlarda `18px–24px`, ikon rozetlerinde `10px–12px`, butonlarda ve arama kapsülünde tam yuvarlatılmış hap (`999px`) köşe formu kullanılır.
2. Tüm cam panellerde arka plan gradyanını süzen yarı saydam alfa dolgular, `1px` yarı saydam kenarlık ve yumuşak `DropShadow` ile arka plan `GaussianBlur` katmanı birlikte kullanılır.
3. Mat obsidyen (`#111318`) birincil aksiyon butonları üzerinde metin rengi her zaman `#FFFFFF` (`-text-on-dark`) olmalıdır.
