package com.teamboard.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_THROW_GENERIC_EXCEPTIONS;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_FIELD_INJECTION;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.annotation.Transactional;

/** Clean-code rules from CONTRIBUTING.md that can be checked on bytecode. */
// ArchUnit discovers @ArchTest static fields: no test methods, no instances, lowerCamel names.
@SuppressWarnings({
  "PMD.TestClassWithoutTestCases",
  "PMD.FieldNamingConventions",
  "PMD.InstantiableUtilityClass"
})
@AnalyzeClasses(packages = "com.teamboard", importOptions = ImportOption.DoNotIncludeTests.class)
class CodingRulesTest {

  @ArchTest static final ArchRule noStandardStreams = NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;

  @ArchTest static final ArchRule noJavaUtilLogging = NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;

  @ArchTest static final ArchRule noFieldInjection = NO_CLASSES_SHOULD_USE_FIELD_INJECTION;

  @ArchTest static final ArchRule noGenericExceptions = NO_CLASSES_SHOULD_THROW_GENERIC_EXCEPTIONS;

  @ArchTest
  static final ArchRule configurationPropertiesAreNamedProperties =
      classes()
          .that()
          .areAnnotatedWith(ConfigurationProperties.class)
          .should()
          .haveSimpleNameEndingWith("Properties")
          .andShould()
          .beRecords();

  @ArchTest
  static final ArchRule configurationClassesAreNamedConfig =
      classes()
          .that()
          .areAnnotatedWith(Configuration.class)
          .should()
          .haveSimpleNameEndingWith("Config");

  @ArchTest
  static final ArchRule transactionsBelongToApplicationServices =
      methods()
          .that()
          .areAnnotatedWith(Transactional.class)
          .should()
          .beDeclaredInClassesThat()
          .resideInAPackage("com.teamboard..application..")
          .because("@Transactional is allowed at the service layer only")
          .allowEmptyShould(true);

  @ArchTest
  static final ArchRule transactionalClassesAreApplicationServices =
      classes()
          .that()
          .areAnnotatedWith(Transactional.class)
          .should()
          .resideInAPackage("com.teamboard..application..")
          .allowEmptyShould(true);

  @ArchTest
  static final ArchRule noJakartaTransactional =
      noClasses()
          .should()
          .dependOnClassesThat()
          .haveFullyQualifiedName("jakarta.transaction.Transactional")
          .because("use Spring's @Transactional so propagation/readOnly semantics are uniform");
}
