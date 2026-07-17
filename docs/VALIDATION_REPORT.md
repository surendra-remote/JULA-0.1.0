# JULA 0.1.0 Validation Report

## Validation date

2026-07-17

## Scope

This report validates the source package delivered in JULA 0.1.0. It does not claim production coverage against the protected insurance repositories; those runs must occur in the user's local environment with corporate Maven and Watsonx access.

## Source inventory

- 60 production Java files
- approximately 3,700 production Java lines
- 19 test Java files
- 24 focused unit/regression tests
- Java release target: 17

## Completed checks

### 1. Java 17 compilation

All production and test sources were compiled with `javac --release 17 -Xlint:all`.

Result:

```text
production compilation: PASS
test compilation: PASS
compiler warnings: 0
```

The sandbox used dependency-compatible JavaParser, JaCoCo, Jackson, Picocli, Jakarta Validation, JUnit, and Mockito libraries plus minimal compile-only Spring Boot API stubs because Maven Central DNS was unavailable.

### 2. Unit/regression tests

JUnit Platform result:

```text
tests found: 24
tests started: 24
tests successful: 24
tests failed: 0
tests skipped: 0
```

Covered contracts include:

- Java source and branch-objective extraction;
- production-initialized field versus collaborator detection;
- helper closure and related-type focal context;
- Lombok constructor/getter/setter/builder contracts;
- exactly-one-test extraction;
- multiple-test rejection;
- test-smell rejection;
- private CUT call, invented accessor, and concrete DTO mock rejection;
- candidate-class assembly;
- JaCoCo complexity-based candidate budgets;
- coverage-gap objective selection;
- JaCoCo XML parsing;
- JaCoCo Core bytecode analysis;
- Surefire XML parsing;
- Maven module selection and parent/project artifact ID handling;
- Maven wrapper/module command construction;
- process output and timeout handling;
- generation prompt contract;
- stub LLM provider;
- lossless report artifacts;
- coverage percentage and improvement calculation.

### 3. Sample generated-test runtime

The included `OrderService` sample and one Mockito/JUnit candidate were compiled and executed directly.

```text
tests found: 1
tests successful: 1
failures: 0
errors: 0
skipped: 0
```

### 4. Configuration/document validation

```text
pom.xml XML parsing: PASS
application.yml parsing: PASS
shell smoke-test syntax: PASS
```

## Maven build limitation in this sandbox

`mvn clean test` was attempted against the real Spring Boot 3.5.16 POM. Maven could not resolve the parent POM because the sandbox could not resolve `repo.maven.apache.org`:

```text
Unknown host repo.maven.apache.org: Temporary failure in name resolution
```

This is an environment/network limitation, not a discovered Java compilation defect. A full Maven build remains a mandatory first local command:

```cmd
mvnw.cmd clean verify
```

## Production acceptance still required

Before calling JULA production-ready, validate sequentially on:

1. `ClientServiceImpl` known-good benchmark;
2. premium ServiceImpl benchmark;
3. `SmeNotificationServiceImpl` attachment/collection benchmark.

For every retained generated suite require:

```text
compilation failures = 0
JUnit failures = 0
JUnit errors = 0
JUnit skipped = 0
test-smell violations = 0
coverage-neutral retained tests = 0
```

Initial target: at least 50% target-class line coverage. Subsequent target: at least 80%, driven by actual JaCoCo gaps.
