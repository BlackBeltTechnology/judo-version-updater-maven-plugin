# Contributing to judo-version-updater-maven-plugin

## Development Environment Setup

### Required Software

| Tool | Version | Recommended Distribution |
|------|---------|--------------------------|
| Java JDK | 21+ | [Azul Zulu JDK](https://www.azul.com/downloads/?version=java-21-lts&package=jdk) |
| Maven | 3.8.x+ | [Apache Maven](https://maven.apache.org/download.cgi) (or use the included `./mvnw` wrapper) |

> **Note:** The `pom.xml` specifies Java 21 as the compiler source/target. The `CONTRIBUTING.adoc` previously referenced Java 11, but the project has since been updated.

Verify your setup:

```bash
java -version
# Expected: openjdk version "21.x.x" ...

./mvnw -version
# Expected: Apache Maven 3.8.x+ ...
```

## Build Commands

```bash
# Run tests
./mvnw clean test

# Full build (compile, test, install to local repo)
./mvnw clean install
```

## Project Structure

This is a single-module Maven plugin project. The source code is organized into three packages:

```mermaid
graph TD
    subgraph "hu.blackbelt.judo.maven.plugin"
        API["api<br/>Log, MavenLog"]
        MOD["modules<br/>PluginHelper, GetLatestJudoVersionsArtifactVersion"]
        MOJ["mojos<br/>AbstractVersionUpdateMojo, CreateEsmProjectMojo,<br/>CreateJslProjectMojo, GetLatestVersionsMojo"]
    end

    MOJ --> MOD
    MOJ --> API
```

## Submission Guidelines

### Submitting an Issue

Before creating a new issue, search the [issue tracker](https://github.com/BlackBeltTechnology/judo-version-updater-maven-plugin/issues) — your problem may already be reported or resolved.

When filing a bug, include:
- Output of `java -version` and `mvn -version`
- Your `pom.xml` or `.flattened-pom.xml` (when applicable)
- A minimal reproduction case that demonstrates the failure

A minimal reproduction helps maintainers quickly confirm and fix the issue. File new issues via the [issue form](https://github.com/BlackBeltTechnology/judo-version-updater-maven-plugin/issues/new/choose).

### Submitting a Pull Request

This project follows [GitHub's standard forking model](https://guides.github.com/activities/forking/). Fork the project, create a feature branch, and submit a pull request.

For details on the CI pipeline and branching conventions, see the [CI Flow documentation](.github/CIFLOW.md).
