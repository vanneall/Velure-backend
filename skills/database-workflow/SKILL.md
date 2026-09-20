---
name: database-workflow
description: Apply Velure database design, migration, and testing rules when changing entities, repositories, schemas, or persistence behavior.
metadata:
  short-description: Velure PostgreSQL and migration rules
---

# Database workflow

Use this skill whenever database entities, repositories, indexes, constraints, SQL schema, or persistence tests are created or changed.

## Database technology

- Use PostgreSQL as the project database in development, tests, and production-compatible workflows.
- Do not introduce H2 or another in-memory database as a substitute for PostgreSQL.
- Keep PostgreSQL-specific behavior visible in migrations and tests.

## Entity and schema naming

- Every persisted field MUST have an explicit database column name.
- Column names MUST use `snake_case`, for example `first_name`, `password_hash`, and `token_version`.
- Keep entity mappings and migration column names exactly aligned.
- Define constraints explicitly, including uniqueness, nullability, and foreign keys.

## Migrations

- Use Flyway migrations for schema changes.
- Before running or shipping a database change, create a new versioned migration.
- If the migration has not been applied anywhere and the change is still local, it may be edited before running it.
- Once a migration has been applied, do not edit it; create the next migration instead.
- Never rely on `ddl-auto: update` for schema evolution. Use validation or migration-controlled schema management.

## Database tests

- When Docker is available and persistence behavior must be tested, use PostgreSQL Testcontainers and configure the datasource from the running container using dynamic Spring properties.
- When Docker is unavailable or the task explicitly forbids containers, use unit tests with repository mocks and clearly distinguish them from persistence integration tests.
- Do not silently substitute H2 or SQLite for PostgreSQL.
- Persistence integration tests should verify real persistence behavior, constraints, derived repository queries, and migration compatibility where relevant.
