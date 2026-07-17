# JUnitForge Python to JULA Java Migration Map

JULA uses the pre-registry JUnitForge archive as behavioral reference, not as a line-by-line translation.

| Legacy responsibility | JULA component | Decision |
|---|---|---|
| `cli.py`, `__main__.py` | `cli/*` | Rewritten with Picocli and truthful exit codes |
| `config.py` | `JulaProperties`, `application.yml` | Rewritten as typed configuration properties |
| `discovery.py` | `MavenProjectDiscoverer` | Preserved concept, typed Java rewrite |
| `compile_gate.py` | `CompileGate` | Preserved and fail-fast |
| `vendor/classpath.py` | `ClasspathResolver` | Preserved through Maven dependency plugin |
| `parser/java_symbols.py` and Java extractor | `JavaSourceAnalyzer`, `ProjectSourceIndex` | Moved in-process using JavaParser |
| `context.py` | `FocalContextBuilder` | Replaced with adaptive focal context |
| `stack/classifier.py` | Deferred | ServiceImpl Mockito strategy fixed for 0.1.0 |
| `prompts/system.py`, `generation.py` | `GenerationPromptBuilder` | Rewritten for exactly one constrained test |
| `prompts/repair.py` | `RepairPromptBuilder` | Rewritten; repair replaces current method |
| `vendor/llm/*` | `llm/*` | Native Java HTTP client and IAM token cache |
| `postprocess.py` | `CandidateMethodExtractor`, `CandidateValidator` | Rewritten with JavaParser and smell gates |
| `execution/assembly.py` | `CandidateAssembler` | Rewritten; fresh candidate class per attempt |
| `loop.py` | `GenerationPipeline`, `MethodGenerationService` | Split into explicit Java services |
| `coverage_run.py`, `coverage_parse.py` | `coverage/*` | Preserved, strengthened with JaCoCo Core inventory |
| `report.py` | `RunArtifactWriter` | Rewritten as lossless JSON and Markdown evidence |
| detailed registry/scenario packages | none | Deliberately discarded from 0.1.0 |

## Historical defects converted into invariants

- `SRC:*` diagnostics can never exist because JULA does not create synthetic executable source records.
- internal locals such as `pdfFile`, `param`, and Java type qualifiers are not preflight fixture obligations.
- one LLM response cannot create five candidate tests.
- runtime repair cannot accumulate stale test methods.
- target-level failure returns nonzero.
- final report distinguishes candidate attempts, accepted methods, final-suite status, and coverage.
