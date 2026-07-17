# JULA Operations Runbook

## 1. Build JULA

```cmd
mvnw.cmd clean verify
```

## 2. Confirm the target project builds

Run the target repository's own Maven compile/test-compile command first. JULA also runs a compile gate, but a known-broken repository should be corrected before spending LLM tokens.

## 3. Configure Watsonx

```cmd
set JULA_LLM_PROVIDER=watsonx
set WATSONX_API_KEY=...
set WATSONX_PROJECT_ID=...
set WATSONX_BASE_URL=https://<region>.ml.cloud.ibm.com
set WATSONX_MODEL_ID=mistralai/mistral-medium-2505
```

## 4. Start with one method and 50% target

```cmd
java -jar target\jula-generator-0.1.0.jar generate ^
  --repo-path "C:\repo" ^
  --target "module\src\main\java\...\ClientServiceImpl.java" ^
  --method selectedPublicMethod ^
  --coverage-target 50 ^
  --max-candidates-per-method 10 ^
  --max-repairs 2
```

## 5. Review the run

Open:

- `reports/run-summary.md` for disposition;
- `reports/run-report.json` for exact machine-readable truth;
- `candidates/*.java` for each generation/repair;
- `compile/*.log` for compiler failures;
- `runtime/*.log` for assertion and Mockito failures;
- `coverage/bytecode-inventory.json` for method budgets;
- JaCoCo XML/report under the target module for final misses.

## 6. Status interpretation

- `SUCCESS`: final suite passes and target reached, or coverage disabled.
- `TARGET_NOT_REACHED`: all retained tests pass, but requested line coverage not reached.
- `GENERATION_FAILED`: no candidate survived all gates.
- `FINAL_SUITE_FAILED`: individual acceptance occurred, but complete final suite did not pass.
- `FAILED`: repository, parsing, provider, coverage infrastructure, or internal failure.

## 7. Debugging sequence

1. `--dry-run` to isolate discovery, compile, parser, and bytecode inventory.
2. Stub provider with `--max-candidates-per-method 1` to isolate generation plumbing.
3. Real Watsonx with `--no-coverage` to isolate compile/runtime generation quality.
4. Enable coverage after one candidate passes.
5. Expand method count and candidate budget only after evidence is clean.

## 8. Corporate Maven settings

```cmd
... --settings "C:\Users\me\.m2\settings.xml" --local-repo "D:\m2repo"
```

Additional flags are repeatable:

```cmd
... --mvn-arg "-DskipITs" --mvn-arg "-Punit-test"
```
