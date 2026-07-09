package com.deiconnect.survey.mapper;

import com.deiconnect.survey.dto.QuestionResponse;
import com.deiconnect.survey.dto.SurveyResponse;
import com.deiconnect.survey.entity.InclusionSurvey;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class SurveyMapper {

    private final SurveyQuestionMapper questionMapper;

   
    public SurveyResponse toResponseWithQuestions(InclusionSurvey survey) {
        List<QuestionResponse> questions = survey.getQuestions().stream()
                .map(questionMapper::toResponse)
                .toList();
        return build(survey, questions);
    }

    
    public SurveyResponse toResponse(InclusionSurvey survey) {
        return build(survey, null);
    }

    private SurveyResponse build(InclusionSurvey survey, List<QuestionResponse> questions) {
        return new SurveyResponse(
                survey.getId(),
                survey.getSurveyName(),
                survey.getSurveyType(),
                survey.getLaunchDate(),
                survey.getCloseDate(),
                survey.getTargetAudience(),
                survey.getAnonymised(),
                survey.getMinResponseThreshold(),
                survey.getStatus(),
                questions);
    }
}
