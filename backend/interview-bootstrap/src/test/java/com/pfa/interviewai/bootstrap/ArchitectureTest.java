package com.pfa.interviewai.bootstrap;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/** Frontières de l'architecture hexagonale (MIGRATION_PLAN.md §6.1). */
@AnalyzeClasses(packages = "com.pfa.interviewai", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule domainDependsOnlyOnJava = classes()
            .that().resideInAPackage("..domain..")
            .should().onlyDependOnClassesThat().resideInAnyPackage("..domain..", "java..");

    @ArchTest
    static final ArchRule applicationDependsOnlyOnDomainAndJava = classes()
            .that().resideInAPackage("..application..")
            .should().onlyDependOnClassesThat().resideInAnyPackage("..application..", "..domain..", "java..");

    @ArchTest
    static final ArchRule coreIgnoresFrameworks = noClasses()
            .that().resideInAnyPackage("..domain..", "..application..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework..", "com.google..",
                    "org.apache.pdfbox..", "io.jsonwebtoken..", "jakarta..", "tools.jackson..",
                    "com.fasterxml..");

    @ArchTest
    static final ArchRule adaptersAreIndependent = slices()
            .matching("com.pfa.interviewai.adapter.(*).(*)..")
            .should().notDependOnEachOther()
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule restControllersLiveInRestAdapter = classes()
            .that().areAnnotatedWith("org.springframework.web.bind.annotation.RestController")
            .should().resideInAPackage("..adapter.in.rest..")
            .allowEmptyShould(true);
}
