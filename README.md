# Stateless Rule Engine

A Spring Boot REST API for managing versionless boolean rules and evaluating one JSON fact payload per request. Rules are stored with Spring Data JPA in an in-memory H2 database and evaluated with Spring Expression Language (SpEL).

## Requirements

- Java 25

## Run

```shell
./gradlew bootRun
```

The API is available at `http://localhost:8080/api/v1/rules`. The H2 database is in memory and resets when the application stops. The H2 console is available at `http://localhost:8080/h2-console` (JDBC URL: `jdbc:h2:mem:rules`, user: `sa`, no password).

Swagger UI is available at `http://localhost:8080/swagger-ui/index.html`; the OpenAPI document is at `http://localhost:8080/v3/api-docs`.

## Build and test

```shell
./gradlew test
./gradlew build
```

## API

See [API contract](docs/api-contract.md) for request and response examples. The implementation supports nested AND/OR groups, all specified comparison operators, dot-notation or nested facts, missing-value policies, and deterministic `NOW`/`TODAY` values anchored by `evaluated_at`.
