# ADR-0002: Spring Boot 3.5 (latest 3.x) on Gradle 9 with toolchain provisioning

- Status: Accepted
- Date: 2026-11-24

## Context
The spec asks for "Spring Boot 3.x (latest stable)". Spring Boot 4.x exists, but moving
majors would change the spec (Jackson 3, Spring Security 7, springdoc 3). The machine that
bootstrapped the project had only a Java 21 *runtime*, not a JDK.

## Decision
- Spring Boot **3.5.16** (Security 6.5, Hibernate 6.6, Flyway 11), springdoc **2.8.x**
  (the line compatible with Boot 3.5).
- Gradle **9.8.1** wrapper (Kotlin DSL) with a Java 21 toolchain and the **Foojay toolchain
  resolver**, so Gradle downloads JDK 21 when none is installed.
- Boot's managed `commons-lang3` (3.17.0) is overridden to 3.21.0. 3.17 is affected by
  CVE-2025-48924, and SpotBugs 4.10 needs ≥ 3.18.

## Consequences
- The Gradle client needs Java 17+ to start; scripts check this and print a fix.
- A future move to Boot 4 is a deliberate, separate decision (new ADR).
