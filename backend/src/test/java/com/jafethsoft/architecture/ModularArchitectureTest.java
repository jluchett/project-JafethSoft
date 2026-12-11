package com.jafethsoft.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaType;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import jakarta.persistence.Entity;
import java.util.HashSet;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RestController;

/**
 * Reglas de arquitectura modular (TC-NTW-04, ADR-001, AUD-E3-05, DEC-IMPL-17, java-springboot SKILL).
 * Valida fronteras estrictas entre modulos, aislamiento de capas (sin {@code allowEmptyShould(true)})
 * y prohibicion de exponer entidades JPA en contratos REST o usar inyeccion por campo.
 */
@AnalyzeClasses(packages = "com.jafethsoft", importOptions = ImportOption.DoNotIncludeTests.class)
class ModularArchitectureTest {

    @ArchTest
    static final ArchRule sharedShouldNotDependOnFeatureModules =
            noClasses()
                    .that().resideInAPackage("com.jafethsoft.shared..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.jafethsoft.auth..",
                            "com.jafethsoft.treasury..",
                            "com.jafethsoft.reporting..")
                    .because("El modulo shared no puede depender de auth, treasury ni reporting (ADR-001).");

    @ArchTest
    static final ArchRule domainLayerShouldNotDependOnSpringOrJpa =
            noClasses()
                    .that().resideInAPackage("..domain..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "org.springframework..",
                            "jakarta.persistence..")
                    .because("La capa domain debe permanecer libre de dependencias de Spring y Jakarta Persistence (ADR-001).");

    @ArchTest
    static final ArchRule applicationLayerShouldNotDependOnWebOrInfrastructure =
            noClasses()
                    .that().resideInAPackage("..application..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "..web..",
                            "..infrastructure..")
                    .because("La capa application no puede depender de web ni de infrastructure (ADR-001, AUD-E3-05).");

    @ArchTest
    static final ArchRule webLayerShouldNotDependOnInfrastructureLayer =
            noClasses()
                    .that().resideInAPackage("..web..")
                    .should().dependOnClassesThat().resideInAPackage("..infrastructure..")
                    .because("La capa web no puede acoplarse directamente a infraestructura/persistencia.");

    @ArchTest
    static final ArchRule authShouldNotDependOnTreasuryOrReporting =
            noClasses()
                    .that().resideInAPackage("com.jafethsoft.auth..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.jafethsoft.treasury..",
                            "com.jafethsoft.reporting..")
                    .because("El modulo auth no puede depender de treasury ni reporting (ADR-001, AUD-E3-05).");

    @ArchTest
    static final ArchRule treasuryShouldNotDependOnAuthInfrastructureOrWeb =
            noClasses()
                    .that().resideInAPackage("com.jafethsoft.treasury..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.jafethsoft.auth.infrastructure..",
                            "com.jafethsoft.auth.web..")
                    .because("El modulo treasury no puede acoplarse a auth.infrastructure ni auth.web (DEC-IMPL-17, AUD-E3-05).");

    @ArchTest
    static final ArchRule treasuryDomainShouldNotDependOnAuth =
            noClasses()
                    .that().resideInAPackage("com.jafethsoft.treasury.domain..")
                    .should().dependOnClassesThat().resideInAPackage("com.jafethsoft.auth..")
                    .because("El dominio puro de treasury no puede depender del modulo auth (ADR-001, AUD-E3-05).");

    @ArchTest
    static final ArchRule treasuryShouldNotDependOnReporting =
            noClasses()
                    .that().resideInAPackage("com.jafethsoft.treasury..")
                    .should().dependOnClassesThat().resideInAPackage("com.jafethsoft.reporting..")
                    .because("El modulo treasury no puede depender de reporting (flujo unidireccional ADR-001).");

    @ArchTest
    static final ArchRule reportingShouldNotDependOnAuthOrTreasuryInfrastructureOrWeb =
            noClasses()
                    .that().resideInAPackage("com.jafethsoft.reporting..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.jafethsoft.auth.infrastructure..",
                            "com.jafethsoft.auth.web..",
                            "com.jafethsoft.treasury.infrastructure..",
                            "com.jafethsoft.treasury.web..")
                    .because("El modulo reporting no puede acoplarse a infraestructura ni web de auth o treasury (ADR-001).");

    @ArchTest
    static final ArchRule reportingDomainShouldNotDependOnOtherFeatureModulesOrJasper =
            noClasses()
                    .that().resideInAPackage("com.jafethsoft.reporting.domain..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.jafethsoft.auth..",
                            "com.jafethsoft.treasury..",
                            "net.sf.jasperreports..")
                    .because("El dominio puro de reporting debe permanecer libre de dependencias externas y de otros modulos (ADR-001).");

    @ArchTest
    static final ArchRule restControllersShouldNotExposeJpaEntities =
            methods()
                    .that().areDeclaredInClassesThat().areAnnotatedWith(RestController.class)
                    .and().arePublic()
                    .should(notExposeJpaEntitiesInPublicSignature())
                    .because("Los controladores REST deben usar DTOs record y nunca entidades @Entity.");

    @ArchTest
    static final ArchRule noFieldInjectionWithAutowired =
            fields()
                    .should().notBeAnnotatedWith(Autowired.class)
                    .because("Se exige inyeccion de dependencias por constructor; prohibido @Autowired en atributos.");

    @ArchTest
    static final ArchRule noCyclesBetweenSiblingPackages =
            slices()
                    .matching("com.jafethsoft.(*)..")
                    .should().beFreeOfCycles()
                    .because("Los modulos hermanos de com.jafethsoft deben permanecer libres de ciclos.");

    private static ArchCondition<JavaMethod> notExposeJpaEntitiesInPublicSignature() {
        return new ArchCondition<>("not use @Entity types in parameters or return type") {
            @Override
            public void check(JavaMethod method, ConditionEvents events) {
                Set<JavaClass> involvedTypes = new HashSet<>(method.getReturnType().getAllInvolvedRawTypes());
                for (JavaType parameterType : method.getParameterTypes()) {
                    involvedTypes.addAll(parameterType.getAllInvolvedRawTypes());
                }
                for (JavaClass involvedType : involvedTypes) {
                    if (involvedType.isAnnotatedWith(Entity.class)) {
                        String message = String.format(
                                "El metodo publico %s expone la entidad JPA %s en su firma.",
                                method.getFullName(),
                                involvedType.getName());
                        events.add(SimpleConditionEvent.violated(method, message));
                    }
                }
            }
        };
    }
}
