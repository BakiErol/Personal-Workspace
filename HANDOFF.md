# Personal Workspace (Life OS) — Mimari ve Kod Devir Dokumani

## 1. Teknoloji Yigini ve Mimari Kurallar
- **Dil & Arayuz:** Java 21, JavaFX 21, Gradle Kotlin DSL (workspace-core, workspace-app), JUnit 5, ArchUnit.
- **Mimari:** Hexagonal Architecture (Ports & Adapters) + Domain-Driven Design. workspace-core icinde JavaFX/UI bagimliligi yasaktir.
- **Veri Sinirlari:** Katmanlar arasi gecislerde yalnizca immutable Java ecord DTO'lar kullanilir; domain entity'leri UI katmanina sizdirilmaz.
- **UI & Tema:** telier-noir.css icindeki CSS token degiskenleri kullanilir. FXML dosyalarinda inline style= kullanilmaz.
- **Git Akisi:** Her yeni modul main dalindan acilan eature/<modul-adi> dalinda gelistirilir.

## 2. Proje Klasor ve Dosya Agaci
```text
.gitignore
build.gradle.kts
gradlew
gradlew.bat
README.md
settings.gradle.kts
docs\adr\001-hexagonal-architecture.md
workspace-app\build.gradle.kts
workspace-app\src\main\java\com\workspace\app\Main.java
workspace-app\src\main\java\com\workspace\app\adapter\InMemoryCalculationRepository.java
workspace-app\src\main\java\com\workspace\app\adapter\InMemoryNoteRepository.java
workspace-app\src\main\java\com\workspace\app\ui\CalculatorController.java
workspace-app\src\main\java\com\workspace\app\ui\NotesController.java
workspace-app\src\main\java\com\workspace\app\ui\WorkspaceDesktopApp.java
workspace-app\src\main\resources\com\workspace\app\ui\atelier-noir.css
workspace-app\src\main\resources\com\workspace\app\ui\calculator-view.fxml
workspace-app\src\main\resources\com\workspace\app\ui\notes-view.fxml
workspace-core\build.gradle.kts
workspace-core\src\main\java\com\workspace\core\calculator\domain\AdditionOperator.java
workspace-core\src\main\java\com\workspace\core\calculator\domain\CalculatorEngine.java
workspace-core\src\main\java\com\workspace\core\calculator\domain\DivisionOperator.java
workspace-core\src\main\java\com\workspace\core\calculator\domain\MathOperator.java
workspace-core\src\main\java\com\workspace\core\calculator\domain\MultiplicationOperator.java
workspace-core\src\main\java\com\workspace\core\calculator\domain\SubtractionOperator.java
workspace-core\src\main\java\com\workspace\core\calculator\dto\CalculationRequest.java
workspace-core\src\main\java\com\workspace\core\calculator\dto\CalculationResult.java
workspace-core\src\main\java\com\workspace\core\calculator\dto\CalculatorDisplayState.java
workspace-core\src\main\java\com\workspace\core\calculator\event\CalculationPerformedEvent.java
workspace-core\src\main\java\com\workspace\core\calculator\exception\CalculationException.java
workspace-core\src\main\java\com\workspace\core\calculator\port\CalculationHistoryRepository.java
workspace-core\src\main\java\com\workspace\core\calculator\service\CalculatorService.java
workspace-core\src\main\java\com\workspace\core\calculator\service\CalculatorSession.java
workspace-core\src\main\java\com\workspace\core\common\event\DomainEvent.java
workspace-core\src\main\java\com\workspace\core\common\event\EventBus.java
workspace-core\src\main\java\com\workspace\core\notes\domain\Note.java
workspace-core\src\main\java\com\workspace\core\notes\domain\NoteColor.java
workspace-core\src\main\java\com\workspace\core\notes\domain\NoteId.java
workspace-core\src\main\java\com\workspace\core\notes\domain\TagExtractor.java
workspace-core\src\main\java\com\workspace\core\notes\dto\CreateNoteRequest.java
workspace-core\src\main\java\com\workspace\core\notes\dto\NoteView.java
workspace-core\src\main\java\com\workspace\core\notes\dto\UpdateNoteRequest.java
workspace-core\src\main\java\com\workspace\core\notes\event\NoteCreatedEvent.java
workspace-core\src\main\java\com\workspace\core\notes\event\NoteDeletedEvent.java
workspace-core\src\main\java\com\workspace\core\notes\event\NoteUpdatedEvent.java
workspace-core\src\main\java\com\workspace\core\notes\exception\NoteNotFoundException.java
workspace-core\src\main\java\com\workspace\core\notes\port\NoteRepository.java
workspace-core\src\main\java\com\workspace\core\notes\service\NoteService.java
workspace-core\src\test\java\com\workspace\core\ArchitectureTest.java
workspace-core\src\test\java\com\workspace\core\calculator\CalculatorEngineTest.java
workspace-core\src\test\java\com\workspace\core\calculator\CalculatorServiceAndEventTest.java
workspace-core\src\test\java\com\workspace\core\calculator\CalculatorSessionTest.java
workspace-core\src\test\java\com\workspace\core\common\EventBusTest.java
workspace-core\src\test\java\com\workspace\core\notes\NoteServiceTest.java
workspace-core\src\test\java\com\workspace\core\notes\TagExtractorTest.java
```

## 3. Gradle Yapilandirmasi
### build.gradle.kts
```kotlin
```

## 5. Tum Sinif, Record, Port ve Servis Imzalari (Gercek Koddan Cikarilmistir)
### workspace-app\src\main\java\com\workspace\app\adapter\InMemoryCalculationRepository.java
```java
