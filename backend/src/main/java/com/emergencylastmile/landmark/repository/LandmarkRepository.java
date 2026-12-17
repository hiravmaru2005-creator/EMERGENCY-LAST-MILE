package com.emergencylastmile.landmark.repository;

import com.emergencylastmile.landmark.entity.Landmark;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LandmarkRepository extends JpaRepository<Landmark, UUID> {

    List<Landmark> findByGraphVersion_IdAndActiveTrue(UUID graphVersionId);

    List<Landmark> findByGraphVersion_IdAndGraphNode_Id(UUID graphVersionId, UUID graphNodeId);
}
