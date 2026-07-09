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
import com.deiconnect.survey.enums.SurveyStatus;
import com.deiconnect.survey.mapper.SurveyQuestionMapper;
import com.deiconnect.survey.repository.SurveyQuestionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;


@Service
@RequiredArgsConstructor
public class SurveyQuestionService {

    private final SurveyQuestionRepository questionRepository;
    private final SurveyQuestionMapper questionMapper;
    private final SurveyService surveyService;
    private final AuditLogWriter auditLogWriter;

    @Transactional(readOnly = true)
    public List<QuestionResponse> listForSurvey(Long surveyId) {
       
        surveyService.getById(surveyId);
        return questionRepository.findBySurvey_IdOrderBySequenceOrderAsc(surveyId).stream()
                .map(questionMapper::toResponse)
                .toList();
    }

    @Transactional
    public QuestionResponse add(Long surveyId, CreateQuestionRequest request) {
        InclusionSurvey survey = surveyService.findOrThrow(surveyId);
        requireDraft(survey);
        SurveyQuestion question = questionMapper.toEntity(request);
        question.setSurvey(survey);
        question = questionRepository.save(question);
        auditLogWriter.record("ADD_QUESTION", "SurveyQuestion", question.getId());
        return questionMapper.toResponse(question);
    }

    @Transactional
    public QuestionResponse update(Long surveyId, Long questionId, UpdateQuestionRequest request) {
        SurveyQuestion question = loadInSurvey(surveyId, questionId);
        requireDraft(question.getSurvey());
        question.setQuestionText(request.questionText());
        question.setQuestionType(request.questionType());
        question.setDimension(request.dimension());
        question.setMandatory(request.mandatory());
        question.setSequenceOrder(request.sequenceOrder());
        question = questionRepository.save(question);
        auditLogWriter.record("UPDATE_QUESTION", "SurveyQuestion", question.getId());
        return questionMapper.toResponse(question);
    }

    @Transactional
    public void delete(Long surveyId, Long questionId) {
        SurveyQuestion question = loadInSurvey(surveyId, questionId);
        requireDraft(question.getSurvey());
        questionRepository.delete(question);
        auditLogWriter.record("DELETE_QUESTION", "SurveyQuestion", questionId);
    }


    private SurveyQuestion loadInSurvey(Long surveyId, Long questionId) {
        SurveyQuestion question = questionRepository.findById(questionId)
                .orElseThrow(() -> new ResourceNotFoundException("SurveyQuestion", questionId));
        if (!question.getSurvey().getId().equals(surveyId)) {
            throw new ForbiddenOperationException("Question does not belong to survey " + surveyId);
        }
        return question;
    }

    private void requireDraft(InclusionSurvey survey) {
        if (survey.getStatus() != SurveyStatus.DRAFT) {
            throw new ConflictException("Questions can only be modified while the survey is DRAFT "
                    + "(current: " + survey.getStatus() + ")");
        }
    }
}
