package com.deiconnect.survey.service;

import com.deiconnect.common.audit.AuditLogWriter;
import com.deiconnect.common.exception.ConflictException;
import com.deiconnect.common.exception.ForbiddenOperationException;
import com.deiconnect.common.exception.ResourceNotFoundException;
import com.deiconnect.survey.dto.CreateQuestionRequest;
import com.deiconnect.survey.dto.QuestionResponse;
import com.deiconnect.survey.dto.UpdateQuestionRequest;
import com.deiconnect.survey.entity.InclusionSurvey;
import com.deiconnect.survey.entity.SurveyQuestion;
import com.deiconnect.survey.enums.QuestionType;
import com.deiconnect.survey.enums.SurveyDimension;
import com.deiconnect.survey.enums.SurveyStatus;
import com.deiconnect.survey.mapper.SurveyQuestionMapper;
import com.deiconnect.survey.repository.SurveyQuestionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SurveyQuestionServiceTest {

    @Mock
    private SurveyQuestionRepository questionRepository;

    @Mock
    private SurveyQuestionMapper questionMapper;

    @Mock
    private SurveyService surveyService;

    @Mock
    private AuditLogWriter auditLogWriter;

    @InjectMocks
    private SurveyQuestionService service;

    @Test
    void shouldAddQuestionSuccessfully() {
        CreateQuestionRequest request = new CreateQuestionRequest(
                "Do you feel included?", QuestionType.LIKERT_SCALE, SurveyDimension.BELONGING, true, 1);

        InclusionSurvey survey = new InclusionSurvey();
        survey.setId(100L);
        survey.setStatus(SurveyStatus.DRAFT);

        when(surveyService.findOrThrow(100L)).thenReturn(survey);
        when(questionMapper.toEntity(any(CreateQuestionRequest.class))).thenReturn(new SurveyQuestion());

        SurveyQuestion savedQuestion = new SurveyQuestion();
        savedQuestion.setId(500L);
        when(questionRepository.save(any(SurveyQuestion.class))).thenReturn(savedQuestion);

        QuestionResponse expected = new QuestionResponse(500L, 100L, "Do you feel included?", QuestionType.LIKERT_SCALE, SurveyDimension.BELONGING, true, 1);
        when(questionMapper.toResponse(savedQuestion)).thenReturn(expected);

        QuestionResponse actual = service.add(100L, request);

        assertThat(actual).isEqualTo(expected);
        verify(auditLogWriter).record("ADD_QUESTION", "SurveyQuestion", 500L);
    }

    @Test
    void shouldThrowConflictWhenAddingToNonDraftSurvey() {
        CreateQuestionRequest request = new CreateQuestionRequest(
                "Do you feel included?", QuestionType.LIKERT_SCALE, SurveyDimension.BELONGING, true, 1);

        InclusionSurvey survey = new InclusionSurvey();
        survey.setId(100L);
        survey.setStatus(SurveyStatus.ACTIVE); // active survey questions cannot be modified

        when(surveyService.findOrThrow(100L)).thenReturn(survey);

        assertThatThrownBy(() -> service.add(100L, request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("only be modified while the survey is DRAFT");
    }

    @Test
    void shouldUpdateQuestionSuccessfully() {
        UpdateQuestionRequest request = new UpdateQuestionRequest(
                "Do you feel included updated?", QuestionType.LIKERT_SCALE, SurveyDimension.BELONGING, true, 1);

        InclusionSurvey survey = new InclusionSurvey();
        survey.setId(100L);
        survey.setStatus(SurveyStatus.DRAFT);

        SurveyQuestion existing = new SurveyQuestion();
        existing.setId(500L);
        existing.setSurvey(survey);

        when(questionRepository.findById(500L)).thenReturn(Optional.of(existing));
        when(questionRepository.save(existing)).thenReturn(existing);

        service.update(100L, 500L, request);

        assertThat(existing.getQuestionText()).isEqualTo("Do you feel included updated?");
        verify(auditLogWriter).record("UPDATE_QUESTION", "SurveyQuestion", 500L);
    }
}
