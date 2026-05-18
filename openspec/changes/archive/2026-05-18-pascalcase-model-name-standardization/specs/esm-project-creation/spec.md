# esm-project-creation — Delta for pascalcase-model-name-standardization (JNG-6395)

## Added Requirements

### Requirement: Model name SHALL be canonicalized to PascalCase before downstream invocation

The `create-judo-project` goal MUST normalize the user-supplied `modelName` parameter to PascalCase at the very top of `execute()`, before any downstream call to `judo-esm-generator-maven-plugin`. All subsequent references to `modelName` (inside this Mojo and in every parameter passed to the generator plugin) MUST use the canonical PascalCase form.

The canonicalization is performed by `hu.blackbelt.judo.maven.plugin.util.ModelNameNormalizer`, which exposes two pure, total, idempotent static helpers sharing one tokenizer:

- `toPascalCase(String)` — produces the canonical JUDO identifier form (e.g. `NewTestModel`). Used for `model.name`, the ESM file path, and every JUDO-identifier slot.
- `toArtifactId(String)` — produces a Maven-idiomatic hyphenated lowercase form (e.g. `new-test-model`). Used for `artifactId` / `modelArtifactId`.

The shared tokenizer splits on runs of `-`, `_`, `.`, `/`, `:`, `#`, whitespace, and on camelCase / acronym / digit boundaries. Neither helper throws on any input — `-` is silently consumed during tokenization, not rejected.

#### Scenario: Canonicalize snake_case input
- **GIVEN** `-DmodelName=New_test_model`
- **WHEN** `create-judo-project` is executed
- **THEN** the downstream `judo-esm-generator-maven-plugin:create` invocation SHALL receive `modelName=NewTestModel`
- **AND** the downstream `judo-esm-generator-maven-plugin:generate` invocation SHALL receive `createdModelName=NewTestModel` and `esm=${basedir}/model/NewTestModel.model`

#### Scenario: Canonicalize kebab-case input (no rejection)
- **GIVEN** `-DmodelName=new-test-model`
- **WHEN** `create-judo-project` is executed
- **THEN** the build SHALL succeed (no `IllegalArgumentException` is thrown)
- **AND** all downstream invocations SHALL receive `modelName=NewTestModel`

#### Scenario: PascalCase passthrough is a no-op
- **GIVEN** `-DmodelName=NewTestModel`
- **WHEN** `create-judo-project` is executed
- **THEN** all downstream invocations SHALL receive `modelName=NewTestModel` unchanged

#### Scenario: Lowercase artifactId derived from canonical form
- **GIVEN** `-DmodelName=New_test_model`
- **WHEN** the generator plugin's `generate` goal is invoked
- **THEN** `artifactId` and `modelArtifactId` SHALL be `newtestmodel` (the `.toLowerCase()` of the canonical PascalCase form)
- **NOTE** The fullstack-project templates currently derive Maven coordinates from `{{ lowerCase model.name }}` rather than the `artifactId` parameter, so the parameter passed here is set defensively to match.

#### Scenario: Artifact ID is byte-identical across all input casings
- **GIVEN** any of `-DmodelName=New_test_model`, `-DmodelName=new-test-model`, `-DmodelName=newTestModel`, `-DmodelName=NewTestModel`, `-DmodelName=NEW_TEST_MODEL`
- **WHEN** `create-judo-project` is executed
- **THEN** the resulting `artifactId` and `modelArtifactId` SHALL all be `newtestmodel`
