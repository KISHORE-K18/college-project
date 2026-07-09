package com.deiconnect.survey.service;

import com.deiconnect.common.audit.AuditLogWriter;
import com.deiconnect.common.enums.Role;
import com.deiconnect.common.exception.ConflictException;
import com.deiconnect.common.exception.ForbiddenOperationException;
import com.deiconnect.common.exception.PrivacyThresholdViolationException;
import com.deiconnect.iam.entity.User;
import com.deiconnect.iam.repository.UserRepository;
import com.deiconnect.security.DeiUserPrincipal;
import com.deiconnect.security.SecurityUtils;
import com.deiconnect.survey.dto.AnswerItem;
import com.deiconnect.survey.dto.SubmitAcknowledgement;
import com.deiconnect.survey.dto.SubmitSurveyRequest;
import com.deiconnect.survey.dto.SummaryResponse;
import com.deiconnect.survey.entity.InclusionSurvey;
import com.deiconnect.survey.entity.SurveyParticipation;
import com.deiconnect.survey.entity.SurveyQuestion;
import com.deiconnect.survey.entity.SurveyResponseSummary;
import com.deiconnect.survey.enums.QuestionType;
import com.deiconnect.survey.enums.SummaryScope;
import com.deiconnect.survey.enums.SummaryStatus;
import com.deiconnect.survey.enums.SurveyStatus;
import com.deiconnect.survey.mapper.SurveyResponseSummaryMapper;
import com.deiconnect.survey.repository.SurveyParticipationRepository;
import com.deiconnect.survey.repository.SurveyQuestionRepository;
import com.deiconnect.survey.repository.SurveyResponseSummaryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SurveyResponseServiceTest {

    @Mock
    private SurveyService surveyService;

    @Mock
    private SurveyQuestionRepository questionRepository;

    @Mock
    private SurveyResponseSummaryRepository summaryRepository;

    @Mock
    private SurveyParticipationRepository participationRepository;

    @Mock
    private SurveyResponseSummaryMapper summaryMapper;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditLogWriter auditLogWriter;

    @InjectMocks
    private SurveyResponseService service;

    @Test
    void shouldSubmitSurveySuccessfully() {
        SubmitSurveyRequest request = new SubmitSurveyRequest(List.of(
                new AnswerItem(1L, 4, null), // Likert 4 -> normalized to 75.0
                new AnswerItem(2L, 1, null)  // Binary 1 -> normalized to 100.0
        ));

        DeiUserPrincipal principal = new DeiUserPrincipal(10L, "EMP010", "user@test.com", "pass", Role.EMPLOYEE, true);
        InclusionSurvey survey = new InclusionSurvey();
        survey.setId(100L);
        survey.setStatus(SurveyStatus.ACTIVE);
        survey.setLaunchDate(LocalDate.now().minusDays(1));
        survey.setCloseDate(LocalDate.now().plusDays(5));

        when(surveyService.findOrThrow(100L)).thenReturn(survey);
        when(participationRepository.existsBySurvey_IdAndEmployeeUserId(100L, 10L)).thenReturn(false);

        SurveyQuestion q1 = new SurveyQuestion();
        q1.setId(1L);
        q1.setQuestionType(QuestionType.LIKERT_SCALE);
        SurveyQuestion q2 = new SurveyQuestion();
        q2.setId(2L);
        q2.setQuestionType(QuestionType.BINARY);

        when(questionRepository.findBySurvey_IdOrderBySequenceOrderAsc(100L)).thenReturn(List.of(q1, q2));

        User user = User.builder()
                .id(10L)
                .departmentId(101L)
                .gradeId(1L)
                .build();
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));

        when(summaryRepository.findBySurvey_IdAndScopeAndScopeValue(100L, SummaryScope.DEPARTMENT, "101"))
                .thenReturn(Optional.empty());
        when(summaryRepository.findBySurvey_IdAndScopeAndScopeValue(100L, SummaryScope.GRADE, "1"))
                .thenReturn(Optional.empty());

        try (MockedStatic<SecurityUtils> securityUtilsMock = Mockito.mockStatic(SecurityUtils.class)) {
            securityUtilsMock.when(SecurityUtils::requireCurrentPrincipal).thenReturn(principal);

            SubmitAcknowledgement ack = service.submit(100L, request);

            assertThat(ack.surveyId()).isEqualTo(100L);
            assertThat(ack.accepted()).isTrue();

            verify(participationRepository).save(any(SurveyParticipation.class));
            verify(summaryRepository, times(2)).save(any(SurveyResponseSummary.class));
            verify(auditLogWriter).record(10L, "SUBMIT_SURVEY", "InclusionSurvey", 100L);
        }
    }

    @Test
    void shouldThrowConflictWhenSubmittingDuplicateSurvey() {
        SubmitSurveyRequest request = new SubmitSurveyRequest(List.of());
        DeiUserPrincipal principal = new DeiUserPrincipal(10L, "EMP010", "user@test.com", "pass", Role.EMPLOYEE, true);
        InclusionSurvey survey = new InclusionSurvey();
        survey.setId(100L);
        survey.setStatus(SurveyStatus.ACTIVE);

        when(surveyService.findOrThrow(100L)).thenReturn(survey);
        when(participationRepository.existsBySurvey_IdAndEmployeeUserId(100L, 10L)).thenReturn(true);

        try (MockedStatic<SecurityUtils> securityUtilsMock = Mockito.mockStatic(SecurityUtils.class)) {
            securityUtilsMock.when(SecurityUtils::requireCurrentPrincipal).thenReturn(principal);

            assertThatThrownBy(() -> service.submit(100L, request))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("already submitted");
        }
    }

    @Test
    void shouldPublishSummarySuccessfully() {
        InclusionSurvey survey = new InclusionSurvey();
        survey.setId(100L);
        survey.setMinResponseThreshold(5);

        SurveyResponseSummary summary = new SurveyResponseSummary();
        summary.setId(500L);
        summary.setSurvey(survey);
        summary.setRespondentCount(10); // Above threshold (5)
        summary.setStatus(SummaryStatus.COMPUTED);

        when(summaryRepository.findById(500L)).thenReturn(Optional.of(summary));
        when(summaryRepository.save(summary)).thenReturn(summary);

        SummaryResponse response = new SummaryResponse(
                500L, 100L, SummaryScope.DEPARTMENT, "GLOBAL", 10, 80.0, "positive", SummaryStatus.PUBLISHED, false);
        when(summaryMapper.toResponse(summary, 5)).thenReturn(response);

        SummaryResponse result = service.publishSummary(100L, 500L);

        assertThat(result.status()).isEqualTo(SummaryStatus.PUBLISHED);
        verify(auditLogWriter).record("PUBLISH_SUMMARY", "SurveyResponseSummary", 500L);
    }

    @Test
    void shouldThrowPrivacyThresholdOnPublishWhenBelowThreshold() {
        InclusionSurvey survey = new InclusionSurvey();
        survey.setId(100L);
        survey.setMinResponseThreshold(5);

        SurveyResponseSummary summary = new SurveyResponseSummary();
        summary.setId(500L);
        summary.setSurvey(survey);
        summary.setRespondentCount(3); // Below threshold (5)

        when(summaryRepository.findById(500L)).thenReturn(Optional.of(summary));

        assertThatThrownBy(() -> service.publishSummary(100L, 500L))
                .isInstanceOf(PrivacyThresholdViolationException.class)
                .hasMessageContaining("below the minimum response threshold");
    }
}
