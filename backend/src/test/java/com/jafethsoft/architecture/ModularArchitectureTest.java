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
 * Reglas de arquitectura modular (TC-NTW-04, ADR-001, java-springboot SKILL).
 * Valida fronteras estrictas entre modulos, aislamiento de capas y prohibicion de
 * exponer entidades JPA en contratos REST o usar inyeccion por campo.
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
                    .because("El modulo shared no puede depender de auth, treasury ni reporting (ADR-001).")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule domainLayerShouldNotDependOnSpringOrJpa =
            noClasses()
                    .that().resideInAPackage("..domain..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "org.springframework..",
                            "jakarta.persistence..")
                    .because("La capa domain debe permanecer libre de dependencias de Spring y Jakarta Persistence (ADR-001).")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule webLayerShouldNotDependOnInfrastructureLayer =
            noClasses()
                    .that().resideInAPackage("..web..")
                    .should().dependOnClassesThat().resideInAPackage("..infrastructure..")
                    .because("La capa web no puede acoplarse directamente a infraestructura/persistencia.")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule restControllersShouldNotExposeJpaEntities =
            methods()
                    .that().areDeclaredInClassesThat().areAnnotatedWith(RestController.class)
                    .and().arePublic()
                    .should(notExposeJpaEntitiesInPublicSignature())
                    .because("Los controladores REST deben usar DTOs record y nunca entidades @Entity.")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule noFieldInjectionWithAutowired =
            fields()
                    .should().notBeAnnotatedWith(Autowired.class)
                    .because("Se exige inyeccion de dependencias por constructor; prohibido @Autowired en atributos.")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule noCyclesBetweenSiblingPackages =
            slices()
                    .matching("com.jafethsoft.(*)..")
                    .should().beFreeOfCycles()
                    .because("Los modulos hermanos de com.jafethsoft deben permanecer libres de ciclos.")
                    .allowEmptyShould(true);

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
