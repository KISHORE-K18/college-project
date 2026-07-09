package com.deiconnect.diversity.repository;

import com.deiconnect.diversity.entity.DemographicProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DemographicProfileRepository extends JpaRepository<DemographicProfile, Long> {

    Optional<DemographicProfile> findByEmployee_Id(Long userId);

    boolean existsByEmployee_Id(Long userId);

    // --------------------------------------------------------------------------------------------
    // Guardrail C aggregation: ONLY consented profiles are counted. Joins to User for dept/grade
    // scope. Each returns rows of [groupValue, count]. Department/grade filters are optional (null).
    // --------------------------------------------------------------------------------------------

    @Query("select dp.gender, count(dp) from DemographicProfile dp join dp.employee u "
            + "where dp.consentStatus = com.deiconnect.diversity.enums.ConsentStatus.CONSENTED "
            + "and (:departmentId is null or u.departmentId = :departmentId) "
            + "and (:gradeId is null or u.gradeId = :gradeId) "
            + "group by dp.gender")
    List<Object[]> aggregateByGender(@Param("departmentId") Long departmentId,
                                     @Param("gradeId") Long gradeId);

    @Query("select dp.ethnicity, count(dp) from DemographicProfile dp join dp.employee u "
            + "where dp.consentStatus = com.deiconnect.diversity.enums.ConsentStatus.CONSENTED "
            + "and (:departmentId is null or u.departmentId = :departmentId) "
            + "and (:gradeId is null or u.gradeId = :gradeId) "
            + "group by dp.ethnicity")
    List<Object[]> aggregateByEthnicity(@Param("departmentId") Long departmentId,
                                        @Param("gradeId") Long gradeId);

    @Query("select dp.disability, count(dp) from DemographicProfile dp join dp.employee u "
            + "where dp.consentStatus = com.deiconnect.diversity.enums.ConsentStatus.CONSENTED "
            + "and (:departmentId is null or u.departmentId = :departmentId) "
            + "and (:gradeId is null or u.gradeId = :gradeId) "
            + "group by dp.disability")
    List<Object[]> aggregateByDisability(@Param("departmentId") Long departmentId,
                                         @Param("gradeId") Long gradeId);

    @Query("select dp.veteranStatus, count(dp) from DemographicProfile dp join dp.employee u "
            + "where dp.consentStatus = com.deiconnect.diversity.enums.ConsentStatus.CONSENTED "
            + "and (:departmentId is null or u.departmentId = :departmentId) "
            + "and (:gradeId is null or u.gradeId = :gradeId) "
            + "group by dp.veteranStatus")
    List<Object[]> aggregateByVeteran(@Param("departmentId") Long departmentId,
                                      @Param("gradeId") Long gradeId);
}
