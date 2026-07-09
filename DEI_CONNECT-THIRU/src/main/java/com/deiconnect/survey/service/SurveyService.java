package com.deiconnect.survey.service;

import com.deiconnect.common.audit.AuditLogWriter;
import com.deiconnect.common.enums.Role;
import com.deiconnect.common.exception.ConflictException;
import com.deiconnect.common.exception.ResourceNotFoundException;
import com.deiconnect.survey.dto.CreateQuestionRequest;
import com.deiconnect.survey.dto.CreateSurveyRequest;
import com.deiconnect.survey.dto.SurveyResponse;
import com.deiconnect.survey.dto.UpdateSurveyRequest;
import com.deiconnect.survey.entity.InclusionSurvey;
import com.deiconnect.survey.entity.SurveyQuestion;
import com.deiconnect.survey.enums.SurveyStatus;
import com.deiconnect.survey.mapper.SurveyMapper;
import com.deiconnect.survey.mapper.SurveyQuestionMapper;
import com.deiconnect.survey.repository.InclusionSurveyRepository;
import com.deiconnect.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Service
@RequiredArgsConstructor
public class SurveyService {

    private final InclusionSurveyRepository surveyRepository;
    private final SurveyMapper surveyMapper;
    private final SurveyQuestionMapper questionMapper;
    private final AuditLogWriter auditLogWriter;

    @Transactional
    public SurveyResponse create(CreateSurveyRequest request) {
        InclusionSurvey survey = InclusionSurvey.builder()
                .surveyName(request.surveyName())
                .surveyType(request.surveyType())
                .launchDate(request.launchDate())
                .closeDate(request.closeDate())
                .targetAudience(request.targetAudience())
                .anonymised(request.anonymised() == null ? Boolean.TRUE : request.anonymised())
                .minResponseThreshold(request.minResponseThreshold())
                .status(SurveyStatus.DRAFT)
                .build();

        if (request.questions() != null) {
            for (CreateQuestionRequest q : request.questions()) {
                SurveyQuestion question = questionMapper.toEntity(q);
                survey.addQuestion(question);
            }
        }

        survey = surveyRepository.save(survey);
        auditLogWriter.record("CREATE_SURVEY", "InclusionSurvey", survey.getId());
        return surveyMapper.toResponseWithQuestions(survey);
    }

    @Transactional
    public SurveyResponse update(Long id, UpdateSurveyRequest request) {
        InclusionSurvey survey = findOrThrow(id);
        requireStatus(survey, SurveyStatus.DRAFT, "update");
        survey.setSurveyName(request.surveyName());
        survey.setSurveyType(request.surveyType());
        survey.setLaunchDate(request.launchDate());
        survey.setCloseDate(request.closeDate());
        survey.setTargetAudience(request.targetAudience());
        survey.setAnonymised(request.anonymised() == null ? survey.getAnonymised() : request.anonymised());
        survey.setMinResponseThreshold(request.minResponseThreshold());
        survey = surveyRepository.save(survey);
        auditLogWriter.record("UPDATE_SURVEY", "InclusionSurvey", survey.getId());
        return surveyMapper.toResponseWithQuestions(survey);
    }

    @Transactional
    public void delete(Long id) {
        InclusionSurvey survey = findOrThrow(id);
        requireStatus(survey, SurveyStatus.DRAFT, "delete");
        surveyRepository.delete(survey); // cascade removes questions
        auditLogWriter.record("DELETE_SURVEY", "InclusionSurvey", id);
    }

    @Transactional(readOnly = true)
    public Page<SurveyResponse> list(SurveyStatus status, Pageable pageable) {
        SurveyStatus effective = restrictForEmployee(status);
        Page<InclusionSurvey> page = (effective == null)
                ? surveyRepository.findAll(pageable)
                : surveyRepository.findByStatus(effective, pageable);
        return page.map(surveyMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public SurveyResponse getById(Long id) {
        InclusionSurvey survey = findOrThrow(id);
       
        if (SecurityUtils.getCurrentRole() == Role.EMPLOYEE && survey.getStatus() != SurveyStatus.ACTIVE) {
            throw new ResourceNotFoundException("InclusionSurvey", id);
        }
        return surveyMapper.toResponseWithQuestions(survey);
    }

    @Transactional
    public SurveyResponse launch(Long id) {
        InclusionSurvey survey = findOrThrow(id);
        requireStatus(survey, SurveyStatus.DRAFT, "launch");
        if (survey.getQuestions().isEmpty()) {
            throw new ConflictException("Cannot launch a survey with no questions");
        }
        survey.setStatus(SurveyStatus.ACTIVE);
        survey = surveyRepository.save(survey);
        auditLogWriter.record("LAUNCH_SURVEY", "InclusionSurvey", survey.getId());
        return surveyMapper.toResponse(survey);
    }

    @Transactional
    public SurveyResponse close(Long id) {
        InclusionSurvey survey = findOrThrow(id);
        requireStatus(survey, SurveyStatus.ACTIVE, "close");
        survey.setStatus(SurveyStatus.CLOSED);
        survey = surveyRepository.save(survey);
        auditLogWriter.record("CLOSE_SURVEY", "InclusionSurvey", survey.getId());
        return surveyMapper.toResponse(survey);
    }

    @Transactional
    public SurveyResponse publishResults(Long id) {
        InclusionSurvey survey = findOrThrow(id);
        requireStatus(survey, SurveyStatus.CLOSED, "publish results for");
        survey.setStatus(SurveyStatus.PUBLISHED);
        survey = surveyRepository.save(survey);
        auditLogWriter.record("PUBLISH_SURVEY", "InclusionSurvey", survey.getId());
        return surveyMapper.toResponse(survey);
    }

   

    public InclusionSurvey findOrThrow(Long id) {
        return surveyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("InclusionSurvey", id));
    }

    private void requireStatus(InclusionSurvey survey, SurveyStatus required, String action) {
        if (survey.getStatus() != required) {
            throw new ConflictException("Cannot " + action + " a survey in status " + survey.getStatus()
                    + " (required: " + required + ")");
        }
    }

    private SurveyStatus restrictForEmployee(SurveyStatus requested) {
        if (SecurityUtils.getCurrentRole() == Role.EMPLOYEE) {
            return SurveyStatus.ACTIVE; // employees only ever see active surveys
        }
        return requested;
    }
}
