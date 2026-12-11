package com.workspace.app;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.workspace.app.ui.WorkspaceDesktopApp;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

class AppArchitectureTest {

    private final JavaClasses appClasses = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.workspace.app");

    @Test
    void uiShouldNotDependOnDomainPackages() {
        noClasses()
                .that().resideInAPackage("com.workspace.app.ui..")
                .should().dependOnClassesThat().resideInAPackage("com.workspace.core..domain..")
                .because("Arayüz katmanı (UI) çekirdek domain nesnelerini doğrudan import edemez; servis ve DTO'lar üzerinden haberleşmelidir.")
                .check(appClasses);
    }

    @Test
    void uiControllersShouldNotDependOnAdaptersDirectly() {
        noClasses()
                .that().resideInAPackage("com.workspace.app.ui..")
                .and().doNotHaveSimpleName(WorkspaceDesktopApp.class.getSimpleName())
                .should().dependOnClassesThat().resideInAPackage("com.workspace.app.adapter..")
                .because("ADR 003: Somut depolama/adaptör bağlantıları yalnızca composition root (WorkspaceDesktopApp) içinde yapılmalıdır.")
                .check(appClasses);
    }
}
