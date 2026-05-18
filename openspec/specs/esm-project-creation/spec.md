# esm-project-creation Specification

## Purpose

Scaffolds a new ESM (Enterprise Service Model) JUDO project by resolving platform versions, updating version properties, and executing the `judo-esm-generator-maven-plugin` with "create" and "generate" goals.

## Architecture

- **`CreateEsmProjectMojo`** (goal: `create-judo-project`, phase: VALIDATE) — extends `AbstractVersionUpdateMojo`
- Requires two mandatory parameters: `modelName` and `projectGroupId`
- Optional version overrides: `judoMetaEsmVersion`, `judoEsmFullstackProjectTemplateVersion`
- Delegates to `judo-esm-generator-maven-plugin` (groupId: `hu.blackbelt.judo.meta`) via MojoExecutor
- Uses template artifacts: `judo-esm-fullstack-project-template-common`, `judo-esm-fullstack-project-template-root`, `judo-esm-fullstack-project-template-application`

Execution flow:
1. `init()` — initializes logging and PluginHelper
2. Resolve latest JUDO version via `GetLatestJudoVersionsArtifactVersion`
3. Apply user property overrides for `judo-meta-esm-version` and `judo-esm-fullstack-project-template-version`
4. Call `pluginHelper.updateVersionsProperties()` to download and merge version properties
5. Execute `judo-esm-generator-maven-plugin:create` — creates the project skeleton with model and root templates
6. Execute `judo-esm-generator-maven-plugin:generate` — generates the application structure using application templates

## Requirements

### Requirement: ESM project scaffolding

The `create-judo-project` goal SHALL create a complete ESM project structure by executing the ESM generator plugin.

#### Scenario: Create project with default versions
- **GIVEN** a valid `modelName=Test` and `projectGroupId=hu.blackbelt.test`
- **WHEN** `create-judo-project` goal is executed
- **THEN** the plugin SHALL resolve the latest JUDO version, download version properties, and execute `judo-esm-generator-maven-plugin` with "create" and "generate" goals

#### Scenario: Create project with overridden ESM version
- **GIVEN** `-Djudo-meta-esm-version=1.5.0` is specified
- **WHEN** `create-judo-project` goal is executed
- **THEN** the `judo-meta-esm-version` in the merged properties SHALL be `1.5.0` regardless of the remote artifact's value

### Requirement: Mandatory parameters

The `create-judo-project` goal SHALL require both `modelName` and `projectGroupId` parameters.

#### Scenario: Missing modelName
- **WHEN** `create-judo-project` is executed without `-DmodelName`
- **THEN** Maven SHALL fail with a parameter validation error

#### Scenario: Missing projectGroupId
- **WHEN** `create-judo-project` is executed without `-DprojectGroupId`
- **THEN** Maven SHALL fail with a parameter validation error

### Requirement: Template URI construction

The plugin SHALL construct template URIs using the resolved `judo-esm-fullstack-project-template-version` from version properties.

#### Scenario: Generator create goal template URIs
- **GIVEN** `judo-esm-fullstack-project-template-version` resolves to `2.0.0`
- **WHEN** the "create" goal is executed
- **THEN** the URIs SHALL be `mvn:hu.blackbelt.judo.template:judo-esm-fullstack-project-template-common:2.0.0` and `mvn:hu.blackbelt.judo.template:judo-esm-fullstack-project-template-root:2.0.0`

#### Scenario: Generator generate goal template URIs
- **GIVEN** `judo-esm-fullstack-project-template-version` resolves to `2.0.0`
- **WHEN** the "generate" goal is executed
- **THEN** the URIs SHALL be `mvn:hu.blackbelt.judo.template:judo-esm-fullstack-project-template-common:2.0.0` and `mvn:hu.blackbelt.judo.template:judo-esm-fullstack-project-template-application:2.0.0`

### Requirement: Template parameter population

The "generate" goal SHALL pass correct template parameters derived from user input.

#### Scenario: Template parameters for model Test with groupId hu.blackbelt.test
- **GIVEN** `modelName=Test` and `projectGroupId=hu.blackbelt.test`
- **WHEN** the "generate" goal is executed
- **THEN** the template parameters SHALL include: `createdModelName=Test`, `groupId=hu.blackbelt.test`, `projectPostfix=-application`, `artifactId=test` (lowercase), `version=1.0.0-SNAPSHOT`, `modelGroupId=hu.blackbelt.test`, `modelArtifactId=test`, `modelVersion=1.0.0-SNAPSHOT`

### Requirement: Conditional generator execution

The plugin SHALL only execute the generator goals if both `judo-meta-esm-version` and `judo-esm-fullstack-project-template-version` are present in the resolved properties.

#### Scenario: Missing ESM version properties
- **GIVEN** the resolved properties do not contain `judo-meta-esm-version`
- **WHEN** `create-judo-project` goal is executed
- **THEN** the generator plugin goals SHALL NOT be executed (silent skip)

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
