# AGENTS.md — `src/main/java/hu/blackbelt/judo/maven/plugin/api`

Logging abstraction used by the version updater, so the helpers do not depend on Maven's logger directly.

| File | Purpose |
| --- | --- |
| `Log.java` | Interface with `debug`, `info`, `warn` and `error` overloads taking a `CharSequence`, a `Throwable`, or both. Javadoc on each method; no implementation. |
| `MavenLog.java` | `MavenLog` adapts `Log` to `org.apache.maven.plugin.logging.Log` by delegating each overload to the wrapped `log` field. |
