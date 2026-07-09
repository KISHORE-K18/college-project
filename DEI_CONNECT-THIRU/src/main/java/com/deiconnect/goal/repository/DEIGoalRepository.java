package com.deiconnect.goal.repository;

import com.deiconnect.goal.entity.DEIGoal;
import com.deiconnect.goal.enums.GoalDimension;
import com.deiconnect.goal.enums.GoalStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DEIGoalRepository extends JpaRepository<DEIGoal, Long> {

    @Query("select g from DEIGoal g where "
            + "(:dimension is null or g.dimension = :dimension) and "
            + "(:status is null or g.status = :status) and "
            + "(:ownerId is null or g.owner.id = :ownerId)")
    Page<DEIGoal> search(@Param("dimension") GoalDimension dimension,
                         @Param("status") GoalStatus status,
                         @Param("ownerId") Long ownerId,
                         Pageable pageable);

 
    long countByStatus(GoalStatus status);
}
