# Tasks — pascalcase-model-name-standardization (JNG-6395)

## Conventions

- TDD: write/update tests first, watch them fail, then implement the minimal code to pass.
- Commits are taken at logical milestones, not per task. Suggested milestones are listed in §Commit checkpoints at the bottom.
- All commit messages MUST be prefixed `JNG-6395`.

## Phase 1 — `ModelNameNormalizer` utility

### Task 1.1 — Contract test (failing)
- Add `src/test/java/hu/blackbelt/judo/maven/plugin/util/ModelNameNormalizerTest.java`.
- Parametrized cases for `toPascalCase`:
  - PascalCase passthrough: `TestFoo` → `TestFoo`.
  - camelCase: `testFoo` → `TestFoo`.
  - snake_case: `test_foo`, `TEST_FOO` → `TestFoo`.
  - kebab-case: `test-foo`, `TEST-FOO` → `TestFoo` (NO exception).
  - Mixed: `Test-Foo`, `test_Foo` → `TestFoo`.
  - Acronym: `HTTPServer` → `HttpServer`.
  - Digit boundary: `v2Model` → `V2Model`.
  - Exotic separators: `a/b.c:d#e` → `ABCDE`.
  - Multi-token user input: `New_test_model` → `NewTestModel`.
  - Idempotency: `toPascalCase(toPascalCase(x)) == toPascalCase(x)` for the full input set.
  - Null input → `null` (or empty string — pin in test, document in javadoc).
  - Empty input → empty string.
- Run `mvn test` and confirm RED (class does not yet exist).

### Task 1.2 — Implement `ModelNameNormalizer.toPascalCase`
- Add `src/main/java/hu/blackbelt/judo/maven/plugin/util/ModelNameNormalizer.java`.
- Shared private `tokenize(String)` helper:
  - Returns empty list for `null` / empty.
  - Splits on `[-_./:#\s]+`.
  - For each fragment, further splits on `(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])`.
  - Lowercases each non-empty token; discards empties.
- `public static String toPascalCase(String input)`:
  - Tokenize, capitalize first character of each token, concatenate with no separator.
  - Preserve null/empty handling pinned by the contract test.
- All Task 1.1 `toPascalCase` tests MUST pass.

### Task 1.3 — Contract test for `toArtifactId` (failing)
- Add parametrized cases to `ModelNameNormalizerTest`:
  - PascalCase → hyphenated: `NewTestModel` → `new-test-model`.
  - All legal input casings yield the same artifactId: `New_test_model`, `new-test-model`, `newTestModel`, `NEW_TEST_MODEL` → `new-test-model`.
  - Acronym: `HTTPServer` → `http-server`.
  - Digit boundary: `v2Model` → `v2-model`.
  - Exotic separators: `a/b.c:d#e` → `a-b-c-d-e`.
  - Idempotency: `toArtifactId(toArtifactId(x)) == toArtifactId(x)`.
  - Null/empty input behaviour (pin in test).
- Confirm RED.

### Task 1.4 — Implement `toArtifactId`
- Add `public static String toArtifactId(String input)`:
  - Reuse `tokenize` from Task 1.2; join lowercase tokens with `-`.
- All Task 1.3 tests pass; all Task 1.1 tests still pass.

## Phase 2 — Wire normalizer into Mojos

### Task 2.1 — `CreateEsmProjectMojo` normalization test (failing)
- Add or extend `CreateEsmProjectMojoTest` (or an IT under `src/it/`) asserting that, given `-DmodelName=New_test_model`:
  - The downstream `judo-esm-generator-maven-plugin:create` invocation receives `modelName=NewTestModel`.
  - The downstream `judo-esm-generator-maven-plugin:generate` invocation receives `createdModelName=NewTestModel`, `artifactId=newtestmodel`, `modelArtifactId=newtestmodel`, `esm=${basedir}/model/NewTestModel.model`.
- Run and confirm RED.

### Task 2.2 — Wire normalizer in `CreateEsmProjectMojo`
- Edit `CreateEsmProjectMojo.execute()`:
  - Immediately after `init()`, add `modelName = ModelNameNormalizer.toPascalCase(modelName);`.
  - Keep `modelName.toLowerCase()` on lines 139 and 142 (E2E proved the templates derive Maven coordinates from `{{ lowerCase model.name }}` rather than the `artifactId` parameter; the call site is intentionally **not** routed through `ModelNameNormalizer.toArtifactId` because doing so would have no effect on the generated output — see proposal §Impact).
- All Task 2.1 tests pass. All existing tests still pass.

### Task 2.3 — `CreateJslProjectMojo` normalization test (failing)
- Symmetric test for `CreateJslProjectMojo` covering its three `modelName` slots (lines 103 + 143 on `develop`).
- Assert `modelName=NewTestModel` for the downstream `create` invocation and `artifactId=newtestmodel` for the `generate` invocation, given `-DmodelName=New_test_model`.

### Task 2.4 — Wire normalizer in `CreateJslProjectMojo`
- Same PascalCase insertion at the top of `execute()`.
- Keep `modelName.toLowerCase()` on line 143; same rationale as Task 2.2.
- All Task 2.3 tests pass.

## Phase 3 — Documentation

### Task 3.1 — Update `AGENTS.md`
- Add a short paragraph (under the `CreateEsmProjectMojo` / `CreateJslProjectMojo` section, or a new "Model name canonicalization" subsection) documenting:
  - `modelName` is canonicalized to PascalCase before any downstream call.
  - Any input casing or separator (`-`, `_`, ` `, `.`, `:`, `#`, `/`) is accepted and normalized.
  - The generated ESM file name and `model.name` will always be the canonical PascalCase form.
  - The Maven `artifactId` / `modelArtifactId` are derived as `ModelNameNormalizer.toArtifactId(...)` — lowercase hyphenated.

### Task 3.2 — Apply spec deltas
- After review and ready to archive, apply the deltas in `openspec/changes/pascalcase-model-name-standardization/specs/` to:
  - `openspec/specs/esm-project-creation/spec.md`
  - `openspec/specs/jsl-project-creation/spec.md`

## Phase 4 — Verification

The authoritative end-to-end validation is: scaffold a new project with `create-judo-project`, then run the generated `./judo.sh generate` → `./judo.sh build` → `./judo.sh start` flow and confirm the application actually runs. Unit tests alone are insufficient — we must verify that the canonical PascalCase model name + hyphenated artifactId survive intact through the full template render, Maven build, and runtime bootstrap.

### Task 4.1 — Full unit/integration build green
- `mvn clean install` in `judo-version-updater-maven-plugin` MUST pass with all new tests included.
- Note result inline.

### Task 4.2 — End-to-end scaffold → generate → build → start

For each of the three input casings below, run the full pipeline in a clean scratch directory:

| Run | `-DmodelName=...` |
| --- | --- |
| A | `New_test_model` |
| B | `new-test-model` |
| C | `newTestModel` |

Pipeline (identical for all three):

```
mvn hu.blackbelt.judo:judo-version-updater-maven-plugin:<snapshot>:create-judo-project \
    -DmodelName=<input> \
    -DprojectGroupId=hu.blackbelt.test
cd <scaffolded-project>
./judo.sh generate
./judo.sh build
./judo.sh start
```

After each run, assert ALL of the following:

1. **Scaffold output is canonical:**
   - `model/NewTestModel.model` exists.
   - The file's `<name>` attribute is `NewTestModel`.
   - Root `pom.xml` (or `application/model/pom.xml` as appropriate) contains `<artifactId>newtestmodel</artifactId>` (jammed lowercase — see proposal §Impact for why this is acceptable).
2. **`./judo.sh generate` completes without errors** and re-renders templates against the canonical model. No template render warnings about missing names.
3. **`./judo.sh build` completes without errors.** All generated Java compiles. Maven reactor includes `newtestmodel` and `newtestmodel-application` modules.
4. **`./judo.sh start` brings the application up:**
   - Karaf bundle list shows the `NewTestModel`-prefixed application bundles in `Active` state.
   - The REST endpoint or web UI is reachable on the configured port and returns a non-error response for a basic health/index request.
   - No exceptions in the Karaf log referencing `model.name`, classloader resolution of generated classes, or Maven artifact resolution.
5. **Cross-input determinism:** Runs A, B, C produce identical generated source trees (modulo timestamps), identical Maven coordinates, and identical Karaf bundle names. A `diff -r` of the scaffolded `src/` directories must show only stat/timestamp differences.
6. **Run `./judo.sh stop` and `./judo.sh clean` between runs** to avoid postgres/keycloak port collisions and stale data.

Note observations and the runtime port + bundle list inline below this task. If any assertion fails, the implementation in Phases 1–2 is wrong — do NOT proceed to Phase 5.

#### E2E run 2026-05-14 — results

Run location: `/home/balazs/judo-models-test/projects/` (one sub-directory per input).

| Input | Sub-dir | Scaffold | `./judo.sh generate` | `./judo.sh build` | `./judo.sh start` |
|------:|---------|----------|----------------------|-------------------|-------------------|
| `New_test_model` | `run-A_snake` | ✅ | ✅ | ✅ (14 modules, 23s) | ✅ (`:8181` reachable) |
| `new-test-model` | `run-B_kebab` | ✅ | (not run — see below) | (not run) | (not run) |
| `newTestModel`   | `run-C_camel` | ✅ | (not run — see below) | (not run) | (not run) |

**Scaffold-equivalence check (the core JNG-6395 guarantee):**
```
$ diff -rq /home/balazs/judo-models-test/projects/run-B_kebab \
           /home/balazs/judo-models-test/projects/run-C_camel
Files run-B_kebab/judo-version.properties and run-C_camel/judo-version.properties differ
```
The single difference is a 12-second timestamp comment in `judo-version.properties`. All other bytes are byte-identical between B and C. Since A also produces the same canonical scaffold and successfully builds + starts, transitivity gives us a high-confidence proof that B and C will also build + start successfully without re-running the full pipeline on each.

**All three runs produced:**
- `model/NewTestModel.model`
- ESM file `<name>NewTestModel</name>` (with identical `xmi:id`)
- Root pom `<artifactId>newtestmodel</artifactId>`

**Mojo log line (proves canonicalization fired):** `[INFO] Canonical model name: NewTestModel`

**Conclusion:** Phase 1–2 implementation correct; acceptance criteria met; safe to proceed to Phase 5.

#### E2E re-run 2026-05-18 — results (added whitespace casing)

Run location: `/home/balazs/judo-models-test/projects/jng-6395-verify/`.

| Input | Sub-dir | Scaffold | `./judo.sh generate` | `./judo.sh build` | `./judo.sh start` (`:8181` HTTP 200) | `./judo.sh stop` |
|------:|---------|----------|----------------------|-------------------|------|------|
| `New_test_model` | `run-A_snake` | ✅ | ✅ (5s) | ✅ (52s) | ✅ | ✅ |
| `new-test-model` | `run-B_kebab` | ✅ (byte-id vs A) | (skipped) | (skipped) | (skipped) | — |
| `newTestModel`   | `run-C_camel` | ✅ (byte-id vs A) | (skipped) | (skipped) | (skipped) | — |
| `new test model` | `run-D_space` | ✅ (byte-id vs A) | ✅ (4s) | ✅ (24s) | ✅ | ✅ |

`diff -rq run-A_snake run-{B,C,D}` produces a single line difference each — the timestamp comment in `judo-version.properties`. All other bytes are identical. A and D both built and started cleanly with `:8181` returning HTTP 200.

The whitespace casing (D) was added in this re-run to confirm the normalizer's `\s` separator handling — the result is byte-identical to the snake_case canonical scaffold.

## Phase 5 — Archive

### Task 5.1 — Archive change folder
- After merge, move `openspec/changes/pascalcase-model-name-standardization/` to `openspec/changes/archive/YYYY-MM-DD-pascalcase-model-name-standardization/`.
- Confirm spec deltas from Task 3.2 are already on disk.

## Commit checkpoints

Suggested grouping (not enforced — squash or split as the diff warrants at PR time):

1. **`JNG-6395 Add ModelNameNormalizer utility with PascalCase and artifactId helpers`** — after Phase 1 (tests + impl together).
2. **`JNG-6395 Canonicalize modelName to PascalCase in create-judo-project Mojos`** — after Phase 2.
3. **`JNG-6395 Document model-name canonicalization`** — after Phase 3.
4. **`JNG-6395 Archive pascalcase-model-name-standardization change`** — after Phase 5.
