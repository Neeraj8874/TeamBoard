package com.teamboard.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** The audit log is append-only in code as well as in the database (V6). */
// ArchUnit discovers @ArchTest static fields: no test methods, no instances, lowerCamel names.
@SuppressWarnings({
  "PMD.TestClassWithoutTestCases",
  "PMD.FieldNamingConventions",
  "PMD.InstantiableUtilityClass"
})
@AnalyzeClasses(packages = "com.teamboard", importOptions = ImportOption.DoNotIncludeTests.class)
class AuditLogRulesTest {

  @ArchTest
  static final ArchRule auditLogHasNoUpdateOrDelete =
      noMethods()
          .that()
          .areDeclaredInClassesThat()
          .resideInAPackage("com.teamboard.audit..")
          .should()
          .haveNameMatching("(?i)(update|delete|remove|save|merge|purge|truncate).*")
          .because("audit entries can only be appended and read; there is no edit API");

  @ArchTest
  static final ArchRule nothingOutsideTheAuditFeatureTouchesItsEntity =
      noClasses()
          .that()
          .resideOutsideOfPackage("com.teamboard.audit..")
          .should()
          .dependOnClassesThat()
          .haveSimpleName("AuditLogEntity")
          .because("entries are written only through AuditRecorder");
}
