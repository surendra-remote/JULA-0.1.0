#!/usr/bin/env sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
export JULA_LLM_PROVIDER=stub
export JULA_STUB_RESPONSE_FILE="$ROOT/examples/stub/order-service-test.java"
java -jar "$ROOT/target/jula-generator-0.1.0.jar" generate \
  --repo-path "$ROOT/examples/sample-target" \
  --target "src/main/java/example/order/OrderService.java" \
  --method process \
  --coverage-target 40 \
  --max-candidates-per-method 1 \
  --max-repairs 0 \
  --report-dir ".jula/runs"
