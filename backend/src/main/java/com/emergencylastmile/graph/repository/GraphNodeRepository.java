package com.emergencylastmile.graph.repository;

import com.emergencylastmile.common.entity.VerificationStatus;
import com.emergencylastmile.graph.entity.GraphNode;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GraphNodeRepository extends JpaRepository<GraphNode, UUID> {

    List<GraphNode> findByGraphVersion_Id(UUID graphVersionId);

    Optional<GraphNode> findByGraphVersion_IdAndNodeCode(UUID graphVersionId, String nodeCode);

    List<GraphNode> findByGraphVersion_IdAndHandoffAllowedTrueAndHandoffVerificationStatus(
            UUID graphVersionId, VerificationStatus verificationStatus);
}
