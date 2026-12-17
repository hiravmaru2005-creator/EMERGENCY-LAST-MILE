package com.emergencylastmile.handoff.repository;

import com.emergencylastmile.handoff.entity.RouteHandoffCandidate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RouteHandoffCandidateRepository extends JpaRepository<RouteHandoffCandidate, UUID> {

    List<RouteHandoffCandidate> findByRoutePlan_IdOrderByCandidateRankAsc(UUID routePlanId);

    Optional<RouteHandoffCandidate> findByRoutePlan_IdAndSelectedTrue(UUID routePlanId);
}
