# Functional Requirements

## Actors

V1 has three approved actor categories, represented by four application roles (one role per user, stored in `app_users.role`):

| Actor | Application role | V1 responsibilities |
|---|---|---|
| Community Member | `COMMUNITY_MEMBER` | Onboard through self-provisioning; create incidents; view own incident information; submit path reports |
| Emergency Response Team: Ambulance Driver | `AMBULANCE_DRIVER` | View assigned emergency responses and assigned vehicle routes; update vehicle-leg statuses (`EN_ROUTE_VEHICLE`, `AT_HANDOFF`) |
| Emergency Response Team: Medical Responder / Paramedic | `MEDICAL_RESPONDER` | View assigned emergency responses, assigned pedestrian routes and landmarks; update pedestrian-leg statuses (`EN_ROUTE_PEDESTRIAN`, `ON_SCENE`, `COMPLETED`) |
| Map Administrator | `MAP_ADMINISTRATOR` | Map administration; verify path reports; approve handoff points; publish graph versions; create emergency responses; assign drivers and responders; initiate route planning; cancel responses |

- There is no separate Dispatcher role in V1. The Map Administrator performs dispatch functions.
- Drivers and responders cannot assign teams, and cannot perform each other's leg-specific operations.
- All new accounts start as `COMMUNITY_MEMBER`. Other roles are assigned only through the controlled administrator procedure.
- Enforcement details: [authentication-and-authorization.md](../security/authentication-and-authorization.md).

## Core Workflows
