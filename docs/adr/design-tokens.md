# Atelier Noir & Brass — Tasarım Token Referansı

Uygulama yalnızca koyu tema (Editorial Dark Mode / Obsidian & Brushed Brass) kullanır. Tüm arayüz renkleri `workspace-app/src/main/resources/com/workspace/app/ui/atelier-noir.css` dosyasında tanımlı token'lardan gelir; FXML dosyalarında satır içi `style=` kullanılmaz.

## Yüzey ve Metin Token'ları

| Token | Hex | Kullanım Yeri |
| :--- | :--- | :--- |
| `-bg-canvas` | `#0B0B0F` | Ana pencere zemini; altın/pirinç buton üzerindeki metin |
| `-bg-surface` | `#16161E` | Kartlar, rakam tuşları, yan panel, geçmiş listesi |
| `-bg-surface-alt` | `#1D1D27` | Yardımcı tuşlar ve hover durumları |
| `-border-subtle` | `#282834` | İnce panel ve bileşen kenarlıkları |
| `-text-primary` | `#F4F1EA` | Ana başlık ve içerik metni |
| `-text-secondary` | `#9E9B95` | İkincil açıklamalar ve pasif etiketler |
| `-text-error` | `#C4624B` | Hata mesajları (Oxidized Rust) |
| `-accent-gold` | `#D4AF37` | Birincil aksiyon (`=` tuşu) ve seçili kart vurgusu |
| `-accent-brass` | `#C5A880` | Operatör tuşları, aktif filtreler, etiket ve marka vurgusu |
| `-accent-sage` | `#43634C` | `AC` (tümünü temizle) tuşu ve doğal vurgu |

## Not Kartı Renkleri (`NoteColor`)

| Enum | Token | Hex |
| :--- | :--- | :--- |
| `DEFAULT` | `-note-default` | `#16161E` |
| `BRASS` | `-note-brass` | `#C5A880` |
| `SAGE` | `-note-sage` | `#43634C` |
| `RUST` | `-note-rust` | `#8C4A3C` |
| `SLATE` | `-note-slate` | `#3B4D5E` |

## Değişmez Görsel Kurallar
1. Altın/pirinç zemin (`#D4AF37`, `#C5A880`) üzerinde metin rengi her zaman `-bg-canvas` (`#0B0B0F`) olmalıdır.
2. Saf beyaz (`#FFFFFF`), soğuk gri (`#808080`) ve glassmorphism efektleri kullanılmaz.