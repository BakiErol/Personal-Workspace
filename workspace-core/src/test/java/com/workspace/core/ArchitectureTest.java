package com.workspace.core;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

class ArchitectureTest {

    private final JavaClasses coreClasses = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.workspace.core");

    @Test
    void coreShouldNotDependOnUiOrSqlLibraries() {
        noClasses()
                .that().resideInAPackage("com.workspace.core..")
                .should().dependOnClassesThat().resideInAnyPackage("javafx..", "java.sql..")
                .because("Kural 1: workspace-core arayüz ve veritabanı kütüphanelerinden tamamen izole olmalıdır.")
                .check(coreClasses);
    }

    @Test
    void notesModuleShouldNotDependOnCalculatorModule() {
        noClasses()
                .that().resideInAPackage("com.workspace.core.notes..")
                .should().dependOnClassesThat().resideInAPackage("com.workspace.core.calculator..")
                .allowEmptyShould(true)
                .because("Modül izolasyonu: notes paketi calculator paketini doğrudan import edemez.")
                .check(coreClasses);
    }

    @Test
    void dtosShouldBeRecords() {
        classes()
                .that().resideInAPackage("com.workspace.core..dto..")
                .should().beRecords()
                .because("Kural 2: Katmanlar arası taşınan tüm DTO'lar immutable record olmalıdır.")
                .check(coreClasses);
    }

    @Test
    void dtosShouldNotLeakDomainClasses() {
        noClasses()
                .that().resideInAPackage("com.workspace.core..dto..")
                .should().dependOnClassesThat().resideInAPackage("com.workspace.core..domain..")
                .because("Kural 2: DTO kayıtları domain nesnelerini dış katmanlara sızdırmamalıdır.")
                .check(coreClasses);
    }
}
