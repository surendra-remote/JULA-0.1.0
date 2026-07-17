# JULA 0.1.0 Architecture

## Architectural objective

JULA is designed around observable proof rather than pre-generation semantic completeness. The deterministic engine owns repository discovery, source truth, bytecode metrics, candidate isolation, compilation, execution, coverage, and reporting. The LLM receives one focused objective and renders one candidate test method.

## Component flow

```text
GenerateCommand
  → GenerationPipeline
      → MavenProjectDiscoverer
      → CompileGate
      → ClasspathResolver
      → JavaSourceAnalyzer
      → JacocoBytecodeAnalyzer
      → ProjectSourceIndex
      → MethodGenerationService
          → TestBudgetCalculator
          → GenerationObjectiveFactory
          → FocalContextBuilder
          → GenerationPromptBuilder
          → LanguageModelGateway
          → CandidateMethodExtractor
          → CandidateValidator / TestSmellDetector
          → CandidateAssembler
          → CandidateCompiler
          → CandidateTestRunner / SurefireReportParser
          → CoverageRunner / JacocoXmlParser
      → final suite execution
      → RunArtifactWriter
```

## Package responsibilities

### `com.jula.generator.cli`

Picocli command surface. It converts user options into an immutable `GenerationRequest`, invokes the pipeline, prints the final JSON report, and maps truthful run status to a process exit code.

### `com.jula.generator.repository`

Discovers the deepest Maven module containing the selected source file, applies corporate Maven settings/local-repository options, executes the repository compile gate, and resolves the effective test classpath.

### `com.jula.generator.source`

Builds a deliberately thin source model:

- target fields and likely collaborators;
- explicit and Lombok-derived constructor contracts;
- public/private methods and exact source ranges;
- local referenced type names;
- called same-class helper names;
- `if`, ternary, switch, loop, catch, and throw objectives;
- lazy summaries for relevant project DTOs/entities/interfaces.

There is no statement registry, fixture-obligation registry, source-line fallback, or `SRC:*` record.

### `com.jula.generator.coverage`

Uses JaCoCo twice:

1. **Before generation:** `JacocoBytecodeAnalyzer` reads compiled class files with empty execution data and obtains method instructions, branches, complexity, and executable lines.
2. **After accepted tests:** `CoverageRunner` runs the final tentative suite with JaCoCo and `JacocoXmlParser` returns covered/missed counters and source-line gaps.

`TestBudgetCalculator` uses complexity as the primary candidate-attempt basis. `GenerationObjectiveFactory` creates initial source objectives and later coverage-gap objectives.

### `com.jula.generator.prompt`

Creates ChatUniTest-inspired adaptive focal context prompts. The model receives the focal method, reachable same-class helpers, collaborator declarations, related project-type members, JaCoCo metrics, current missed lines, and already accepted tests. It never receives a repository-wide dump.

### `com.jula.generator.llm`

Provider boundary. JULA 0.1.0 supports:

- native IBM watsonx.ai chat endpoint with IAM token caching, retry, timeout, and token accounting;
- deterministic file-backed stub provider for smoke testing.

### `com.jula.generator.generation`

Enforces the one-scenario/one-test invariant:

- extract exactly one `@Test` method;
- reject classes, multiple tests, or malformed Java;
- detect test smells;
- reject private CUT calls, unknown CUT calls, invented project accessors, and concrete DTO/entity mocks;
- assemble a fresh candidate class with Mockito extension, collaborator mocks, and one CUT.

### `com.jula.generator.execution`

Runs Maven compilation and exact Surefire selection:

```text
-Dtest=<candidate FQCN>#<candidate method>
```

A candidate is valid only when Surefire reports exactly one test, zero failures, zero errors, and zero skips. Repair replaces the same candidate method and fresh candidate source; it never appends another test.

### `com.jula.generator.pipeline`

Orchestrates candidate attempts and final acceptance. A passing candidate is tentatively merged into the final `*JulaTest`. When coverage is enabled, the complete tentative suite is run under JaCoCo. A coverage-neutral candidate is removed and the previous final source is restored.

### `com.jula.generator.report`

Creates lossless per-run evidence and final JSON/Markdown reports.

## Key invariants

1. No source diagnostic is an executable objective.
2. One generation objective produces at most one test method.
3. A repair replaces the current method.
4. Candidate execution is isolated by exact test method.
5. Failed candidates never enter final test source.
6. Runtime pass is required; compilation alone is insufficient.
7. Coverage truth comes from JaCoCo, not static prediction.
8. A generation failure cannot return exit code zero.
9. No protected source is sent except the focal method/helper/type context required for one objective.
10. Every important stage writes inspectable evidence.

## Why the detailed registry was removed

The previous design attempted to establish complete statement, provenance, fixture, and scenario truth before generation. In production it misclassified valid Java lines and internal locals, blocked every baseline, and made failures difficult to debug across Python modules. JULA retains only source facts needed to construct focal context and uses compiler, JUnit, Mockito strictness, and JaCoCo as progressively stronger truth gates.
