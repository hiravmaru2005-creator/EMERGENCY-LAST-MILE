# Project Structure

```text
MULTI MODEL LOCALIZATION/
├── backend/                  # Spring Boot 3.x (Java 21) modular monolith
│   ├── src/main/java/com/emergencylastmile/
│   │   ├── admin/            # Report verification, rejection, approved graph updates
│   │   ├── auth/             # Application-profile provisioning (/api/v1/auth/provision, /me)
│   │   ├── common/           # Shared exceptions, response wrappers, validation utilities
│   │   ├── config/           # Application and infrastructure configuration
│   │   ├── graph/            # Nodes, edges, connectivity, accessibility, validation
│   │   ├── handoff/          # Candidate eligibility, handoff cost, tie-breaking
│   │   ├── incident/         # Emergency request creation and incident lifecycle
│   │   ├── landmark/         # Landmark data and navigation instructions
│   │   ├── localization/     # Landmark selection, map-pin confirmation, graph snapping
│   │   ├── pedestrian/       # Pedestrian routing and accessibility rules
│   │   ├── reports/          # Blocked paths, dead ends, accessibility reports
│   │   ├── response/         # Emergency response assignment and status tracking
│   │   ├── security/         # Supabase JWT verification, roles/permissions, access policies
│   │   └── vehicle/          # Vehicle profiles and vehicle-accessible routing
│   └── src/main/resources/
│       └── db/migration/     # Flyway PostgreSQL/PostGIS migrations
├── frontend/                 # React + TypeScript + Vite + Leaflet application
│   └── src/
│       ├── app/              # Application routes and providers
│       ├── components/       # Reusable UI, layout, forms, feedback components
│       ├── features/         # Feature modules aligned with emergency workflows
│       ├── maps/             # Leaflet map components, layers, controls, utilities
│       ├── pages/            # Route-level pages (home, emergency, response, map, admin)
│       └── services/         # Backend API client and external routing integrations
├── docs/                     # Architecture, requirements, algorithms, database, API, ADRs
├── data/                     # Raw, processed, seed, and validation datasets
└── scripts/                  # Supporting data and automation scripts
```
