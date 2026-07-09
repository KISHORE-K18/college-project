package com.deiconnect.diversity.repository;

import com.deiconnect.diversity.entity.RepresentationSnapshot;
import com.deiconnect.diversity.enums.DemographicDimension;
import com.deiconnect.diversity.enums.SnapshotStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RepresentationSnapshotRepository extends JpaRepository<RepresentationSnapshot, Long> {

    /** Filtered, paginated search. All filters optional (null = no constraint on that axis). */
    @Query("select s from RepresentationSnapshot s where "
            + "(:dimension is null or s.dimension = :dimension) and "
            + "(:departmentId is null or s.departmentId = :departmentId) and "
            + "(:gradeId is null or s.gradeId = :gradeId) and "
            + "(:status is null or s.status = :status)")
    Page<RepresentationSnapshot> search(@Param("dimension") DemographicDimension dimension,
                                        @Param("departmentId") Long departmentId,
                                        @Param("gradeId") Long gradeId,
                                        @Param("status") SnapshotStatus status,
                                        Pageable pageable);
}
