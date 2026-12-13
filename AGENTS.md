# AI Agent Guide

## Project Overview

This repository implements a stateless rule-evaluation REST API. It manages rule definitions and evaluates one JSON facts object against a stored rule. The API contract, examples, validation rules, and date/time semantics are documented in [docs/api-contract.md](docs/api-contract.md); keep that document aligned with observable API behavior.

The application uses Java 25, Spring Boot 4.2, Gradle Kotlin DSL, Spring MVC, Spring Data JPA, H2, SpEL, Jackson 3, Lombok, and Springdoc OpenAPI. Use the checked-in Gradle Wrapper rather than a locally installed Gradle version.

## Architecture

- `api/`: HTTP controller, request-error mapping, and API exceptions.
- `api/dto/`: HTTP request and response types; keep transport concerns out of persistence entities.
- `service/`: rule-management orchestration, rule validation, and evaluation.
- `model/`: expression nodes, enums, and the JPA rule entity.
- `repository/`: Spring Data persistence access.
- `src/test/`: API integration tests exercising the application through MockMvc.

The request flow is `RuleController` → `RuleService` / `RuleServiceImpl` → validator, evaluator, and repository. Keep controllers thin and put business orchestration in the service layer.

## Behavioral Invariants

- Preserve the versionless rule model: a `ruleCode` identifies one active rule, and `PUT` replaces its definition.
- Evaluation accepts one facts object and does not persist evaluation history.
- API JSON property names are camelCase. Keep DTOs, Swagger documentation, tests, and the API contract consistent when changing the wire format.
- Validate rule structure, operator/type compatibility, and values before saving a definition.
- Missing or `null` facts follow `missingValuePolicy`; a present fact with an incompatible runtime type evaluates to `false` regardless of that policy.
- Relative `NOW` and `TODAY` values use the request's `evaluatedAt` when supplied. Preserve the request's timezone offset for relative-time calculations; when omitted, the service uses the current instant and UTC.
- SpEL expressions are generated internally from the supported operator enum. Do not evaluate expressions supplied by clients.
- `MissingValuePolicy` is persisted as a string enum. Keep enum values stable unless the API and persistence implications are intentionally addressed.
- Rule listing uses zero-based pages, defaults to page `0` and size `10`, caps size at `2000`, and sorts by `ruleCode`.
- Keep error responses consistent with `ApiExceptionHandler`; do not expose stack traces or internal exception details to clients.
- Logs may describe business-flow events and error codes, but must not include submitted facts, rule expressions, or other request payload data.

## Change Guidelines

- Preserve the existing package structure and interface/implementation split. Inject dependencies through constructors; follow the existing Lombok conventions where appropriate.
- Use request DTO validation for HTTP input and keep API DTOs separate from JPA entities.
- When changing API behavior, update `docs/api-contract.md` and the relevant integration tests. Update the README when setup or usage instructions change.
- Prefer focused changes and tests for observable behavior. Avoid unrelated refactors and additional dependencies unless required.
- Use the Conventional Commits format for every commit created by an AI agent: `type(scope): imperative subject`.
  - Use a concise lowercase type such as `feat`, `fix`, `refactor`, `docs`, `test`, `build`, `ci`, `chore`, or `perf`.
  - Keep the subject under 72 characters, omit a trailing period, and describe the change rather than the files edited.
  - Add an optional scope for a focused area, for example `feat(api): add rule search`.
  - Use a blank line followed by a focused body and/or footer when additional context or breaking-change metadata is needed.
- Rewrite or amend commit history when the task explicitly requires committing or correcting commit messages; do not rewrite commit history unless explicitly requested.

## Build and Verification

```shell
./gradlew test
./gradlew build
```

Run `./gradlew test` for changes to application behavior. Documentation-only changes do not require a build unless documentation checks are added.
