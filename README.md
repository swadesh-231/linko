# Linko

A URL shortener API with JWT authentication, built with Spring Boot.

## Requirements

- Java 21
- Redis on `localhost:6379`

## Setup

Create a `.env` file in the project root:

```
DB_URL=jdbc:h2:file:~/linko-dev
JWT_ACCESS_SECRET=<random string, at least 32 characters>
JWT_ACCESS_EXPIRATION=900000
JWT_REFRESH_SECRET=<a different random string>
JWT_REFRESH_EXPIRATION=604800000
```

`openssl rand -hex 32` generates a suitable secret. Expiration times are in milliseconds.

## Run

```bash
./gradlew bootRun --args='--spring.profiles.active=dev'
```

The API is served at `http://localhost:8081/api/v1`.

## API

| Method | Path | Auth | Body |
|---|---|---|---|
| POST | `/auth/register` | No | `name`, `email`, `password` |
| POST | `/auth/login` | No | `email`, `password` |
| POST | `/auth/refresh` | No | `refreshToken` |
| POST | `/auth/logout` | No | `refreshToken` |
| POST | `/shorten` | Yes | `originalUrl`, optional `customAlias`, `expiresAt` |
| GET | `/health` | No | |
| GET | `/{shortCode}` | No | |
| GET | `/stats/{shortCode}` | Yes | |
| GET | `/analytics/{shortCode}` | Yes | |
| DELETE | `/{shortCode}` | Yes | |

For protected endpoints, send `Authorization: Bearer <accessToken>`. A refresh token can be used only once.

## Test

```bash
./gradlew build
```
