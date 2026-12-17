package com.emergencylastmile.vehicle.repository;

import com.emergencylastmile.vehicle.entity.VehicleProfile;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VehicleProfileRepository extends JpaRepository<VehicleProfile, UUID> {

    Optional<VehicleProfile> findByName(String name);

    List<VehicleProfile> findByActiveTrue();
}
