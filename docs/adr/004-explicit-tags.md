# ADR 004: Açık Etiketler (Explicit Tags) ve Hibrit Etiket Modeli

- **Durum:** Kabul edildi (ADR 002'yi geçersiz kılar / genişletir)
- **Tarih:** 2026-11

## Bağlam
ADR 002'de etiketlerin yalnızca metin gövdesi içindeki `#etiket` ifadelerinden regex ile türetilmesi kararlaştırılmıştı. Ancak kullanıcı deneyimi ve güvenlik gereksinimleri şu kısıtları ortaya çıkardı:
1. Kullanıcılar not metnini kirletmeden veya başlık/içerik dışında bağımsız etiket atamak (ör. dosya seviyesi etiketleme) istemektedir.
2. Editörde tek satıra yazılan `#etiket` ifadelerinin metin içinde kalması yerine doğrudan notun metaveri etiketlerine taşınması daha temiz bir yazma akışı sunar.
3. Şifreli/gizli notlarda gövde şifrelendiğinde içerikten regex ile etiket çıkarılamayacağı için açık metaveri etiketlerine (`explicitTags`) ihtiyaç vardır.

## Karar
1. **Hibrit Etiket Modeli:** `Note` sınıfı saklanan açık etiketleri (`explicitTags`) ve gövdeden regex ile dinamik çıkarılan etiketleri (`TagExtractor.extract(content)`) birlikte destekler.
2. **Kombine Görünüm:** `Note.tags()` metodu, hem açık etiketleri hem de içerik etiketlerini içeren birleştirilmiş, ekleme sırasını koruyan ve değiştirilemez (`unmodifiable`) bir küme döner.
3. **Kalıcılık Uyumluluğu:** `JsonNoteRepository` içinde `NoteRecord` null-güvenli bir `tags` alanı tutar; eski kayıtlarda etiket alanı olmasa dahi dosya sorunsuz açılır ve veri kaybı yaşanmaz.
4. **Editör Davranışı:** Editörde `Enter` tuşuna basıldığında satırın tamamı tek bir `#etiket`'ten oluşuyorsa, bu ifade metinden silinir ve notun açık etiketler kümesine eklenir. Henüz kaydedilmemiş taslak notlarda etiketler bellekte (`draftTags`) tutulur ve ilk kayıtta aktarılır.
5. **Rozet (Chip) Arayüzü:** Arayüzde etiketler düz metin yerine rozet (chip) olarak sunulur; rozete tıklanarak anlık arama/filtreleme yapılır, `×` butonuna basılarak etiket (hem `explicitTags` hem satır içi içerikten) kaldırılır.

## Alternatifler
- *Yalnızca içerikten etiket türetmeye devam etmek (ADR 002):* Şifreli notlarda gövde okunamayacağı için etiketleme tamamen imkansız hale gelir.
- *İçerikteki etiketleri tamamen terk edip yalnızca açık etiket kullanmak:* Hızlı not alırken `#fikir` yazıp devam etme alışkanlığını ve esnekliği bozar.

## Sonuçlar
- (+) Metin gövdesi temiz kalır, kullanıcı hem satır içi hem bağımsız etiketleme yapabilir.
- (+) Şifreli not altyapısı için metaveri hazırlığı tamamlanmış olur.
- (+) Mevcut `notes.json` kayıtlarıyla tam geriye dönük uyumluluk sağlanır.
