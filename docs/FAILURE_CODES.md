# Failure Codes

| Code | Stage | Meaning |
|---|---|---|
| `INVALID_CONFIGURATION` | initialization/LLM | Required CLI or provider configuration missing |
| `TARGET_NOT_FOUND` | discovery | Target source does not exist |
| `MAVEN_MODULE_NOT_FOUND` | discovery | No containing Maven module found |
| `REPOSITORY_COMPILE_FAILED` | compile gate | Production repository does not compile |
| `CLASSPATH_RESOLUTION_FAILED` | compile gate | Maven test classpath could not be resolved |
| `SOURCE_PARSE_FAILED` | source analysis | JavaParser could not parse target/source |
| `CLASS_FILE_NOT_FOUND` | bytecode analysis | Compile gate did not produce target class |
| `BYTECODE_ANALYSIS_FAILED` | bytecode analysis | JaCoCo Core could not analyze class |
| `FOCAL_CONTEXT_FAILED` | context | Required focal context could not be assembled |
| `LLM_AUTHENTICATION_FAILED` | LLM | IBM IAM token acquisition failed |
| `LLM_REQUEST_FAILED` | LLM | Watsonx request failed after retries |
| `LLM_RESPONSE_INVALID` | validation | Response empty or not parseable as a test |
| `MULTIPLE_TEST_METHODS_RETURNED` | validation | One scenario returned zero/multiple tests |
| `CANDIDATE_VALIDATION_FAILED` | validation | Structural/project-member gate failed |
| `CANDIDATE_COMPILE_FAILED` | compilation | Candidate did not compile |
| `CANDIDATE_RUNTIME_FAILED` | runtime | Candidate failed isolated JUnit execution |
| `CANDIDATE_TEST_COUNT_INVALID` | runtime | Surefire did not report exactly one test |
| `TEST_SMELL_DETECTED` | validation | Candidate violates smell rules |
| `COVERAGE_EXECUTION_FAILED` | coverage | JaCoCo Maven run failed |
| `COVERAGE_REPORT_MISSING` | coverage | `jacoco.xml` absent/unreadable |
| `COVERAGE_NOT_IMPROVED` | coverage | Passing test added no target coverage |
| `FINAL_SUITE_FAILED` | finalization | Complete generated class failed |
| `IO_FAILED` | any | File/process I/O failed |
| `INTERNAL_ERROR` | finalization | Unclassified engine defect |
