# Velure Backend — project rules

## Stack

- Kotlin 2.3.x and Java 25 (Gradle toolchain)
- Spring Boot 4.x
- Spring Web MVC and REST
- Spring Data JPA / Hibernate
- Spring Security with JWT authentication/authorization
- Jakarta Bean Validation
- PostgreSQL
- Docker and Docker Compose

## Architecture

The project is intended to become multi-module. One feature equals one real
Gradle module created through the IDE's `New → Module` flow, for example
`feature-catalog`. Do not model a feature as a source-only directory in the
root project.

Inside each feature module, keep responsibilities separated into these packages:

- `api` — controllers, REST request/response models, HTTP errors, exception
  handlers, filters and other transport concerns.
- `domain` — business rules, business validation, factories, strategies and
  application services. Domain code must not depend on transport details.
- `data` — JPA entities and repositories, database adapters, external clients,
  cache integrations and other infrastructure.

Reusable infrastructure belongs in a core module under `modules/core/<name>`.
For example, date/time extensions and shared date abstractions belong in
`core-localdate` (the Gradle path is `:core:localdate`). Core modules must stay
feature-agnostic.

## Module rules

- A new feature is added as a real Gradle subproject and must be explicitly
  included in `settings.gradle.kts`.
- Keep dependencies directed toward the domain: `api -> domain`,
  `data -> domain`. Do not let domain depend on API or concrete infrastructure.
- Use constructor injection and immutable Kotlin types by default.
- Secure REST endpoints with Spring Security; JWT parsing and token creation
  belong in the security/infrastructure layer, never in domain services.
- Keep JWT secrets and token lifetimes in environment-backed configuration;
  never commit secrets to the repository.
- Validate external input with Bean Validation at the API boundary and keep
  business invariants in the domain.
- Expose DTOs from REST endpoints; do not expose JPA entities directly.
- Prefer database migrations for production schema changes; `ddl-auto: update`
  is only a local development default.

## Running locally

```bash
docker compose up -d postgres
./gradlew bootRun
```

Build the container image with `./gradlew bootJar && docker build -t velure-backend .`.
