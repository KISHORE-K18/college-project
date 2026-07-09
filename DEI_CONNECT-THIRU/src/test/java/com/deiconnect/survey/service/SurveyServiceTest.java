package com.deiconnect.survey.service;

import com.deiconnect.common.audit.AuditLogWriter;
import com.deiconnect.common.enums.Role;
import com.deiconnect.common.exception.ConflictException;
import com.deiconnect.common.exception.ResourceNotFoundException;
import com.deiconnect.security.SecurityUtils;
import com.deiconnect.survey.dto.CreateSurveyRequest;
import com.deiconnect.survey.dto.SurveyResponse;
import com.deiconnect.survey.dto.UpdateSurveyRequest;
import com.deiconnect.survey.entity.InclusionSurvey;
import com.deiconnect.survey.entity.SurveyQuestion;
import com.deiconnect.survey.enums.SurveyStatus;
import com.deiconnect.survey.enums.SurveyType;
import com.deiconnect.survey.mapper.SurveyMapper;
import com.deiconnect.survey.mapper.SurveyQuestionMapper;
import com.deiconnect.survey.repository.InclusionSurveyRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SurveyServiceTest {

    @Mock
    private InclusionSurveyRepository surveyRepository;

    @Mock
    private SurveyMapper surveyMapper;

    @Mock
    private SurveyQuestionMapper questionMapper;

    @Mock
    private AuditLogWriter auditLogWriter;

    @InjectMocks
    private SurveyService service;

    @Test
    void shouldCreateSurveySuccessfully() {
        CreateSurveyRequest request = new CreateSurveyRequest(
                "Annual Survey", SurveyType.ANNUAL, LocalDate.now(), LocalDate.now().plusDays(10), "All employees", true, 5, List.of());

        InclusionSurvey saved = new InclusionSurvey();
        saved.setId(100L);
        when(surveyRepository.save(any(InclusionSurvey.class))).thenReturn(saved);

        SurveyResponse expected = new SurveyResponse(100L, "Annual Survey", SurveyType.ANNUAL, LocalDate.now(), LocalDate.now().plusDays(10), "All employees", true, 5, SurveyStatus.DRAFT, List.of());
        when(surveyMapper.toResponseWithQuestions(saved)).thenReturn(expected);

        SurveyResponse actual = service.create(request);

        assertThat(actual).isEqualTo(expected);
        verify(auditLogWriter).record("CREATE_SURVEY", "InclusionSurvey", 100L);
    }

    @Test
    void shouldUpdateSurveySuccessfully() {
        UpdateSurveyRequest request = new UpdateSurveyRequest(
                "Annual Survey updated", SurveyType.ANNUAL, LocalDate.now(), LocalDate.now().plusDays(10), "All employees", true, 5);

        InclusionSurvey existing = new InclusionSurvey();
        existing.setId(100L);
        existing.setStatus(SurveyStatus.DRAFT);

        when(surveyRepository.findById(100L)).thenReturn(Optional.of(existing));
        when(surveyRepository.save(existing)).thenReturn(existing);

        service.update(100L, request);

        assertThat(existing.getSurveyName()).isEqualTo("Annual Survey updated");
        verify(auditLogWriter).record("UPDATE_SURVEY", "InclusionSurvey", 100L);
    }

    @Test
    void shouldThrowConflictWhenUpdatingNonDraftSurvey() {
        UpdateSurveyRequest request = new UpdateSurveyRequest(
                "Annual Survey updated", SurveyType.ANNUAL, LocalDate.now(), LocalDate.now().plusDays(10), "All employees", true, 5);

        InclusionSurvey existing = new InclusionSurvey();
        existing.setId(100L);
        existing.setStatus(SurveyStatus.ACTIVE); // active survey cannot be updated

        when(surveyRepository.findById(100L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.update(100L, request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Cannot update a survey in status ACTIVE");
    }

    @Test
    void shouldLaunchSurveySuccessfully() {
        InclusionSurvey survey = new InclusionSurvey();
        survey.setId(100L);
        survey.setStatus(SurveyStatus.DRAFT);
        survey.addQuestion(new SurveyQuestion()); // must have questions to launch

        when(surveyRepository.findById(100L)).thenReturn(Optional.of(survey));
        when(surveyRepository.save(survey)).thenReturn(survey);

        service.launch(100L);

        assertThat(survey.getStatus()).isEqualTo(SurveyStatus.ACTIVE);
        verify(auditLogWriter).record("LAUNCH_SURVEY", "InclusionSurvey", 100L);
    }

    @Test
    void shouldThrowConflictWhenLaunchingSurveyWithNoQuestions() {
        InclusionSurvey survey = new InclusionSurvey();
        survey.setId(100L);
        survey.setStatus(SurveyStatus.DRAFT);

        when(surveyRepository.findById(100L)).thenReturn(Optional.of(survey));

        assertThatThrownBy(() -> service.launch(100L))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("no questions");
    }
}
