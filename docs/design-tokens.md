# Frost Slate & Ocean Glass — Tasarım Token Referansı

Uygulama "Frost Slate & Ocean Glass" temasını kullanır (soğuk arduvaz-okyanus gradyan zemin üzerinde katmanlı buzlu cam kartlar). Tüm arayüz renkleri, saydamlıklar, kenarlıklar ve gölge efektleri `workspace-app/src/main/resources/com/workspace/app/ui/frost-slate.css` dosyasında tanımlı token'lardan gelir; FXML dosyalarında satır içi `style=` kullanılmaz.

## Yüzey, Gölge ve Metin Token'ları

| Token | Değer | Kullanım Yeri |
| :--- | :--- | :--- |
| `-bg-canvas-gradient` | `#1E4363` → `#35678B` → `#4A7DA1` | Ana pencere okyanus-arduvaz geçişli zemini |
| `-ambient-orb-primary` | `rgba(92, 184, 230, 0.28)` | Arka plan `GaussianBlur` birincil ışık katmanı |
| `-ambient-orb-secondary` | `rgba(52, 168, 115, 0.18)` | Arka plan `GaussianBlur` ikincil ışık katmanı |
| `-glass-card` | `rgba(226, 236, 245, 0.80)` | Açık buzlu cam ana çalışma yüzeyi ve kartlar |
| `-glass-card-elevated` | `rgba(238, 245, 251, 0.88)` | Vurgulu cam yüzeyler, yan liste ve metin editörü |
| `-glass-card-hover` | `rgba(238, 245, 251, 0.96)` | Kart ve tuş hover yüzeyi |
| `-glass-card-pressed` | `rgba(210, 224, 238, 0.92)` | Tuş basılı yüzeyi |
| `-surface-popup` | `#EEF5FB` | Kart bağlam menüsü (`⋮`) açılır yüzeyi |
| `-glass-dark` | `rgba(18, 42, 64, 0.55)` | Sol kenar çubuğu (sidebar) koyu cam yüzeyi |
| `-glass-dark-hover` | `rgba(255, 255, 255, 0.12)` | Koyu cam menü öğesi hover dolgusu |
| `-glass-dark-active` | `rgba(238, 245, 251, 0.20)` | Seçili sekme vurgu hapı dolgusu |
| `-badge-glass-bg` | `rgba(255, 255, 255, 0.18)` | Pasif kenar çubuğu sayaç rozeti |
| `-border-glass-light` | `rgba(255, 255, 255, 0.25)` | Açık buzlu cam kartların `1px` dış kenarlığı |
| `-border-glass-dark` | `rgba(255, 255, 255, 0.14)` | Koyu cam panellerin `1px` dış kenarlığı |
| `-border-subtle` | `rgba(17, 24, 39, 0.10)` | İnce ayırıcı ve kontrol kenarlıkları |
| `-hover-subtle` | `rgba(17, 24, 39, 0.08)` | İkincil ikon/menü düğmesi hover dolgusu |
| `-scrollbar-thumb` | `rgba(82, 100, 119, 0.35)` | İnce kaydırma çubuğu tutamacı |
| `-shadow-sidebar` | `rgba(10, 24, 38, 0.28)` | Sol kenar çubuğu gölge rengi |
| `-shadow-surface` | `rgba(16, 36, 56, 0.18)` | Ana cam yüzey gölge rengi |
| `-text-primary` | `#111827` | Açık cam kartlar üzerindeki ana metin |
| `-text-primary-alt` | `#162230` | Açık cam buton ve etiket rozet metni |
| `-text-secondary` | `#526477` | İkincil açıklamalar ve pasif etiketler |
| `-text-on-dark` | `#FFFFFF` | Koyu cam paneller ve mat obsidyen butonlar üzerindeki ana metin |
| `-text-on-dark-muted` | `#B8D0E4` | Koyu cam paneller üzerindeki ikincil/pasif metin |
| `-text-error` | `#E66A4E` | Hata mesajları |
| `-accent-obsidian` | `#111318` | Birincil aksiyon hap butonları ve `=` tuşu (üzerinde `#FFFFFF` metin) |
| `-accent-sky` | `#5CB8E6` | Gökyüzü mavisi vurgu (operatörler, odak kenarlığı, aktif rozet) |
| `-accent-emerald` | `#34A873` | Zümrüt yeşili vurgu (`AC` tuşu ve başarı göstergeleri) |
| `-accent-coral` | `#E66A4E` | Mercan turuncusu vurgu (silme/uyarı/yüksek öncelik) |
| `-accent-amber` | `#F0A830` | Sıcak kehribar vurgu (sabitleme rozeti/orta öncelik) |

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
1. Ana panellerde `18px–22px`, kartlarda `14px`, butonlarda ve rozetlerde tam yuvarlatılmış hap (`999px`) köşe formu kullanılır.
2. Tüm cam panellerde yarı saydam alfa dolgular, `1px` yarı saydam kenarlık ve arka plan `GaussianBlur` katmanı birlikte kullanılır.
3. Mat obsidyen (`#111318`) birincil aksiyon butonları üzerinde metin rengi her zaman `#FFFFFF` (`-text-on-dark`) olmalıdır.
