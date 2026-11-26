package com.teamboard.architecture;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Package-by-feature with hexagonal layers inside each feature (ADR-0001).
 *
 * <p>Several rules use {@code allowEmptyShould(true)} because the layer they constrain does not
 * exist yet in early phases; the rule still activates automatically the moment it does.
 */
// ArchUnit discovers @ArchTest static fields: no test methods, no instances, lowerCamel names.
@SuppressWarnings({
  "PMD.TestClassWithoutTestCases",
  "PMD.FieldNamingConventions",
  "PMD.InstantiableUtilityClass"
})
@AnalyzeClasses(packages = "com.teamboard", importOptions = ImportOption.DoNotIncludeTests.class)
class LayeredArchitectureTest {

  private static final Pattern FEATURE_LAYER =
      Pattern.compile(
          "^com\\.teamboard\\.(?!common\\.)([a-z]+)\\.(api|application|domain|infrastructure)(\\..*)?$");

  @ArchTest
  static final ArchRule domainIsFreeOfFrameworks =
      noClasses()
          .that()
          .resideInAPackage("com.teamboard..domain..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "org.springframework..",
              "jakarta.persistence..",
              "jakarta.servlet..",
              "org.hibernate..",
              "com.fasterxml.jackson..",
              "..api..",
              "..application..",
              "..infrastructure..")
          .because("domain code must stay plain Java (Dependency Inversion)");

  @ArchTest
  static final ArchRule applicationDoesNotDependOnAdapters =
      noClasses()
          .that()
          .resideInAPackage("com.teamboard..application..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "com.teamboard..api..",
              "com.teamboard..infrastructure..",
              "org.springframework.web..",
              "org.springframework.data.redis..",
              "jakarta.servlet..")
          .because("application services depend on ports they own, not on adapters")
          .allowEmptyShould(true);

  @ArchTest
  static final ArchRule apiDoesNotReachIntoInfrastructure =
      noClasses()
          .that()
          .resideInAPackage("com.teamboard..api..")
          .should()
          .dependOnClassesThat()
          .resideInAPackage("com.teamboard..infrastructure..")
          .because("controllers delegate to application services only")
          .allowEmptyShould(true);

  @ArchTest
  static final ArchRule sharedKernelDoesNotDependOnFeatures =
      noClasses()
          .that()
          .resideInAPackage("com.teamboard.common..")
          .should()
          .dependOnClassesThat(
              resideInAPackage("com.teamboard..")
                  .and(not(resideInAPackage("com.teamboard.common.."))))
          .because("common is the shared kernel every feature may use, so it may use none");

  @ArchTest
  static final ArchRule featuresCollaborateOnlyThroughApplicationLayer =
      classes()
          .that()
          .resideInAPackage("com.teamboard..")
          .should(onlyUseOtherFeaturesThroughTheirApplicationOrDomainLayer())
          .because("a feature's api and infrastructure are private to it");

  private static ArchCondition<JavaClass>
      onlyUseOtherFeaturesThroughTheirApplicationOrDomainLayer() {
    return new ArchCondition<>("only use other features through their application/domain layer") {
      @Override
      public void check(JavaClass origin, ConditionEvents events) {
        for (Dependency dependency : origin.getDirectDependenciesFromSelf()) {
          if (crossesIntoPrivateLayerOfAnotherFeature(origin, dependency.getTargetClass())) {
            events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
          }
        }
      }
    };
  }

  private static boolean crossesIntoPrivateLayerOfAnotherFeature(
      JavaClass origin, JavaClass target) {
    Optional<String[]> targetFeatureLayer = featureAndLayer(target.getPackageName());
    if (targetFeatureLayer.isEmpty()) {
      return false;
    }
    String targetFeature = targetFeatureLayer.get()[0];
    String targetLayer = targetFeatureLayer.get()[1];
    boolean privateLayer = "api".equals(targetLayer) || "infrastructure".equals(targetLayer);
    return privateLayer && !origin.getPackageName().startsWith("com.teamboard." + targetFeature);
  }

  private static Optional<String[]> featureAndLayer(String packageName) {
    Matcher matcher = FEATURE_LAYER.matcher(packageName);
    return matcher.matches()
        ? Optional.of(new String[] {matcher.group(1), matcher.group(2)})
        : Optional.empty();
  }
}
