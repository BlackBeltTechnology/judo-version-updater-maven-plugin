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

## Technology Stack

### Core Technologies
- **Maven Plugin API 3.1.0** — plugin development framework
- **Maven Versions Plugin 2.16.0** — version resolution and comparison
- **MojoExecutor 2.3.0** — programmatic execution of other Maven plugins
- **Eclipse JGit 5.10.0** — Git operations
- **Apache HttpClient 4.5.13** — HTTP communication
- **Aether (Maven Resolver)** — artifact resolution from remote repositories
- **Lombok 1.18.48** — builder pattern code generation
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

<!-- dox-doctrine -->
## Documentation Update Protocol (WRITE discipline)

Per-directory `AGENTS.md` files form a tree. Each directory `AGENTS.md` is the
per-file record for the files in that directory. This module-root `AGENTS.md`
holds doctrine + architecture pointers only — never a per-file index.

**Keep the root lean.** This file loads into every agent turn — every byte costs
tokens on every turn. A verbose root file buries the rules the model must follow
(signal dilution) and measurably degrades adherence; a lean file keeps doctrine
salient. Default assumption: your update does NOT belong in the root — route it
by the table below.

**Route every doc update by kind:**

| Kind of update | Goes in |
|---|---|
| New file in a directory, or its per-file detail / change history | Nearest directory `AGENTS.md`. Add a `` | `<basename>` | <purpose> | `` row, path-alphabetical. |
| Data flow, protocol, architecture rationale | `docs/architecture.md` or a `docs/<topic>.md` |
| End-user / developer setup | `README.md` |
| Cross-cutting rule every agent needs every turn (rare) | this module-root `AGENTS.md` |

**Read before editing (chain walk).** Before editing a file, read the nearest
`AGENTS.md` chain root→leaf so you know the file's recorded purpose, contracts,
and change history. Do not edit blind.

**Update after editing (closeout pass).** After changing a file, update its row
in the nearest directory `AGENTS.md`: find the file's row, update its purpose in
place; if absent, add it in path-alphabetical order. New directory → scaffold
its `AGENTS.md`. One row per file. The purpose carries a one-line summary, key
exported symbols, contracts/invariants, and `See change: <id>` history.

**Row style (caveman).** Short declarative fragments. Drop articles. Subject →
verb → object, present tense. One fact per row. Prefer concrete tokens (paths,
symbols, env vars) over prose. Keep identifiers verbatim.

**Size rule — split an over-large directory `AGENTS.md` file-based.** pi
auto-injects a directory `AGENTS.md` on every turn when cwd sits at/below it, so
an over-large directory `AGENTS.md` is not supported. Split it file-based: a row
exceeding the length threshold promotes to a per-file `<File>.AGENTS.md`
sidecar carrying that file's full detail (including every `See change:`). The
sidecar is pull-only — its name is not `AGENTS.md`, so pi never auto-injects it
— yet it stays search-indexed (`agents` doc_type). The directory `AGENTS.md`
keeps a one-line summary plus a `→ see `<File>.AGENTS.md`` pointer. Rows within
the threshold stay verbatim (lossless).

## Finding docs (READ discipline)

`kb_*` tools are faster and cheaper than raw search — they return a one-line
purpose + key exports per file, not raw bytes. **This fires on the ACTION, not
the intent** — before you `grep`/`rg` for a symbol, `cat`/read a file to learn
what it does, or chase an import, the kb call goes first. It fires **even
mid-task when you already know the file**; knowing the file does not exempt you.
When your reflex is the left column, run the right column instead:

| You're about to… | Do this FIRST instead |
|---|---|
| `grep -rn "SymbolName" src/` — find where a fn / type / const lives | `kb_search --doc-type agents "SymbolName"` — tree indexes key exports per file |
| `grep -rn "feature\|topic" src/` — how does X work / where's X handled | `kb_search "feature topic"` |
| `cat` / read a file just to learn its purpose before editing | `kb agents <path>` — one-line purpose + exports + change history |
| chase imports / callers across files | `kb_neighbors <path\|heading>` |
| read one doc section in full | `kb_get <path> <section>` |

**Fall-through (explicit):** if the kb call returns nothing relevant, `rg` /
source read is allowed — then add the missing directory `AGENTS.md` row per the
WRITE discipline. kb does NOT replace grep; it goes first.

<!-- dox-check -->
## Pull request check for `AGENTS.md` rows

Which files need a row: files in a directory that has an `AGENTS.md`. Files in the repository root need none, and files
in an existing directory without an `AGENTS.md` need none until it gets one; never add them to this file. A new source
directory gets its own `AGENTS.md`. Without the `kb_*` tools, search with `rg` and read the files directly.

`.github/workflows/dox.yml` reports on a pull request: a changed file whose row was not updated, a deleted file that still
has a row, and in `src/` also a new file without a row, a new directory without an `AGENTS.md`, and a new row that
names a missing file. It does not ask for changes to `pom.xml` rows. With `--mode warn` in the workflow it only reports, with `--mode fail` it fails the pull request.
Run it before you push: `python3 .github/scripts/check-dox.py --base origin/develop` (`origin/master` in a repository
without `develop`).

Rows still right after the change? End a commit message with an empty line and then this line:
`Dox-Unchanged: <reason>`
It counts for every unchanged row of the pull request, so read them all first.
