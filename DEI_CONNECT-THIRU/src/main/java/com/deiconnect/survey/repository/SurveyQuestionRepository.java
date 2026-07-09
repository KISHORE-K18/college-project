package com.deiconnect.survey.repository;

import com.deiconnect.survey.entity.SurveyQuestion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SurveyQuestionRepository extends JpaRepository<SurveyQuestion, Long> {

    List<SurveyQuestion> findBySurvey_IdOrderBySequenceOrderAsc(Long surveyId);
}
