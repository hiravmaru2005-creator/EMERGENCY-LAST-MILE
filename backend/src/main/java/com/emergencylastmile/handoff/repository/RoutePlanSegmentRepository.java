package com.emergencylastmile.handoff.repository;

import com.emergencylastmile.handoff.entity.RoutePlanSegment;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoutePlanSegmentRepository extends JpaRepository<RoutePlanSegment, UUID> {

    List<RoutePlanSegment> findByRoutePlan_IdOrderBySequenceNoAsc(UUID routePlanId);
}
