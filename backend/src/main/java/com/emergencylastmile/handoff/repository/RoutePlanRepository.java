package com.emergencylastmile.handoff.repository;

import com.emergencylastmile.handoff.entity.RoutePlan;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoutePlanRepository extends JpaRepository<RoutePlan, UUID> {

    List<RoutePlan> findByIncident_IdOrderByCreatedAtDesc(UUID incidentId);
}
