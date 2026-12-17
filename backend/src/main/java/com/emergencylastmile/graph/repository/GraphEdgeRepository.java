package com.emergencylastmile.graph.repository;

import com.emergencylastmile.graph.entity.EdgeStatus;
import com.emergencylastmile.graph.entity.GraphEdge;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GraphEdgeRepository extends JpaRepository<GraphEdge, UUID> {

    List<GraphEdge> findByGraphVersion_Id(UUID graphVersionId);

    List<GraphEdge> findByGraphVersion_IdAndStatus(UUID graphVersionId, EdgeStatus status);

    Optional<GraphEdge> findByGraphVersion_IdAndEdgeCode(UUID graphVersionId, String edgeCode);
}
