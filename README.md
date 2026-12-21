# Multi-Modal Localization & Topological Routing for Last-Mile Emergency Services in Informal Settlements

**Emergency Last-Mile Routing System** — Initial pilot geography: Dharavi, Mumbai, Maharashtra, India.

## Overview

This repository contains the modular-monolith backend, React + TypeScript map frontend, spatial data assets, and technical documentation for planning last-mile emergency routes across vehicle-accessible roads, verified handoff points, and pedestrian lanes in dense informal settlements.

## Repository Layout

See [PROJECT_STRUCTURE.md](PROJECT_STRUCTURE.md) for the complete directory layout and module responsibilities.

- `backend/` — Java 21 / Spring Boot 3.4.3 modular monolith (Maven Wrapper, Flyway `V1`–`V8`, Hibernate Spatial)
- `frontend/` — React 18 + TypeScript + Vite + Leaflet web application
- `docs/` — Architecture, requirements, algorithms, database ([schema-overview.md](docs/database/schema-overview.md), [er-diagram.md](docs/database/er-diagram.md)), security ([authentication-and-authorization.md](docs/security/authentication-and-authorization.md)), API, and decision records
- `data/` — Raw, processed, seed, and validation spatial datasets
- `scripts/` — Data validation and utility scripts

## Backend Configuration

1. Copy `backend/.env.example` to a local untracked `.env` (never commit secrets or expose `service_role` keys to `frontend/`).
2. Use a direct/session Supabase PostgreSQL connection on port `5432` (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`) so Flyway and `SET search_path TO public, extensions` execute cleanly.
3. Set the Supabase Auth verification variables `SUPABASE_ISSUER_URI` and `SUPABASE_JWKS_URI` (required, or startup fails), plus optional `SUPABASE_EXPECTED_AUDIENCE` and `CORS_ALLOWED_ORIGINS`. See [authentication-and-authorization.md](docs/security/authentication-and-authorization.md).
4. Run offline unit, security and migration SQL verification tests from `backend/` using `.\mvnw.cmd clean test` (live PostgreSQL integration tests require `RUN_POSTGRES_INTEGRATION_TESTS=true` against the TEST project).
