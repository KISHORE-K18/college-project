package com.deiconnect.survey.repository;

import com.deiconnect.survey.entity.InclusionSurvey;
import com.deiconnect.survey.enums.SurveyStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InclusionSurveyRepository extends JpaRepository<InclusionSurvey, Long> {

    Page<InclusionSurvey> findByStatus(SurveyStatus status, Pageable pageable);
}
