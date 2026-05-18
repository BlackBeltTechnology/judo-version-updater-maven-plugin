# jsl-project-creation Specification

## Purpose

Scaffolds a new JSL (JUDO Scripting Language) Karaf project by resolving platform versions, updating version properties, and executing the `judo-jsl-generator-maven-plugin` with "create" and "generate" goals.

## Architecture

- **`CreateJslProjectMojo`** (goal: `create-jsl-judo-karaf-project`, phase: VALIDATE) — extends `AbstractVersionUpdateMojo`
- Requires two mandatory parameters: `modelName` and `projectGroupId`
- Optional version overrides: `judoMetaJslVersion`, `judoJslFullstackProjectTemplateVersion`
- Delegates to `judo-jsl-generator-maven-plugin` (groupId: `hu.blackbelt.judo.meta`) via MojoExecutor
- Uses template artifacts: `judo-jsl-fullstack-karaf-project-template-common`, `judo-jsl-fullstack-karaf-project-template-root`, `judo-jsl-fullstack-karaf-project-template-application`

Execution flow:
1. `init()` — initializes logging and PluginHelper
2. Resolve latest JUDO version via `GetLatestJudoVersionsArtifactVersion`
3. Apply user property overrides for `judo-meta-jsl-version` and `judo-jsl-fullstack-karaf-project-template-version`
4. Call `pluginHelper.updateVersionsProperties()` to download and merge version properties
5. Execute `judo-jsl-generator-maven-plugin:create` — creates the project skeleton with model directory structure and root templates
6. Execute `judo-jsl-generator-maven-plugin:generate` — generates the application structure using application templates

## Requirements

### Requirement: JSL Karaf project scaffolding

The `create-jsl-judo-karaf-project` goal SHALL create a complete JSL Karaf project structure by executing the JSL generator plugin.

#### Scenario: Create project with default versions
- **GIVEN** a valid `modelName=Test` and `projectGroupId=hu.blackbelt.test`
- **WHEN** `create-jsl-judo-karaf-project` goal is executed
- **THEN** the plugin SHALL resolve the latest JUDO version, download version properties, and execute `judo-jsl-generator-maven-plugin` with "create" and "generate" goals

#### Scenario: Create project with overridden JSL version
- **GIVEN** `-Djudo-meta-jsl-version=1.5.0` is specified
- **WHEN** `create-jsl-judo-karaf-project` goal is executed
- **THEN** the `judo-meta-jsl-version` in the merged properties SHALL be `1.5.0` regardless of the remote artifact's value

### Requirement: Mandatory parameters

The `create-jsl-judo-karaf-project` goal SHALL require both `modelName` and `projectGroupId` parameters.

#### Scenario: Missing modelName
- **WHEN** `create-jsl-judo-karaf-project` is executed without `-DmodelName`
- **THEN** Maven SHALL fail with a parameter validation error

#### Scenario: Missing projectGroupId
- **WHEN** `create-jsl-judo-karaf-project` is executed without `-DprojectGroupId`
- **THEN** Maven SHALL fail with a parameter validation error

### Requirement: JSL-specific directory configuration

The "create" goal SHALL configure JSL-specific directory parameters for source model target and model directory.

#### Scenario: Create goal directory parameters
- **WHEN** the "create" goal is executed
- **THEN** `srcModelTarget` SHALL be `${basedir}/target/classes/model` and `modelDirectory` SHALL be `${basedir}/src/main/model`

### Requirement: Template URI construction

The plugin SHALL construct template URIs using the resolved `judo-jsl-fullstack-karaf-project-template-version` from version properties.

#### Scenario: Generator create goal template URIs
- **GIVEN** `judo-jsl-fullstack-karaf-project-template-version` resolves to `2.0.0`
- **WHEN** the "create" goal is executed
- **THEN** the URIs SHALL be `mvn:hu.blackbelt.judo.template:judo-jsl-fullstack-karaf-project-template-common:2.0.0` and `mvn:hu.blackbelt.judo.template:judo-jsl-fullstack-karaf-project-template-root:2.0.0`

#### Scenario: Generator generate goal template URIs
- **GIVEN** `judo-jsl-fullstack-karaf-project-template-version` resolves to `2.0.0`
- **WHEN** the "generate" goal is executed
- **THEN** the URIs SHALL be `mvn:hu.blackbelt.judo.template:judo-jsl-fullstack-karaf-project-template-common:2.0.0` and `mvn:hu.blackbelt.judo.template:judo-jsl-fullstack-karaf-project-template-application:2.0.0`

### Requirement: Template parameter population

The "generate" goal SHALL pass correct template parameters derived from user input.

#### Scenario: Template parameters for model Test with groupId hu.blackbelt.test
- **GIVEN** `modelName=Test` and `projectGroupId=hu.blackbelt.test`
- **WHEN** the "generate" goal is executed
- **THEN** the template parameters SHALL include: `groupId=hu.blackbelt.test`, `projectPostfix=-application`, `artifactId=test` (lowercase), `version=1.0.0-SNAPSHOT`

### Requirement: Conditional generator execution

The plugin SHALL only execute the generator goals if both `judo-meta-jsl-version` and `judo-jsl-fullstack-karaf-project-template-version` are present in the resolved properties.

#### Scenario: Missing JSL version properties
- **GIVEN** the resolved properties do not contain `judo-meta-jsl-version`
- **WHEN** `create-jsl-judo-karaf-project` goal is executed
- **THEN** the generator plugin goals SHALL NOT be executed (silent skip)

### Requirement: Model name SHALL be canonicalized to PascalCase before downstream invocation

The `create-jsl-judo-karaf-project` goal MUST apply the identical PascalCase canonicalization to `modelName` that `create-judo-project` applies, via the same shared utility `hu.blackbelt.judo.maven.plugin.util.ModelNameNormalizer`. PascalCase is used for the model-name slot; hyphenated lowercase (`toArtifactId`) is used for the Maven `artifactId` slot. The normalization MUST run at the top of `execute()`, before any downstream call to `judo-jsl-generator-maven-plugin`.

#### Scenario: Canonicalize snake_case input
- **GIVEN** `-DmodelName=New_test_model`
- **WHEN** `create-jsl-judo-karaf-project` is executed
- **THEN** the downstream `judo-jsl-generator-maven-plugin:create` invocation SHALL receive `modelName=NewTestModel`
- **AND** the downstream `judo-jsl-generator-maven-plugin:generate` invocation SHALL receive `artifactId=newtestmodel` (jammed lowercase — see `esm-project-creation` spec for rationale)

#### Scenario: Canonicalize kebab-case input (no rejection)
- **GIVEN** `-DmodelName=new-test-model`
- **WHEN** `create-jsl-judo-karaf-project` is executed
- **THEN** the build SHALL succeed and all downstream invocations SHALL receive `modelName=NewTestModel` and `artifactId=newtestmodel`
