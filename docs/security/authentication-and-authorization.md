# Authentication & Authorization (Phase 4A)

Canonical description of how the Spring Boot backend authenticates Supabase Auth users and authorizes the four application roles. Status as of 2026-12-18.

## 1. Layers and Responsibilities

| Layer | Owner | What it decides | Status |
|---|---|---|---|
| **Authentication** | Supabase Auth (sign-up, login, passwords, sessions) | Who the caller is. Issues ES256-signed access tokens | Supabase-managed |
| **Token verification** | Spring Security OAuth2 Resource Server (Nimbus) | Whether the bearer token is genuine and currently valid for this project | **Implemented** |
| **Application authorization** | Spring Security URL rules, `@PreAuthorize`, `ResourceAccessPolicy` | What the caller may do, based on `app_users.role` and record ownership/assignment | **Foundation implemented** (business endpoints not yet built) |
| **Database RLS** | PostgreSQL | Direct Supabase Data API (PostgREST) access | RLS enabled, **no policies** (default-deny). The backend connects as the table owner and bypasses RLS. Hardening is a later phase |

The backend never stores or handles Supabase passwords. Supabase JWT identity is **not** propagated into PostgreSQL: backend database access runs as one privileged role, so **application-level authorization is the only enforcement layer on the backend path**.

## 2. Request Flow

1. The user signs up or logs in through Supabase Auth (frontend, Supabase JS client).
2. The frontend sends the Supabase **access token** with every API request:
   `Authorization: Bearer <access_token>`. Tokens in query parameters or cookies are not accepted.
3. Spring Security verifies the token (section 3). Any failure returns JSON `401 INVALID_TOKEN`.
4. The verified `sub` claim (= `auth.users.id` = `app_users.user_id`) is used to load the trusted application profile from `app_users` **on every request**.
5. Authorities are derived from `app_users.role` and `is_active` (section 5). The role is never read from the token.
6. URL rules, method security and resource policies authorize the request. Failures return JSON `403`.

## 3. JWT Verification

Configured in `security/SupabaseJwtDecoderConfig.java`:

| Check | Rule |
|---|---|
| Signature | Verified with public keys fetched from `SUPABASE_JWKS_URI`, selected by `kid`. An unknown `kid` triggers a JWKS refresh, then rejection. Supports key rotation |
| Algorithm | **ES256 only.** RS256, HS256 (legacy shared secret) and `alg=none` are rejected, even when a matching key is published |
| `iss` | Must equal `SUPABASE_ISSUER_URI` exactly (`https://<project-ref>.supabase.co/auth/v1`) |
| `aud` | Must contain `SUPABASE_EXPECTED_AUDIENCE` (`authenticated` for Supabase user access tokens) |
| `exp` | Required; must not be expired (60 s clock skew) |
| `nbf` | Respected when present |
| `sub` | Required; must be a UUID |
| `is_anonymous` | Anonymous Supabase sessions (`true`) are rejected |

No signing keys, secrets or private keys exist in source code or configuration. JWKS fetches use 5 s connect/read timeouts.

**Supabase `role` claim:** Supabase access tokens contain `role: "authenticated"`. This is the Supabase/PostgreSQL API role, **not** an application role, and is ignored for authorization, as are `user_metadata` (user-editable), `app_metadata` and any other client-controllable claim.

### TEST Project Key (informational)

The TEST project (`EMERGENCY-LAST-MILE-TEST`) signs with an ECC P-256 key (ES256), current key ID `e82cda19-3deb-4898-b3d7-a01101b42d27`. The key ID is **not** configured anywhere: keys are always selected dynamically from the JWKS.

## 4. Environment Variables

| Variable | Required | Example (placeholder) |
|---|---|---|
| `SUPABASE_ISSUER_URI` | Yes. Startup fails without it | `https://<project-ref>.supabase.co/auth/v1` |
| `SUPABASE_JWKS_URI` | Yes. Startup fails without it | `https://<project-ref>.supabase.co/auth/v1/.well-known/jwks.json` |
| `SUPABASE_EXPECTED_AUDIENCE` | No (default `authenticated`) | `authenticated` |
| `CORS_ALLOWED_ORIGINS` | No (default: none) | `http://localhost:5173,https://<app>.vercel.app` |

Both URIs must be HTTPS (plain HTTP is accepted only for loopback hosts, e.g. the local Supabase CLI and tests). CORS origins must be exact origins: no wildcards, no paths. Use the TEST project's values for TEST and the production project's values only for production.

## 5. Application Roles and Permissions

One role per user (`app_users.role`, PostgreSQL enum `user_role`). Granted authorities:

| Profile state | Authorities | Can reach |
|---|---|---|
| Authenticated, **no `app_users` row** | none | `POST /api/v1/auth/provision`, `GET /api/v1/auth/me` only (others: `403 PROFILE_NOT_PROVISIONED`) |
| Provisioned, `is_active = FALSE` | `APP_PROFILE_PROVISIONED`, `APP_PROFILE_INACTIVE` | Auth endpoints only (others: `403 ACCOUNT_INACTIVE`) |
| Provisioned, active | `APP_PROFILE_PROVISIONED`, `ROLE_<role>`, `PERM_*`, plus `GROUP_EMERGENCY_RESPONSE_TEAM` for drivers/responders | Per the matrix below |

| Permission (`PERM_*`) | Community Member | Ambulance Driver | Medical Responder | Map Administrator |
|---|:-:|:-:|:-:|:-:|
| `INCIDENT_CREATE` | ✅ | | | |
| `INCIDENT_READ_OWN` | ✅ | | | |
| `PATH_REPORT_SUBMIT` | ✅ | | | |
| `EMERGENCY_RESPONSE_READ_ASSIGNED` | | ✅ | ✅ | |
| `ROUTE_VEHICLE_READ_ASSIGNED` | | ✅ | | |
| `RESPONSE_STATUS_UPDATE_VEHICLE_LEG` | | ✅ | | |
| `ROUTE_PEDESTRIAN_READ_ASSIGNED` | | | ✅ | |
| `RESPONSE_STATUS_UPDATE_PEDESTRIAN_LEG` | | | ✅ | |
| `INCIDENT_READ_ALL` | | | | ✅ |
| `EMERGENCY_RESPONSE_READ_ALL` | | | | ✅ |
| `MAP_ADMINISTER` | | | | ✅ |
| `PATH_REPORT_VERIFY` | | | | ✅ |
| `HANDOFF_APPROVE` | | | | ✅ |
| `GRAPH_VERSION_PUBLISH` | | | | ✅ |
| `EMERGENCY_RESPONSE_CREATE` | | | | ✅ |
| `EMERGENCY_TEAM_ASSIGN` | | | | ✅ |
| `ROUTE_PLANNING_INITIATE` | | | | ✅ |

The Map Administrator handles emergency-response creation, crew assignment and route initiation in V1. There is no Dispatcher role. The Emergency Response Team is two distinct subroles sharing `GROUP_EMERGENCY_RESPONSE_TEAM`; their operational permissions do not overlap.

### Ownership and Assignment (`security/ResourceAccessPolicy.java`)

A permission alone never grants access to someone else's record. Services must call these checks:

- **Incidents:** readable by the reporter (`incidents.reported_by`) or a Map Administrator.
- **Emergency responses:** readable by the assigned driver (`ambulance_driver_id`, role `AMBULANCE_DRIVER`), the assigned responder (`medical_responder_id`, role `MEDICAL_RESPONDER`), or a Map Administrator.
- **Vehicle route:** assigned driver or Map Administrator. **Pedestrian route and landmarks:** assigned responder or Map Administrator.
- **Status updates:** `EN_ROUTE_VEHICLE`, `AT_HANDOFF` → assigned driver only. `EN_ROUTE_PEDESTRIAN`, `ON_SCENE`, `COMPLETED` → assigned responder only. `ASSIGNED`, `CANCELLED` → Map Administrator only. `COMPLETED`/`CANCELLED` responses cannot be changed.
- Identity is always the verified token subject compared with the stored owner/assignee, so changing a UUID in a URL or body cannot grant access.

## 6. Provisioning Workflow

`POST /api/v1/auth/provision` (valid token required, no role required):

```http
POST /api/v1/auth/provision
Authorization: Bearer <supabase access token>
Content-Type: application/json

{ "fullName": "Asha Patel", "phoneNumber": "+91 98200 00000" }
```

- No profile exists → creates one with role **`COMMUNITY_MEMBER`** → `201 Created`.
- Profile exists → returns it **unchanged** (any role, body ignored) → `200 OK`.
- The identity is only the token `sub`. Fields other than `fullName`/`phoneNumber` (e.g. `role`, `userId`, `user_id`, `id`, `sub`) → `400 UNSUPPORTED_FIELDS`. Nothing is applied.
- `fullName` is required to create a profile (`400 FULL_NAME_REQUIRED`). Validation errors → `400 VALIDATION_FAILED`.
- If the `sub` has no `auth.users` row → `403 AUTH_USER_NOT_FOUND`.
- Idempotent and race-safe: `INSERT … ON CONFLICT (user_id) DO NOTHING` on the primary key with the role as a SQL literal.

`GET /api/v1/auth/me` returns the caller's profile (`userId`, `fullName`, `phoneNumber`, `role`, `active`, `createdAt`) or `404 PROFILE_NOT_PROVISIONED`.

**Frontend sequence after every login:** call `GET /api/v1/auth/me`. On `404 PROFILE_NOT_PROVISIONED`, call `POST /api/v1/auth/provision` with the user's name.

## 7. Administrator Provisioning (TEST, manual and auditable)

There is no API for creating administrators or changing roles, and users can never change their own role. The first `MAP_ADMINISTRATOR` (and any driver/responder role in V1) is assigned by a database owner. **Run only against `EMERGENCY-LAST-MILE-TEST`, and confirm the project name in the Supabase dashboard before opening the SQL editor.**

1. **The person signs up through Supabase Auth** and logs in once through the app (or calls `POST /api/v1/auth/provision`), creating a `COMMUNITY_MEMBER` profile.
2. **Confirm the Auth user exists and is the intended person** (expect exactly one row):
   ```sql
   SELECT id, email, created_at, email_confirmed_at, last_sign_in_at
   FROM auth.users
   WHERE email = '<intended-admin-email>';
   ```
3. **Confirm the application profile:**
   ```sql
   SELECT user_id, full_name, role, is_active, created_at
   FROM public.app_users
   WHERE user_id = '<uuid-from-step-2>';
   ```
4. **Promote with a guarded, explicit transaction** (expect `UPDATE 1`, otherwise `ROLLBACK`):
   ```sql
   BEGIN;
   UPDATE public.app_users
   SET role = 'MAP_ADMINISTRATOR', updated_at = NOW()
   WHERE user_id = '<uuid-from-step-2>'
     AND role = 'COMMUNITY_MEMBER'
     AND is_active = TRUE;
   SELECT user_id, role, is_active, updated_at FROM public.app_users WHERE user_id = '<uuid-from-step-2>';
   COMMIT;  -- or ROLLBACK if the result is not exactly as intended
   ```
5. **Record the change** (date, operator, target UUID, old → new role, reason, approver) in the project change log. No role-audit table exists yet (see section 9).
6. The new role takes effect on the user's **next request**, because roles are loaded from the database each time. No re-login is needed. Deactivate with `UPDATE public.app_users SET is_active = FALSE, updated_at = NOW() WHERE user_id = '…';`.

Never: make the first registered user an administrator, expose an admin-creation endpoint, or set roles through Supabase `user_metadata`.

## 8. Error Format

All security and API errors use one JSON shape:

```json
{ "timestamp": "2026-12-18T10:00:00Z", "status": 403, "error": "Forbidden",
  "code": "PROFILE_NOT_PROVISIONED", "message": "...", "path": "/api/v1/..." }
```

| Status | Codes |
|---|---|
| 401 | `AUTHENTICATION_REQUIRED` (no bearer token), `INVALID_TOKEN` (any verification failure, with header `WWW-Authenticate: Bearer error="invalid_token"`) |
| 403 | `PROFILE_NOT_PROVISIONED`, `ACCOUNT_INACTIVE`, `ACCESS_DENIED`, `AUTH_USER_NOT_FOUND` |
| 400 | `UNSUPPORTED_FIELDS`, `FULL_NAME_REQUIRED`, `VALIDATION_FAILED`, `MALFORMED_REQUEST` |
| 404 | `PROFILE_NOT_PROVISIONED` (`GET /api/v1/auth/me`) |

## 9. Other Controls and Current Limitations

- **Stateless:** no HTTP session, no cookies. CSRF is disabled because authentication is header-only. Re-enable it if cookie authentication is ever introduced.
- **Endpoint exposure:** only `GET /actuator/health` is public (no details). All other actuator endpoints and unmapped paths are denied.
- **CORS:** only configured exact origins, headers `Authorization`/`Content-Type`, no credentials.

**Limitations (not yet addressed):**

- No business endpoints exist yet. `ResourceAccessPolicy` must be called by each future incident/response/route service, which is a review requirement for every new endpoint.
- Status-transition ordering (e.g. `AT_HANDOFF` before `EN_ROUTE_PEDESTRIAN`) is not enforced yet. Only who may set which status is.
- No role-change audit table, and role assignment is a manual SQL operation.
- Database hardening is pending: the runtime connection uses the privileged table-owner role, `anon`/`authenticated` grants are not revoked, there are no RLS policies, and `flyway_schema_history` is unprotected.
- No rate limiting on provisioning or future incident creation.
- An access token remains cryptographically valid until `exp` after logout, but role and active status are re-read on every request.
- Live PostgreSQL provisioning tests (`PostgresUserProvisioningIntegrationTest`) run only with `RUN_POSTGRES_INTEGRATION_TESTS=true` against TEST.

## 10. Tests

| Test class | Covers |
|---|---|
| `SupabaseJwtValidationTest` | End-to-end token handling over HTTP: valid ES256, rotation via `kid`, invalid signature, tampering, unknown `kid`, RS256/HS256/`none`, issuer, audience, expiry, `nbf`, `exp`/`sub` required, anonymous sessions, malformed tokens, no token, non-Bearer and query-parameter tokens |
| `SupabaseJwtDecoderTest` | Each rejection pinned to its specific verification rule |
| `AuthProvisioningEndpointTest` | Provisioning: new → `COMMUNITY_MEMBER`, existing role unchanged, idempotency, role/identity fields rejected, JWT role claims ignored, `/me`, unprovisioned access blocked |
| `UserProvisioningServiceTest` | 32-thread concurrent provisioning, FK mapping, SQL contract (role literal, `ON CONFLICT`) |
| `RoleAuthorizationTest` | Full 4-role × 17-permission matrix, subrole separation, admin-only operations, inactive users, spoofed claims, live role changes, actuator/unmapped denial, no sessions, CORS |
| `ResourceAccessPolicyTest` | Ownership and assignment, subrole/column mismatch, status legs, terminal states |
| `SecurityPropertiesTest` | Fail-fast configuration validation |
| `PostgresUserProvisioningIntegrationTest` (live, gated) | Real `ON CONFLICT` under concurrent transactions, role preservation, `auth.users` FK, cleanup |

Tests use freshly generated key pairs served from a loopback JWKS server. No Supabase keys or secrets are needed.

```powershell
# From backend/ (offline-capable once dependencies are cached)
.\mvnw.cmd clean test

# Additionally run the live TEST-database tests (TEST credentials set as in the Phase 3F procedure)
$env:RUN_POSTGRES_INTEGRATION_TESTS = 'true'
.\mvnw.cmd clean test
```
