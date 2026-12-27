Build a simple, clean frontend for my URL shortener "Linko" in this folder.

## Project rules

- React + TypeScript with Bun is already set up here. Inspect it first. Do not re-scaffold.
- Check whether it uses Vite or Bun's own dev server, and configure that one.
- Use `bun add` and `bun run`. Reuse any styling setup already present.
- Libraries: axios, react-router and one chart library (recharts). Ask before adding others.
- TypeScript strict, no `any`. No comments in code.
- The backend is finished and runs separately. Do not modify it or invent endpoints.

## Backend connection

- Base URL: `http://localhost:8081/api/v1`. Put it in a public env variable, using this tool's prefix.
- The dev server must run on `http://localhost:4200` with a strict port. CORS only allows `localhost:4200` and `localhost:8082`. Do not use port 5173 or `127.0.0.1`.
- The backend runs from its own folder with `./gradlew bootRun --args='--spring.profiles.active=dev'` and needs Redis on port 6379. Ask me to start it if it is not running.
- The dev profile allows only 2 new links per minute and 10 per hour, and 5 logins per minute. A 429 during testing is expected.

## API contract

Protected requests need the header `Authorization: Bearer <accessToken>`.

| Method | Path | Auth | Body | Success |
|---|---|---|---|---|
| POST | `/auth/register` | No | `{name, email, password}` | 201 `User` |
| POST | `/auth/login` | No | `{email, password}` | 200 `Tokens` |
| POST | `/auth/refresh` | No | `{refreshToken}` | 200 `Tokens` |
| POST | `/auth/logout` | No | `{refreshToken}` | 204 |
| POST | `/shorten` | Yes | `{originalUrl, customAlias?, expiresAt?}` | 201 `Url` |
| GET | `/stats/{shortCode}` | Yes | | 200 `Url` |
| GET | `/analytics/{shortCode}` | Yes | | 200 `Analytics` |
| DELETE | `/{shortCode}` | Yes | | 204 |

```ts
type Tokens = { accessToken: string; refreshToken: string }

type User = {
  id: number
  name: string
  email: string
  createdAt: string
  updatedAt: string
}

type Url = {
  shortCode: string
  shortUrl: string
  originalUrl: string
  createdAt: string
  expiresAt: string | null
  clickCount: number
  active: boolean
}

type Click = {
  timestamp: string
  userAgent: string | null
  referrer: string | null
  country: string | null
  city: string | null
}

type Analytics = {
  shortCode: string
  originalUrl: string
  totalClicks: number
  createdAt: string
  expiresAt: string | null
  recentClicks: Click[]
  clicksByReferrer: Record<string, number>
  clicksByHour: Record<string, number>
  clicksByDay: Record<string, number>
}

type ApiError = { status: number; error: string; message: string }
```

Errors: 400 validation, 401 bad credentials or token, 404 not found, 409 email or alias taken, 429 rate limit, 503 service unavailable. Show `message` to the user. For 429 show "Too many requests, wait and try again". The `Retry-After` header is not readable through CORS.

## Auth

- Register returns no tokens: redirect to login with a success message.
- Login returns only tokens. There is no `/me` endpoint: read the email from the access token's `sub` claim.
- Store both tokens in localStorage behind one small storage module.
- Logout: `POST /auth/logout` with the refresh token, then clear tokens and redirect, even if the call fails.
- Protected routes redirect to `/login`. Login and register redirect to `/dashboard` when signed in.

## Axios (get this exactly right)

- One axios instance with a request interceptor that adds the Bearer token.
- Response interceptor: on a 401 from a non-`/auth` request, refresh and retry that request once.
- Refresh tokens are single use. Sending an old one revokes the whole session. So:
  - all concurrent 401s share one in-flight refresh promise
  - save both new tokens before retrying
  - wrap the refresh in `navigator.locks` so two tabs cannot refresh at once. Inside the lock, if the stored refresh token has already changed, skip the call and use the new access token
  - call `/auth/refresh` with a separate bare axios instance
  - do not refresh in a mount effect. Let a 401 trigger it
- If refresh returns 401, clear the session and go to `/login`. On network errors or 503, keep the session and show an error.
- A 401 from `/auth/login` is a wrong password: show it, never refresh.

## Important limitation: there is no "list my links" endpoint

- Save created short codes in localStorage, keyed by user email. Keep them after logout.
- Load each one with `GET /stats/{shortCode}`.
- Add an "Add existing short code" input.
- Remove codes that return 404.

## Pages

1. `/register`: name (2 to 100 characters), email (max 255), password (8 to 72 characters, max 72 bytes).
2. `/login`: email, password.
3. `/dashboard`:
   - summary cards: total links, total clicks, active links
   - create form: `originalUrl` (https only, max 2048), optional alias (`^[a-zA-Z0-9_-]{3,50}$`), optional expiry (future `datetime-local`, sent as ISO UTC). Omit empty optional fields, never send `""`
   - links table: short URL, original URL, clicks, created, expiry, status, actions (copy, open, analytics, delete with confirmation)
   - status: "Expired" if `expiresAt` is in the past, otherwise "Inactive" if `active` is false, otherwise "Active"
4. `/analytics/:shortCode`:
   - total clicks, created, expiry
   - clicks by day line chart, clicks by hour bar chart, referrers bar chart
   - recent clicks table (the API returns at most 10)
   - a refresh button

## Data details

- Open short links with a normal `<a target="_blank">` using `shortUrl`. Never request them with axios. Offer open and delete only for active links.
- Delete only deactivates a link: its stats still load, with `active` set to false.
- Chart maps are unsorted, in UTC and omit empty buckets. Sort and zero-fill them. Hour keys look like `9:00`, not `09:00`. `clicksByHour` is hour of day across all dates. Label the charts "UTC".
- Null referrers are not in `clicksByReferrer`: Direct = `totalClicks` minus the sum of the others, never below 0.
- `country` and `city` are always null: no geography charts or columns.

## Quality

- Folders: `api/`, `auth/`, `components/`, `pages/`, `types/`. Keep it simple.
- Loading, empty and error states on every page. Disable buttons while submitting.
- Responsive layout and accessible labels.

## Process

First show me a short plan and file list, and wait for approval. Then build in this order: axios and auth, dashboard, analytics.

## Done when

- Type check and production build pass.
- Verified in the browser: register, log in, create a link, open the short link, see the click in analytics, delete, log out.
- With at least two saved links and the stored access token replaced by junk, reloading the dashboard sends exactly one `/auth/refresh` and the page loads.
