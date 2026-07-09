package com.deiconnect.survey.mapper;

import com.deiconnect.survey.dto.CreateQuestionRequest;
import com.deiconnect.survey.dto.QuestionResponse;
import com.deiconnect.survey.entity.SurveyQuestion;
import org.springframework.stereotype.Component;

@Component
public class SurveyQuestionMapper {

    public SurveyQuestion toEntity(CreateQuestionRequest request) {
        return SurveyQuestion.builder()
                .questionText(request.questionText())
                .questionType(request.questionType())
                .dimension(request.dimension())
                .mandatory(request.mandatory())
                .sequenceOrder(request.sequenceOrder())
                .build();
    }

    public QuestionResponse toResponse(SurveyQuestion question) {
        return new QuestionResponse(
                question.getId(),
                question.getSurvey() == null ? null : question.getSurvey().getId(),
                question.getQuestionText(),
                question.getQuestionType(),
                question.getDimension(),
                question.getMandatory(),
                question.getSequenceOrder());
    }
}
