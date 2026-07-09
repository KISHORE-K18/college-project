package com.deiconnect.survey.repository;

import com.deiconnect.survey.entity.SurveyResponseSummary;
import com.deiconnect.survey.enums.SummaryScope;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface SurveyResponseSummaryRepository extends JpaRepository<SurveyResponseSummary, Long> {

    Optional<SurveyResponseSummary> findBySurvey_IdAndScopeAndScopeValue(
            Long surveyId, SummaryScope scope, String scopeValue);

    Page<SurveyResponseSummary> findBySurvey_Id(Long surveyId, Pageable pageable);

    
    @Query("select avg(s.inclusionIndex) from SurveyResponseSummary s "
            + "where s.status = com.deiconnect.survey.enums.SummaryStatus.PUBLISHED")
    Double avgPublishedInclusionIndex();
}
