---
name: kotlin-code-style
description: Apply the Velure Kotlin code-writing rules for class structure, naming, annotations, spacing, and control-flow formatting.
metadata:
  short-description: Velure Kotlin code style rules
---

# Kotlin code style

Use these rules when adding or modifying Kotlin source code in Velure-backend.

## File and type structure

- Every `class`, `object`, and `interface` MUST be declared in its own file.
- A sealed hierarchy is the exception: direct implementations of a `sealed interface` or `sealed class` MUST be declared in the same file as that sealed type.
- Keep the file name aligned with its primary type, using PascalCase, for example `AuthService.kt` or `AuthorizationApi.kt`.

## Naming

- Use human-readable, intention-revealing names for variables, properties, classes, objects, methods, and functions.
- Avoid unexplained abbreviations and one-letter names except for conventional short-lived loop indexes where the context is unambiguous.
- Names should describe the domain meaning and the action or result, not implementation details.

## Annotations and declarations

- Place each annotation on its own line directly above the property, parameter, class, or method it annotates.
- Do not stack multiple annotations on one line.
- Keep annotations visually attached to the declaration they modify.

## Formatting

- Put a blank line between methods and between logically separate declaration blocks.
- Use braces `{}` for every conditional and loop construct, including single-statement bodies.
- Do not write Kotlin statements on one line separated by semicolons. Semicolons are forbidden.
- Prefer readable multi-line expressions over compressed one-line declarations when a statement contains multiple operations or branches.
- When a function immediately returns a constructed value or another expression, use Kotlin expression-body syntax with `=` instead of a block containing only `return`, for example `private fun issueTokens(...) = TokenPair(...)`.
- Max line 120 symbols

## Review checklist

Before finishing a change, verify that:

- each ordinary top-level type has its own file;
- sealed implementations are colocated only when they belong to the same sealed hierarchy;
- names are understandable without reverse-engineering abbreviations;
- annotations are vertically separated;
- methods have blank lines between them;
- all control-flow bodies use braces;
- no semicolons are present.
