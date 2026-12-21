# REST API Overview

## Base Conventions

- **Base path:** `/api/v1`. JSON request and response bodies.
- **Authentication:** every `/api/**` endpoint requires a Supabase access token in `Authorization: Bearer <access_token>`. Tokens in query parameters or cookies are not accepted. See [authentication-and-authorization.md](../security/authentication-and-authorization.md).
- **Authorization:** apart from the two auth endpoints below, every `/api/**` endpoint requires a provisioned, active application profile, plus the endpoint's `PERM_*` permission and the relevant ownership/assignment check.
- **Errors:** uniform JSON `{timestamp, status, error, code, message, path}` with stable `code` values (`AUTHENTICATION_REQUIRED`, `INVALID_TOKEN`, `PROFILE_NOT_PROVISIONED`, `ACCOUNT_INACTIVE`, `ACCESS_DENIED`, `VALIDATION_FAILED`, …).
- **Public endpoints:** `GET /actuator/health` only (status without details).
- **CORS:** only origins listed in `CORS_ALLOWED_ORIGINS`.

## Endpoints by Module

### Auth (`auth`)

| Method | Path | Requires | Description |
|---|---|---|---|
| `POST` | `/api/v1/auth/provision` | Valid token (no profile needed) | Creates the caller's `COMMUNITY_MEMBER` profile (`201`) or returns the existing profile unchanged (`200`). Body: optional `{fullName, phoneNumber}`; `fullName` required on first call. Any other field → `400 UNSUPPORTED_FIELDS` |
| `GET` | `/api/v1/auth/me` | Valid token (no profile needed) | Caller's profile `{userId, fullName, phoneNumber, role, active, createdAt}`, or `404 PROFILE_NOT_PROVISIONED` |

### Other modules

Incident, localization, routing, emergency-response, map-administration and path-report endpoints are not implemented yet. Each must declare its `PERM_*` permission and call `ResourceAccessPolicy` for record-level access.
