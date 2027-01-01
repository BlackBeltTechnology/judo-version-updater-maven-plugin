# AGENTS.md — `src/main/java/hu/blackbelt/judo/maven/plugin/modules`

Version-resolution and `versions.properties` logic used by the version updater mojos.

| File | Purpose |
| --- | --- |
| `GetLatestJudoVersionsArtifactVersion.java` | Lombok `@Builder` that finds the newest `hu.blackbelt.judo:judo-versions` version through `getLatestJudoVersion()`. The allow-flags pick the unchanged segment. `channel` and `currentVersion` are `@Builder.Default` fields that are never read; the lookup passes the literal `"0"`. |
| `PluginHelper.java` | Lombok `@Builder` helper for version lookup and artifact download. `getVersionHelper` builds the rules URI from `updateChannel` when `rulesUri` is unset, using a hard-coded nexus URL. `getStreamFromArchive` returns `null` when the entry is missing. `mergeWithArtifactProperties` uses the old file as defaults, so `updateVersionsProperties` drops keys that exist only in it. |
