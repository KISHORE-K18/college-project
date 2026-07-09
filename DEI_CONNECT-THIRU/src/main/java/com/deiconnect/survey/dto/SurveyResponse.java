package com.deiconnect.survey.dto;

import com.deiconnect.survey.enums.SurveyStatus;
import com.deiconnect.survey.enums.SurveyType;

import java.time.LocalDate;
import java.util.List;


public record SurveyResponse(
        Long surveyId,
        String surveyName,
        SurveyType surveyType,
        LocalDate launchDate,
        LocalDate closeDate,
        String targetAudience,
        Boolean anonymised,
        Integer minResponseThreshold,
        SurveyStatus status,
        List<QuestionResponse> questions
) {
}
