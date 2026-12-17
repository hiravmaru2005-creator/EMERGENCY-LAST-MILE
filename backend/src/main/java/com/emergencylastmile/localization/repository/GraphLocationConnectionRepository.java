package com.emergencylastmile.localization.repository;

import com.emergencylastmile.localization.entity.AccessMode;
import com.emergencylastmile.localization.entity.GraphLocationConnection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GraphLocationConnectionRepository extends JpaRepository<GraphLocationConnection, UUID> {

    List<GraphLocationConnection> findByIncident_Id(UUID incidentId);

    List<GraphLocationConnection> findByIncident_IdAndAccessMode(UUID incidentId, AccessMode accessMode);
}
