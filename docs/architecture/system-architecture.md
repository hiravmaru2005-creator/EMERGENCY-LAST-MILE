# System Architecture

## Overview

Multi-Modal Localization & Topological Routing for Last-Mile Emergency Services in Informal Settlements (pilot geography: Dharavi, Mumbai, Maharashtra, India).

## Modular Monolith Structure

- **Backend (`backend/`):** Java 21, Spring Boot 3.4.3 modular monolith using Maven Wrapper, Spring Web, Spring Data JPA, Hibernate Spatial (JTS `SRID 4326`), and Flyway.
- **Frontend (`frontend/`):** React 18, TypeScript, Vite, React Router, Leaflet, React Leaflet, and Axios.
- **Database & Auth:** Supabase PostgreSQL + PostGIS (installed in the `extensions` schema) and Supabase Auth.

## Security & Deployment Topology

- **Request Flow:** `React (Vercel) -> Spring Boot REST API (Render) -> Supabase PostgreSQL (Port 5432 / Session Pooler)`.
- **Row Level Security:** Enabled on all 14 `public` tables with default-deny for PostgREST (`anon`/`authenticated`). Spring Boot connects via a privileged database role and independently verifies Supabase Auth JWTs and application roles (`COMMUNITY_MEMBER`, `AMBULANCE_DRIVER`, `MEDICAL_RESPONDER`, `MAP_ADMINISTRATOR`).
- **Credentials:** PostgreSQL credentials and Supabase `service_role` keys are stored strictly in backend environment variables (`backend/.env.example` documents required variables) and are never exposed to `frontend/`.
