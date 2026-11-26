package com.teamboard.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;

import com.teamboard.common.persistence.TenantScopedEntity;
import com.teamboard.security.authorization.RequirePermission;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaParameterizedType;
import com.tngtech.archunit.core.domain.JavaType;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import jakarta.persistence.Entity;
import java.lang.reflect.Parameter;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.Repository;

/** Tenant isolation rules that can be checked on bytecode (ADR-0014). */
// ArchUnit discovers @ArchTest static fields: no test methods, no instances, lowerCamel names.
@SuppressWarnings({
  "PMD.TestClassWithoutTestCases",
  "PMD.FieldNamingConventions",
  "PMD.InstantiableUtilityClass"
})
@AnalyzeClasses(packages = "com.teamboard", importOptions = ImportOption.DoNotIncludeTests.class)
class TenancyRulesTest {

  /** Features whose data belongs to one tenant. */
  static final List<String> TENANT_FEATURES =
      List.of(
          "com.teamboard.membership..",
          "com.teamboard.apikey..",
          "com.teamboard.project..",
          "com.teamboard.task..",
          "com.teamboard.comment..");

  static final Set<String> UNSCOPED_LOOKUPS = Set.of("findById", "findAllById", "getReferenceById");

  @ArchTest
  static final ArchRule tenantEntitiesExtendTenantScopedEntity =
      classes()
          .that()
          .areAnnotatedWith(Entity.class)
          .and()
          .resideInAnyPackage(TENANT_FEATURES.toArray(String[]::new))
          .should()
          .beAssignableTo(TenantScopedEntity.class)
          .because("tenant rows need org_id and the Hibernate tenant filter");

  @ArchTest
  static final ArchRule tenantRepositoriesExposeNoUnscopedLookup =
      classes()
          .that()
          .areAssignableTo(Repository.class)
          .and()
          .areInterfaces()
          .should(notExposeUnscopedLookupsForTenantEntities())
          .because(
              "Hibernate filters do not apply to loads by id; every tenant lookup must name the org");

  @ArchTest
  static final ArchRule tenantPortsExposeNoUnscopedLookup =
      noMethods()
          .that()
          .areDeclaredInClassesThat()
          .resideInAnyPackage(
              "com.teamboard.project.application..",
              "com.teamboard.task.application..",
              "com.teamboard.comment.application..",
              "com.teamboard.apikey.application..",
              "com.teamboard.membership.application..")
          .and()
          .areDeclaredInClassesThat()
          .haveSimpleNameEndingWith("Repository")
          .should()
          .haveNameMatching("findById|findAllById")
          .because("services may only look tenant data up together with its org id");

  @ArchTest
  static final ArchRule permissionChecksNameTheOrg =
      methods()
          .that()
          .areAnnotatedWith(RequirePermission.class)
          .should(haveAUuidParameterNamedOrgId())
          .because("@RequirePermission resolves the caller's membership in the orgId argument");

  private static ArchCondition<JavaClass> notExposeUnscopedLookupsForTenantEntities() {
    return new ArchCondition<>("not expose findById or CrudRepository for tenant entities") {
      @Override
      public void check(JavaClass repository, ConditionEvents events) {
        if (!managesTenantEntity(repository)) {
          return;
        }
        if (repository.isAssignableTo(CrudRepository.class)) {
          events.add(
              SimpleConditionEvent.violated(
                  repository, repository.getName() + " extends CrudRepository (exposes findById)"));
        }
        repository.getAllMethods().stream()
            .filter(method -> UNSCOPED_LOOKUPS.contains(method.getName()))
            .forEach(method ->
                events.add(
                    SimpleConditionEvent.violated(
                        method, method.getFullName() + " looks tenant data up without org")));
      }
    };
  }

  private static boolean managesTenantEntity(JavaClass repository) {
    return repository.getInterfaces().stream()
        .filter(JavaParameterizedType.class::isInstance)
        .map(JavaParameterizedType.class::cast)
        .flatMap(type -> type.getActualTypeArguments().stream())
        .map(JavaType::toErasure)
        .anyMatch(type -> type.isAssignableTo(TenantScopedEntity.class));
  }

  private static ArchCondition<JavaMethod> haveAUuidParameterNamedOrgId() {
    return new ArchCondition<>("have a UUID parameter named orgId") {
      @Override
      public void check(JavaMethod method, ConditionEvents events) {
        Parameter[] parameters = method.reflect().getParameters();
        boolean found =
            Arrays.stream(parameters)
                .anyMatch(p -> "orgId".equals(p.getName()) && p.getType() == UUID.class);
        if (!found) {
          events.add(
              SimpleConditionEvent.violated(method, method.getFullName() + " has no UUID orgId"));
        }
      }
    };
  }
}
