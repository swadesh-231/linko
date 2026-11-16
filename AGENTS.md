
# Linko Backend — Agent Rules

## Project

Production-ready URL shortener backend.

Existing Spring Boot 4, Spring Security 7 and Gradle
Groovy DSL project. Folder structure is already created.

Stack:
- Neon PostgreSQL + Spring Data JPA
- Upstash Redis
- JJWT 0.13.0
- Google and GitHub OAuth2
- Java records + Lombok + MapStruct

Backend only.

## Rules

- Preserve existing packages and project structure.
- Inspect existing code before implementation.
- Do not recreate the project.
- Follow SOLID without overengineering.
- Use constructor injection.
- Keep controllers thin and logic in services.
- Use record DTOs and MapStruct.
- Never expose entities, secrets or tokens.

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

1. Read specs and relevant skills.
2. Inspect existing implementation.
3. Define acceptance criteria and implementation plan.
4. Request approval.
5. Write failing tests (RED).
6. Implement minimum solution (GREEN).
7. Refactor and run regression tests.
8. Verify API behavior on localhost.
9. Review Git diff and update specs/tasks.md.
10. Report results and suggest a commit message.

Stop after each approved task.

## Testing

Use the existing Gradle Wrapper.

    ./gradlew test
    ./gradlew check
    ./gradlew bootRun

Use isolated test databases.
Never run tests against production Neon or Upstash.

## Git

- Preserve existing user changes.
- Provide a conventional commit message for each task.
- Ask before committing.
- Never push. The user handles pushing.

## Scope

No frontend.
No Docker, CI/CD or deployment until backend completion.

Start with read-only repository inspection.
