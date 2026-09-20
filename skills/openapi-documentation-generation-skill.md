# OpenAPI Documentation Generation

## Purpose

Generate and maintain the project's HTTP API contract in `openapi.yaml`.

The project follows an **OpenAPI-first / contract-first** approach.

`openapi.yaml` is the source of truth for the HTTP API contract.

The API contract MUST be created or modified and explicitly approved by
the developer before corresponding Java API interfaces, DTOs,
controllers, services, or implementation code are generated or modified.

## When this skill MUST be used

This skill MUST be used whenever a task creates, removes, or modifies
externally observable HTTP API behavior.

This includes, but is not limited to: - creating an endpoint; -
modifying an endpoint; - removing an endpoint; - renaming or moving an
endpoint; - changing request models; - changing response models; -
changing HTTP status codes; - changing path parameters; - changing query
parameters; - changing request headers; - changing response headers; -
changing authentication requirements; - changing validation rules; -
changing API versioning; - changing externally observable error
responses.

The skill MUST be triggered based on the semantic impact of the task,
not only by explicit keywords.

Typical trigger keywords include `endpoint`, `ручка`, `api`,
`API contract`, `request`, `response`, and `OpenAPI`. Keywords are hints
only.

## OpenAPI version

Use:

``` yaml
openapi: 3.1.2
```

Do not change the OpenAPI specification version unless explicitly
requested.

## OpenAPI-first workflow

When a task requires an API contract change, follow this sequence:

``` text
Developer request
        ↓
Create / modify openapi.yaml
        ↓
Validate contract
        ↓
Detect breaking changes
        ↓
Present contract changes
        ↓
STOP
        ↓
Wait for explicit developer approval
        ↓
Generate Java API interfaces and DTOs
        ↓
Implement API
```

During the contract-design phase: - modify only the API contract and
directly related OpenAPI files; - do NOT generate Java API interfaces; -
do NOT generate Java DTOs; - do NOT create or modify controllers; - do
NOT create or modify services; - do NOT create implementation code; - do
NOT run code generation.

After preparing the contract, STOP and wait for explicit developer
approval.

Examples of approval include `approve`, `approved`, `контракт ок`,
`аппрув`, `реализуй`, or another explicit confirmation that the proposed
API contract is accepted.

Code generation or implementation MUST NOT start implicitly.

## General workflow

1.  Inspect the existing `openapi.yaml`.
2.  Find related endpoints and components.
3.  Inspect existing schemas, parameters, responses, headers, examples,
    and security schemes.
4.  Reuse compatible existing components whenever possible.
5.  Determine whether the requested change introduces breaking changes.
6.  If a breaking change exists, notify the developer and recommend
    introducing a new API/function version.
7.  Update the API contract.
8.  Add examples for affected endpoints.
9.  Validate `$ref` references and schemas.
10. Verify success and error responses.
11. Verify headers and validation rules.
12. Report API contract changes and detected breaking changes.
13. STOP and wait for approval.

Never create duplicate components when an existing component has the
same semantics.

Follow existing project conventions when they are more specific than
this document.

## API versioning

Top-level API versions use `/v1`, `/v2`, `/v3`.

Every externally observable API path MUST include an explicit top-level
version prefix. New endpoints MUST start with `/v1/` unless the developer
explicitly requests another supported version. Do not publish unversioned
paths such as `/api/auth/login`.

The first version of a particular operation MUST NOT contain an
additional operation version.

Example:

``` text
POST /v1/movies/rate
```

If the behavior or contract of the `rate` operation must change
incompatibly while `/v1` must remain supported, introduce an
operation-specific version:

``` text
POST /v1/movies/v2/rate
```

Do NOT create `POST /v1/movies/v1/rate`.

## JSON field naming

All JSON request and response field names MUST use `snake_case` with an
underscore, for example `first_name`, `access_token`, and
`password_confirmation`. Do not use camelCase in OpenAPI schemas, examples,
or generated API models unless the developer explicitly overrides this rule.

## Response format

Every response that contains a response body MUST use JSON with
`Content-Type: application/json` and a schema from `components.schemas`.
Plain-text response bodies, raw strings, HTML, and untyped objects are not
allowed. Error responses must also use the shared JSON error schema.

The only exception is `204 No Content`: it MUST have no response body and
must not define a `Content-Type` or response schema.

Before introducing a new version, check whether the requested change can
be implemented without breaking the existing API contract.

## Breaking changes

Before modifying an existing endpoint, compare the current contract with
the proposed contract.

The following changes MUST be treated as breaking changes:

### Endpoint changes

-   removing an existing endpoint;
-   renaming an existing endpoint;
-   changing the URI path so that the previous URI becomes unavailable.

### Query parameter changes

-   removing a required query parameter;
-   adding a new required query parameter;
-   changing an optional query parameter to required.

### Request body changes

-   removing a required field;
-   adding a new required field;
-   changing an optional field to required;
-   renaming an existing field;
-   changing the data type of an existing field;
-   changing an enum in a way that changes the accepted contract.

### Response changes

-   renaming an existing response field;
-   changing the data type of an existing response field;
-   changing an enum in a way that changes the response contract.

When a breaking change is detected: 1. Do NOT silently replace the
existing contract. 2. Clearly notify the developer that the requested
change is breaking. 3. Describe the affected parts of the contract. 4.
Recommend creating a new API or operation version. 5. Preserve the
previous version unless the developer explicitly requests its removal.

## Paths and operations

Every operation MUST define: - `operationId`; - `summary`; -
`description`; - appropriate `tags`; - applicable parameters; - request
body when applicable; - successful responses; - applicable error
responses; - examples.

Every operation MUST have at least one explicit tag. Tags MUST be declared
under the top-level `tags` section with a description and reused consistently
for related operations. Do not leave operations untagged or use undeclared
tags.

## operationId

Every endpoint MUST have a globally unique `operationId`.

The `operationId` MUST be generated deterministically from
`HTTP Method + URI Path` using camelCase.

Path parameters MUST be represented using `By<ParameterName>`.

Examples:

``` text
GET /v1/movies
→ getV1Movies

POST /v1/movies
→ postV1Movies

GET /v1/movies/{movieId}
→ getV1MoviesByMovieId

DELETE /v1/movies/{movieId}
→ deleteV1MoviesByMovieId

POST /v1/movies/{movieId}/rate
→ postV1MoviesByMovieIdRate

POST /v1/movies/v2/rate
→ postV1MoviesV2Rate
```

Do NOT manually invent semantic names when the deterministic rule can be
used.

## Request and response models

Before creating any schema: 1. Inspect existing schemas under
`components.schemas`. 2. Determine whether an existing schema has the
same semantics. 3. Reuse it with `$ref` when appropriate. 4. Create a
new schema only when no suitable schema exists.

All request and response object schemas MUST be defined under
`components.schemas`.

Do NOT define complex request or response object schemas inline inside
operations.

### Request models

Create a dedicated request schema for every logically distinct
operation.

Request schemas MUST NOT be reused merely because their current fields
happen to be identical.

Examples: `CreateMovieRequest`, `UpdateMovieRequest`,
`RateMovieRequest`.

Every request field MUST have: - type; - appropriate validation
constraints; - description; - format when a standard format exists; -
example when meaningful.

### Response models

Response schemas MAY be reused when their semantics are identical.

Prefer existing shared schemas instead of duplicating equivalent
response structures.

Reusable responses MAY also be placed under `components.responses`.

## Validation

Every externally supplied value MUST be evaluated for appropriate
validation, including path parameters, query parameters, request
headers, and request body fields.

Depending on the value, consider: - `required`; - `minLength`; -
`maxLength`; - `minimum`; - `maximum`; - `exclusiveMinimum`; -
`exclusiveMaximum`; - `minItems`; - `maxItems`; - `pattern`; -
`format`; - `enum`.

Strings that require meaningful content MUST NOT accept blank values.

Do NOT invent arbitrary validation limits. Reuse values from application
code, configuration, domain rules, database constraints, or existing
OpenAPI schemas.

If an appropriate validation boundary cannot be determined, notify the
developer instead of silently inventing one.

## Standard request headers

### Accept

Every endpoint MUST accept:

``` http
Accept: application/json
```

### Accept-Language

Every endpoint MUST accept:

``` http
Accept-Language: ru
```

The header is optional and its default value is `ru`.

Prefer defining it as a reusable parameter under
`components.parameters`.

### X-User-Authorization

Endpoints covered by authorization MUST accept:

``` http
X-User-Authorization: <credentials>
```

as a required request header.

`X-User-Authorization` is a REQUEST header only. It MUST NOT be returned
or documented as a response header.

Prefer defining it once as a reusable parameter.

## Content-Type

JSON request bodies MUST explicitly document `application/json` using
`requestBody.content.application/json`.

JSON response bodies MUST explicitly document `application/json` through
the response `content`.

Do NOT model `Content-Type` as an ordinary OpenAPI header parameter.

## Standard response headers

### Location

Successful resource creation MUST return:

``` http
Location: /v1/movies/123
```

Creation endpoints normally return `201 Created`.

The `Location` header MUST be documented for resource-creation
responses.

### X-Request-Id

Every HTTP response MUST return:

``` http
X-Request-Id: <request-id>
```

This applies to both successful and error responses.

`X-Request-Id` identifies the request and can be used for log
correlation and troubleshooting.

If the backend guarantees UUID values, document it as `type: string`,
`format: uuid`. Otherwise use `type: string`.

`X-Request-Id` MUST NOT be duplicated inside the standard error response
body.

## Query parameters

Endpoints that provide searching, filtering, or collection retrieval
MUST support pagination unless the existing API explicitly uses another
pagination mechanism.

Default pagination parameters: - `limit` - `offset`

Both parameters MUST define: - type; - default value; - minimum value; -
maximum value when defined by the project; - description; - example.

Do NOT invent arbitrary pagination limits when the project already
defines them elsewhere.

Prefer reusable pagination parameter components.

## HTTP success responses

Use the following default conventions unless an existing project
convention requires otherwise:

``` text
GET collection     → 200 OK
GET resource       → 200 OK
POST create        → 201 Created
PUT update         → 200 OK or 204 No Content
PATCH update       → 200 OK or 204 No Content
DELETE             → 204 No Content
```

For resource creation: `POST → 201 Created + Location`.

Use `200` when a response body is returned. Use `204` when no response
body is returned.

## Error responses

Every endpoint MUST document all applicable error responses.

All API errors MUST follow the shared error contract.

### ErrorResponse

The standard error response contains: - `code` - `description` -
`details[]` - `timestamp`

All fields are required.

Example:

``` json
{
  "code": "MOVIE.NOT_FOUND",
  "description": "Movie was not found",
  "details": [],
  "timestamp": "2026-09-20T14:25:31Z"
}
```

### Error code

`code` MUST be a string and follow:

``` text
<CONTEXT>.<REASON>
```

The context identifies the entity or business area. The reason
identifies the error.

Examples:

``` text
MOVIE.NOT_FOUND
MOVIE.ALREADY_EXISTS
USER.NOT_FOUND
USER.ALREADY_EXISTS
RATING.OUT_OF_RANGE
AUTH.INVALID_TOKEN
AUTH.ACCESS_DENIED
VALIDATION.FAILED
```

Use `UPPER_SNAKE_CASE` within each segment and `.` as the separator.

Additional hierarchy MAY be used when it meaningfully represents the
business domain, for example `MOVIE.RATING.OUT_OF_RANGE`.

Before creating a new error code, inspect existing API error codes. Do
NOT create a new code when an existing code has the same semantics.

### Error description

`description` MUST: - be a string; - be required; - always be written in
English; - contain a short human-readable explanation.

`description` MUST remain English regardless of `Accept-Language`.

Clients MUST use `code`, not `description`, to determine the type of
error.

### Error details

`details` MUST always be present and MUST be a list.

When no additional details exist:

``` json
"details": []
```

Each detail MUST contain required `code` and `description` fields. A detail
about an invalid request value MUST additionally contain `field_name` with
the corresponding JSON field name in `snake_case`; domain-level details may
omit `field_name`.

Example:

``` json
{
  "code": "VALIDATION.FAILED",
  "description": "Request validation failed",
  "details": [
    {
      "code": "RATING.OUT_OF_RANGE",
      "field_name": "rating",
      "description": "Field 'rating' must be between 1 and 10"
    },
    {
      "code": "TITLE.TOO_SHORT",
      "description": "Field 'title' must contain at least 2 characters"
    }
  ],
  "timestamp": "2026-09-20T14:25:31Z"
}
```

The detail description MUST: - be written in English; - identify the
affected field; - briefly explain why the supplied value is invalid.

When multiple input values are invalid, return all known validation
errors rather than only the first one.

### Error timestamp

Every error response MUST contain `timestamp`.

Use an ISO 8601 / RFC 3339 timestamp in UTC.

Example:

``` json
"timestamp": "2026-09-20T14:25:31Z"
```

OpenAPI representation:

``` yaml
timestamp:
  type: string
  format: date-time
  description: Time when the error occurred in UTC.
  example: "2026-09-20T14:25:31Z"
```

### Error security

Error responses MUST NOT expose: - stack traces; - Java exception class
names; - package names; - SQL queries; - database implementation
details; - internal infrastructure details; - secrets; - tokens; -
credentials; - sensitive implementation details.

### 400 Bad Request

Every endpoint accepting user-controlled input MUST document
`400 Bad Request`.

Examples include invalid request body, validation failure, invalid query
parameter, invalid path parameter, and malformed value.

Validation failures SHOULD use `VALIDATION.FAILED` with field-level
errors inside `details`.

### 404 Not Found

Endpoints operating on a specific resource identified by the client MUST
document `404 Not Found` when the target resource may not exist.

A collection search returning no elements SHOULD normally return
`200 OK` with an empty collection rather than `404`.

### Authentication errors

Authorized endpoints MUST document: - `401 Unauthorized` when
authentication information is missing or invalid; - `403 Forbidden` when
authentication succeeded but the user does not have permission.

### Error components

Define reusable `ErrorResponse` and `ErrorDetail` schemas under
`components.schemas`.

Reusable error responses SHOULD be placed under `components.responses`,
for example: - `BadRequest` - `Unauthorized` - `Forbidden` - `NotFound`

All error responses MUST use the standard `ErrorResponse` schema.

## Examples

Every endpoint MUST contain examples demonstrating its API contract.

Examples MUST cover the primary successful use case.

When an endpoint has a request body, provide a valid request example.

When an endpoint returns a response body, provide a successful response
example.

Applicable error responses SHOULD also contain examples.

Examples MUST: - conform to their schemas; - satisfy validation
constraints; - use realistic values; - not contain secrets; - not
contain real credentials; - not contain sensitive production data.

## Components

Prefer reusable components for shared API concepts.

Use: - `components.schemas` - `components.parameters` -
`components.responses` - `components.headers` -
`components.securitySchemes`

when appropriate.

Use `$ref` instead of duplicating equivalent definitions.

Before adding a component, search for an existing equivalent component.

## Documentation quality

Every endpoint MUST contain enough information for a client developer
unfamiliar with the implementation to understand: - what the endpoint
does; - required inputs; - validation constraints; - expected content
type; - authentication requirements; - successful result; - possible
errors.

Descriptions MUST explain semantics rather than simply repeat names.

Bad:

``` yaml
description: Movie ID
```

Better:

``` yaml
description: Unique identifier of the movie being rated.
```

## Final verification

Before presenting an API contract for approval, verify: - `openapi.yaml`
is valid YAML; - the document conforms to OpenAPI 3.1.x; - all `$ref`
targets exist; - every endpoint has an `operationId`; - every
`operationId` follows the HTTP Method + URI Path convention; - every
`operationId` is globally unique; - every endpoint contains examples; -
request examples conform to request schemas; - response examples conform
to response schemas; - schemas are reused where appropriate; - request
schemas are operation-specific; - all externally supplied values have
appropriate validation; - every endpoint accepts
`Accept: application/json`; - every endpoint accepts
`Accept-Language`; - `Accept-Language` defaults to `ru`; - authorized
endpoints accept `X-User-Authorization`; - `X-User-Authorization` is
never documented as a response header; - JSON request and response
content types are explicitly documented; - every response documents
`X-Request-Id`; - applicable `400` responses are documented; -
applicable `404` responses are documented; - authorized endpoints
document `401` and `403`; - creation endpoints document `201 Created`; -
creation endpoints document `Location`; - collection/search endpoints
document `limit` and `offset`; - error responses use the shared error
contract; - error descriptions are English-only; - error timestamps use
UTC; - error details are represented as a list; - existing error codes
are reused when semantically appropriate; - breaking changes have been
identified; - API versioning rules are respected.

## Change report

After preparing or modifying the API contract, briefly report: 1.
endpoints added, changed, or removed; 2. schemas added; 3. schemas
reused; 4. headers added or reused; 5. error codes added or reused; 6.
affected API versions; 7. detected breaking changes; 8. validation or
contract decisions requiring developer confirmation.

After the report, STOP and wait for explicit developer approval.

Do NOT generate or modify Java implementation code before approval.
