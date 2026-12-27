# Linko Backend — Agent Rules

## Project

URL shortener backend with JWT authentication.

Stack:
- Java 21, Spring Boot 4, Spring Security 7, Gradle Groovy DSL
- Spring Data JPA with H2
- Redis for the URL cache, rate limits and refresh tokens
- JJWT 0.13.0
- Java records, Lombok and MapStruct

Planned, not built yet:
- Neon PostgreSQL
- Upstash Redis
- Google and GitHub OAuth2

Backend only.

## Rules

- Preserve existing packages and project structure.
- Inspect existing code before implementation.
- Do not recreate the project.
- Follow SOLID without overengineering.
- Use the builder pattern where an object has many fields.
- Use constructor injection.
- Keep controllers thin and logic in services.
- Use record DTOs and MapStruct.
- Never expose entities, secrets or tokens.
- Never add comments to code or configuration.
- Add only what the task needs.

## Approval

Ask before:
- Adding, removing or upgrading dependencies.
- Modifying build.gradle or Gradle configuration.
- Installing tools or starting external infrastructure.
- Renaming packages or restructuring the project.
- Making destructive database changes.

Explain why the change is required and wait for approval.

## Development Loop

For each task:

1. Inspect the existing implementation.
2. Define acceptance criteria and an implementation plan.
3. Request approval.
4. Write failing tests (RED).
5. Implement the minimum solution (GREEN).
6. Refactor and run regression tests.
7. Verify API behavior on localhost.
8. Review the Git diff.
9. Commit and report the results.

Stop after each approved task.

## Testing

Use the existing Gradle Wrapper.

    ./gradlew test
    ./gradlew build
    ./gradlew bootRun --args='--spring.profiles.active=dev'

Use isolated test databases.
Never run tests against production Neon or Upstash.

## Git

- Work directly on `master`.
- Preserve existing user changes.
- Commit after each finished change, once `./gradlew build` passes.
- Use one-line messages: `feat|fix|docs|chore|refactor|style: <specific change>`.
- Push only when the user asks.
- Never force-push or rewrite pushed history.
- Never add agent attribution to commits.

## Scope

No frontend.
No Dockerfiles, CI/CD or deployment until the backend is complete.
