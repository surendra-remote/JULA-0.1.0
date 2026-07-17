# ChatUniTest and JaCoCo Adoption

## ChatUniTest concepts adopted

JULA independently implements the following proven workflow concepts:

- focal-class/focal-method context rather than repository-wide prompts;
- adaptive inclusion of relevant helper methods and project types;
- Generate → Validate → Fix lifecycle;
- method-oriented generation;
- bounded compiler/runtime repair;
- final test assembly only after validation.

JULA does not embed or fork the ChatUniTest source tree in 0.1.0. The implementation is intentionally smaller and optimized for the current ServiceImpl target and IBM watsonx provider.

## HITS-inspired direction

JULA 0.1.0 creates branch, loop, switch, exception, and coverage-gap objectives from the focal method. A deeper program-slicing implementation may be introduced after the vertical slice is proven. The current approach preserves the key HITS principle: the model should receive a smaller objective-specific source region rather than reason about a complex class in one request.

## JaCoCo usage

### Static bytecode inventory

`JacocoBytecodeAnalyzer` analyzes compiled production classes before tests exist. It records method-level:

- instructions;
- branches;
- cyclomatic complexity;
- executable lines;
- JVM descriptors and source ranges.

Complexity determines the initial independent-path candidate budget. Branch count supplies a minimum budget, and long instruction-heavy methods receive a small allowance.

### Runtime feedback

After a candidate passes isolated JUnit execution, JULA runs the tentative final suite under the JaCoCo Maven plugin. It parses target-class counters and missed source lines. Only coverage-improving tests are retained when coverage gating is enabled.

### What JaCoCo does not decide

JaCoCo does not generate test data, stubs, fixtures, assertions, or exact semantic branch meanings. JavaParser and the focal context provide source-level information; the LLM renders the candidate; Maven/JUnit/Mockito/JaCoCo prove it.
