---
name: gradle-module-dependencies
description: Add, configure, and verify Gradle dependencies in this Kotlin/Spring multi-module project. Use when creating a module or changing its build dependencies.
metadata:
  short-description: Configure dependencies for Velure Gradle modules
---

# Gradle module dependencies

Use this skill when adding a feature module or changing dependencies in an existing module of Velure-backend.

## Project conventions

- The root project is the Spring Boot application. Feature modules live under `feature/<name>` and must be included in `settings.gradle.kts` with `include(":feature:<name>")`.
- The application must depend on every feature module it uses: add `implementation(project(":feature:<name>"))` to the root `dependencies` block.
- A feature module must not depend on the root application project. This creates a dependency cycle once the root depends on the feature.
- Keep a feature's compile/runtime dependencies in its own `feature/<name>/build.gradle.kts`.
- Use constructor injection and keep dependency direction aligned with the project rules; build configuration must not create source-level coupling between unrelated features.

## Adding a dependency

1. Inspect `settings.gradle.kts`, the root `build.gradle.kts`, and the target module's build file before editing.
2. Add the module if it does not exist, then include it in `settings.gradle.kts`.
3. Add the module dependency to the root application so Spring Boot packages and scans the module at runtime.
4. Add the library to the feature module using the appropriate configuration:
   - `implementation` for production compile/runtime code;
   - `runtimeOnly` for runtime providers such as JDBC drivers or JWT implementations;
   - `compileOnly` only when the runtime supplies the dependency;
   - `testImplementation` and `testRuntimeOnly` for test-only dependencies.
5. Pin a version when the feature module is not receiving dependency management from the root. In this repository, standalone feature modules should use explicit versions for Spring Boot starters unless a platform/BOM is explicitly imported in that module.
6. Never commit secrets, credentials, repository tokens, or environment-specific URLs into Gradle files.

## Spring Boot and BOMs

The root build applies Spring Boot plugins to the application, but a feature module should not assume that root dependency-management automatically supplies starter versions. Either:

- specify the Spring Boot version on starter dependencies in the feature module; or
- explicitly import the matching Spring Boot BOM/platform in that module and keep versions aligned with the root plugin.

Do not mix incompatible Spring Boot versions across modules.

## Verification

After changing dependencies, run from the repository root:

```bash
./gradlew --no-daemon compileKotlin
```

For a broader verification, run:

```bash
./gradlew --no-daemon test
```

Treat `BUILD SUCCESSFUL` as the minimum confirmation that Gradle resolved and compiled the module. If Gradle cannot access its local cache, report the environment issue and retry only when access is available; do not silently claim synchronization succeeded.

When a dependency cannot be resolved, first check whether the module has a version or imported BOM. When a class is unavailable at runtime, check that the root application depends on the feature module and that the dependency uses `implementation` or `runtimeOnly` as appropriate.
