# version-resolution Specification

## Purpose

Resolves the latest JUDO platform version from remote Maven repositories and manages local `judo-version.properties` files by downloading, extracting, and merging version metadata from the `hu.blackbelt.judo:judo-versions` artifact.

## Architecture

The version resolution capability spans two main classes:

- **`GetLatestJudoVersionsArtifactVersion`** — Builder-pattern class that queries Maven repositories for the latest version of `hu.blackbelt.judo:judo-versions`, respecting major/minor/incremental update constraints via the Maven Versions Plugin API (`VersionHelper`, `ArtifactVersions`, `Segment`).
- **`PluginHelper`** — Provides `updateVersionsProperties()` which downloads the resolved version artifact, extracts `version.properties` from the JAR, merges it with the local properties file, and applies any user overrides.
- **`GetLatestVersionsMojo`** (goal: `update-judo-versions`) — The Mojo entry point that wires these together and writes the result to `judo-version.properties`.

Key relationships:
- `GetLatestVersionsMojo` → `GetLatestJudoVersionsArtifactVersion` (queries latest version)
- `GetLatestVersionsMojo` → `PluginHelper.updateVersionsProperties()` (downloads artifact and merges properties)
- `PluginHelper` → Maven Versions Plugin `VersionHelper` (artifact version lookup)
- `PluginHelper` → Aether `RepositorySystem` (artifact download and resolution)

## Requirements

### Requirement: Latest JUDO version resolution

The plugin SHALL resolve the latest version of `hu.blackbelt.judo:judo-versions` from configured remote repositories.

#### Scenario: Resolve latest version with all updates allowed
- **GIVEN** remote repositories contain `judo-versions` artifacts at versions 1.0.0, 1.1.0, and 2.0.0
- **WHEN** `getLatestJudoVersion()` is called with `allowMajorUpdates=true`, `allowMinorUpdates=true`, `allowIncrementalUpdates=true`
- **THEN** the returned `ArtifactVersion` SHALL be 2.0.0

#### Scenario: Resolve latest version with major updates disallowed
- **GIVEN** remote repositories contain `judo-versions` artifacts at versions 1.0.0, 1.1.0, and 2.0.0
- **WHEN** `getLatestJudoVersion()` is called with `allowMajorUpdates=false`
- **THEN** the MAJOR segment SHALL be unchanged, restricting results to the 1.x line

#### Scenario: Version resolution failure
- **GIVEN** no `judo-versions` artifact is available in configured repositories
- **WHEN** `getLatestJudoVersion()` is called
- **THEN** a `MojoExecutionException` SHALL be thrown with message "Could not retrieve version"

### Requirement: Version properties file management

The plugin SHALL download the resolved `judo-versions` artifact, extract `version.properties`, and merge it with the local `judo-version.properties` file.

#### Scenario: Create new properties file
- **GIVEN** no local `judo-version.properties` file exists
- **WHEN** `update-judo-versions` goal is executed
- **THEN** a new `judo-version.properties` file SHALL be created containing all properties from the remote artifact

#### Scenario: Merge with existing properties file
- **GIVEN** a local `judo-version.properties` file exists with some entries
- **WHEN** `update-judo-versions` goal is executed
- **THEN** the remote artifact's properties SHALL be merged into the local file, updating existing entries and adding new ones

### Requirement: Update channel support

The plugin SHALL support configurable update channels (default: `develop`) for version ruleset resolution.

#### Scenario: Custom update channel
- **GIVEN** the parameter `updateChannel` is set to `release`
- **WHEN** version resolution is performed
- **THEN** the version ruleset SHALL be fetched from `https://nexus.judo.technology/repository/judo-versions/version-ruleset-release.xml`

### Requirement: Configurable version artifact coordinates

The `update-judo-versions` goal SHALL allow overriding the groupId and artifactId of the versions artifact via `versionsGroupId` and `versionsArtifactId` parameters (defaults: `hu.blackbelt.judo` and `judo-versions`).

#### Scenario: Default coordinates
- **WHEN** `update-judo-versions` is executed without specifying `versionsGroupId` or `versionsArtifactId`
- **THEN** the plugin SHALL query `hu.blackbelt.judo:judo-versions`

#### Scenario: Custom coordinates
- **GIVEN** `-Dversion-groupId=com.example` and `-Dversion-artifactId=custom-versions` are specified
- **WHEN** `update-judo-versions` is executed
- **THEN** the plugin SHALL query `com.example:custom-versions`
