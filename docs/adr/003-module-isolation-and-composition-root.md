# ADR 003: Modül İzolasyonu ve Composition Root Entegrasyonu

- **Durum:** Kabul edildi
- **Tarih:** 2026-11

## Bağlam
Hesap makinesi sonucunun tek tıkla aktif nota gönderilmesi ("Nota Aktar") kullanıcı deneyimi açısından gereklidir. Ancak `workspace-core` içindeki özellik modüllerinin (`calculator` ve `notes`) birbirine doğrudan bağımlı hale gelmesi, ileride görevler gibi yeni modüller eklendiğinde bağımlılık karmaşasına yol açacaktır.

## Karar
1. `com.workspace.core.notes..` ve `com.workspace.core.calculator..` paketleri çekirdek katmanında birbirini hiçbir şekilde import edemez. Bu sınır `ArchitectureTest` içindeki ArchUnit kurallarıyla otomatik denetlenir.
2. Modüller arası entegrasyon yalnızca uygulamanın giriş noktası olan `WorkspaceDesktopApp` (composition root) içinde kurulur:
    - `CalculatorController`, kurucusundan `Consumer<String> onSendToNote` geri çağrısı alır ve bu uç `WorkspaceDesktopApp` içinde `notesController::appendCalculation` metoduna bağlanır.
    - Katman içi durum güncellemeleri ve liste yenilemeleri `EventBus` üzerinden yayınlanan immutable `DomainEvent` kayıtlarıyla yürütülür.

## Alternatifler
- `CalculatorService` içinden doğrudan `NoteService` çağırmak: Modüller arası sıkı bağlılık yaratır ve modüllerin tek başına test edilmesini veya çıkarılmasını zorlaştırır.
- Modüller arası veri aktarımı için global state / Singleton kullanmak: Test izolasyonunu bozar ve veri akışını gizler.

## Sonuçlar
- (+) Modüller birbirinden bağımsız geliştirilebilir, test edilebilir ve ileride farklı istemcilere ayrı ayrı açılabilir.
- (+) Mimari sınırlar ArchUnit ile korunduğu için zamanla istenmeyen bağımlılık sızıntısı oluşmaz.
- (−) Modül sayısı arttıkça `WorkspaceDesktopApp` içindeki kurulum kodu büyür; bu durum ortak bir `WorkspaceModule` soyutlamasıyla çözülecektir.
