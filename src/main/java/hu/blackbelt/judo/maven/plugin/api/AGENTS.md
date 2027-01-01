# AGENTS.md — `src/main/java/hu/blackbelt/judo/maven/plugin/api`

Logging interface of the version updater and its adapter over Maven's logger. `PluginHelper` also takes Maven's logger (`mavenLog`) directly.

| File | Purpose |
| --- | --- |
| `Log.java` | Interface with `debug`, `info`, `warn` and `error` overloads taking a `CharSequence`, a `Throwable`, or both. Javadoc on each method; no implementation. |
| `MavenLog.java` | `MavenLog` adapts `Log` to `org.apache.maven.plugin.logging.Log` by delegating each overload to the wrapped `log` field. |
