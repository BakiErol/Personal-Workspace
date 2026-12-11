# ADR 005: Görevler Modülü, Şifreli Gizli Not Kasası ve `WorkspaceModule` Sözleşmesi

- **Durum:** Kabul edildi
- **Tarih:** 2026-12

## Bağlam
Uygulama Notlar ve Hesap Makinesi'nin ötesine geçerek Görevler (`tasks`) ve Bento Genel Bakış (`dashboard`) ekranlarını da içerecek şekilde büyüdü. Aynı zamanda `#gizli` etiketli notların yalnızca arayüzde maskelenmesi değil, diskte (`notes.json`) gerçek şifrelemeyle korunması gerekiyordu.

## Karar
1. **Görevler Modülü (`tasks`):** `TaskId`, `TaskPriority`, `TaskNotFoundException`, `dueDate` ve `createdAt`/`updatedAt` alanlarıyla çekirdek zenginleştirildi; `TaskRepository` üzerindeki sızan `sourceDescription()` metodu kaldırıldı ve `~/.personal-workspace/tasks.json` üzerinde atomik/hata toleranslı `JsonTaskRepository` ile `TasksController` eklendi.
2. **Gerçek Gizli Not Güvenliği (`NoteSecretVault`):**
   - Çekirdek katmanda `com.workspace.core.notes.port.NoteSecretVault` portu tanımlandı; UI ve adaptörler bu port üzerinden haberleşir.
   - `NoteSecretManager`, parola doğrulama ve anahtar türetme için `PBKDF2WithHmacSHA256` (210.000 iterasyon, ayrı doğrulama/şifreleme tuzu), içerik şifreleme için `AES-256-GCM` (`v1:<iv>:<cipher>`) kullanır.
   - `JsonNoteRepository` gizli notları kasa açıkken şifreleyerek yazar; kasa kilitliyken şifreli yükü bozmadan korur. 5 dakikalık hareketsizlikte otomatik kilitleme uygulanır.
3. **Kalıcı Hesap Geçmişi ve Pencere Durumu:** `JsonCalculationHistoryRepository` (`calc-history.json`, son 200 kayıt) ve `WindowStateRepository` (`window-state.json`) ortak `JsonMapperFactory`, `AtomicJsonWriter` ve `FileBackupSupport` altyapısını kullanır.
4. **`WorkspaceModule` ve `WorkspaceLayoutStore`:** ADR 003'te öngörülen `WorkspaceModule` arayüzüyle kabuk (`WorkspaceDesktopApp`) modül kaydını tek listeden yönetir. `DashboardController`, somut adaptör yerine `WorkspaceLayoutStore` üzerinden Bento profillerini yönetir.

## Sonuçlar
- (+) Çekirdek saf JDK kalır; ArchUnit ile tüm modüller arası çift yönlü izolasyon ve UI → adapter yasağı korunur.
- (+) Gizli not içerikleri diskte düz metin olarak saklanmaz.
- (+) Yeni modüller kabuğu şişirmeden `WorkspaceModule` listesine eklenebilir.
