package com.workspace.core;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.workspace.core.common.event.DomainEvent;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

class ArchitectureTest {

    private final JavaClasses coreClasses = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.workspace.core");

    @Test
    void coreShouldNotDependOnUiSqlOrThirdPartyLibraries() {
        noClasses()
                .that().resideInAPackage("com.workspace.core..")
                .should().dependOnClassesThat().resideInAnyPackage("javafx..", "java.sql..", "com.fasterxml..")
                .because("Kural 1: workspace-core arayüz, veritabanı ve üçüncü parti kütüphanelerden izole olmalıdır.")
                .check(coreClasses);
    }

    @Test
    void notesModuleShouldNotDependOnOtherFeatureModules() {
        noClasses()
                .that().resideInAPackage("com.workspace.core.notes..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "com.workspace.core.calculator..",
                        "com.workspace.core.tasks.."
                )
                .allowEmptyShould(true)
                .because("Modül izolasyonu: notes paketi calculator veya tasks paketlerini import edemez.")
                .check(coreClasses);
    }

    @Test
    void calculatorModuleShouldNotDependOnOtherFeatureModules() {
        noClasses()
                .that().resideInAPackage("com.workspace.core.calculator..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "com.workspace.core.notes..",
                        "com.workspace.core.tasks.."
                )
                .allowEmptyShould(true)
                .because("Modül izolasyonu: calculator paketi notes veya tasks paketlerini import edemez.")
                .check(coreClasses);
    }

    @Test
    void tasksModuleShouldNotDependOnOtherFeatureModules() {
        noClasses()
                .that().resideInAPackage("com.workspace.core.tasks..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "com.workspace.core.notes..",
                        "com.workspace.core.calculator.."
                )
                .allowEmptyShould(true)
                .because("Modül izolasyonu: tasks paketi notes veya calculator paketlerini import edemez.")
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

    @Test
    void featureEventsShouldBeRecordsImplementingDomainEvent() {
        classes()
                .that().resideInAPackage("com.workspace.core..event..")
                .and().resideOutsideOfPackage("com.workspace.core.common.event..")
                .should().beRecords()
                .andShould().beAssignableTo(DomainEvent.class)
                .because("Kural 3: Tüm modül olayları immutable record olmalı ve DomainEvent arayüzünü uygulamalıdır.")
                .check(coreClasses);
    }
}
