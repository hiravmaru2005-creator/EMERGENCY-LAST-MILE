# Routing & Handoff Algorithms (Locked V1 Model)

## Internal Settlement Routing Objective

$$T_{\text{internal}} = T_{\text{vehicle}} + T_{\text{handoff}} + T_{\text{walk}}$$

External Mumbai city approach routing (`city_approach_time_s`, `city_approach_distance_m`, `city_approach_geometry`) is computed by an external routing provider and stored separately from internal settlement routing totals (`settlement_total_time_s`, `settlement_total_distance_m`).

## Vehicle Routing

- **Eligibility rules:** `status = OPEN`, `vehicle_allowed = TRUE`, `min_width_m IS NOT NULL`, `min_width_m >= vehicle.widthMeters`, and valid `directionality` (`BIDIRECTIONAL`, `FORWARD_ONLY`, `REVERSE_ONLY`). Unknown `min_width_m` excludes the edge from vehicle routing.
- **Default internal speed:** `5.50 m/s` (`vehicle_profiles.default_speed_mps`).
- **Objective:** Minimum-distance feasible vehicle route.

## Handoff Selection & Delay Model

- **Eligibility:** `is_handoff_allowed = TRUE`, `handoff_verification_status = VERIFIED`, verified by an administrator with timestamp, and (`verified_road_width_m >= 3.50` OR `has_verified_junction_shoulder = TRUE`), plus topological vehicle reachability from start and pedestrian reachability to incident.
- **Delay formula:** `T_handoff = 90 + (high_congestion ? 30 : 0)` (`90s` base, `+30s` when `high_congestion = TRUE`).

## Pedestrian Routing & Cost Classification

- **Eligibility rules:** `status = OPEN`, `pedestrian_allowed = TRUE`, and valid `directionality`. Unknown `width_m` is permitted.
- **Cost classification (steps take priority over width):**
  1. `has_steps = TRUE`: speed `0.45 m/s`, obstacle penalty `20 s`.
  2. Tight alley or unknown width (`width_m < 1.50` OR `width_m IS NULL`): speed `0.65 m/s`, obstacle penalty `10 s`.
  3. Standard lane (`width_m >= 1.50`): speed `1.10 m/s`, obstacle penalty `0 s`.
- **Objective:** Minimum estimated travel time.
