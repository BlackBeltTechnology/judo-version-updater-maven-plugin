# AGENTS.md — `src/main/java/hu/blackbelt/judo/maven/plugin/mojos`

Maven mojos of the version updater: the shared base class, the version-update goal and the two project-creation goals.

| File | Purpose |
| --- | --- |
| `AbstractVersionUpdateMojo.java` | Abstract base mojo with shared parameters: `updateChannel`, `allowMajorUpdates`, `allowMinorUpdates`, `allowIncrementalUpdates`, `ignoredVersions`, `rulesUri` and `serverId`. `init()` builds `PluginHelper` and `MavenLog`. `serverId` defaults to the literal `serverId`. |
| `CreateEsmProjectMojo.java` | Mojo `create-judo-project` for ESM projects. Writes override versions from `judoMetaEsmVersion` and `judoEsmFullstackProjectTemplateVersion`, then runs `judo-esm-generator-maven-plugin` goals `create` and `generate` only when both version keys exist. Otherwise it skips silently. |
| `CreateJslProjectMojo.java` | Mojo `create-jsl-judo-karaf-project`, the JSL and Karaf variant of `CreateEsmProjectMojo`. Uses `judo-meta-jsl-version` and `judo-jsl-fullstack-karaf-project-template-version`, and logs the overrides with `getLog().info`. Skips silently when the version keys are missing. |
| `GetLatestVersionsMojo.java` | Mojo `update-judo-versions`. Resolves the latest judo version and writes that artifact's `versions.properties` entries to `versionsProperties` (default `./judo-version.properties`). Throws `MojoFailureException` when nothing resolves. Does not pass the current version to the resolver. |
