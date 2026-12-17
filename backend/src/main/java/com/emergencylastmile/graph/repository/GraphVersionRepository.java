package com.emergencylastmile.graph.repository;

import com.emergencylastmile.graph.entity.GraphVersion;
import com.emergencylastmile.graph.entity.GraphVersionStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GraphVersionRepository extends JpaRepository<GraphVersion, UUID> {

    Optional<GraphVersion> findByStatus(GraphVersionStatus status);

    Optional<GraphVersion> findByVersionNumber(Integer versionNumber);
}
