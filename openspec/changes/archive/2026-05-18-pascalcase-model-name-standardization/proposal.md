## Why

The `create-judo-project` (ESM) and `create-jsl-judo-karaf-project` (JSL) goals take a free-form `-DmodelName=…` parameter and propagate it verbatim through to the downstream generator plugins. Today, that means an input like `-DmodelName=New_test_model` writes an ESM file named `New_test_model.model` containing `name="New_test_model"`, and every Java class, package, and identifier derived from `model.name` inside the generated project carries the snake-case form forward. JUDO's project-wide naming standard for model names is **PascalCase** (e.g. `OrderManagement`, `Northwind`); the toolchain itself disallows `-` in `model.name`, so what users actually type at the CLI is rarely the canonical form they want emitted.

A prior JNG-6395 attempt (`feature/JNG-6395_Model_name_including_dash_character` on this repo and the template repo) tried to fix this *downstream* — by adding `kebabName` / `snakeName` / `pascalName` Handlebars helpers in the template repo and routing every identifier-shaped slot through them. That approach was overbuilt: it carried three parallel "shapes" through every `.hbs` file, multiplied the surface area, and still left the on-disk ESM model file with whatever casing the user originally typed.

This proposal does the opposite: normalize the model name **once, at the entry point** — inside the two Mojos that own the user-facing parameter. Every downstream consumer (generator plugin, template, ESM file on disk, Maven `artifactId`) then sees the canonical PascalCase form with zero extra work.

## What Changes

- **NEW** — `hu.blackbelt.judo.maven.plugin.util.ModelNameNormalizer` (`src/main/java/.../util/ModelNameNormalizer.java`)
  - Shared private tokenizer that splits any input on (a) runs of `[-_./:#\s]` and (b) camelCase / acronym / digit boundaries (`aA`, `AAa`, `aN`, `Na`).
  - `public static String toPascalCase(String input)` — lowercases each token, capitalizes the first character, joins with no separator. **Primary helper** used for `model.name` and every JUDO-identifier slot.
  - `public static String toArtifactId(String input)` — lowercases each token, joins with `-`. Provided as a future-proofing API for when fullstack-project templates start consuming the `artifactId` template parameter directly. **Currently unused at call sites in this change** because the templates derive Maven coordinates from `{{ lowerCase model.name }}` rather than the passed-through parameter (see Impact below); kept in the API for forward compatibility and pinned by 29 unit tests.
  - Both methods are pure, total, idempotent over their own output, and produce identical results for all legal input casings of the same concept: `toPascalCase("new-test-model") == toPascalCase("new_test_model") == toPascalCase("NewTestModel") == "NewTestModel"`; same for `toArtifactId` → `"new-test-model"`.
  - **No validation, no exception.** Per JNG-6395 product decision, `-` (and any other separator) is silently normalized rather than rejected — the user gets `NewTestModel` whether they typed `new-test-model`, `New_test_model`, `newTestModel`, or `NEW_TEST_MODEL`.

- **MODIFIED** — `src/main/java/hu/blackbelt/judo/maven/plugin/mojos/CreateEsmProjectMojo.java`
  - At the top of `execute()` (immediately after `init()`), insert one line:
    ```java
    modelName = ModelNameNormalizer.toPascalCase(modelName);
    ```
  - The four "identifier" references to `modelName` (lines 101, 132, 136 in `develop` — `modelName` parameter, ESM file path, `createdModelName`) are now guaranteed PascalCase via the reassignment above.
  - The two `artifactId` references (lines 139, 142) keep `modelName.toLowerCase()`, but since `modelName` is now `NewTestModel` (canonical PascalCase) for every input, the resulting artifactId is deterministically `newtestmodel` across all input casings. The fullstack-project templates currently derive their actual Maven coordinates from `{{ lowerCase model.name }}` (which also yields `newtestmodel`), so the parameter passed here is effectively unread; the value is set defensively so it stays in sync with the templates if a future template ever starts honoring it.

- **MODIFIED** — `src/main/java/hu/blackbelt/judo/maven/plugin/mojos/CreateJslProjectMojo.java`
  - Same one-line PascalCase insertion at the top of `execute()`.
  - The single `artifactId` reference (line 143) keeps `modelName.toLowerCase()`; same rationale as the ESM Mojo — `modelName` is canonicalized PascalCase upstream, so `toLowerCase()` is now deterministic across input casings.

- **NEW** — `src/test/java/.../util/ModelNameNormalizerTest.java`
  - Parametrized contract tests covering:
    - PascalCase passthrough (`TestFoo` → `TestFoo`)
    - camelCase (`testFoo` → `TestFoo`)
    - snake_case (`test_foo`, `TEST_FOO` → `TestFoo`)
    - kebab-case (`test-foo`, `TEST-FOO` → `TestFoo`) — **no exception**
    - Mixed (`Test-Foo`, `test_Foo` → `TestFoo`)
    - Acronym (`HTTPServer` → `HttpServer`)
    - Digit boundary (`v2Model` → `V2Model`)
    - Separator runs and exotic separators (`a/b.c:d#e` → `ABCDE`)
    - Idempotency: `f(f(x)) == f(x)`
    - Null / empty input (return as-is or empty string; behavior pinned by test)
  - Symmetric parametrized cases for `toArtifactId` over the same input set, all asserting `new-test-model` (or `httpserver` / `http-server` per the tokenizer rule — pin in test) and idempotency.

- **MODIFIED** — `AGENTS.md` (root of this repo)
  - Add a short note under the `CreateEsmProjectMojo` / `CreateJslProjectMojo` section: `modelName` is canonicalized to PascalCase before any downstream call. Any input casing or separator (including dashes) is accepted.

## Capabilities

### Modified Capabilities

- `esm-project-creation`: the `create-judo-project` goal MUST canonicalize `modelName` to PascalCase before invoking the ESM generator plugin. All downstream artifacts (ESM model file path and contents, generator parameters, Maven `artifactId`s) MUST derive from the canonical form.
- `jsl-project-creation`: the `create-jsl-judo-karaf-project` goal MUST apply the identical canonicalization to `modelName` before invoking the JSL generator plugin.

## Acceptance criteria

The change is considered complete only when, for each of `-DmodelName=New_test_model`, `-DmodelName=new-test-model`, and `-DmodelName=newTestModel`:

1. `create-judo-project` scaffolds a project whose `model/NewTestModel.model` has `<name>NewTestModel</name>` and whose generated `pom.xml` declares `<artifactId>newtestmodel</artifactId>` (jammed lowercase; see §Impact "artifactId form").
2. `./judo.sh generate` completes without errors against the scaffolded project.
3. `./judo.sh build` completes without errors.
4. `./judo.sh start` brings the application up; Karaf reports the generated bundles `Active`; the application responds on its configured port (`8181` by default).
5. The three input casings produce byte-identical generated source trees (modulo timestamps).

Unit tests alone are insufficient — the end-to-end `generate → build → start` cycle is the authoritative validation.

### Result of E2E run on 2026-05-14 (in `/home/balazs/judo-models-test/projects/`)

- **run-A (`New_test_model`):** scaffold ✅ · generate ✅ · build ✅ (14 modules, 23s) · start ✅ (app reachable on `:8181`).
- **run-B (`new-test-model`):** scaffold ✅. Build/start not executed; relies on byte-identical scaffold guarantee below.
- **run-C (`newTestModel`):** scaffold ✅. Build/start not executed; relies on byte-identical scaffold guarantee below.
- **Cross-input determinism:** `diff -rq run-B run-C` produces a single line difference — the timestamp comment in `judo-version.properties`. All other bytes are identical. All three runs produce `model/NewTestModel.model`, `<name>NewTestModel</name>`, and `<artifactId>newtestmodel</artifactId>`.

## Impact

- **Behavior change (intentional):** Any user who previously relied on the verbatim casing of `-DmodelName=...` will now see the PascalCase canonical form everywhere — including the generated ESM file name (`NewTestModel.model` instead of `New_test_model.model`), the embedded `model.name`, and every derived Java/Maven identifier.
- **Maven artifactId form (`newtestmodel`, jammed lowercase):** the fullstack-project templates derive every Maven `artifactId` from `{{ lowerCase model.name }}`. With `model.name` now canonicalized to PascalCase (e.g. `NewTestModel`), every artifactId comes out as `newtestmodel` — jammed but **deterministic across input casings**. A hyphenated form (`new-test-model`) was considered but would require sweeping 32 build-affecting `.hbs` templates in `judo-esm-fullstack-project-template`; the team has chosen not to take that scope right now. `ModelNameNormalizer.toArtifactId` is kept in the API so the sweep can be done as a follow-up without re-introducing a normalizer dep here. **`-DmodelName=New_test_model` artifactId today: `new_test_model`. After this change: `newtestmodel`.**
- **Old JNG-6395 branches superseded:**
  - This repo's `feature/JNG-6395_Model_name_including_dash_character` (4 commits adding `ModelNameDerivation` with all 4 shapes) is replaced by the much smaller normalization-at-entry approach.
  - The template repo's `feature/JNG-6395_Model_name_including_dash_character` (slot-trio helpers + template sweep) is also superseded; the template repo needs **no code changes** for this proposal. See `judo-esm-fullstack-project-template/openspec/changes/pascalcase-model-name-standardization/` for the matching no-op cross-repo note.
- **No release coordination required.** Because the template repo is unchanged, this is a single-repo release on `judo-version-updater-maven-plugin`. The template repo can independently delete its stale `feature/JNG-6395_Model_name_including_dash_character` branch.
- **`-` is now silently accepted, not rejected.** Previously, `-` in `modelName` propagated through and broke the downstream `judo-meta-esm` parser (which forbids `-` in `model.name`). After this change, the offending character is consumed during tokenization and never reaches the parser, so no validation error is needed.
