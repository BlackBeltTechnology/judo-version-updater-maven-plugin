# Development Version and Branch Handling

This document describes the Git branching strategy, version numbering policy, and CI/CD pipeline flows used across JUDO NG modules.

## Branching Strategy

The project follows a GitFlow-based workflow. Each branch type serves a distinct purpose in the development lifecycle.

| Branch Pattern | Base Branch | Purpose |
|---------------|-------------|---------|
| `develop` | — | Main development branch; contains the latest sources for the active version |
| `feature/JNG-NUMBER_summary` | `develop` | New feature work, merged back into `develop` when complete |
| `(release/)X.Y.Z` | `develop` | Stabilization branch for a specific release; the `release/` prefix is reserved for CI |
| `bugfix/JNG-NUMBER_summary` | release branch | Bug fixes applied during release testing, before merging to `master` |
| `support/JNG-NUMBER_summary` | release branch | Minor changes to a previous release; merged back to the release branch |
| `master` | — | Contains the latest released (stable) sources |
| `hotfix/JNG-NUMBER_summary` | `master` | Critical fixes applied to both release and master branches |

```mermaid
gitGraph
    commit id: "init"
    branch develop
    commit id: "dev-1"
    branch feature/JNG-1
    commit id: "feat-1"
    commit id: "feat-2"
    checkout develop
    merge feature/JNG-1 id: "merge-feat"
    commit id: "dev-2"
    branch release/1.0-beta1
    commit id: "rc-1"
    branch bugfix/JNG-4
    commit id: "fix-1"
    checkout release/1.0-beta1
    merge bugfix/JNG-4 id: "merge-fix"
    checkout develop
    merge release/1.0-beta1 id: "merge-release"
    checkout master
    merge release/1.0-beta1 id: "release-1.0"
```

## Version Numbering

Version numbers follow semantic versioning with these rules:

| Event | Version Change | Example |
|-------|---------------|---------|
| Start a `feature/` branch | No change | stays `1.2.0-SNAPSHOT` |
| Start a `release/` branch | Increment 2nd number on `develop` | `develop` becomes `1.3.0-SNAPSHOT` |
| Start a `bugfix/` branch | No change | stays at release version |
| Start a `support/` branch | Increment 3rd number | `1.2.0` → `1.2.1` |
| Start a `hotfix/` branch | Increment 4th number | `1.2.0` → `1.2.0.1` |

## GitHub Actions CI/CD Pipelines

The CI system uses four interconnected GitHub Actions workflows that trigger each other via tags and branch events.

### Pipeline Overview

```mermaid
flowchart TD
    subgraph Triggers
        PUSH["Push to develop"]
        PR["PR to develop / master / release/*"]
        MANUAL["Manual trigger (release.yml)"]
        TAG["Push merge-pr/* tag"]
        MASTER["Push to master"]
    end

    subgraph Workflows
        BUILD["build.yml"]
        MERGE["merge-pr-tagged.yml"]
        RELEASE_MASTER["create-release-on-master.yml"]
        RELEASE["release.yml"]
    end

    PUSH --> BUILD
    PR --> BUILD
    BUILD -->|"creates merge-pr/* tag<br/>(for release/increment PRs)"| TAG
    TAG --> MERGE
    MERGE -->|"merges to master<br/>(release versions)"| MASTER
    MERGE -->|"squashes to develop<br/>(increment versions)"| PUSH
    MASTER --> RELEASE_MASTER
    MANUAL --> RELEASE
    RELEASE -->|"creates PRs to master & develop"| PR
```

### build.yml — Build and Deploy

This workflow triggers on pushes to `develop` and pull requests targeting `develop`, `master`, `increment/*`, or `release/*` branches.

```mermaid
flowchart LR
    START([Push / PR]) --> CHECK{Base branch?}
    CHECK -->|"master, release/*"| VER_RELEASE["Version = pom.xml<br/>(without -SNAPSHOT)"]
    CHECK -->|"develop, increment/*"| VER_DEV["Version = major.minor.qualifier<br/>.date_commitId_branch"]
    VER_RELEASE --> BUILD[Build & Deploy<br/>to Nexus]
    VER_DEV --> BUILD
    BUILD --> TAG_V["Create tag<br/>v&lt;version&gt;"]
    TAG_V --> IS_RELEASE{"increment/* or<br/>release/* branch?"}
    IS_RELEASE -->|Yes| TAG_MERGE["Create tag<br/>merge-pr/&lt;version&gt;"]
    TAG_MERGE --> TRIGGER_MERGE["Triggers<br/>merge-pr-tagged.yml"]
    IS_RELEASE -->|No| IS_DEVELOP{"develop branch?"}
    IS_DEVELOP -->|Yes| CHANGELOG["Build changelog &<br/>create GitHub pre-release"]
    IS_DEVELOP -->|No| DONE([End])
    CHANGELOG --> DONE
    TRIGGER_MERGE --> DONE
```

### merge-pr-tagged.yml — Auto-Merge Pull Requests

Triggered when a `merge-pr/*` tag is pushed. Determines whether to merge to `master` (release versions) or squash to `develop` (increment versions).

```mermaid
flowchart LR
    START(["merge-pr/* tag pushed"]) --> PARSE["Extract version<br/>from tag name"]
    PARSE --> CHECK{"Version format?"}
    CHECK -->|"major.minor.qualifier<br/>(release)"| MERGE_MASTER["Merge PR to master"]
    MERGE_MASTER --> TRIGGER_RELEASE["Triggers<br/>create-release-on-master.yml"]
    CHECK -->|"Other format<br/>(increment)"| SQUASH_DEV["Squash PR to develop"]
    SQUASH_DEV --> TRIGGER_BUILD["Triggers<br/>build.yml"]
    TRIGGER_RELEASE --> CLEANUP["Delete merge-pr/* tag"]
    TRIGGER_BUILD --> CLEANUP
```

### create-release-on-master.yml — Publish Release

Triggered when `master` receives a push (after a release merge). Builds a changelog and creates a GitHub release marked as the latest.

### release.yml — Start a Release

Manually triggered with a version parameter (`auto` or a specific `major.minor.qualifier`). Creates two pull requests:
1. A PR to `master` with the release version
2. A PR to `develop` with the next development version (qualifier incremented by 1)

Both PRs trigger `build.yml` for validation.

## Development Rules

> **Important:** Every commit must include a JIRA ticket number (e.g., `JNG-xxx`). There is no commit without a ticket number.

Issue tracking is managed in [JIRA](https://blackbelt.atlassian.net/jira/dashboards).
