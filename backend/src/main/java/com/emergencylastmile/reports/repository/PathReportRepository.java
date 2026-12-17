package com.emergencylastmile.reports.repository;

import com.emergencylastmile.reports.entity.PathReport;
import com.emergencylastmile.reports.entity.PathReportStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PathReportRepository extends JpaRepository<PathReport, UUID> {

    List<PathReport> findByStatusOrderByCreatedAtDesc(PathReportStatus status);

    List<PathReport> findByGraphVersion_IdAndStatus(UUID graphVersionId, PathReportStatus status);
}
