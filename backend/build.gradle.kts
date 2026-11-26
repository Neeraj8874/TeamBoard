import com.github.spotbugs.snom.Confidence
import com.github.spotbugs.snom.Effort
import com.github.spotbugs.snom.SpotBugsTask

plugins {
    java
    jacoco
    checkstyle
    pmd
    id("org.springframework.boot") version "3.5.16"
    id("io.spring.dependency-management") version "1.1.7"
    id("com.diffplug.spotless") version "8.12.0"
    id("com.github.spotbugs") version "6.5.13"
    id("org.owasp.dependencycheck") version "13.0.0"
}

group = "com.teamboard"
version = "0.1.0-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

// Boot 3.5 pins commons-lang3 3.17.0, which has CVE-2025-48924 and lacks the API SpotBugs 4.10
// needs. Overriding the managed property fixes both the application and the analyzer.
extra["commons-lang3.version"] = "3.21.0"

// Security patches over Boot 3.5's managed versions (OSV scan, Phase 7; docs/SECURITY.md):
// Tomcat (auth bypass, access control), Netty (SNI bypass, DoS), Jackson (ReDoS, DoS,
// @JsonView bypass) and Log4j API (encoding). All are patch releases of the same lines.
extra["tomcat.version"] = "10.1.60"
extra["netty.version"] = "4.1.138.Final"
extra["jackson-bom.version"] = "2.21.9"
extra["log4j2.version"] = "2.25.5"

val springdocVersion = "2.8.17"
val logstashEncoderVersion = "8.1"
val archunitVersion = "1.5.1"
val findSecBugsVersion = "1.14.0"
val bucket4jVersion = "8.22.0"
val mapstructVersion = "1.6.3"
val bouncyCastleVersion = "1.87"

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-oauth2-resource-server")
    implementation("org.springframework.boot:spring-boot-starter-oauth2-client")
    implementation("org.springframework.boot:spring-boot-starter-mail")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-data-redis")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.flywaydb:flyway-core")
    implementation("org.flywaydb:flyway-database-postgresql")
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:$springdocVersion")
    implementation("net.logstash.logback:logstash-logback-encoder:$logstashEncoderVersion")
    implementation("com.bucket4j:bucket4j_jdk17-core:$bucket4jVersion")
    implementation("com.bucket4j:bucket4j_jdk17-lettuce:$bucket4jVersion")
    implementation("org.mapstruct:mapstruct:$mapstructVersion")
    // Argon2PasswordEncoder delegates the Argon2 computation to BouncyCastle.
    implementation("org.bouncycastle:bcprov-jdk18on:$bouncyCastleVersion")
    runtimeOnly("org.postgresql:postgresql")
    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")
    annotationProcessor("org.mapstruct:mapstruct-processor:$mapstructVersion")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.springframework.security:spring-security-test")
    testImplementation("org.testcontainers:junit-jupiter")
    testImplementation("org.testcontainers:postgresql")
    testImplementation("com.tngtech.archunit:archunit-junit5:$archunitVersion")
    testImplementation("org.awaitility:awaitility")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")

    spotbugsPlugins("com.h3xstream.findsecbugs:findsecbugs-plugin:$findSecBugsVersion")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.addAll(
        listOf(
            "-parameters",
            "-Xlint:all,-processing,-serial",
            "-Werror",
            // Generated mappers are Spring beans; an unmapped field is a compile error, not a silent gap.
            "-Amapstruct.defaultComponentModel=spring",
            "-Amapstruct.unmappedTargetPolicy=ERROR",
        ),
    )
}

// ---------------------------------------------------------------------------
// Tests: unit (*Test) and integration (*IT) share src/test/java but run as
// separate tasks so `make test` stays fast and Docker-free.
// ---------------------------------------------------------------------------
tasks.test {
    description = "Runs unit, slice and architecture tests (*Test)."
    useJUnitPlatform()
    filter { includeTestsMatching("*Test") }
}

val integrationTest =
    tasks.register<Test>("integrationTest") {
        description = "Runs Testcontainers-backed integration tests (*IT). Requires Docker."
        group = LifecycleBasePlugin.VERIFICATION_GROUP
        testClassesDirs =
            sourceSets.test
                .get()
                .output.classesDirs
        classpath = sourceSets.test.get().runtimeClasspath
        useJUnitPlatform()
        filter { includeTestsMatching("*IT") }
        shouldRunAfter(tasks.test)
    }

tasks.withType<Test>().configureEach {
    jvmArgs("-XX:+EnableDynamicAgentLoading")
    // OpenApiContractIT rewrites frontend/openapi/openapi.json when this is "true".
    systemProperty("teamboard.openapi.update", System.getProperty("teamboard.openapi.update", "false"))
    testLogging {
        events("failed", "skipped")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

// ---------------------------------------------------------------------------
// Coverage: merged unit + integration execution data. The gate applies to the
// security-critical packages named in the spec, plus invitation (it grants
// memberships), audit (accountability) and admin (impersonation); packages that do not exist yet simply contribute no classes.
// ---------------------------------------------------------------------------
val securityCriticalPackages =
    listOf(
        "com.teamboard.auth*",
        "com.teamboard.security*",
        "com.teamboard.membership*",
        "com.teamboard.invitation*",
        "com.teamboard.apikey*",
        "com.teamboard.audit*",
        "com.teamboard.admin*",
    )

tasks.jacocoTestReport {
    dependsOn(tasks.test, integrationTest)
    executionData.setFrom(fileTree(layout.buildDirectory).include("jacoco/*.exec"))
    reports {
        xml.required = true
        html.required = true
    }
}

tasks.jacocoTestCoverageVerification {
    dependsOn(tasks.test, integrationTest)
    executionData.setFrom(fileTree(layout.buildDirectory).include("jacoco/*.exec"))
    violationRules {
        rule {
            element = "PACKAGE"
            includes = securityCriticalPackages
            limit {
                counter = "LINE"
                minimum = "0.85".toBigDecimal()
            }
        }
    }
}

tasks.check {
    dependsOn(integrationTest, tasks.jacocoTestCoverageVerification)
}

// ---------------------------------------------------------------------------
// Static analysis. All of these fail the build on violations.
// ---------------------------------------------------------------------------
spotless {
    java {
        target("src/**/*.java")
        googleJavaFormat()
        removeUnusedImports()
        trimTrailingWhitespace()
        endWithNewline()
    }
    kotlinGradle {
        target("*.gradle.kts")
        ktlint()
    }
}

checkstyle {
    toolVersion = "14.4.0"
    configFile = file("config/checkstyle.xml")
    configProperties["suppressionFile"] = file("config/checkstyle-suppressions.xml").absolutePath
    maxWarnings = 0
    isIgnoreFailures = false
}

pmd {
    toolVersion = "7.29.0"
    ruleSetFiles = files("config/pmd-ruleset.xml")
    ruleSets = listOf()
    isConsoleOutput = true
    isIgnoreFailures = false
}

spotbugs {
    effort = Effort.MAX
    reportLevel = Confidence.LOW
    excludeFilter = file("config/spotbugs-exclude.xml")
    ignoreFailures = false
}

tasks.withType<SpotBugsTask>().configureEach {
    reports.create("html") { required = true }
}

// ---------------------------------------------------------------------------
// OWASP dependency-check: run explicitly (CI job), not part of `build`, because
// it needs the NVD feed and an API key.
// ---------------------------------------------------------------------------
dependencyCheck {
    failBuildOnCVSS = 7.0f
    formats = listOf("HTML", "SARIF")
    suppressionFile = "config/dependency-check-suppressions.xml"
    nvd.apiKey = System.getenv("NVD_API_KEY") ?: ""
}

// One predictable artifact name for the Dockerfile; the plain (non-executable) jar is unused.
tasks.bootJar {
    archiveFileName = "teamboard.jar"
}

tasks.jar {
    enabled = false
}
