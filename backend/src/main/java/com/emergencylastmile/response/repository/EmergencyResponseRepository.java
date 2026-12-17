package com.emergencylastmile.response.repository;

import com.emergencylastmile.response.entity.EmergencyResponse;
import com.emergencylastmile.response.entity.EmergencyResponseStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmergencyResponseRepository extends JpaRepository<EmergencyResponse, UUID> {

    List<EmergencyResponse> findByIncident_Id(UUID incidentId);

    List<EmergencyResponse> findByStatus(EmergencyResponseStatus status);
}
