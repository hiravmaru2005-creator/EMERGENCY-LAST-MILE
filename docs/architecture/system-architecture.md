# System Architecture

## Overview

Multi-Modal Localization & Topological Routing for Last-Mile Emergency Services in Informal Settlements (pilot geography: Dharavi, Mumbai, Maharashtra, India).

## Modular Monolith Structure

- **Backend (`backend/`):** Java 21, Spring Boot 3.4.3 modular monolith using Maven Wrapper, Spring Web, Spring Data JPA, Hibernate Spatial (JTS `SRID 4326`), Flyway, Spring Security (OAuth2 Resource Server), Bean Validation, and Actuator (health only).
- **Frontend (`frontend/`):** React 18, TypeScript, Vite, React Router, Leaflet, React Leaflet, and Axios.
- **Database & Auth:** Supabase PostgreSQL + PostGIS (installed in the `extensions` schema) and Supabase Auth.

## Security & Deployment Topology

- **Request Flow:** `React (Vercel) -> Spring Boot REST API (Render) -> Supabase PostgreSQL (Port 5432 / Session Pooler)`.
- **Authentication (implemented, Phase 4A):** Spring Security OAuth2 Resource Server verifies Supabase Auth access tokens (ES256 via JWKS, issuer, audience `authenticated`, expiry, UUID `sub`). The stateless API accepts only `Authorization: Bearer` tokens.
- **Authorization (foundation implemented):** Application roles (`COMMUNITY_MEMBER`, `AMBULANCE_DRIVER`, `MEDICAL_RESPONDER`, `MAP_ADMINISTRATOR`) are loaded from `app_users` on every request, never from token claims, and mapped to `PERM_*` authorities. Ownership and assignment are checked by `ResourceAccessPolicy`. See [authentication-and-authorization.md](../security/authentication-and-authorization.md).
- **Row Level Security:** Enabled on all 14 `public` tables with no policies (default-deny for PostgREST `anon`/`authenticated`). Spring Boot connects as the privileged table-owner role, which bypasses RLS, so backend authorization is the only enforcement layer on the API path. Runtime-role separation and grant/RLS hardening are pending.
- **Credentials:** PostgreSQL credentials and Supabase `service_role` keys are stored strictly in backend environment variables (`backend/.env.example` documents required variables) and are never exposed to `frontend/`.
