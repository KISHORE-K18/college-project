package com.deiconnect.survey.service;

import com.deiconnect.common.audit.AuditLogWriter;
import com.deiconnect.common.exception.ConflictException;
import com.deiconnect.common.exception.ForbiddenOperationException;
import com.deiconnect.common.exception.PrivacyThresholdViolationException;
import com.deiconnect.common.exception.ResourceNotFoundException;
import com.deiconnect.iam.entity.User;
import com.deiconnect.iam.repository.UserRepository;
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
import com.deiconnect.security.DeiUserPrincipal;
import com.deiconnect.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


@Service
@RequiredArgsConstructor
public class SurveyResponseService {

    private final SurveyService surveyService;
    private final SurveyQuestionRepository questionRepository;
    private final SurveyResponseSummaryRepository summaryRepository;
    private final SurveyParticipationRepository participationRepository;
    private final SurveyResponseSummaryMapper summaryMapper;
    private final UserRepository userRepository;
    private final AuditLogWriter auditLogWriter;

    @Transactional
    public SubmitAcknowledgement submit(Long surveyId, SubmitSurveyRequest request) {
        DeiUserPrincipal principal = SecurityUtils.requireCurrentPrincipal();
        InclusionSurvey survey = surveyService.findOrThrow(surveyId);

        validateOpenForSubmission(survey);

        
        if (participationRepository.existsBySurvey_IdAndEmployeeUserId(surveyId, principal.getId())) {
            throw new ConflictException("You have already submitted this survey");
        }

        Map<Long, SurveyQuestion> questions = loadQuestions(surveyId);
        double submissionScore = scoreSubmission(survey, questions, request.answers());

     
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User", principal.getId()));
        if (user.getDepartmentId() != null) {
            updateRunningSummary(survey, SummaryScope.DEPARTMENT,
                    String.valueOf(user.getDepartmentId()), submissionScore);
        }
        if (user.getGradeId() != null) {
            updateRunningSummary(survey, SummaryScope.GRADE,
                    String.valueOf(user.getGradeId()), submissionScore);
        }

        participationRepository.save(SurveyParticipation.builder()
                .survey(survey)
                .employeeUserId(principal.getId())
                .build());

      
        auditLogWriter.record(principal.getId(), "SUBMIT_SURVEY", "InclusionSurvey", surveyId);

        return new SubmitAcknowledgement(surveyId, true,
                "Your anonymous response has been recorded. Thank you for participating.");
    }

    @Transactional(readOnly = true)
    public Page<SummaryResponse> getSummaries(Long surveyId, Pageable pageable) {
        InclusionSurvey survey = surveyService.findOrThrow(surveyId);
        int threshold = survey.getMinResponseThreshold();
        auditLogWriter.record("VIEW_SUMMARIES", "SurveyResponseSummary", surveyId);
        return summaryRepository.findBySurvey_Id(surveyId, pageable)
                .map(s -> summaryMapper.toResponse(s, threshold));
    }

    @Transactional
    public SummaryResponse publishSummary(Long surveyId, Long summaryId) {
        SurveyResponseSummary summary = summaryRepository.findById(summaryId)
                .orElseThrow(() -> new ResourceNotFoundException("SurveyResponseSummary", summaryId));
        if (!summary.getSurvey().getId().equals(surveyId)) {
            throw new ForbiddenOperationException("Summary does not belong to survey " + surveyId);
        }
        int threshold = summary.getSurvey().getMinResponseThreshold();

     
        if (summary.getRespondentCount() == null || summary.getRespondentCount() < threshold) {
            throw new PrivacyThresholdViolationException(
                    "Cannot publish a summary below the minimum response threshold");
        }
        summary.setStatus(SummaryStatus.PUBLISHED);
        summary = summaryRepository.save(summary);
        auditLogWriter.record("PUBLISH_SUMMARY", "SurveyResponseSummary", summary.getId());
        return summaryMapper.toResponse(summary, threshold);
    }

  

    private void validateOpenForSubmission(InclusionSurvey survey) {
        if (survey.getStatus() != SurveyStatus.ACTIVE) {
            throw new ConflictException("Survey is not open for responses (status: "
                    + survey.getStatus() + ")");
        }
        LocalDate today = LocalDate.now();
        if (survey.getLaunchDate() != null && today.isBefore(survey.getLaunchDate())) {
            throw new ConflictException("Survey has not launched yet");
        }
        if (survey.getCloseDate() != null && today.isAfter(survey.getCloseDate())) {
            throw new ConflictException("Survey response window has closed");
        }
    }

    private Map<Long, SurveyQuestion> loadQuestions(Long surveyId) {
        Map<Long, SurveyQuestion> map = new HashMap<>();
        for (SurveyQuestion q : questionRepository.findBySurvey_IdOrderBySequenceOrderAsc(surveyId)) {
            map.put(q.getId(), q);
        }
        return map;
    }

    
    private double scoreSubmission(InclusionSurvey survey, Map<Long, SurveyQuestion> questions,
                                   List<AnswerItem> answers) {
        Map<Long, AnswerItem> answered = new HashMap<>();
        for (AnswerItem a : answers) {
            SurveyQuestion question = questions.get(a.questionId());
            if (question == null) {
                throw new ForbiddenOperationException(
                        "Answer references a question not in this survey: " + a.questionId());
            }
            answered.put(a.questionId(), a);
        }

        double sum = 0.0;
        int numericCount = 0;

        for (SurveyQuestion question : questions.values()) {
            AnswerItem answer = answered.get(question.getId());
            boolean hasValue = answer != null
                    && (answer.numericValue() != null
                    || (answer.textValue() != null && !answer.textValue().isBlank()));

            if (Boolean.TRUE.equals(question.getMandatory()) && !hasValue) {
                throw new ConflictException("Mandatory question not answered: " + question.getId());
            }
            if (answer == null) {
                continue;
            }

            Double normalised = normalise(question.getQuestionType(), answer.numericValue());
            if (normalised != null) {
                sum += normalised;
                numericCount++;
            }
        }

        return numericCount == 0 ? 0.0 : round(sum / numericCount);
    }

    
    private Double normalise(QuestionType type, Integer value) {
        return switch (type) {
            case LIKERT_SCALE -> {
                if (value == null) {
                    yield null;
                }
                if (value < 1 || value > 5) {
                    throw new ConflictException("Likert answer must be between 1 and 5");
                }
                yield ((value - 1) / 4.0) * 100.0;
            }
            case BINARY -> {
                if (value == null) {
                    yield null;
                }
                if (value != 0 && value != 1) {
                    throw new ConflictException("Binary answer must be 0 or 1");
                }
                yield value * 100.0;
            }
          //  case OPEN_TEXT -> null;
        };
    }

    private void updateRunningSummary(InclusionSurvey survey, SummaryScope scope,
                                      String scopeValue, double submissionScore) {
        SurveyResponseSummary summary = summaryRepository
                .findBySurvey_IdAndScopeAndScopeValue(survey.getId(), scope, scopeValue)
                .orElseGet(() -> SurveyResponseSummary.builder()
                        .survey(survey)
                        .scope(scope)
                        .scopeValue(scopeValue)
                        .respondentCount(0)
                        .inclusionIndex(0.0)
                        .status(SummaryStatus.COMPUTED)
                        .build());

        int oldCount = summary.getRespondentCount() == null ? 0 : summary.getRespondentCount();
        double oldIndex = summary.getInclusionIndex() == null ? 0.0 : summary.getInclusionIndex();
        int newCount = oldCount + 1;
        double newIndex = round(((oldIndex * oldCount) + submissionScore) / newCount);

        summary.setRespondentCount(newCount);
        summary.setInclusionIndex(newIndex);
        summaryRepository.save(summary);
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
