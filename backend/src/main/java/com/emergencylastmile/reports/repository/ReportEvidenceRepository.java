package com.emergencylastmile.reports.repository;

import com.emergencylastmile.reports.entity.ReportEvidence;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportEvidenceRepository extends JpaRepository<ReportEvidence, UUID> {

    List<ReportEvidence> findByPathReport_Id(UUID pathReportId);
}
