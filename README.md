# JUDO Version Updater Maven Plugin

A Maven plugin for creating and managing JUDO platform projects. It resolves the latest JUDO platform versions from remote artifact repositories and scaffolds new projects by orchestrating downstream generator plugins.

## What This Plugin Does

1. **Resolves JUDO platform versions** — queries the `hu.blackbelt.judo:judo-versions` artifact to find the latest compatible platform version, respecting update channel and version constraints
2. **Scaffolds ESM projects** — creates Enterprise Service Model projects using `judo-esm-generator-maven-plugin`
3. **Scaffolds JSL Karaf projects** — creates JUDO Scripting Language projects using `judo-jsl-generator-maven-plugin`

## Plugin Coordinates

```xml
<plugin>
    <groupId>hu.blackbelt.judo</groupId>
    <artifactId>judo-version-updater-maven-plugin</artifactId>
    <version>LATEST</version>
</plugin>
```

## Maven Goals

| Goal | Class | Description |
|------|-------|-------------|
| `update-judo-versions` | `GetLatestVersionsMojo` | Fetches the latest JUDO platform version and writes `judo-version.properties` |
| `create-judo-project` | `CreateEsmProjectMojo` | Scaffolds a new ESM-based JUDO project |
| `create-jsl-judo-karaf-project` | `CreateJslProjectMojo` | Scaffolds a new JSL-based JUDO Karaf project |

### Creating an ESM Project

```bash
mvn hu.blackbelt.judo:judo-version-updater-maven-plugin:1.0.0-SNAPSHOT:create-judo-project \
    -DmodelName=Test \
    -DprojectGroupId=hu.blackbelt.test
```

### Creating a JSL Karaf Project

```bash
mvn hu.blackbelt.judo:judo-version-updater-maven-plugin:1.0.0-SNAPSHOT:create-jsl-judo-karaf-project \
    -DmodelName=Test \
    -DprojectGroupId=hu.blackbelt.test
```

## Parameters

### Required Parameters

| Parameter | Description |
|-----------|-------------|
| `-DprojectGroupId=<groupId>` | The Maven groupId for the generated project |
| `-DmodelName=<modelName>` | The target model name |

### Optional Parameters (All Goals)

| Parameter | Description |
|-----------|-------------|
| `-DupdateChannel=<channel>` | The update channel used for `judo-versions` resolution |
| `-Djudo-version-ignore=<v1, v2, ...>` | Versions to ignore (same syntax as Maven Versions Plugin) |
| `-Djudo-version-rules=<v1, v2, ...>` | Version rules to apply |
| `-DserverId=<server-name>` | Server ID from `settings.xml` for repository authentication |

### ESM-Specific Parameters

| Parameter | Description |
|-----------|-------------|
| `-DjudoMetaEsmVersion=<version>` | Override the `judo-meta-esm` version |
| `-DjudoEsmFullstackProjectTemplateVersion=<version>` | Override the `judo-esm-fullstack-project-template` version |

### JSL-Specific Parameters

| Parameter | Description |
|-----------|-------------|
| `-DjudoMetaJslVersion=<version>` | Override the `judo-meta-jsl` version |
| `-DjudoJslFullstackProjectTemplateVersion=<version>` | Override the `judo-jsl-fullstack-karaf-project-template` version |

## Architecture

The plugin follows a layered design where all Mojos share a common base class for Maven component injection and version resolution, then delegate to specialized generator plugins for actual project creation.

```mermaid
graph TD
    subgraph Mojos ["Maven Goals"]
        GV[GetLatestVersionsMojo<br/>update-judo-versions]
        CE[CreateEsmProjectMojo<br/>create-judo-project]
        CJ[CreateJslProjectMojo<br/>create-jsl-judo-karaf-project]
    end

    AVM[AbstractVersionUpdateMojo<br/>Shared config & Maven injection]
    GV --> AVM
    CE --> AVM
    CJ --> AVM

    subgraph Modules ["Business Logic"]
        PH[PluginHelper<br/>Version resolution & artifact I/O]
        GLV[GetLatestJudoVersionsArtifactVersion<br/>JUDO version querying]
    end

    AVM --> PH
    AVM --> GLV
    PH --> GLV

    subgraph External ["External Plugins (via MojoExecutor)"]
        ESM[judo-esm-generator-maven-plugin]
        JSL[judo-jsl-generator-maven-plugin]
    end

    CE -.->|executes| ESM
    CJ -.->|executes| JSL
```

### Project Creation Sequence

```mermaid
sequenceDiagram
    participant User
    participant Mojo as CreateEsmProjectMojo / CreateJslProjectMojo
    participant PH as PluginHelper
    participant Repo as Remote Repository
    participant Gen as Generator Plugin

    User->>Mojo: mvn create-judo-project
    Mojo->>PH: init(session, project, repoSystem)
    Mojo->>PH: getLatestJudoVersion()
    PH->>Repo: resolve hu.blackbelt.judo:judo-versions
    Repo-->>PH: latest ArtifactVersion
    PH->>Repo: download judo-versions JAR
    Repo-->>PH: JAR with version.properties
    PH-->>Mojo: merged properties
    Mojo->>Mojo: apply user overrides
    Mojo->>Gen: MojoExecutor.execute("create")
    Mojo->>Gen: MojoExecutor.execute("generate")
    Gen-->>User: scaffolded project
```

### Key Dependency Graph

```mermaid
graph LR
    subgraph External Dependencies
        MVP[Maven Plugin API]
        MVS[Maven Versions Plugin 2.16.0]
        ME[MojoExecutor 2.3.0]
        JGit[Eclipse JGit]
        HTTP[Apache HttpClient]
        Aether[Aether / Maven Resolver]
    end

    subgraph Plugin
        Mojos --> MVP
        Mojos --> ME
        PluginHelper --> MVS
        PluginHelper --> Aether
        PluginHelper --> JGit
        PluginHelper --> HTTP
    end
```

## Build

```bash
# Full build
./mvnw clean install

# Skip tests
./mvnw clean install -DskipTests
```

> **Note:** This project uses CI-friendly versioning (`${revision}` property, default `1.0.0-SNAPSHOT`) resolved by the `flatten-maven-plugin` at build time.

## License

Eclipse Public License 2.0 (EPL-2.0)
