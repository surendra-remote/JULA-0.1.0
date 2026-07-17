# Known Limitations — JULA 0.1.0

1. The generation strategy is currently fixed to JUnit 5 + Mockito unit tests for ServiceImpl-style classes.
2. Maven is the only supported build backend. Gradle and Ant are deferred.
3. Method/member validation is source-based and does not yet use the JavaParser symbol solver or bytecode signature resolution.
4. Overloaded method validation is name-oriented; the real compiler remains the authoritative overload gate.
5. Related project types are indexed by FQCN and unique simple name. Ambiguous duplicate simple names are intentionally omitted rather than guessed.
6. Branch objectives are syntax-oriented. JaCoCo coverage feedback corrects missed bytecode paths after execution.
7. Exception paths caused only by external collaborators may not be discovered statically; coverage-gap and repair requests can still target them.
8. Generated test quality is proven through structural gates, compilation, isolated runtime, strict Mockito behavior, and coverage contribution. It is not a formal proof of business semantics.
9. Existing unrelated compile-broken tests in the target Maven module can prevent `test-compile`.
10. The first release does not mutate or repair production code.
11. Parallel generation is intentionally disabled to preserve deterministic evidence.
12. Controller/MockMvc, repository-slice, reactive, and Spring context tests are deferred.
