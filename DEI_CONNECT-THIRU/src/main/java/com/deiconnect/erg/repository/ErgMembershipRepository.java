package com.deiconnect.erg.repository;

import com.deiconnect.erg.entity.ERGMembership;
import com.deiconnect.erg.enums.MembershipStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface ErgMembershipRepository extends JpaRepository<ERGMembership, Long> {

    Optional<ERGMembership> findByErg_IdAndEmployee_Id(Long ergId, Long employeeUserId);

    Page<ERGMembership> findByErg_Id(Long ergId, Pageable pageable);

    Page<ERGMembership> findByEmployee_Id(Long employeeUserId, Pageable pageable);

   
    int countByErg_IdAndStatus(Long ergId, MembershipStatus status);

   
    @Query("select count(distinct m.employee.id) from ERGMembership m "
            + "where m.status = com.deiconnect.erg.enums.MembershipStatus.ACTIVE")
    long countDistinctActiveMembers();
}
