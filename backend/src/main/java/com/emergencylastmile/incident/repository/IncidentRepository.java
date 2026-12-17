package com.emergencylastmile.incident.repository;

import com.emergencylastmile.incident.entity.Incident;
import com.emergencylastmile.incident.entity.IncidentStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IncidentRepository extends JpaRepository<Incident, UUID> {

    List<Incident> findByStatusOrderByReportedAtDesc(IncidentStatus status);
}
