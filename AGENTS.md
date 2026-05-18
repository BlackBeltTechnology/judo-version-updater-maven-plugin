# JUDO Version Updater Maven Plugin - Project Documentation

## Project Overview


**Repository:** BlackBeltTechnology/judo-version-updater-maven-plugin
**License:** Eclipse Public License 2.0 (EPL-2.0)
**Java Version:** 21
**Build System:** Maven with Maven Wrapper (`./mvnw`), CI-friendly versioning via `flatten-maven-plugin`

1. Provides a Maven plugin that resolves the latest JUDO platform versions from remote artifact repositories (`hu.blackbelt.judo:judo-versions`)
2. Scaffolds new ESM (Enterprise Service Model) projects by orchestrating `judo-esm-generator-maven-plugin` via MojoExecutor
3. Scaffolds new JSL (JUDO Scripting Language) Karaf projects by orchestrating `judo-jsl-generator-maven-plugin` via MojoExecutor
4. Manages version properties files (`judo-version.properties`) by downloading, extracting, and merging properties from remote JUDO version artifacts
5. Supports configurable update channels, version constraints (major/minor/incremental), and custom version rulesets from Nexus

## Code Instructions

1. First think through the problem, read the codebase for relevant files.
2. Before you make any major changes, check in with me and I will verify the plan.
3. Please every step of the way just give me a high level explanation of what changes you made.
4. Make every task and code change you do as simple as possible. We want to avoid making any massive or complex changes. Every change should impact as little code as possible. Everything is about simplicity.
5. Maintain a documentation file that describes how the architecture of the app works inside and out.
6. Never speculate about code you have not opened. If the user references a specific file, you MUST read the file before answering. Make sure to investigate and read relevant files BEFORE answering questions about the codebase. Never make any claims about code before investigating unless you are certain of the correct answer - give grounded and hallucination-free answers.
7. For implementation use TDD (Test-Driven Development): write or update tests first to define the expected behaviour, verify they fail, then write the minimal implementation to make them pass.
8. Use DRY (Don't Repeat Yourself): extract reusable logic into separate classes, utilities, or components. If the same pattern appears in multiple places, refactor it into a shared helper.

## Directory Structure

```
judo-version-updater-maven-plugin/
├── pom.xml                          # Single-module Maven plugin POM
├── mvnw / mvnw.cmd                  # Maven wrapper scripts
├── src/
│   └── main/
│       ├── java/hu/blackbelt/judo/maven/plugin/
│       │   ├── api/                 # Logging abstraction (Log interface, MavenLog adapter)
│       │   ├── modules/             # Business logic (PluginHelper, version resolution)
│       │   └── mojos/               # Maven Mojo implementations (plugin goals)
│       └── resources/
│           └── META-INF/m2e/        # Eclipse M2E lifecycle mapping
├── .github/                         # CI workflow docs and issue templates
├── .vscode/                         # VS Code settings
├── .zed/                            # Zed editor settings
└── openspec/                        # OpenSpec configuration and specs
```

## Core Modules

This is a single-module project. The source code is organized into three packages:

### API Layer

| Class | Type | Purpose |
|-------|------|---------|
| `Log` | Interface | Logging abstraction with debug/info/warn/error levels |
| `MavenLog` | Class | Adapter wrapping Maven's native logging system |

### Business Logic Layer

| Class | Type | Purpose |
|-------|------|---------|
| `PluginHelper` | Class (Lombok Builder) | Central utility for version resolution, artifact downloading, properties file I/O, and JAR extraction. Wraps Maven Versions Plugin API |
| `GetLatestJudoVersionsArtifactVersion` | Class (Lombok Builder) | Queries `hu.blackbelt.judo:judo-versions` for the latest platform version with configurable update constraints |

### Mojo Layer

| Class | Goal | Purpose |
|-------|------|---------|
| `AbstractVersionUpdateMojo` | — (abstract) | Base class providing Maven component injection (RepositorySystem, Aether, BuildPluginManager, Wagon) and shared parameters |
| `GetLatestVersionsMojo` | `update-judo-versions` | Fetches latest JUDO version and writes `judo-version.properties` |
| `CreateEsmProjectMojo` | `create-judo-project` | Scaffolds an ESM project using `judo-esm-generator-maven-plugin` |
| `CreateJslProjectMojo` | `create-jsl-judo-karaf-project` | Scaffolds a JSL Karaf project using `judo-jsl-generator-maven-plugin` |

### Model name canonicalization (JNG-6395)

Both `CreateEsmProjectMojo` and `CreateJslProjectMojo` canonicalize the user-supplied `-DmodelName=...` value at the very top of `execute()`, via `hu.blackbelt.judo.maven.plugin.util.ModelNameNormalizer`. Every downstream slot derives from this single canonical form:

| Slot | Source in Mojo | Example for `-DmodelName=New_test_model` |
|------|----------------|------------------------------------------|
| ESM file path, `model.name`, `modelName` / `createdModelName` parameters | `ModelNameNormalizer.toPascalCase(modelName)` (called once at top of `execute()`) | `NewTestModel` |
| Maven `artifactId`, `modelArtifactId` parameters | `modelName.toLowerCase()` on the already-canonical PascalCase form | `newtestmodel` |

The normalizer accepts **any** input casing or separator — PascalCase, camelCase, `snake_case`, `kebab-case`, `ALL_CAPS`, mixed, dots, slashes, colons, hashes, whitespace. All legal inputs for the same concept produce byte-identical output. `-` is silently consumed during tokenization, **never rejected** (this is intentional — JUDO's ESM parser forbids `-` in `model.name`, so we strip it at the entry point before it reaches the parser).

`ModelNameNormalizer.toArtifactId(...)` exists in the API and is fully tested but **is not used at any call site in this Mojo today**. The fullstack-project templates derive their Maven coordinates from `{{ lowerCase model.name }}` rather than the `artifactId` parameter we pass, so calling `toArtifactId` here would have no effect on generated output. The helper is preserved for the day a template sweep is done to make artifactIds hyphenated (`new-test-model`); at that point both call sites in this Mojo should switch to `ModelNameNormalizer.toArtifactId(modelName)`.

See `openspec/changes/archive/<DATE>-pascalcase-model-name-standardization/` for the full spec + acceptance criteria. The matching no-op cross-repo note lives in `judo-esm-fullstack-project-template/openspec/changes/`.

## Technology Stack

### Core Technologies
- **Maven Plugin API 3.1.0** — plugin development framework
- **Maven Versions Plugin 2.16.0** — version resolution and comparison
- **MojoExecutor 2.3.0** — programmatic execution of other Maven plugins
- **Eclipse JGit 5.10.0** — Git operations
- **Apache HttpClient 4.5.13** — HTTP communication
- **Aether (Maven Resolver)** — artifact resolution from remote repositories
- **Lombok 1.18.34** — builder pattern code generation
- **org.json 20171018** — JSON processing

### Build & Quality
- **Maven 3.8+** with Maven Wrapper
- **flatten-maven-plugin 1.3.0** — CI-friendly `${revision}` versioning
- **maven-plugin-plugin 3.8.2** — Mojo descriptor generation

## Build Commands

```bash
# Full build
./mvnw clean install

# Skip tests
./mvnw clean install -DskipTests

# Generate plugin descriptors only
./mvnw process-classes

# Build with specific version
./mvnw clean install -Drevision=1.2.3
```

### Maven Profiles

| Profile | Purpose |
|---------|---------|
| `sign-artifacts` | Signs build artifacts using `sign-maven-plugin` |
| `release-judong` | Deploys to JUDO NG Nexus repository (`nexus.judo.technology`) |
| `release-central` | Deploys to Maven Central via Sonatype OSSRH |
| `generate-github-asciidoc-diagrams` | Generates diagram images from AsciiDoc sources |
| `update-source-code-license` | Updates EPL-2.0 license headers in source files |

## Key Configuration Files

| File | Purpose |
|------|---------|
| `pom.xml` | Single-module Maven plugin POM with CI-friendly `${revision}` versioning |
| `src/main/resources/META-INF/m2e/lifecycle-mapping-metadata.xml` | Eclipse M2E integration — disables automatic goal execution in IDE |
| `logback-test.xml` | Logging configuration for test execution |

## Development Environment

**Required:**
- Java 21 JDK (Azul Zulu recommended)
- Maven 3.8+ (or use included `./mvnw`)

**IDE Setup:**
- VS Code settings provided in `.vscode/settings.json` (auto-build disabled, format disabled)
- Zed settings provided in `.zed/settings.json`

## Git Workflow

- **Main Branch:** `develop`
- **Release Branch:** `master` (contains latest stable release)
- **Versioning:** CI-friendly `${revision}` property (default `1.0.0-SNAPSHOT`)
- **Branch naming:** `feature/JNG-NUMBER_summary`, `bugfix/JNG-NUMBER_summary`, `release/X.Y.Z`
- **Commit rule:** Every commit must include a JIRA ticket number (e.g., `JNG-xxx`)
- **CI/CD:** GitHub Actions workflows — see [CI Flow documentation](.github/CIFLOW.md)

## Important Notes

1. This plugin does not contain unit tests — validation happens through integration testing when creating actual JUDO projects
2. The plugin resolves version rulesets from `https://nexus.judo.technology/repository/judo-versions/version-ruleset-{channel}.xml`
3. The `CreateEsmProjectMojo` and `CreateJslProjectMojo` are structurally similar — they differ in which downstream generator plugin they invoke and which template artifacts they reference
4. `PluginHelper` is the most complex class, combining version resolution, artifact downloading, properties merging, and archive extraction in a single builder-pattern utility
5. External project templates (`judo-esm-fullstack-project-template-*` and `judo-jsl-fullstack-karaf-project-template-*`) are resolved from remote repositories at runtime — they are not bundled in this plugin

## Related Documentation

- [README](README.md) — plugin usage, parameters, and architecture diagrams
- [Contributing Guide](CONTRIBUTING.md) — development setup and submission guidelines
- [CI Flow](.github/CIFLOW.md) — branching strategy and GitHub Actions pipelines
