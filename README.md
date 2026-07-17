# JULA 0.1.0 — JUnit AI Library

JULA is a Java 17, Spring Boot 3.5.16, CLI-first engine that generates JUnit 5 and Mockito tests for one Java production class at a time. It uses JavaParser for focal source context, JaCoCo for bytecode complexity and runtime coverage truth, and IBM watsonx.ai Mistral Medium 2505 for constrained test-method generation and bounded repair.

JULA 0.1.0 deliberately does **not** carry forward the blocking detailed-registry architecture from JUnitForge. It follows a coverage-first vertical slice:

```text
compile repository
→ parse one target class
→ calculate method instructions/branches/complexity with JaCoCo
→ build ChatUniTest-inspired focal context
→ request exactly one @Test method
→ validate test structure and smells
→ compile the candidate
→ execute exactly that candidate
→ merge only passing tests
→ measure actual JaCoCo coverage
→ target the next uncovered region
```

## Guarantees for retained tests

A test method is retained only when all applicable gates pass:

1. The LLM response contains exactly one `@Test` method.
2. The class under test is not mocked, stubbed, or spied.
3. The test does not invoke private target methods.
4. Project methods and accessors referenced by the test exist in local source.
5. The test passes the test-smell gate.
6. The candidate compiles against the real Maven project.
7. Exactly one candidate test executes with zero failures, errors, and skips.
8. When coverage gating is enabled, the test improves instruction, branch, or complexity coverage for the target class.
9. The complete final generated class compiles and passes as a suite.

Failed candidates remain in the JULA run artifacts; they are never merged into the final test source.

## Technology baseline

- Java 17
- Spring Boot 3.5.16
- Maven
- JavaParser 3.26.4
- JaCoCo Core/Maven Plugin 0.8.13
- Picocli 4.7.7
- JUnit Jupiter and Mockito in the target repository
- IBM watsonx.ai Mistral Medium 2505

## Build

Requirements:

- JDK 17 or later
- Maven 3.9 or later
- Network or an enterprise Maven repository containing the declared dependencies

```bash
./mvnw clean verify
```

Windows:

```cmd
mvnw.cmd clean verify
```

The included `mvnw` launchers delegate to the Maven installation on `PATH`.

## Watsonx configuration

Set secrets only in the local environment. Do not commit them.

```text
JULA_LLM_PROVIDER=watsonx
WATSONX_API_KEY=<IBM Cloud API key>
WATSONX_PROJECT_ID=<watsonx project ID>
WATSONX_BASE_URL=https://<region>.ml.cloud.ibm.com
WATSONX_MODEL_ID=mistralai/mistral-medium-2505
WATSONX_MAX_TOKENS=8000
WATSONX_TEMPERATURE=0.1
```

`WATSONX_URL` is also supported as a fallback for the base URL.

## Generate tests

```cmd
java -jar target\jula-generator-0.1.0.jar generate ^
  --repo-path "C:\work\insurance-project" ^
  --target "src\main\java\com\company\service\impl\ClientServiceImpl.java" ^
  --coverage-target 50
```

Multi-module project:

```cmd
java -jar target\jula-generator-0.1.0.jar generate ^
  --repo-path "C:\work\insurance-parent" ^
  --module "client-service" ^
  --target "client-service\src\main\java\com\company\service\impl\ClientServiceImpl.java" ^
  --coverage-target 50
```

One method:

```cmd
java -jar target\jula-generator-0.1.0.jar generate ^
  --repo-path "C:\work\insurance-project" ^
  --target "src\main\java\com\company\service\impl\ClientServiceImpl.java" ^
  --method getClient ^
  --coverage-target 50
```

Compile and inspect without using the LLM:

```cmd
java -jar target\jula-generator-0.1.0.jar generate ^
  --repo-path "C:\work\insurance-project" ^
  --target "src\main\java\com\company\service\impl\ClientServiceImpl.java" ^
  --dry-run
```

## Important CLI options

| Option | Meaning |
|---|---|
| `--repo-path` | Maven repository root |
| `--target` | Absolute target source path or path relative to repository root |
| `--module` | Optional Maven artifact ID or module folder name |
| `--method` | Optional public method name or JULA method ID |
| `--coverage-target` | Target-class line coverage percentage |
| `--max-candidates-per-method` | Safety cap over the JaCoCo-derived candidate budget |
| `--max-repairs` | Compile/runtime repair attempts per candidate |
| `--no-coverage` | Retain passing tests without coverage-contribution gating |
| `--dry-run` | Compile, parse, and inventory only |
| `--settings` | Maven `settings.xml` |
| `--local-repo` | Maven local repository path |
| `--mvn-arg` | Additional Maven argument; repeatable |
| `--preserve-jula-test` | Fail rather than replace an existing `*JulaTest.java` |

## JaCoCo-driven candidate budget

JULA analyzes the compiled target `.class` before generation. For each method it obtains:

- bytecode instruction count;
- branch-outcome count;
- cyclomatic complexity;
- executable-line count.

Cyclomatic complexity is the initial independent-path basis. Instruction volume adds a small allowance for long straight-line methods, and branch-bearing methods receive a minimum two-candidate budget. The value is a **candidate-attempt budget**, not a claim that the method requires exactly that many final tests.

After every accepted candidate, actual JaCoCo coverage is measured. The next objective is selected from remaining uncovered branch lines and instructions.

## Stub smoke test

The repository contains a small Maven target and a deterministic LLM response:

```bash
./mvnw clean package
./scripts/smoke-test.sh
```

Windows:

```cmd
mvnw.cmd clean package
scripts\smoke-test.cmd
```

The smoke test proves the complete orchestration without spending Watsonx tokens.

## Run artifacts

Each run creates a directory under `.jula/runs` by default:

```text
source/       parsed target model
context/      classpath and focal context
prompts/      exact LLM requests
llm/          raw generated content and provider metadata
candidates/   every candidate/repair source snapshot
compile/      Maven compilation diagnostics
runtime/      isolated JUnit diagnostics
coverage/     bytecode inventory and JaCoCo results
reports/      run-report.json and run-summary.md
```

Canonical artifacts are written without the lossy depth/length truncation that existed in the previous Python implementation.

## Exit codes

| Exit | Meaning |
|---:|---|
| 0 | Success or dry run |
| 1 | Configuration, discovery, build, provider, or internal failure |
| 4 | Passing tests generated but requested coverage target not reached |
| 5 | No candidate survived all acceptance gates |
| 6 | Final generated suite failed |

## Scope of 0.1.0

Optimized first for Mockito unit tests of Java/Spring `ServiceImpl` classes. Controller, repository-slice, configuration, reactive, and integration-test strategies are intentionally deferred until the core ServiceImpl vertical slice is proven on production code.

See:

- `docs/ARCHITECTURE.md`
- `docs/RUNBOOK.md`
- `docs/FAILURE_CODES.md`
- `docs/LEGACY_MIGRATION_MAP.md`
- `docs/CHATUNITEST_JACOCO_ADOPTION.md`
- `docs/KNOWN_LIMITATIONS.md`
- `docs/VALIDATION_REPORT.md`
