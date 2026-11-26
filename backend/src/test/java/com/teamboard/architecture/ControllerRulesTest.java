package com.teamboard.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import jakarta.persistence.Entity;
import java.lang.annotation.Annotation;
import java.util.Arrays;
import java.util.List;
import org.springframework.data.repository.Repository;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Rules for the HTTP edge. These are empty-selection rules until the first controller lands in
 * Phase 1, hence {@code allowEmptyShould(true)}; they switch on automatically from then on.
 */
// ArchUnit discovers @ArchTest static fields: no test methods, no instances, lowerCamel names.
@SuppressWarnings({
  "PMD.TestClassWithoutTestCases",
  "PMD.FieldNamingConventions",
  "PMD.InstantiableUtilityClass"
})
@AnalyzeClasses(packages = "com.teamboard", importOptions = ImportOption.DoNotIncludeTests.class)
class ControllerRulesTest {

  /** Fully-qualified so this rule exists before the annotations themselves are introduced. */
  static final List<String> AUTHORIZATION_ANNOTATIONS =
      List.of(
          "org.springframework.security.access.prepost.PreAuthorize",
          "com.teamboard.security.authorization.RequireUser",
          "com.teamboard.security.authorization.RequirePermission",
          "com.teamboard.security.authorization.RequireSuperAdmin",
          "com.teamboard.security.authorization.PublicEndpoint");

  @ArchTest
  static final ArchRule everyEndpointDeclaresItsAuthorization =
      methods()
          .that()
          .arePublic()
          .and()
          .areDeclaredInClassesThat()
          .areAnnotatedWith(RestController.class)
          .should(beAnnotatedWithAnAuthorizationDecision())
          .because("an endpoint without an explicit authorization decision is a hole")
          .allowEmptyShould(true);

  /** Sudo mode adds a password check; it never replaces deciding who may call the endpoint. */
  @ArchTest
  static final ArchRule recentAuthenticationIsAlwaysOnTopOfARealCheck =
      methods()
          .that()
          .areAnnotatedWith("com.teamboard.security.authorization.RequiresRecentAuth")
          .should(beAnnotatedWithAnAuthorizationDecision())
          .andShould()
          .notBeAnnotatedWith("com.teamboard.security.authorization.PublicEndpoint")
          .because("@RequiresRecentAuth only works for a signed-in, authorized caller")
          .allowEmptyShould(true);

  /**
   * An org-scoped endpoint may be called by an API key, whose principal is not a user: the caller
   * must come from {@code CurrentActor} (bound by the permission check), never from the principal.
   */
  @ArchTest
  static final ArchRule orgScopedEndpointsTakeTheCallerFromTheActor =
      methods()
          .that()
          .areAnnotatedWith("com.teamboard.security.authorization.RequirePermission")
          .should(notHaveAParameterAnnotatedWith(AuthenticationPrincipal.class))
          .because("@AuthenticationPrincipal AuthenticatedUser is null for API-key callers");

  /** The admin API is for super-admins only, whatever else a method carries. */
  @ArchTest
  static final ArchRule adminEndpointsRequireASuperAdmin =
      methods()
          .that()
          .arePublic()
          .and()
          .areDeclaredInClassesThat()
          .areAnnotatedWith(RestController.class)
          .and()
          .areDeclaredInClassesThat()
          .areAnnotatedWith(RequestMapping.class)
          .and(declaredInAdminApi())
          .should()
          .beAnnotatedWith("com.teamboard.security.authorization.RequireSuperAdmin")
          .because("/api/admin/** must never be reachable by an ordinary user or an API key");

  @ArchTest
  static final ArchRule controllersAreNamedAndPlacedPredictably =
      classes()
          .that()
          .areAnnotatedWith(RestController.class)
          .should()
          .haveSimpleNameEndingWith("Controller")
          .andShould()
          .resideInAPackage("com.teamboard..api..")
          .allowEmptyShould(true);

  @ArchTest
  static final ArchRule controllersNeverTouchRepositories =
      noClasses()
          .that()
          .areAnnotatedWith(RestController.class)
          .should()
          .dependOnClassesThat()
          .areAssignableTo(Repository.class)
          .allowEmptyShould(true);

  @ArchTest
  static final ArchRule entitiesNeverLeaveTheServiceLayer =
      noClasses()
          .that()
          .resideInAPackage("com.teamboard..api..")
          .should()
          .dependOnClassesThat()
          .areAnnotatedWith(Entity.class)
          .because("controllers return DTO records, never JPA entities")
          .allowEmptyShould(true);

  private static ArchCondition<JavaMethod> notHaveAParameterAnnotatedWith(
      Class<? extends Annotation> annotation) {
    return new ArchCondition<>(
        "not have a parameter annotated with @" + annotation.getSimpleName()) {
      @Override
      public void check(JavaMethod method, ConditionEvents events) {
        boolean found =
            method.getParameters().stream()
                .anyMatch(parameter -> parameter.isAnnotatedWith(annotation));
        if (found) {
          events.add(
              SimpleConditionEvent.violated(
                  method, method.getFullName() + " reads the caller from the principal"));
        }
      }
    };
  }

  private static DescribedPredicate<JavaMethod> declaredInAdminApi() {
    return DescribedPredicate.describe(
        "declared in a controller mapped under /api/admin",
        method -> {
          RequestMapping mapping =
              method.getOwner().tryGetAnnotationOfType(RequestMapping.class).orElse(null);
          return mapping != null
              && Arrays.stream(mapping.value()).anyMatch(path -> path.startsWith("/api/admin"));
        });
  }

  private static ArchCondition<JavaMethod> beAnnotatedWithAnAuthorizationDecision() {
    return new ArchCondition<>("be annotated with " + AUTHORIZATION_ANNOTATIONS) {
      @Override
      public void check(JavaMethod method, ConditionEvents events) {
        boolean annotated =
            AUTHORIZATION_ANNOTATIONS.stream()
                .anyMatch(name -> method.isAnnotatedWith(name) || method.isMetaAnnotatedWith(name));
        if (!annotated) {
          events.add(
              SimpleConditionEvent.violated(
                  method, method.getFullName() + " has no authorization annotation"));
        }
      }
    };
  }
}
