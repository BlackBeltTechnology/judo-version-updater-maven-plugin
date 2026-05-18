# jsl-project-creation — Delta for pascalcase-model-name-standardization (JNG-6395)

## Added Requirements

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
