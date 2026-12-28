# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

The project's agent rules live in AGENTS.md and apply in full:

@AGENTS.md

## Commands

Always use the Gradle wrapper (Gradle 9.9.4, Java 21 toolchain).

```bash
./gradlew bootRun --args='--spring.profiles.active=dev'   # run locally on port 8081
./gradlew test                                            # all tests (JUnit 5)
./gradlew test --tests 'com.controller.AuthControllerTest' # one test class
./gradlew build                                           # compile, test, assemble jar
```

Running the app needs Redis on `localhost:6379` and a `.env` file (see README.md). Tests need Docker but no `.env`.

## Structure notes

- The root package is `com` (`com.LinkoApplication`), so new packages go under `com.`. Do not rename or move it without approval.
- `controller`, `service`, `repository`, `entity`, `dto`, `mapper`, `config` and `exception` hold the layers. JWT, filters, users and refresh tokens live under `security`.
- The context path is `/api/v1`. Only `/auth/**`, `GET /{shortCode}`, `GET` and `HEAD` on `/health` and `/actuator/health/liveness` are public.
- Tests mirror the main packages and cover controllers and services. Spring tests extend `IntegrationTest`, which uses the `test` profile (`application-test.yml`), H2 in memory and a Redis container from Testcontainers that is cleared before each test.
- This uses Spring Boot 4.2.1 with modular starters. The web starter is `spring-boot-starter-webmvc`, not `-web`. Test slice annotations come from per-feature test starters, so check the actual packages instead of relying on Boot 3 import paths.
