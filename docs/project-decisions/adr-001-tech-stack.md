# ADR-001: Technology Stack & V1 Database Decisions

## Status

Accepted (V1 Database Schema Reconciled)

## Context

Emergency routing in dense informal settlements such as Dharavi requires separate vehicle clearance vs. pedestrian width modeling, immutable versioned topology graphs, administrator-verified handoff points, and strict separation between external city approaches and internal settlement routing.

## Decision

- **Backend:** Java 21, Spring Boot 3.4.3, Spring Web, Spring Data JPA, Hibernate Spatial (`jts-core` SRID 4326), Flyway (`V1`–`V8`).
- **Database:** Supabase PostgreSQL with PostGIS in the `extensions` schema (`ddl-auto: validate`).
- **Security:** Default-deny RLS on all 14 `public` tables. Spring Boot (Spring Security OAuth2 Resource Server) verifies Supabase ES256 access tokens via JWKS and enforces application roles (`COMMUNITY_MEMBER`, `AMBULANCE_DRIVER`, `MEDICAL_RESPONDER`, `MAP_ADMINISTRATOR`) loaded from `app_users`, never from token claims (implemented in Phase 4A).
- **Routing Implementation:** Custom Java Dijkstra and handoff selection in the modular monolith (no pgRouting for V1).

## Consequences

- `graph_edges` maintains separate `min_width_m` (vehicle clearance) and `width_m` (pedestrian width) alongside `has_steps`, `vehicle_allowed`, `pedestrian_allowed`, and `directionality` (`BIDIRECTIONAL`, `FORWARD_ONLY`, `REVERSE_ONLY`).
- `route_plans` isolates internal settlement totals from optional external city-approach fields.
- Published (`ACTIVE`/`ARCHIVED`) graph versions are immutable at the PostgreSQL trigger level; verified `path_reports` are applied via new `DRAFT` graph versions.
