# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

The project's agent rules live in AGENTS.md and apply in full. They cover the approval gates, the TDD development loop, testing safety and git policy:

@AGENTS.md

## Commands

Always use the Gradle wrapper (Gradle 9.9.1, Java 21 toolchain).

```bash
./gradlew bootRun                                   # run locally (DevTools enabled)
./gradlew test                                      # all tests (JUnit 5)
./gradlew test --tests 'com.LinkoApplicationTests'  # one test class
./gradlew test --tests 'com.SomeTests.methodName'   # one test method
./gradlew check                                     # tests + verification tasks
./gradlew build                                     # compile, test, assemble jar
```

## Current state vs. target stack

This is a fresh Spring Initializr scaffold. The only code is `LinkoApplication` and a `contextLoads` test. `application.yaml` sets only the application name. `.env` exists but is empty.

The stack listed in AGENTS.md is **not yet fully in `build.gradle`**. These are present: Redis, Security, Validation, WebMVC, Lombok, DevTools and the PostgreSQL driver. These are missing: Spring Data JPA, the OAuth2 client, JJWT 0.13.0 and MapStruct. Adding any of them changes `build.gradle`, so you must ask for approval first, per AGENTS.md. Note also that `specs/tasks.md`, which the development loop refers to, does not exist yet.

## Structure notes

- The root package is `com` (`com.LinkoApplication`), even though the Gradle `group` is `dev.swadesh`. Component scanning therefore covers `com.*`, so new packages go under `com.` (for example `com.linko...` or `com.<feature>`). Do not rename or move the root package without approval.
- This uses Spring Boot 4.1.2 with modular starters. The web starter is `spring-boot-starter-webmvc`, not `-web`. Each feature has its own test starter (for example `spring-boot-starter-webmvc-test` or `spring-boot-starter-data-redis-test`). Test slice annotations and their imports come from those modules, so check the actual packages instead of relying on Boot 3 import paths.
- The test task uses `useJUnitPlatform()`. Integration tests must target isolated databases and Redis, never production Neon or Upstash.
