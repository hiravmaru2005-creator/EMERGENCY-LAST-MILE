# Entity-Relationship Diagram (V1)

```mermaid
erDiagram
    auth_users ||--o| app_users : "1:1 identity"
    app_users ||--o{ graph_versions : "creates / publishes"
    app_users ||--o{ graph_nodes : "verifies handoff"
    app_users ||--o{ graph_edges : "verifies edge"
    app_users ||--o{ landmarks : "verifies landmark"
    app_users ||--o{ incidents : "reports / confirms pin"
    app_users ||--o{ graph_location_connections : "confirms snap"
    app_users ||--o{ route_plans : "plans"
    app_users ||--o{ emergency_responses : "driver / responder"
    app_users ||--o{ path_reports : "reports / reviews"
    app_users ||--o{ report_evidence : "uploads"

    graph_versions ||--o{ graph_nodes : "contains"
    graph_versions ||--o{ graph_edges : "contains"
    graph_versions ||--o{ landmarks : "contains"
    graph_versions ||--o{ graph_location_connections : "localizes against"
    graph_versions ||--o{ route_plans : "routed on"
    graph_versions ||--o{ path_reports : "reported against"

    graph_nodes ||--o{ graph_edges : "source / target (same version)"
    graph_nodes ||--o{ landmarks : "anchored at (same version)"
    graph_nodes ||--o{ graph_location_connections : "snaps to node (same version)"
    graph_nodes ||--o{ route_plans : "selected handoff (same version)"
    graph_nodes ||--o{ route_handoff_candidates : "evaluated candidate (same version)"
    graph_nodes ||--o{ route_plan_segments : "from / to node (same version)"
    graph_nodes ||--o{ path_reports : "targets node (same version)"

    graph_edges ||--o{ graph_location_connections : "snaps to edge (same version)"
    graph_edges ||--o{ route_plan_segments : "traverses edge (same version)"
    graph_edges ||--o{ path_reports : "targets edge (same version)"

    landmarks ||--o{ incidents : "nearest landmark"
    landmarks ||--o{ route_plan_segments : "navigation reference (same version)"

    incidents ||--o{ graph_location_connections : "localized positions"
    incidents ||--o{ route_plans : "planned routes"
    incidents ||--o{ emergency_responses : "dispatched responses"

    vehicle_profiles ||--o{ route_plans : "constrains routing"
    vehicle_profiles ||--o{ emergency_responses : "assigned vehicle"

    graph_location_connections ||--o{ route_plans : "start & incident connections (same version)"

    route_plans ||--o{ route_handoff_candidates : "evaluates candidates (same version)"
    route_plans ||--o{ route_plan_segments : "ordered route legs (same version)"
    route_plans ||--o{ emergency_responses : "active route (same incident)"

    path_reports ||--o{ report_evidence : "has evidence"
```
